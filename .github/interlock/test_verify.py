"""Independent R1 negative tests. Inputs and oracles added during controlled completion."""
import copy
import importlib.util
import io
import tarfile
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("verify", Path(__file__).with_name("verify.py"))
v = importlib.util.module_from_spec(spec)
spec.loader.exec_module(v)


class Interlock(unittest.TestCase):
    def setUp(self):
        repo = {"id": v.REPO_ID, "full_name": v.REPO, "private": False}
        self.pr = {"state": "open", "number": 21,
                   "base": {"ref": "main", "sha": v.BASE, "repo": dict(repo)},
                   "head": {"ref": v.SEEDS[21][0], "sha": "a" * 40, "repo": dict(repo)}}
        self.event = {"repository": repo, "pull_request": self.pr, "number": 21}
        self.ctx = dict(GITHUB_REPOSITORY=v.REPO, GITHUB_EVENT_NAME="pull_request",
                        VERIFIER_REPO=v.REPO, VERIFIER_SHA="b" * 40, RUNNER_KIND="github-hosted",
                        HOSTED_OS="Linux", REPO_VISIBILITY="false", GITHUB_REF="refs/pull/21/merge",
                        GITHUB_SHA="c" * 40, GITHUB_RUN_ID="123", GITHUB_RUN_ATTEMPT="1")
        self.b = v.bind_event(self.event, self.ctx)
        self.refs = {"refs/heads/main": v.BASE, "refs/pull/21/head": self.b["head"],
                     self.b["ref"]: self.b["merge"]}
        self.d = tempfile.TemporaryDirectory()
        self.addCleanup(self.d.cleanup)
        self.marker = Path(self.d.name) / "once"
        self.observed = dict(manifest=v.digest(b"manifest"), config=v.digest(b"config"),
                             image_id=v.digest(b"config"), container="d" * 64)
        self.receipt = dict(binding=dict(self.b), issued_at=500, **self.observed,
                            schema="TACTIX_VERIFY_RECEIPT_V1", production="HOLD", release="SEPARATE",
                            validations=["source", "oci", "isolation", "runtime", "fresh_refs"])
        self.img = {"Id": v.digest(b"config"), "Config": {"Labels": {"org.tactix.binding": "key"}}}
        self.manifest = v.digest(b"manifest")
        self.meta = {"containerimage.descriptor": {"digest": self.manifest},
                     "containerimage.digest": self.manifest,
                     "containerimage.config.digest": self.img["Id"]}
        self.proc = {"State": {"Running": True}, "Image": self.img["Id"],
                     "Config": {"Image": self.img["Id"], "Labels": {"org.tactix.binding": "key"},
                                "User": "10001", "Env": ["TACTIX_BUILD_SHA=" + self.b["head"]]},
                     "HostConfig": {"Binds": [], "CapDrop": ["ALL"], "Privileged": False,
                                    "ReadonlyRootfs": True, "NetworkMode": "none",
                                    "SecurityOpt": ["no-new-privileges"]},
                     "NetworkSettings": {"Networks": {"none": {}}}, "Mounts": []}
        self.archived = (self.manifest, self.img["Id"])
        v.check_refs(self.b, self.refs)
        v.check_image(self.meta, self.img, self.proc, "key", self.archived)
        v.check_isolation(self.proc, self.b["head"], [])

    def rejects(self, reason):
        return self.assertRaisesRegex(v.Denied, "^" + reason + "$")

    def test_N01_workflow_changed(self):
        expected = (v.HERE / "caller.template").read_bytes().replace(
            b"VERIFIER_REVISION", self.b["authority"].encode())
        v.check_caller(expected, self.b["authority"])
        with self.rejects("WORKFLOW"):
            v.check_caller(expected.replace(b"contents: read", b"contents: write"), self.b["authority"])

    def test_N02_verifier_substituted(self):
        with self.rejects("VERIFIER"):
            v.check_predicate(b"substituted verifier")

    def test_N03_wrong_oci_digest(self):
        with self.rejects("OCI"):
            v.check_image(self.meta | {"containerimage.digest": v.digest(b"wrong")},
                          self.img, self.proc, "key", self.archived)

        minimal = dict(self.meta)
        del minimal["containerimage.descriptor"]
        self.assertEqual(v.check_image(minimal, self.img, self.proc, "key", self.archived),
                         (self.manifest, self.img["Id"]))
        for bad in ({"containerimage.descriptor": {"digest": v.digest(b"wrong")}},
                    {"containerimage.descriptor": None},
                    {"containerimage.digest": self.img["Id"]},
                    {"containerimage.digest": None},
                    {"containerimage.config.digest": v.digest(b"wrong")},
                    {"containerimage.config.digest": None}):
            with self.subTest(bad=bad), self.rejects("OCI"):
                v.check_image(minimal | bad, self.img, self.proc, "key", self.archived)
        payload = b"fixture layer"
        config = v.encode({"architecture": "amd64"})
        manifest = v.encode({"config": {"digest": v.digest(config)},
                             "layers": [{"size": len(payload), "digest": v.digest(payload)}]})
        path = self.marker.with_name("image.tar")
        for layer, cfg in ((payload, config), (None, config), (b"wrong content", config),
                           (payload, None), (payload, b"wrong config")):
            with tarfile.open(path, "w") as archive:
                for data, original in ((cfg, config), (manifest, manifest), (layer, payload)):
                    if data is None:
                        continue
                    ref = v.digest(original)
                    entry = tarfile.TarInfo("blobs/sha256/" + ref.split(":")[1])
                    entry.size = len(data)
                    archive.addfile(entry, io.BytesIO(data))
            if (layer, cfg) != (payload, config):
                with self.rejects("LAYER" if layer != payload else "OCI"):
                    v.verify_archive(path, v.digest(manifest))
                continue
            result = v.verify_archive(path, v.digest(manifest))
            self.assertEqual(result, (v.digest(manifest), v.digest(config)))
            with self.rejects("LAYER"):
                v.verify_archive(path, v.digest(manifest), layer_count=2)
            meta = {"containerimage.digest": result[0],
                    "containerimage.descriptor": {"digest": result[0]}}
            img = self.img | {"Id": result[0]}
            proc = self.proc | {"Image": result[0],
                               "Config": self.proc["Config"] | {"Image": result[0]}}
            self.assertEqual(v.check_image(meta, img, proc, "key", result), result)
            for bad in (None, v.digest(b"other config")):
                with self.rejects("OCI"):
                    v.check_image(meta | {"containerimage.config.digest": bad},
                                  img, proc, "key", result)

    def test_N04_foreign_run(self):
        self.receipt["binding"]["run"] = "122"
        with self.rejects("FOREIGN_RUN"):
            v.consume(self.receipt, self.b, 510, self.marker, self.observed)

    def test_N05_stale_head(self):
        with self.rejects("HEAD"):
            v.check_refs(self.b, self.refs | {"refs/pull/21/head": "e" * 40})

    def test_N06_base_and_merge_drift(self):
        for name, reason in (("refs/heads/main", "BASE"), (self.b["ref"], "MERGE")):
            with self.subTest(name=name), self.rejects(reason):
                v.check_refs(self.b, self.refs | {name: "f" * 40})

    def test_N07_replay(self):
        v.consume(self.receipt, self.b, 505, self.marker, self.observed)
        with self.rejects("REPLAY"):
            v.consume(self.receipt, self.b, 506, self.marker, self.observed)
        with self.rejects("REPLAY"):
            v.bind_event(self.event, self.ctx | {"GITHUB_RUN_ATTEMPT": "2"})

    def test_N08_expired_receipt(self):
        for now in (499, 621):
            with self.rejects("STALE"):
                v.consume(self.receipt, self.b, now, self.marker, self.observed)

    def test_N09_foreign_repository(self):
        self.pr["head"]["repo"]["id"] = 1
        with self.rejects("REPO"):
            v.bind_event(self.event, self.ctx)

    def test_N10_secret_access(self):
        self.proc["Config"]["Env"].append("SYNTHETIC_RESTRICTED=fixture")
        with self.rejects("SECRET"):
            v.check_isolation(self.proc, self.b["head"], [])

    def test_N11_provider_access(self):
        self.proc["HostConfig"]["NetworkMode"] = "bridge"
        with self.rejects("PROVIDER"):
            v.check_isolation(self.proc, self.b["head"], [])

    def test_N12_unknown_cost(self):
        for change in (dict(RUNNER_KIND="unknown"), dict(REPO_VISIBILITY="unknown")):
            with self.rejects("COST"):
                v.bind_event(self.event, self.ctx | change)

    # Additional R1 cases for the NEXUS boundaries, not recovered original definitions.
    def test_N13_header_alone_cannot_prove_image(self):
        with self.rejects("OCI"):
            v.check_image(self.meta, self.img, self.proc | {"Image": v.digest(b"other")}, "key", self.archived)

    def test_N14_pr_cannot_be_authority(self):
        with self.rejects("AUTHORITY"):
            v.bind_event(self.event, self.ctx | {"VERIFIER_SHA": self.b["head"]})

    def test_N15_wrong_environment_ref(self):
        with self.rejects("MERGE"):
            v.bind_event(self.event, self.ctx | {"GITHUB_REF": "refs/heads/main"})

    def test_N16_missing_runtime_evidence(self):
        for key in ("schema", "image_id", "container", "config", "manifest"):
            incomplete = dict(self.receipt)
            del incomplete[key]
            with self.subTest(key=key), self.rejects("PROOF"):
                v.consume(incomplete, self.b, 510, self.marker, self.observed)
        with self.rejects("PROOF"):
            v.consume(self.receipt | {"manifest": self.observed["config"]},
                      self.b, 510, self.marker, self.observed)
        incomplete = copy.deepcopy(self.receipt)
        incomplete["validations"].remove("runtime")
        with self.rejects("PROOF"):
            v.consume(incomplete, self.b, 510, self.marker, self.observed)

    def test_N17_old_base_and_predecessors(self):
        for number in (17, 18, 19, 20):
            previous = dict(self.pr, number=number)
            with self.subTest(number=number), self.rejects("SCOPE"):
                v.bind_event(dict(self.event, number=number, pull_request=previous), self.ctx)
        for old in ("ff4cb7c20d44fe65caabfb29efc4ab85b4e683cd", "37809c1e9395fe8ad56901f624f8ffbde2824b29", "e017241e98d62c3952e7ef6e26aaa7586bf4aaa1"):
            self.pr["base"]["sha"] = old
            with self.subTest(base=old), self.rejects("BASE"):
                v.bind_event(self.event, self.ctx)

    def test_N18_displaced_seed_or_wrong_parent(self):
        seed = v.SEEDS[self.b["pr"]][1]
        entry = "100644 blob " + "a" * 40 + "\t" + v.CALLER
        v.check_lineage([v.BASE], seed, seed, v.CALLER, entry)
        for parents, ancestor in ((["f" * 40], seed), ([v.INITIAL], seed), ([v.BASE, seed], seed),
                                  ([v.BASE], v.BASE)):
            with self.subTest(parents=parents, ancestor=ancestor), self.rejects("ANCESTRY"):
                v.check_lineage(parents, seed, ancestor, v.CALLER, entry)

    def test_N19_scope_drift_and_symlink(self):
        seed = v.SEEDS[self.b["pr"]][1]
        entry = "100644 blob " + "a" * 40 + "\t" + v.CALLER
        with self.rejects("SCOPE"):
            v.check_lineage([v.BASE], seed, seed, v.CALLER + "\nsync_pilot/postgres/cluster.py", entry)
        with self.rejects("SCOPE"):
            v.check_lineage([v.BASE], seed, seed, v.CALLER, entry.replace("100644", "120000"))
        for old in ("tactix-ai-forge/supabase-e01-20261227", "tactix-ai-forge/supabase-e01-20261228"):
            self.pr["head"]["ref"] = old
            with self.subTest(branch=old), self.rejects("HEAD"):
                v.bind_event(self.event, self.ctx)

    def test_N20_exact_codeql_seed_and_caller_parent(self):
        seed = v.SEEDS[self.b["pr"]][1]
        entry = "100644 blob " + v.CANDIDATE_BLOB + "\t" + v.CANDIDATE
        v.check_seed([v.BASE], v.CANDIDATE, entry, [seed], seed)
        for start, parents in (([v.BASE], [v.BASE]), ([v.BASE], [seed, v.BASE]), ([], [seed])):
            with self.subTest(start=start, parents=parents), self.rejects("ANCESTRY"):
                v.check_seed(start, v.CANDIDATE, entry, parents, seed)
        for path, data in ((v.CANDIDATE + "\nDockerfile", entry), (v.CANDIDATE, entry + "x"),
                           (v.CANDIDATE, entry.replace("100644", "120000"))):
            with self.subTest(path=path, data=data), self.rejects("SCOPE"):
                v.check_seed([v.BASE], path, data, [seed], seed)


if __name__ == "__main__":
    unittest.main()
