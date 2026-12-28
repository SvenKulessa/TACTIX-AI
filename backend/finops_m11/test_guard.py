import multiprocessing as mp
import sqlite3
import tempfile
import unittest
from concurrent.futures import ProcessPoolExecutor
from contextlib import closing
from datetime import datetime, timezone
from pathlib import Path

from guard import Guard, Denied, initialize, MCPAdapter, LIMIT, PROJECT, MODEL, PRICE, PROCESSES


def configure_worker(start):
    global barrier
    barrier = start


def race(path, key, amount):
    g = Guard(path)
    barrier.wait(timeout=15)
    try:
        return g.reserve(key, "chat", MODEL, amount, synthetic=True)
    except Denied:
        return "DENIED"


class TransactionTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.path = Path(tmp.name) / "fixture.db"
        initialize(self.path)
        self.month = 1
        self.g = Guard(self.path, clock=lambda: datetime(2026, self.month, 1, tzinfo=timezone.utc))

    def reserve(self, key, units=1):
        return self.g.reserve(key, "chat", MODEL, units, synthetic=True)

    def compete(self, ids, amount):
        ctx = mp.get_context("spawn")
        with ProcessPoolExecutor(6, mp_context=ctx, initializer=configure_worker,
                                 initargs=(ctx.Barrier(6),)) as pool:
            jobs = [pool.submit(race, self.path, k, amount) for k in ids]
            return [j.result(timeout=30) for j in jobs]

    def read_ledger(self, query):
        # The worker pool has exited. Verify committed state using a fresh read-only handle.
        with closing(sqlite3.connect(self.path.as_uri() + "?mode=ro", uri=True)) as db:
            return db.execute(query).fetchall()

    def test_budget_race(self):
        ids = list("abcdef")
        results = self.compete(ids, 1_000_000)
        self.assertEqual(results.count("RESERVED_SYNTHETIC"), 4)
        self.assertEqual(results.count("DENIED"), 2)
        accepted = [key for key, result in zip(ids, results) if result == "RESERVED_SYNTHETIC"]
        self.assertEqual(Guard(self.path).recover(), sorted(accepted))
        totals = self.read_ledger("""
            SELECT COUNT(*), SUM(reserved), COUNT(actual), COUNT(receipt), COUNT(closed)
            FROM ledger
        """)
        self.assertEqual(LIMIT, 4_000_000)
        self.assertEqual(totals, [(4, LIMIT, 0, 0, 0)])

    def test_same_id_race(self):
        results = self.compete(["same"] * 6, 1)
        self.assertEqual(results.count("RESERVED_SYNTHETIC"), 1)
        self.assertEqual(results.count("REPLAY_HELD"), 5)
        self.assertEqual(Guard(self.path).recover(), ["same"])
        rows = self.read_ledger("""
            SELECT id, process, model, price_ref, units, reserved, actual, receipt, closed
            FROM ledger
        """)
        self.assertEqual(rows, [("same", "chat", MODEL, PRICE, 1, 1, None, None, None)])

    def test_lost_reply_and_changed_retry(self):
        self.reserve("a", LIMIT)
        self.assertEqual(Guard(self.path).recover(), ["a"])
        self.assertEqual(self.reserve("a", LIMIT), "REPLAY_HELD")
        self.assertRaises(Denied, self.reserve, "a", 2)
        self.assertRaises(Denied, self.reserve, "b")

    def test_rollover_and_late_receipt(self):
        self.reserve("a", LIMIT)
        self.month = 2
        self.assertRaises(Denied, self.reserve, "b")
        self.g.settle_fixture("a", "r", LIMIT - 1)
        self.reserve("b")
        self.assertRaises(Denied, self.reserve, "c")
        self.month = 3
        self.reserve("c", LIMIT - 1)
        self.assertEqual(self.g.recover(), ["b", "c"])

    def test_settlement_conflict_and_receipt_reuse(self):
        self.reserve("a")
        self.reserve("b")
        for _ in range(2):
            self.assertEqual(self.g.settle_fixture("a", "r", 0), "SETTLED")
        self.assertEqual(self.reserve("a"), "REPLAY_SETTLED")
        self.assertRaises(Denied, self.g.settle_fixture, "a", "r", 1)
        self.assertRaises(Denied, self.g.settle_fixture, "b", "r", 0)
        self.assertEqual(self.g.recover(), ["b"])

    def test_overrun_freezes_after_restart(self):
        self.reserve("a")
        self.assertEqual(self.g.settle_fixture("a", "r", 2), "FROZEN")
        self.g = Guard(self.path)
        self.assertRaises(Denied, self.reserve, "b")

    def test_clock_regression(self):
        self.month = 2
        self.reserve("a")
        self.month = 1
        self.assertRaises(Denied, self.reserve, "b")

    def test_missing_database_no_reset(self):
        self.path.unlink()
        self.assertRaises(Denied, self.reserve, "a")
        self.assertFalse(self.path.exists())

    def test_interrupted_transaction(self):
        self.reserve("a", LIMIT)
        with self.assertRaises(RuntimeError):
            with self.g.transaction() as (db, _):
                db.execute("DELETE FROM ledger")
                raise RuntimeError("interruption")
        self.assertRaises(Denied, self.reserve, "b")

    def test_mcp_process_bindings(self):
        self.assertRaises(Denied, MCPAdapter, self.g, "other", "chat")
        for process in PROCESSES:
            adapter = MCPAdapter(self.g, PROJECT, process)
            args = dict(request_id=process, model=MODEL, units=1)
            self.assertEqual(adapter.call(adapter.name, args),
                             dict(status="RESERVED_SYNTHETIC", live_allowed=False))
            self.assertEqual(adapter.call("settle", args)["status"], "DENIED")
            for override in [dict(price=0), dict(fallback=True), dict(model="unknown"),
                             dict(process="chat"), dict(units=True), dict(units=0),
                             dict(units=-1), dict(units=1.5), dict(live_allowed=True)]:
                self.assertEqual(adapter.call(adapter.name, args | override)["status"], "DENIED")
        self.assertEqual(len(self.g.recover()), 5)
        self.assertRaises(Denied, self.g.reserve, "live", "chat", MODEL, 1)

    def test_cross_process_replay(self):
        self.reserve("a")
        self.assertRaises(Denied, self.g.reserve, "a", "player_extract", MODEL, 1,
                          synthetic=True)


if __name__ == "__main__":
    unittest.main()
