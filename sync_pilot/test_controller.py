import tempfile
import unittest
from pathlib import Path
from sync_pilot.controller import Controller, Conflict

class Target:
    def __init__(self):
        self.items = {}
        self.fail = False
    def read(self, key):
        return self.items.get(key)
    def create_if_absent(self, key, body):
        self.items.setdefault(key, body)
        if self.fail:
            raise TimeoutError("ambiguous write")

class Tests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path = Path(self.tmp.name) / "journal.db"
        self.c = Controller(self.path)
        self.addCleanup(self.c.db.close)
        self.t = Target()
    def test_replay(self):
        self.assertEqual(self.c.sync("a",1,{"x":1},self.t), self.c.sync("a",1,{"x":1},self.t))
        self.assertEqual(len(self.t.items),1)
    def test_source_conflict(self):
        self.c.sync("a",1,{"x":1},self.t)
        with self.assertRaises(Conflict):
            self.c.sync("a",1,{"x":2},self.t)
    def test_manual_edit(self):
        k=self.c.sync("a",1,{"x":1},self.t)
        self.t.items[k]="manual"
        with self.assertRaises(Conflict):
            self.c.sync("a",1,{"x":1},self.t)
        self.assertEqual(self.t.items[k],"manual")
    def test_recovery(self):
        self.t.fail=True
        with self.assertRaises(TimeoutError):
            self.c.sync("a",1,{"x":1},self.t)
        c=Controller(self.path)
        self.addCleanup(c.db.close)
        c.sync("a",1,{"x":1},self.t)
        self.assertEqual(len(self.t.items),1)
    def test_deleted_target(self):
        k=self.c.sync("a",1,{},self.t)
        del self.t.items[k]
        with self.assertRaises(Conflict):
            self.c.sync("a",1,{},self.t)

    def test_failed_write_before_commit(self):
        class Failing(Target):
            def create_if_absent(self, key, body):
                raise OSError("write failed before commit")
        t = Failing()
        with self.assertRaises(OSError):
            self.c.sync("a",1,{},t)
        self.assertEqual(len(t.items),0)
        self.assertEqual(self.c.db.execute("SELECT state FROM events").fetchone()[0],"PENDING")
        self.c.sync("a",1,{},self.t)
        self.assertEqual(len(self.t.items),1)

    def test_competing_revision_payload(self):
        other = Controller(self.path)
        self.addCleanup(other.db.close)
        self.c.sync("a",1,{"x":1},self.t)
        with self.assertRaises(Conflict):
            other.sync("a",1,{"x":2},self.t)
        self.assertEqual(len(self.t.items),1)

    def test_concurrent_replay(self):
        from concurrent.futures import ThreadPoolExecutor
        from threading import Barrier, Lock
        barrier = Barrier(2)
        lock = Lock()
        class AtomicTarget(Target):
            def read(self, key):
                with lock:
                    return super().read(key)
            def create_if_absent(self, key, body):
                with lock:
                    super().create_if_absent(key, body)
        target = AtomicTarget()
        def run():
            c = Controller(self.path)
            try:
                barrier.wait(timeout=5)
                return c.sync("a",1,{},target)
            finally:
                c.db.close()
        with ThreadPoolExecutor(max_workers=2) as pool:
            a,b = [pool.submit(run) for _ in range(2)]
            self.assertEqual(a.result(timeout=15),b.result(timeout=15))
        self.assertEqual(len(target.items),1)
