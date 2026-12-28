"""One-run verification of the CodeQL scheduling-only change in PR21. No external receipt input."""
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import subprocess
import tarfile
import tempfile
import time

REPO = "SvenKulessa/TACTIX-AI"
REPO_ID = 1507029144
BASE = "493e333d2432139cbff88fddc9f218cd732a4c50"
INITIAL = "1bb7b9cf4396c936c8918dca673d4af90caf4a43"
CANDIDATE = ".github/workflows/tactix-codeql.yml"
CANDIDATE_BLOB = "441f07f0cde21d05ec74e746548dfc97aeaa4acb"
SEEDS = {
    21: ("tactix-ai-forge/codeql-concurrency-20261228", "1bb7b9cf4396c936c8918dca673d4af90caf4a43"),
}
HERE = Path(__file__).resolve().parent
CALLER = ".github/workflows/tactix-backend-bootstrap.yml"
PREDICATE = ".github/scripts/verify-render-bootstrap.py"
PREDICATE_BLOB = "8f2deb72aa81efd2ce0d6e288ffe57e1fdef76ec"
PINNED_RUNTIME = "python:3.12-slim@sha256:d348349087e79cfc52b4a3eda389c62ff9cee8f71f01cafb9e0f4e3e7eb70c14"
INPUTS = (".dockerignore", "Dockerfile", "backend/requirements.txt",
          "backend/main.py", "backend/tactix_integrations_router.py",
          "backend/test_gateway.py", "backend/requirements-test.txt")
DIGEST = r"sha256:[0-9a-f]{64}"
SAFE_ENV = {"PATH": "/usr/local/bin:/usr/bin:/bin", "HOME": "/tmp", "GIT_TERMINAL_PROMPT": "0",
            "GIT_CONFIG_NOSYSTEM": "1", "GIT_CONFIG_GLOBAL": "/dev/null"}


class Denied(Exception):
    pass


def require(condition, reason):
    if not condition:
        raise Denied(reason)


def run(*args, cwd=None, timeout=60):
    return subprocess.check_output(args, cwd=cwd, env=SAFE_ENV, timeout=timeout)


def git(repo, *args):
    return run("git", *args, cwd=repo).decode().strip()


def blob(repo, commit, path):
    return run("git", "cat-file", "blob", f"{commit}:{path}", cwd=repo)


def digest(data):
    return "sha256:" + hashlib.sha256(data).hexdigest()


def encode(obj):
    return json.dumps(obj, sort_keys=True, separators=(",", ":"), allow_nan=False).encode()


def bind_event(event, ctx):
    pr = event["pull_request"]
    number = event["number"]
    require(number in SEEDS and pr["number"] == number, "SCOPE")
    for repo in (event["repository"], pr["base"]["repo"], pr["head"]["repo"]):
        require((repo["id"], repo["full_name"], repo["private"]) == (REPO_ID, REPO, False), "REPO")
    require(ctx["GITHUB_EVENT_NAME"] == "pull_request" and
            ctx["GITHUB_REPOSITORY"] == ctx["VERIFIER_REPO"] == REPO, "REPO")
    require(ctx["RUNNER_KIND"] == "github-hosted" and ctx["HOSTED_OS"] == "Linux"
            and ctx["REPO_VISIBILITY"] == "false", "COST")
    require(pr["base"]["ref"] == "main" and pr["base"]["sha"] == BASE, "BASE")
    require(pr["state"] == "open" and pr["head"]["ref"] == SEEDS[number][0], "HEAD")
    ref = f"refs/pull/{number}/merge"
    require(ctx["GITHUB_REF"] == ref, "MERGE")
    for value in (pr["head"]["sha"], ctx["GITHUB_SHA"], ctx["VERIFIER_SHA"]):
        require(re.fullmatch("[0-9a-f]{40}", value), "SHA")
    require(ctx["VERIFIER_SHA"] not in (pr["head"]["sha"], ctx["GITHUB_SHA"]), "AUTHORITY")
    require(ctx["GITHUB_RUN_ID"].isdigit() and ctx["GITHUB_RUN_ATTEMPT"] == "1", "REPLAY")
    return dict(repository=REPO, pr=number, head=pr["head"]["sha"], base=BASE,
                merge=ctx["GITHUB_SHA"], ref=ref, authority=ctx["VERIFIER_SHA"],
                run=ctx["GITHUB_RUN_ID"], attempt=ctx["GITHUB_RUN_ATTEMPT"])


def check_refs(b, refs):
    require(refs.get("refs/heads/main") == b["base"], "BASE")
    require(refs.get(f"refs/pull/{b['pr']}/head") == b["head"], "HEAD")
    require(refs.get(b["ref"]) == b["merge"], "MERGE")


def freshness(b):
    # Anonymous public Git read. Neither the builder nor the runtime gets a token.
    out = run("git", "ls-remote", "--refs", f"https://github.com/{REPO}.git", "refs/heads/main",
              f"refs/pull/{b['pr']}/head", b["ref"], timeout=25).decode()
    check_refs(b, {ref: sha for sha, ref in (line.split() for line in out.splitlines())})


def check_caller(actual, authority):
    template = (HERE / "caller.template").read_bytes()
    require(actual == template.replace(b"VERIFIER_REVISION", authority.encode()), "WORKFLOW")


def check_predicate(data):
    git_id = hashlib.sha1(b"blob %d\0" % len(data) + data, usedforsecurity=False).hexdigest()
    require(git_id == PREDICATE_BLOB, "VERIFIER")


def check_seed(initial_parents, paths, entry, head_parents, seed):
    require(initial_parents == [BASE] and head_parents == [seed], "ANCESTRY")
    require(paths == CANDIDATE and entry == f"100644 blob {CANDIDATE_BLOB}\t{CANDIDATE}", "SCOPE")


def check_lineage(seed_parents, seed, ancestor, changes, caller_entry):
    # The pinned seed contains only the reviewed CodeQL scheduling change on the approved base.
    require(seed == INITIAL and seed_parents == [BASE] and ancestor == seed, "ANCESTRY")
    require(changes == CALLER and caller_entry.startswith("100644 blob "), "SCOPE")


def bind_checkout(b, source, authority):
    require(git(authority, "rev-parse", "HEAD") == b["authority"], "AUTHORITY")
    for name in ("verify.py", "test_verify.py", "probe.py", "caller.template"):
        require((HERE / name).read_bytes() == blob(authority, b["authority"],
                ".github/interlock/" + name), "VERIFIER")
    head, merge = b["head"], b["merge"]
    require(git(source, "rev-parse", "HEAD") == merge, "MERGE")
    require(git(source, "show", "-s", "--format=%P", merge).split() == [BASE, head], "PARENTS")
    require(git(source, "rev-parse", merge + "^{tree}") ==
            git(source, "rev-parse", head + "^{tree}"), "MERGE_TREE")
    seed = SEEDS[b["pr"]][1]
    check_seed(git(source, "show", "-s", "--format=%P", INITIAL).split(),
               git(source, "diff", "--no-renames", "--name-only", BASE, seed, "--"),
               git(source, "ls-tree", seed, "--", CANDIDATE),
               git(source, "show", "-s", "--format=%P", head).split(), seed)
    check_lineage(git(source, "show", "-s", "--format=%P", seed).split(), seed,
                  git(source, "merge-base", seed, head),
                  git(source, "diff", "--no-renames", "--name-only", seed, head, "--"),
                  git(source, "ls-tree", head, "--", CALLER))
    check_caller(blob(source, head, CALLER), b["authority"])
    require(git(source, "rev-parse", f"{BASE}:{CALLER}") ==
            "3c8f307077521ecadeb1b84c3663eb7b0a02a558", "BASE_WORKFLOW")
    check_predicate(blob(source, BASE, PREDICATE))
    for path in (*INPUTS, "backend", PREDICATE):
        require(git(source, "rev-parse", f"{head}:{path}") ==
                git(source, "rev-parse", f"{BASE}:{path}"), "INPUT")
    b.update(seed=seed, tree=git(source, "rev-parse", head + "^{tree}"),
             workflow=digest(blob(source, head, CALLER)), predicate=PREDICATE_BLOB,
             verifier=digest((HERE / "verify.py").read_bytes()))


def check_image(meta, image, proc, label, archive):
    manifest, config = archive
    require(meta.get("containerimage.digest") == manifest, "OCI")
    # The daemon archive binds both digests. Buildx may omit a field.
    # An explicit null, a conflict or a config-only export is never valid.
    if "containerimage.config.digest" in meta:
        require(meta["containerimage.config.digest"] == config, "OCI")
    require(all(isinstance(x, str) and re.fullmatch(DIGEST, x) for x in (manifest, config))
            and manifest != config, "OCI")
    if "containerimage.descriptor" in meta:
        desc = meta["containerimage.descriptor"]
        require(isinstance(desc, dict) and desc.get("digest") == manifest, "OCI")
    require(image["Id"] in (manifest, config) and proc["Image"] == image["Id"], "OCI")
    require(proc["Config"]["Image"] == image["Id"] and proc["State"]["Running"], "RUNTIME")
    for obj in (image, proc):
        require(obj["Config"]["Labels"].get("org.tactix.binding") == label, "BINDING")
    if proc.get("ImageManifestDescriptor"):
        require(proc["ImageManifestDescriptor"]["digest"] == manifest, "OCI")
    return manifest, config


def verify_archive(path, manifest, *, layer_count=None):
    # Recompute the OCI manifest and config hashes from the actual daemon export.
    # No archive extraction, no artifact from another job.
    with tarfile.open(path, "r:") as tar:
        def read(ref):
            require(isinstance(ref, str) and re.fullmatch(DIGEST, ref), "OCI")
            name = "blobs/sha256/" + ref.removeprefix("sha256:")
            require(tar.getnames().count(name) == 1, "OCI")
            member = tar.getmember(name)
            require(member.isfile() and member.size < 1024 * 1024, "OCI")
            data = tar.extractfile(member).read()
            require(digest(data) == ref, "OCI")
            return json.loads(data)
        doc = read(manifest)
        config = doc["config"]["digest"]
        require(config != manifest and doc["layers"], "OCI")
        require(read(config)["architecture"] == "amd64", "OCI")
        if layer_count is not None:
            require(len(doc["layers"]) == layer_count, "LAYER")
        for layer in doc["layers"]:
            ref = layer["digest"]
            require(re.fullmatch(DIGEST, ref), "LAYER")
            name = "blobs/sha256/" + ref.removeprefix("sha256:")
            require(tar.getnames().count(name) == 1, "LAYER")
            member = tar.getmember(name)
            require(member.isfile() and member.size == layer["size"], "LAYER")
            with tar.extractfile(member) as stream:
                actual = hashlib.file_digest(stream, "sha256").hexdigest()
            require("sha256:" + actual == ref, "LAYER")
        return manifest, config


def check_isolation(proc, head, image_env):
    host = proc["HostConfig"]
    require(host["NetworkMode"] == "none" and not host.get("PortBindings")
            and set(proc["NetworkSettings"]["Networks"]) == {"none"}, "PROVIDER")
    require(proc["Config"]["User"] == "10001" and not host["Privileged"] and
            host["ReadonlyRootfs"] and not host["Binds"] and
            {s.upper() for s in host["CapDrop"]} == {"ALL"} and not host.get("CapAdd") and
            any(s in ("no-new-privileges", "no-new-privileges=true") for s in host["SecurityOpt"])
            and all(m["Type"] == "tmpfs" and m["Destination"] == "/tmp" for m in proc["Mounts"]),
            "ISOLATION")
    allowed = {"PATH", "LANG", "GPG_KEY", "PYTHON_VERSION", "PYTHON_SHA256", "PYTHON_PIP_VERSION",
               "PYTHON_SETUPTOOLS_VERSION", "PYTHON_GET_PIP_URL", "PYTHON_GET_PIP_SHA256"}
    require(all(v.partition("=")[0] in allowed for v in image_env), "SECRET")
    require(sorted(proc["Config"]["Env"]) == sorted([*image_env, "TACTIX_BUILD_SHA=" + head]), "SECRET")


def consume(receipt, binding, now, marker, observed):
    require(receipt.get("binding") == binding, "FOREIGN_RUN")
    require(set(receipt) == {"schema", "binding", "issued_at", "manifest", "config", "image_id",
                             "container", "validations", "release", "production"}
            and receipt["schema"] == "TACTIX_VERIFY_RECEIPT_V1"
            and (receipt["release"], receipt["production"]) == ("SEPARATE", "HOLD"), "PROOF")
    require(set(observed) == {"manifest", "config", "image_id", "container"}
            and all(receipt[key] == value for key, value in observed.items())
            and all(re.fullmatch(DIGEST, receipt[key]) for key in ("manifest", "config", "image_id"))
            and re.fullmatch("[0-9a-f]{64}", receipt["container"])
            and receipt["image_id"] in (receipt["manifest"], receipt["config"]), "PROOF")
    require(0 <= now - receipt["issued_at"] <= 120, "STALE")
    require(receipt["validations"] == ["source", "oci", "isolation", "runtime", "fresh_refs"], "PROOF")
    try:
        with marker.open("xb") as file:
            file.write(encode(receipt))
    except FileExistsError as exc:
        raise Denied("REPLAY") from exc
    require(marker.read_bytes() == encode(receipt), "RECEIPT")


def inspect(kind, ref):
    return json.loads(run("docker", kind, "inspect", ref))[0]


def verify(b, source, tmp):
    ctx = tmp / "context"
    (ctx / "backend").mkdir(parents=True)
    for name in INPUTS:
        (ctx / name).write_bytes(blob(source, b["head"], name))
    (tmp / "predicate.py").write_bytes(blob(source, BASE, PREDICATE))
    label = digest(encode(b))
    tag = "tactix-r1:" + b["nonce"]
    meta = tmp / "build.json"
    run("docker", "buildx", "build", "--load", "--platform=linux/amd64", "--provenance=false",
        "--sbom=false", "--metadata-file", str(meta), "--label", "org.tactix.binding=" + label,
        "--tag", tag, str(ctx), timeout=300)
    image = inspect("image", tag)
    image_id = image["Id"]
    require(re.fullmatch(DIGEST, image_id), "IMAGE_ID")
    limits = ("--read-only", "--cap-drop=ALL", "--security-opt=no-new-privileges",
              "--pids-limit=100", "--memory=512m")
    name = "tactix-r1-" + b["nonce"]
    try:
        cid = run("docker", "run", "--detach", "--name", name, "--network=none",
                  "--tmpfs=/tmp:rw,noexec,nosuid,size=32m", *limits, "--env",
                  "TACTIX_BUILD_SHA=" + b["head"], image_id).decode().strip()
        require(re.fullmatch("[0-9a-f]{64}", cid), "CONTAINER")
        proc = inspect("container", cid)
        metadata = json.loads(meta.read_text())
        print("BUILD_EVIDENCE", "descriptor", "containerimage.descriptor" in metadata,
              "manifest", metadata.get("containerimage.digest"),
              "config", metadata.get("containerimage.config.digest", "omitted"),
              "image", image_id, "runtime", proc["Image"], flush=True)
        check_isolation(proc, b["head"], image["Config"]["Env"])
        archive = tmp / "image.tar"
        run("docker", "image", "save", "--output", str(archive), tag, timeout=90)
        archived = verify_archive(archive, metadata.get("containerimage.digest"),
                                  layer_count=len(image["RootFS"]["Layers"]))
        manifest, config = check_image(metadata, image, proc, label, archived)
        print("OCI_ARCHIVE_VERIFIED", manifest, config, "layers",
              len(image["RootFS"]["Layers"]), flush=True)
        # Probe from a separate digest-pinned image sharing only the isolated network.
        # Both mount sources are immutable verifier inputs, never the candidate tree.
        (tmp / "predicate.py").chmod(0o444)
        out = run("docker", "run", "--rm", "--user=10001:10001", *limits, "--network=container:" + cid,
                  "--mount", f"type=bind,src={tmp / 'predicate.py'},dst=/predicate.py,readonly",
                  "--mount", f"type=bind,src={HERE / 'probe.py'},dst=/probe.py,readonly",
                  "--entrypoint=python", PINNED_RUNTIME, "-I", "-B", "/probe.py", b["head"],
                  timeout=90)
        require(out.strip() == b"TACTIX_RUNTIME_VERIFIED", "PROBE")
        after = inspect("container", cid)
        require(after["Id"] == cid and after["RestartCount"] == 0
                and after["State"]["StartedAt"] == proc["State"]["StartedAt"], "RESTART")
        final_manifest, final_config = check_image(json.loads(meta.read_text()),
                                                   inspect("image", image_id), after, label, archived)
        observed = dict(manifest=final_manifest, config=final_config,
                        image_id=after["Image"], container=after["Id"])
        check_isolation(after, b["head"], image["Config"]["Env"])
        freshness(b)
        return dict(schema="TACTIX_VERIFY_RECEIPT_V1", binding=dict(b), issued_at=int(time.time()),
                    manifest=manifest, config=config, image_id=image_id, container=cid,
                    validations=["source", "oci", "isolation", "runtime", "fresh_refs"],
                    release="SEPARATE", production="HOLD"), observed
    finally:
        run("docker", "rm", "-f", name)


def main():
    source = Path.cwd() / "source"
    event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_bytes())
    b = bind_event(event, os.environ)
    bind_checkout(b, source, HERE.parents[1])
    freshness(b)
    b["nonce"] = secrets.token_hex(16)
    with tempfile.TemporaryDirectory() as root:
        receipt, observed = verify(b, source, Path(root))
        consume(receipt, b, int(time.time()), Path(root) / "consumed", observed)
        print("TACTIX_VERIFY_RECEIPT_V1", encode(receipt).decode(), flush=True)
        print("RECEIPT_SHA256", digest(encode(receipt)), flush=True)


if __name__ == "__main__":
    main()
