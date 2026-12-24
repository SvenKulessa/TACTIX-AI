"""Local CodeQL SARIF file-coverage reconciliation. No network or uploads."""
import json
import os
import posixpath
import re
import subprocess
import sys
from pathlib import Path
from urllib.parse import unquote, urljoin, urlsplit

EXPECTED = "cli/expected-extracted-files/kotlin"
EXTRACTED = "java/diagnostics/successfully-extracted-files"


def resolve_location(run, artifact, root):
    if not isinstance(artifact, dict):
        return None
    index = artifact.get("index")
    if type(index) is int:
        artifacts = run.get("artifacts", [])
        if not 0 <= index < len(artifacts):
            return None
        entry = artifacts[index].get("location", {})
        artifact = {**entry, **artifact}
    uri = artifact.get("uri")
    if not isinstance(uri, str):
        return None
    bases = run.get("originalUriBaseIds", {})
    base_id = artifact.get("uriBaseId")
    seen = set()
    while base_id:
        if base_id in seen:
            return None
        seen.add(base_id)
        base = bases.get(base_id)
        if not isinstance(base, dict) or not isinstance(base.get("uri"), str):
            # CodeQL commonly uses %SRCROOT% for the known source root.
            if base_id == "%SRCROOT%":
                uri = urljoin("file://" + root.rstrip("/") + "/", uri)
                break
            return None
        uri = urljoin(base["uri"], uri)
        base_id = base.get("uriBaseId")
    parsed = urlsplit(uri)
    if parsed.scheme not in ("", "file") or parsed.netloc not in ("", "localhost") or parsed.query or parsed.fragment:
        return None
    path = unquote(parsed.path)
    if not path or "\x00" in path:
        return None
    if not path.startswith("/"):
        path = posixpath.join(root, path)
    normalized = posixpath.normpath(path)
    if not normalized.startswith(root.rstrip("/") + "/"):
        return None
    return normalized[len(root.rstrip("/")) + 1:]


def reconcile(data, root, tracked, *, official_action_no_baseline=False):
    expected, extracted = set(), set()
    unresolved_expected = 0
    runs = data.get("runs", [])
    if not runs or not tracked:
        raise ValueError("Missing real analysis or tracked Kotlin inventory")
    for run in runs:
        for invocation in run.get("invocations", []):
            if invocation.get("executionSuccessful") is False:
                raise ValueError("CodeQL analysis unsuccessful")
            for note in invocation.get("toolExecutionNotifications", []):
                diagnostic = note.get("descriptor", {}).get("id")
                if diagnostic not in (EXPECTED, EXTRACTED):
                    continue
                locations = note.get("locations", [])
                if not locations and diagnostic == EXPECTED:
                    unresolved_expected += 1
                for loc in locations:
                    path = resolve_location(run, loc.get("physicalLocation", {}).get("artifactLocation"), root)
                    if path is None:
                        if diagnostic == EXPECTED:
                            unresolved_expected += 1
                        continue
                    if path.endswith(".kt"):
                        (expected if diagnostic == EXPECTED else extracted).add(path)
    missing = tracked - extracted
    missing_expected = tracked - expected
    # Official CodeQL Action init can use --no-calculate-baseline. In that
    # documented runtime mode the exact checked-out Git source inventory is
    # the independent expected set. Never infer provider baseline diagnostics.
    provider_baseline_available = bool(expected)
    use_git_expectation = official_action_no_baseline and not expected and not unresolved_expected
    return {
        "coverage_basis": "SHA_BOUND_GIT_TRACKED" if use_git_expectation else "PROVIDER_EXPECTED_DIAGNOSTICS",
        "provider_expected_baseline_available": provider_baseline_available,
        "tracked_count": len(tracked),
        "tracked_extracted_count": len(tracked & extracted),
        "tracked_expected_count": len(tracked & expected),
        "missing_tracked": sorted(missing),
        "missing_tracked_expected": sorted(missing_expected),
        "expected_kotlin_count": len(expected),
        "untracked_expected_count": len(expected - tracked),
        "untracked_expected_not_extracted_count": len((expected - tracked) - extracted),
        "unresolved_expected_locations": unresolved_expected,
        "tracked_coverage_verified": not missing and not unresolved_expected and (not missing_expected or use_git_expectation),
    }


def main():
    official = len(sys.argv) == 4 and sys.argv[2] == "--official-action-no-baseline"
    if len(sys.argv) != 2 and not official:
        return 2
    root = os.environ["GITHUB_WORKSPACE"].rstrip("/")
    if official:
        sha = sys.argv[3]
        if not re.fullmatch(r"[a-f0-9]{40}", sha):
            return 2
        actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root).decode().strip()
        if sha != actual:
            raise ValueError("Coverage checkout SHA mismatch")
        subprocess.run(["git", "diff", "--quiet", "HEAD", "--", "*.kt"], cwd=root, check=True)
    inventory = ["git", "ls-tree", "-r", "--name-only", "-z", sha] if official else ["git", "ls-files", "-z"]
    paths = subprocess.check_output(inventory, cwd=root).decode().split("\0")
    tracked = {p for p in paths if p.endswith(".kt")}
    data = json.loads(Path(sys.argv[1]).read_text())
    result = reconcile(data, root, tracked, official_action_no_baseline=official)
    if official:
        result['tracked_revision'] = sha
    # Only public, tracked missing names and aggregate counts; no source or SARIF upload.
    print("KOTLIN_COVERAGE_RECONCILIATION", json.dumps(result, sort_keys=True))
    return 0 if result["tracked_coverage_verified"] else 2


if __name__ == "__main__":
    raise SystemExit(main())
