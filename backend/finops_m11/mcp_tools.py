"""Host-side MCP handlers. Mount one per authorized process, never from user input."""
import json

from guard import MCPAdapter, MODEL, LIMIT, PROJECT


class ProcessTools:
    def __init__(self, guard, process):
        self.adapter = MCPAdapter(guard, PROJECT, process)

    def list_tools(self):
        return {"tools": [{
            "name": self.adapter.name,
            "description": "Reserve synthetic fixture units only. Cannot authorize inference.",
            "inputSchema": {
                "type": "object",
                "properties": {
                    "request_id": {"type": "string", "pattern": "^[a-zA-Z0-9._:-]{1,128}$"},
                    "model": {"type": "string", "enum": [MODEL]},
                    "units": {"type": "integer", "minimum": 1, "maximum": LIMIT}
                },
                "required": ["request_id", "model", "units"],
                "additionalProperties": False
            }
        }]}

    def call_tool(self, params):
        if type(params) is not dict or set(params) != {"name", "arguments"}:
            params = {"name": None, "arguments": None}
        result = self.adapter.call(params["name"], params["arguments"])
        return {"content": [{"type": "text", "text": json.dumps(result)}],
                "isError": result["status"] == "DENIED"}
