"""Read the two immutable GitHub Gradle snapshots without executing candidate code."""
import hashlib
import io
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
import zipfile

REPO = "SvenKulessa/TACTIX-AI"
ROOT = "https://api.github.com/repos/" + REPO + "/actions/"
PINS = {
    "main": (52236188567, 18025093750, "e017241e98d62c3952e7ef6e26aaa7586bf4aaa1",
             "5393da5291cbfba211db9eac5f31f1c418901396a335144bc4dca0847bdbcb6a"),
    "candidate": (52252849618, 18031548628, "1b54472b05b870d14cb8fa32a7e482ef85b1a867", "06229d7901f3a16a4acec7d9280afe8b241b6b87ff750a62dd51db46a4b9c306"),
}
VERSIONS = {
    "org.jdom:jdom2": "2.0.6.1",
    "org.bitbucket.b_c:jose4j": "0.9.6",
    "org.apache.commons:commons-lang3": "3.18.0",
    "org.apache.httpcomponents:httpclient": "4.5.14",
    "com.google.guava:guava": "33.7.2",
    "org.bouncycastle:bcprov-jdk18on": "1.86",
    "org.bouncycastle:bcpkix-jdk18on": "1.86",
}
for family in ("handler", "handler-proxy", "common", "codec", "codec-http", "codec-http2"):
    VERSIONS["io.netty:netty-" + family] = "4.1.142.Final"


def check(ok, message):
    if not ok:
        raise ValueError(message)


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def read_artifact(pin):
    run, aid, sha, digest = pin
    def request(path):
        req = urllib.request.Request(ROOT + path)
        req.add_unredirected_header("Authorization", "Bearer " + os.environ["GH_TOKEN"])
        req.add_header("Accept", "application/vnd.github+json")
        return urllib.request.build_opener(NoRedirect()).open(req, timeout=30)

    with request(f"runs/{run}") as resp:
        info = json.load(resp)
    check(info["head_sha"] == sha and info["repository"]["full_name"] == REPO
          and info["event"] == "dynamic" and info["conclusion"] == "success"
          and info["path"] == "dynamic/dependency-graph/auto-submission", "run provenance")
    with request(f"artifacts/{aid}") as resp:
        meta = json.load(resp)
    check(meta["workflow_run"]["id"] == run and meta["workflow_run"]["head_sha"] == sha
          and meta["digest"] == "sha256:" + digest and not meta["expired"], "artifact provenance")
    try:
        with request(f"artifacts/{aid}/zip"):
            raise ValueError("unexpected archive response")
    except urllib.error.HTTPError as ex:
        check(ex.code == 302, "download authorization")
        url = ex.headers["Location"]
    dest = urllib.parse.urlsplit(url)
    check(dest.scheme == "https" and dest.hostname.endswith(
        (".blob.core.windows.net", ".actions.githubusercontent.com", ".githubusercontent.com")),
        "artifact origin")
    # Use a new unauthenticated request. Never send credentials to the artifact CDN.
    with urllib.request.build_opener(NoRedirect()).open(url, timeout=30) as resp:
        data = resp.read(4 * 1024 * 1024)
    check(hashlib.sha256(data).hexdigest() == digest, "archive checksum")
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        files = [m for m in archive.infolist() if not m.is_dir()]
        check(len(files) == 1 and files[0].filename.endswith(".json")
              and files[0].file_size < 32 * 1024 * 1024, "archive content")
        doc = json.loads(archive.read(files[0]))
    check(doc.get("sha") == sha, "snapshot SHA")
    result = {}
    for manifest in doc["manifests"].values():
        for dep in manifest["resolved"].values():
            purl = urllib.parse.unquote(dep.get("package_url", ""))
            found = re.fullmatch(r"pkg:maven/([\w.-]+)/([\w.-]+)@([\w.+-]+)(?:[?#].*)?", purl)
            if found:
                group, artifact, version = found.groups()
                result.setdefault(group + ":" + artifact, set()).add(version)
    print("SNAPSHOT", sha, "sha256:" + digest, "modules", len(result))
    return result


def compare():
    before, after = [read_artifact(x) for x in PINS.values()]
    check(len(before) > 100 and len(after) > 100, "truncated inventory")
    print("INVENTORY", "removed", len(before.keys() - after.keys()), "new", len(after.keys() - before.keys()))
    issues = []
    for key, floor in sorted(VERSIONS.items()):
        old, new = before.get(key, set()), after.get(key, set())
        allowed = {floor} if key != "com.google.guava:guava" else {floor + "-jre", floor + "-android"}
        ok = bool(old and new) and new <= allowed
        print("MODULE", key, sorted(old), "=>", sorted(new), "OK" if ok else "REVIEW")
        if not ok:
            issues.append(key)
    for k in sorted(after):
        if k.startswith("io.netty:netty-"):
            check(all(v == "4.1.142.Final" for v in after[k] if v.startswith("4.1.")), "Netty alignment")
        if k == "org.bouncycastle:bcutil-jdk18on":
            check(after[k] == {"1.86"}, "Bouncy Castle alignment")
    check(not issues, "unexpected selected versions")
    print("RESOLUTION_VERIFIED", len(VERSIONS), "module families")



def provenance():
    # Maven Central repository and its public mirror. Treat POM files only as metadata.
    import xml.etree.ElementTree as ET
    bases = ("https://repo.maven.apache.org/maven2/",
             "https://maven-central.storage-download.googleapis.com/maven2/")

    def get(base, path, limit):
        with urllib.request.build_opener(NoRedirect()).open(base + path, timeout=20) as response:
            data = response.read(limit + 1)
        check(0 < len(data) <= limit, "unexpected artifact size")
        return data

    def path(key, version):
        group, name = key.split(":")
        check(re.fullmatch(r"[a-zA-Z0-9._-]+", group) and ".." not in group and
              re.fullmatch(r"[a-zA-Z0-9_-]+", name) and
              re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9._-]*", version), "coordinates")
        return f"{group.replace('.', '/')}/{name}/{version}/{name}-{version}"

    def licenses(key, version, depth=0):
        check(depth < 5, "POM parent depth")
        content = get(bases[0], path(key, version) + ".pom", 2**20)
        check(b"<!DOCTYPE" not in content and b"<!ENTITY" not in content, "POM markup")
        xml = ET.fromstring(content)
        matches = [item.text for item in xml.findall("./{*}licenses/{*}license/{*}name") if item.text]
        if matches:
            return matches
        parent = xml.find("{*}parent")
        check(parent is not None, "license not found")
        return licenses(parent.findtext("{*}groupId") + ":" + parent.findtext("{*}artifactId"),
                        parent.findtext("{*}version"), depth+1)

    inventory = {**VERSIONS, "org.bouncycastle:bcutil-jdk18on": "1.86"}
    inventory["com.google.guava:guava"] += "-jre"
    for key, version in sorted(inventory.items()):
        jar = path(key, version) + ".jar"
        first, mirror = [hashlib.sha256(get(base, jar, 32 * 2**20)).hexdigest() for base in bases]
        check(first == mirror, "mirror mismatch")
        names = licenses(key, version)
        print("VERIFIED_PUBLISHED", key, version, first, json.dumps(names, ensure_ascii=True)[:300])
    print("PROVENANCE", len(inventory))


if __name__ == "__main__":
    try:
        if sys.argv[1:] == ["--provenance"]:
            provenance()
        else:
            compare()
    except Exception as exc:
        # Keep signed locations, request contents and tokens out of logs.
        print("GRAPH_CHECK_FAILED", type(exc).__name__, getattr(exc, "code", ""),
              str(exc) if type(exc) is ValueError else "", "at line",
              __import__("traceback").extract_tb(sys.exc_info()[2])[-1].lineno)
        raise SystemExit(1) from None
