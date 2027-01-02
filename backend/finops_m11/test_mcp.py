import json
import tempfile
import unittest
from pathlib import Path

from guard import Guard, initialize, MODEL, PROCESSES
from mcp_tools import ProcessTools


class ToolProtocol(unittest.TestCase):
    def test_scoped_dispatch_and_envelopes(self):
        with tempfile.TemporaryDirectory() as tmp:
            db = Path(tmp) / "mcp.db"
            initialize(db)
            g = Guard(db)
            for process in PROCESSES:
                host = ProcessTools(g, process)
                tool, = host.list_tools()["tools"]
                params = {"name": tool["name"], "arguments": {
                    "request_id": process, "model": MODEL, "units": 2}}
                reply = host.call_tool(params)
                self.assertFalse(reply["isError"])
                self.assertEqual(json.loads(reply["content"][0]["text"]),
                                 {"status": "RESERVED_SYNTHETIC", "live_allowed": False})
                other = "chat" if process != "chat" else "quick_tip"
                self.assertTrue(ProcessTools(g, other).call_tool(params)["isError"])
                self.assertTrue(host.call_tool(params | {"allow_paid": True})["isError"])
            self.assertEqual(sorted(PROCESSES), g.recover())
