"""Offline regression tests for the release decision and asset read-back paths."""
import contextlib
import hashlib
import importlib.util
import json
import os
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("waymark_release", Path(__file__).with_name("github_release.py"))
release = importlib.util.module_from_spec(spec)
spec.loader.exec_module(release)


class ReleaseTest(unittest.TestCase):
    head = "a" * 40
    def setUp(self):
        self.work = tempfile.TemporaryDirectory()
        self.addCleanup(self.work.cleanup)
        self.old_cwd = os.getcwd()
        os.chdir(self.work.name)
        self.addCleanup(os.chdir, self.old_cwd)
        self.enter_context(patch.dict(os.environ, {"CI_PIPELINE_IID": "15", "GITHUB_REPOSITORY":"owner/waymark",
                                                 "GITHUB_SHA":self.head, "GITHUB_SERVER_URL":"https://github.com",
                                                 "GITHUB_RUN_ID":"1", "WAYMARK_SIGNING_PEM_B64":""}))
        Path("VERSION").write_text("2.3.3")
        Path("CHANGELOG.md").write_text("## 2.3.3\n\nChange.\n\n## 2.3.2\n\nOlder.\n")
        Path("dist").mkdir()
        release.NOTICE_DIR.mkdir(parents=True)
        (release.NOTICE_DIR / "README.md").write_text("Fixture notice")
        Path("dist/Waymark-2.3.3-b15.apk").write_bytes(b"fake-apk-for-readback-tests-only")
        self.rows = {}
        self.tags = {}
        self.remote = {}
        self.break_download = False
        self.enter_context(patch.object(release, "call", self.call))
    def enter_context(self, ctx):
        value = ctx.__enter__()
        self.addCleanup(ctx.__exit__, None,None,None)
        return value
    def call(self, *args, **kwargs):
        a = [str(x) for x in args]
        if a[:2] == ["git","rev-parse"]:
            return self.head.encode()
        if a[:2] == ["git","tag"]:
            return "\n".join(self.tags).encode()
        if a[:2] == ["git","log"]:
            return b"- change"
        if a[:2] == ["gh","api"]:
            if "/releases?" in a[-1]:
                return json.dumps([list(self.rows.values())]).encode()
            return json.dumps({"sha": self.tags[a[-1].split("/")[-1]]}).encode()
        method, tag = a[2:4]
        if method == "create":
            assert "--draft" in a and tag not in self.rows
            self.rows[tag] = {"tag_name":tag,"name":a[a.index("--title")+1],"draft":True,
                              "body":Path(a[a.index("--notes-file")+1]).read_text(),
                              "target_commitish":a[a.index("--target")+1],"assets":[]}
        elif method == "view":
            r = self.rows[tag]
            return json.dumps({"tagName": tag, "name":r["name"], "isDraft":r["draft"], "body":r["body"],
                               "targetCommitish":r["target_commitish"],"assets":r["assets"],"url":"test-fixture"}).encode()
        elif method == "upload":
            path=Path(a[4])
            assert self.rows[tag]["draft"] and (tag,path.name) not in self.remote
            self.remote[tag,path.name] = path.read_bytes()
            self.rows[tag]["assets"].append({"name":path.name})
        elif method == "download":
            fname=a[a.index("--pattern")+1]
            Path(a[a.index("--dir")+1], fname).write_bytes(b"corrupt" if self.break_download else self.remote[tag,fname])
        elif method == "edit":
            assert "--draft=false" in a
            self.rows[tag]["draft"]=False
            self.tags[tag]=self.head
        else:
            raise AssertionError(a)
        return b""
    def test_new_draft_published_checked_and_idempotent(self):
        release.main("publish")
        self.assertFalse(self.rows["v2.3.3"]["draft"])
        self.assertEqual(len(self.remote),3)
        release.main("publish")
        self.assertEqual(len(self.rows),1)
    def test_notice_archive_is_deterministic_and_matches_source(self):
        a, b = Path("dist/a.zip"), Path("dist/b.zip")
        self.assertEqual(release.make_notice_archive(a), release.make_notice_archive(b))
        with zipfile.ZipFile(a) as z:
            self.assertEqual(z.read("README.md"), b"Fixture notice")
    def test_apk_bundle_matches_and_detects_corruption(self):
        apk = Path("dist/fixture.apk")
        with zipfile.ZipFile(apk, "w") as z:
            z.writestr("assets/third_party_notices/README.md", "Fixture notice")
        release.verify_bundled_notices(apk)
        with zipfile.ZipFile(apk, "w") as z:
            z.writestr("assets/third_party_notices/README.md", "wrong content")
        with self.assertRaisesRegex(SystemExit, "Bundled notice differs"):
            release.verify_bundled_notices(apk)
    def test_existing_release_preserved(self):
        self.rows["v2.3.3"]={"tag_name":"v2.3.3","name":"Waymark 2.3.3 · Build 14","body":"prior","draft":False,
                              "assets":[{"name":"Waymark-2.3.3-b14.apk"}]}
        self.tags["v2.3.3"]="b"*40
        release.main("publish")
        self.assertEqual(self.tags["v2.3.3"],"b"*40)
        self.assertEqual(self.tags["v2.3.3-b15"],self.head)
    def test_stale_build_rejected(self):
        self.rows["v3.0.0"]={"tag_name":"v3.0.0","name":"future","draft":False,"assets":[{"name":"Waymark-3.0.0-b16.apk"}]}
        with self.assertRaisesRegex(SystemExit,"newer build"):
            release.main("publish")
        self.assertEqual(len(self.rows),1)
    def test_corrupt_asset_never_published(self):
        self.break_download=True
        with self.assertRaisesRegex(SystemExit,"differs"):
            release.main("publish")
        self.assertTrue(self.rows["v2.3.3"]["draft"])
    def test_missing_signer_rejected(self):
        with patch.dict(os.environ, {"ANDROID_HOME":"/missing"}):
            with self.assertRaisesRegex(SystemExit,"Missing original"):
                release.main("sign")


if __name__ == "__main__":
    unittest.main()
