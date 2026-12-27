"""Only synthetic fixtures in the disposable cluster, never an existing DB."""
import hashlib
import json
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from threading import Barrier
import tempfile
import unittest

import psycopg
from psycopg.types.json import Jsonb
from cluster import Cluster
from sync_pilot.controller import Controller, Conflict, canonical

ROOT = Path(__file__).resolve().parents[2]
UP, = (ROOT / "supabase/migrations").glob("*_tactix_e01_claims.sql")
DOWN = ROOT / "supabase/rollback/tactix_e01_claims.sql"
MAIN, HEAD, SCRIPT, DATA, PROOF = "1" * 40, "2" * 40, "3" * 64, "4" * 64, "5" * 64
ENVELOPE = dict(project="FC-MOBILE_27", sender="ATLAS", recipient="FORGE",
                main_sha=MAIN, mission_id="TEST", task="synthetic", sequence=1)


def enqueue(c, *, msg=ENVELOPE, revision=1, main=MAIN, head=HEAD, script=SCRIPT, payload=DATA):
    return c.execute("SELECT tactix_e01.enqueue(%s,%s,%s,%s,%s,%s) AS k",
                     (Jsonb(msg), revision, main, head, script, payload)).fetchone()["k"]


def step(c, key, op, fence, *, actor="FORGE", worker="a", main=MAIN, head=HEAD,
         script=SCRIPT, ttl=None, proof=None):
    return c.execute("SELECT * FROM tactix_e01.transition(%s,%s,%s,%s,%s,%s,%s,%s,%s,%s)",
                     (key, op, fence, actor, worker, main, head, script, ttl, proof)).fetchone()


def race(cluster, actions):
    barrier = Barrier(len(actions))

    def runner(action):
        with cluster.connect() as c:
            c.execute("SET ROLE installer")
            barrier.wait(timeout=5)
            try:
                return action(c)
            except (psycopg.errors.UniqueViolation, psycopg.errors.InvalidParameterValue) as exc:
                return exc.sqlstate

    with ThreadPoolExecutor(max_workers=len(actions)) as pool:
        return list(pool.map(runner, actions, timeout=12))


class Claims(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.cluster = Cluster()
        cls.addClassCleanup(cls.cluster.close)
        cls.cluster.start()
        cls.c = cls.cluster.connect()
        cls.addClassCleanup(cls.c.close)
        cls.c.execute("SET ROLE installer")
        cls.migrate(UP)

    @classmethod
    def migrate(cls, path):
        with cls.c.transaction():
            cls.c.execute(path.read_text(encoding="utf-8"))

    def setUp(self):
        self.c.execute("TRUNCATE tactix_e01.events, tactix_e01.jobs")
        self.k = enqueue(self.c)

    def claim(self, ttl=30):
        return step(self.c, self.k, "CLAIM", 0, ttl=ttl)

    def expire(self):
        self.c.execute("UPDATE tactix_e01.jobs SET lease_until = clock_timestamp() - interval '1s' "
                       "WHERE job_id = %s", (self.k,))

    def history(self):
        return [r["event_type"] for r in self.c.execute(
            "SELECT event_type FROM tactix_e01.events WHERE job_id=%s ORDER BY id", (self.k,))]

    def test_pilot_keys_and_replay(self):
        def digest(parts):
            return hashlib.sha256(json.dumps(parts, separators=(",", ":")).encode()).hexdigest()

        self.assertEqual(self.k, digest(["FC-MOBILE_27", "synthetic", 1]))
        self.assertEqual(enqueue(self.c), self.k)
        row = self.c.execute("SELECT * FROM tactix_e01.jobs").fetchone()
        self.assertEqual(row["event_id"], digest(["FC-MOBILE_27", "TEST", "synthetic", 1]))
        self.assertEqual(self.history(), ["ENQUEUE"])

    def test_envelope_validation(self):
        for change in (dict(project="other"), dict(sender="FORGE"), dict(recipient="ATLAS"),
                       dict(recipient="unknown"), dict(task="bad input"), dict(task=1),
                       dict(sequence=True), dict(sequence=-1), dict(extra="x"), dict(task=None),
                       dict(task="TACTIX_GOVERNANCE_AUTOMATION_E11"), dict(main_sha="6" * 40)):
            with self.subTest(change=change), self.assertRaises((psycopg.DataError,
                                                                  psycopg.errors.CheckViolation)):
                enqueue(self.c, msg=ENVELOPE | change)
        with self.assertRaises(psycopg.DataError):
            enqueue(self.c, msg={k: v for k, v in ENVELOPE.items() if k != "recipient"})

    def test_conflict_never_overwrites(self):
        for kwargs in (dict(payload="a" * 64), dict(head="a" * 40), dict(script="a" * 64),
                       dict(msg=ENVELOPE | dict(recipient="NEXUS")), dict(revision=2),
                       dict(msg=ENVELOPE | dict(sequence=2))):
            with self.subTest(kwargs=kwargs), self.assertRaises(psycopg.errors.UniqueViolation):
                enqueue(self.c, **kwargs)
        self.assertEqual(enqueue(self.c), self.k)
        self.assertEqual(self.history(), ["ENQUEUE"])

    def test_concurrent_insert(self):
        def insert(c):
            return [enqueue(c, msg=ENVELOPE | dict(task=f"race_{i}")) for i in range(25)]

        values = race(self.cluster, [insert] * 4)
        self.assertIsInstance(values[0], list)
        self.assertEqual(len(set(values[0])), 25)
        self.assertTrue(all(v == values[0] for v in values))
        self.assertEqual(self.c.execute("SELECT count(*) n FROM tactix_e01.events").fetchone()["n"], 26)

    def test_concurrent_changed_payload_is_a_conflict(self):
        message = ENVELOPE | dict(task="changed")
        results = race(self.cluster, [
            lambda c: enqueue(c, msg=message, payload=DATA),
            lambda c: enqueue(c, msg=message, payload=PROOF)])
        self.assertEqual(results.count("23505"), 1)
        self.assertEqual(sum(len(x) == 64 for x in results), 1)
        self.assertEqual(self.c.execute("SELECT count(*) n FROM tactix_e01.events").fetchone()["n"], 2)

    def test_duplicate_claim_concurrent_connections(self):
        result = race(self.cluster, [
            lambda c: step(c, self.k, "CLAIM", 0, ttl=25)["state"],
            lambda c: step(c, self.k, "CLAIM", 0, worker="b", ttl=25)["state"]])
        self.assertCountEqual(result, ["CLAIMED", "22023"])
        self.assertEqual(self.history(), ["ENQUEUE", "CLAIM"])

    def test_one_writer_across_distinct_jobs(self):
        other = enqueue(self.c, msg=ENVELOPE | dict(task="another"))
        result = race(self.cluster, [
            lambda c: step(c, self.k, "CLAIM", 0, ttl=25)["state"],
            lambda c: step(c, other, "CLAIM", 0, worker="b", ttl=25)["state"]])
        self.assertCountEqual(result, ["CLAIMED", "23505"])

    def test_ttl_role_and_sha(self):
        for kwargs in (dict(ttl=0), dict(ttl=None), dict(ttl=301), dict(worker=""), dict(worker=None),
                       dict(actor="NEXUS"), dict(head="0" * 40), dict(main="0" * 40),
                       dict(script="0" * 64), dict(main=None)):
            with self.subTest(kwargs=kwargs), self.assertRaises((psycopg.DataError,
                                                                psycopg.errors.RaiseException)):
                step(self.c, self.k, "CLAIM", 0, **(dict(ttl=20) | kwargs))
        self.assertEqual(self.history(), ["ENQUEUE"])

    def test_ack_heartbeat_and_receipt_readback(self):
        claim = self.claim()
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "SUBMIT", 1, proof=PROOF)
        step(self.c, self.k, "ACK", 1)
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "ACK", 1)
        beat = step(self.c, self.k, "HEARTBEAT", 1, ttl=120)
        self.assertGreater(beat["lease_until"], claim["lease_until"])
        with self.cluster.connect() as other:
            other.execute("SET ROLE installer")
            step(other, self.k, "SUBMIT", 1, proof=PROOF)  # discard response
        self.assertEqual(enqueue(self.c), self.k)
        row = step(self.c, self.k, "SUBMIT", 1, proof=PROOF)
        self.assertEqual((row["state"], row["receipt_sha256"]), ("REVIEW", PROOF))
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "SUBMIT", 1, proof=DATA)
        self.assertEqual(self.history(), ["ENQUEUE", "CLAIM", "ACK", "HEARTBEAT", "SUBMIT"])

    def test_binding_and_fence_on_leased_job(self):
        self.claim()
        for kwargs in (dict(worker="wrong"), dict(actor=None), dict(head="0" * 40),
                       dict(main="0" * 40), dict(script=None)):
            with self.subTest(kwargs=kwargs), self.assertRaises((psycopg.DataError,
                                                                psycopg.errors.RaiseException)):
                step(self.c, self.k, "ACK", 1, **kwargs)
        with self.assertRaises(psycopg.DataError):
            step(self.c, self.k, "ACK", 2)
        self.assertEqual(self.history(), ["ENQUEUE", "CLAIM"])

    def test_expiry_and_explicit_recovery(self):
        self.claim()
        step(self.c, self.k, "ACK", 1)
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "RECOVER", 1, actor="ATLAS")
        self.expire()
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "HEARTBEAT", 1, ttl=30)
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "SUBMIT", 1, proof=PROOF)
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "RECOVER", 1)
        row = step(self.c, self.k, "RECOVER", 1, actor="ATLAS")
        self.assertEqual((row["state"], row["fence"]), ("RECOVERY_REQUIRED", 2))
        with self.assertRaises(psycopg.errors.RaiseException):
            step(self.c, self.k, "CLAIM", 2, ttl=30)
        with self.assertRaises(psycopg.DataError):
            step(self.c, self.k, "REQUEUE", 2, actor="ATLAS")
        step(self.c, self.k, "REQUEUE", 2, actor="ATLAS", proof=PROOF)
        step(self.c, self.k, "CLAIM", 3, ttl=30)
        step(self.c, self.k, "ACK", 4)
        with self.assertRaises(psycopg.DataError):
            step(self.c, self.k, "SUBMIT", 1, proof=PROOF)
        self.assertEqual(step(self.c, self.k, "SUBMIT", 4, proof=DATA)["state"], "REVIEW")

    def test_late_heartbeat_samples_time_after_lock(self):
        self.claim(ttl=1)
        with self.cluster.connect() as other, ThreadPoolExecutor(max_workers=1) as pool:
            other.execute("SET ROLE installer")
            with self.c.transaction():
                self.c.execute("SELECT FROM tactix_e01.jobs WHERE job_id=%s FOR UPDATE", (self.k,))
                result = pool.submit(step, other, self.k, "HEARTBEAT", 1, ttl=20)
                self.c.execute("SELECT pg_sleep(1.05)")
            with self.assertRaises(psycopg.errors.RaiseException):
                result.result(timeout=5)
        self.assertEqual(self.history(), ["ENQUEUE", "CLAIM"])

    def test_evidence_mirror_is_only_a_readback(self):
        # The existing pilot drives a fake target. No API or real Notion writes.
        self.claim()
        step(self.c, self.k, "ACK", 1)
        row = step(self.c, self.k, "SUBMIT", 1, proof=PROOF)
        payload = {"head_sha": row["head_sha"], "receipt_sha256": row["receipt_sha256"]}

        class Mirror:
            def __init__(self):
                self.rows = []

            def read(self, key):
                hits = [v for k, v in self.rows if k == key]
                if len(hits) > 1:
                    raise Conflict("ambiguous evidence")
                return hits[0] if hits else None

            def create_if_absent(self, key, body):
                if self.read(key) is None:
                    self.rows.append((key, body))

        with tempfile.TemporaryDirectory() as d:
            pilot = Controller(Path(d) / "journal.db")
            try:
                mirror = Mirror()
                for _ in range(2):
                    self.assertEqual(pilot.sync(row["task"], row["revision"], payload, mirror), self.k)
                self.assertEqual(mirror.rows, [(self.k, canonical(payload))])
                mirror.rows *= 2
                with self.assertRaises(Conflict):
                    pilot.sync(row["task"], row["revision"], payload, mirror)
            finally:
                pilot.db.close()
        self.assertEqual(self.history(), ["ENQUEUE", "CLAIM", "ACK", "SUBMIT"])

    def test_no_client_acl_and_forced_rls(self):
        tables = self.c.execute(
            "SELECT relname, relrowsecurity, relforcerowsecurity FROM pg_class "
            "WHERE relnamespace='tactix_e01'::regnamespace AND relkind='r'").fetchall()
        self.assertEqual({t["relname"] for t in tables}, {"jobs", "events"})
        self.assertTrue(all(t["relrowsecurity"] and t["relforcerowsecurity"] for t in tables))
        for row in self.c.execute("""
            SELECT rolname, p.proname, p.prosecdef,
                has_schema_privilege(rolname,'tactix_e01','USAGE') AS usage,
                has_function_privilege(rolname,p.oid,'EXECUTE') AS call,
                has_table_privilege(rolname,'tactix_e01.events','SELECT,INSERT,UPDATE,DELETE') AS events,
                has_table_privilege(rolname,'tactix_e01.jobs','SELECT,INSERT,UPDATE,DELETE') AS jobs
            FROM pg_roles CROSS JOIN pg_proc p
            WHERE rolname IN ('anon','authenticated','authenticator','service_role')
              AND p.pronamespace='tactix_e01'::regnamespace
        """):
            self.assertFalse(any(row[k] for k in ("prosecdef", "usage", "call", "events", "jobs")))

    def test_disconnect_before_commit(self):
        other = self.cluster.connect()
        try:
            other.execute("SET ROLE installer")
            other.execute("BEGIN")
            step(other, self.k, "CLAIM", 0, ttl=30)
        finally:
            other.close()
        self.assertEqual(self.claim()["fence"], 1)
        self.assertEqual(self.history(), ["ENQUEUE", "CLAIM"])

    def test_default_deny(self):
        with self.cluster.connect() as c:
            for name in ("anon", "authenticated", "authenticator", "service_role"):
                c.execute(psycopg.sql.SQL("SET ROLE {}").format(psycopg.sql.Identifier(name)))
                with self.assertRaises(psycopg.errors.InsufficientPrivilege):
                    enqueue(c)
                with self.assertRaises(psycopg.errors.InsufficientPrivilege):
                    c.execute("SELECT * FROM tactix_e01.jobs")
                c.execute("RESET ROLE")
            with c.transaction(force_rollback=True):
                c.execute("GRANT USAGE ON SCHEMA tactix_e01 TO authenticated")
                c.execute("GRANT SELECT, INSERT ON tactix_e01.jobs TO authenticated")
                c.execute("SET LOCAL ROLE authenticated")
                self.assertEqual(c.execute("SELECT * FROM tactix_e01.jobs").fetchall(), [])
                with self.assertRaises(psycopg.errors.InsufficientPrivilege):
                    with c.transaction():
                        c.execute("INSERT INTO tactix_e01.jobs DEFAULT VALUES")

    def test_reapply_and_rollback_protect_data(self):
        with self.assertRaises(psycopg.errors.DuplicateSchema):
            self.migrate(UP)
        with self.assertRaises(psycopg.errors.RaiseException):
            self.migrate(DOWN)
        self.assertEqual(self.history(), ["ENQUEUE"])
        self.c.execute("TRUNCATE tactix_e01.events, tactix_e01.jobs")
        self.migrate(DOWN)
        self.assertIsNone(self.c.execute("SELECT to_regnamespace('tactix_e01') n").fetchone()["n"])
        with self.cluster.connect() as c:
            self.assertEqual(c.execute("SELECT n FROM unrelated.sentinel").fetchone()["n"], 1)
        self.migrate(UP)
