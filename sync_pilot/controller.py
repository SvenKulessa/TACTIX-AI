"""Isolated single-writer sync pilot; no live provider credentials."""
import hashlib
import json
import sqlite3

def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), allow_nan=False)

class Conflict(Exception):
    pass

class Controller:
    def __init__(self, path):
        self.db = sqlite3.connect(path)
        self.db.execute("CREATE TABLE IF NOT EXISTS events (id TEXT PRIMARY KEY, payload TEXT NOT NULL, state TEXT NOT NULL)")
        self.db.commit()

    def sync(self, task, revision, payload, target):
        # target must implement atomic create-if-absent and read by event ID.
        key = hashlib.sha256(canonical(["FC-MOBILE_27", task, revision]).encode()).hexdigest()
        body = canonical(payload)
        with self.db:
            self.db.execute("INSERT OR IGNORE INTO events VALUES (?, ?, 'PENDING')", (key, body))
            stored, state = self.db.execute("SELECT payload,state FROM events WHERE id=?", (key,)).fetchone()
            if stored != body:
                raise Conflict("source revision reused with different payload")
        existing = target.read(key)
        if existing is None:
            if state == "DONE":
                raise Conflict("previously verified target missing")
            target.create_if_absent(key, body)
        if target.read(key) != body:
            raise Conflict("target differs; preserve manual edits")
        with self.db:
            self.db.execute("UPDATE events SET state='DONE' WHERE id=?", (key,))
        return key
