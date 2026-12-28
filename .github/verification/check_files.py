import hashlib
import json
import os
from pathlib import Path

temp = Path(os.environ["RUNNER_TEMP"])
expected = json.loads((temp / "expected.json").read_text())
tracked = {gav.rsplit(":", 1)[0] for gav in expected}
for edition in ("base", "fixed"):
    items = json.loads((temp / (edition + ".json")).read_text())
    selected = {(name, key): version for name, key, version in items if key in tracked}
    print("RESOLVED", edition, len(selected), "selections")
    if edition == "base":
        before = selected
        continue
    for target in sorted(before.keys() | selected.keys()):
        old, new = before.get(target), selected.get(target)
        print("DELTA", *target, old, "=>", new)
        if new and target[1] not in ("org.checkerframework:checker-qual", "org.jspecify:jspecify"):
            if target[1] + ":" + new not in expected:
                raise RuntimeError("Gradle 9.3.1 selected an unverified version")
    required = {"buildscript", "debugRuntimeClasspath", "debugUnitTestRuntimeClasspath",
                "releaseRuntimeClasspath", "debugAndroidTestRuntimeClasspath"}
    if not required <= {name for name, _, _ in items}:
        raise RuntimeError("Missing Android configuration")
    print("CONFIGURATIONS", len({name for name, _, _ in items}))

cache = Path(os.environ["GRADLE_USER_HOME"]) / "caches/modules-2/files-2.1"
checked = set()
for gav, digest in sorted(expected.items()):
    group, artifact, version = gav.split(":")
    root = cache / group / artifact / version
    for jar in root.glob("*/" + artifact + "-" + version + ".jar"):
        if hashlib.sha256(jar.read_bytes()).hexdigest() != digest:
            raise RuntimeError("Unverified cached binary: " + gav)
        checked.add(gav)
print("CACHE_BINARIES", len(checked), "SHA256_MATCH", sorted(checked))
if not checked:
    raise RuntimeError("Missing cached binaries")
