"""Execute the untouched, pinned base predicate from a second container."""
import runpy
import socket
import sys
import time
import urllib.request

if {name for _, name in socket.if_nameindex()} != {"lo"}:
    raise RuntimeError("non-loopback interface")
base = runpy.run_path("/predicate.py")
origin = base["ORIGIN"]
opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), base["NoRedirect"]())


class Loopback:
    def open(self, url, timeout):
        path = url.removeprefix(origin)
        if url != origin + path or path not in {
            "/healthz", "/version", "/readyz", "/v1/status", "/v1/notion/pages"
        }:
            raise ValueError("unexpected URL")
        return opener.open("http://127.0.0.1:10000" + path, timeout=min(timeout, 3))


for attempt in range(10):
    try:
        base["verify"](sys.argv[1], Loopback())
        break
    except OSError:
        if attempt == 9:
            raise
        time.sleep(0.5)
print("TACTIX_RUNTIME_VERIFIED")
