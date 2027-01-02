"""M11 E17.6. Local synthetic admission only. No provider or production credentials."""
import os
import re
import sqlite3
from contextlib import closing, contextmanager
from datetime import datetime, timezone
from pathlib import Path

PROJECT = "FC-MOBILE_27"
LIMIT = 4_000_000  # proposed fixture ceiling, integer micro-EUR
PRICE = "fixture-v1"
MODEL = "synthetic-model"
PROCESSES = ("chat", "quick_tip", "screenshot", "player_extract", "tactics_visual")


class Denied(Exception):
    pass


def check(ok):
    if not ok:
        raise Denied("COST_ADMISSION_DENIED")


def utc_now():
    return datetime.now(timezone.utc)


def initialize(path):
    """Explicit test provisioning. Never recreate a lost ledger on a request."""
    os.close(os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600))
    with closing(sqlite3.connect(path)) as db, db:
        db.execute("""CREATE TABLE ledger (
            id TEXT PRIMARY KEY NOT NULL,
            process TEXT NOT NULL, model TEXT NOT NULL, price_ref TEXT NOT NULL,
            units INTEGER NOT NULL CHECK(units > 0),
            reserved INTEGER NOT NULL CHECK(reserved > 0),
            opened TEXT NOT NULL, closed TEXT,
            actual INTEGER CHECK(actual >= 0),
            receipt TEXT UNIQUE,
            CHECK((actual IS NULL AND receipt IS NULL AND closed IS NULL)
               OR (actual IS NOT NULL AND receipt IS NOT NULL AND closed IS NOT NULL))
        ) STRICT""")


def identifier(value):
    check(type(value) is str and re.fullmatch(r"[a-zA-Z0-9._:-]{1,128}", value))


class Guard:
    def __init__(self, path, *, clock=utc_now):
        self.uri = Path(path).resolve().as_uri() + "?mode=rw"
        self.clock = clock

    @contextmanager
    def transaction(self):
        try:
            with closing(sqlite3.connect(self.uri, uri=True, timeout=5)) as db, db:
                db.row_factory = sqlite3.Row
                db.execute("BEGIN IMMEDIATE")
                now = self.clock()
                check(now.tzinfo is not None)
                month = now.astimezone(timezone.utc).strftime("%Y-%m")
                yield db, month
        except sqlite3.Error as exc:
            raise Denied("LEDGER_UNAVAILABLE") from exc

    def reserve(self, request_id, process, model, units, *, synthetic=False):
        identifier(request_id)
        check(synthetic is True and process in PROCESSES and model == MODEL)
        check(type(units) is int and 0 < units <= LIMIT)
        # One synthetic micro-EUR per unit. Price and scope never come from MCP.
        amount = units
        with self.transaction() as (db, month):
            previous = db.execute("SELECT * FROM ledger WHERE id=?", (request_id,)).fetchone()
            if previous:
                check((previous["process"], previous["model"], previous["units"],
                       previous["price_ref"]) == (process, model, units, PRICE))
                return "REPLAY_SETTLED" if previous["actual"] is not None else "REPLAY_HELD"
            # Retain ALL unsettled months. Late settlements count in closing month.
            row = db.execute("""
                SELECT coalesce(sum(CASE WHEN actual IS NULL THEN reserved
                                     WHEN closed=? THEN actual ELSE 0 END), 0) used,
                       max(coalesce(actual > reserved, 0) OR opened > ?
                           OR coalesce(closed > ?, 0)) frozen
                FROM ledger""", (month, month, month)).fetchone()
            check(not row["frozen"] and row["used"] + amount <= LIMIT)
            db.execute("""INSERT INTO ledger
                       (id,process,model,price_ref,units,reserved,opened)
                       VALUES (?,?,?,?,?,?,?)""",
                       (request_id, process, model, PRICE, units, amount, month))
            return "RESERVED_SYNTHETIC"

    def settle_fixture(self, request_id, receipt, actual):
        """Trusted test harness only. An unknown outcome never calls settlement."""
        identifier(request_id)
        identifier(receipt)
        check(type(actual) is int and 0 <= actual <= 2**63 - 1)
        with self.transaction() as (db, month):
            row = db.execute("SELECT * FROM ledger WHERE id=?", (request_id,)).fetchone()
            check(row is not None and row["opened"] <= month)
            if row["actual"] is not None:
                check((row["receipt"], row["actual"]) == (receipt, actual))
            else:
                db.execute("UPDATE ledger SET actual=?,receipt=?,closed=? WHERE id=?",
                           (actual, receipt, month, request_id))
            return "FROZEN" if actual > row["reserved"] else "SETTLED"

    def recover(self):
        with self.transaction() as (db, _):
            return [r["id"] for r in db.execute(
                "SELECT id FROM ledger WHERE actual IS NULL ORDER BY id")]


class MCPAdapter:
    """Process binding comes from trusted host construction, never tool arguments."""
    def __init__(self, guard, project, process):
        check(project == PROJECT and process in PROCESSES)
        self.guard = guard
        self.process = process
        self.name = f"tactix.{process}.reserve.synthetic"

    def call(self, name, args):
        try:
            check(name == self.name and type(args) is dict)
            check(set(args) == {"request_id", "model", "units"})
            status = self.guard.reserve(process=self.process, synthetic=True, **args)
        except Denied:
            status = "DENIED"
        return {"status": status, "live_allowed": False}
