"""Waymark GitHub release tool. Keep signed historical releases immutable."""
import base64
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

CERT = "43be999d7ecb5ad69b7ec0a9e0a0f7664473b47f88b6dbf39a92694ab7684f76"
PACKAGE = "dev.mynk.waymark"
NOTICE_DIR = Path("app/src/main/assets/third_party_notices")
NOTICE_ARCHIVE = "Waymark-third-party-notices.zip"
env = os.environ


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def call(*argv, **kw):
    return subprocess.check_output([str(a) for a in argv], **kw)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def notice_files():
    files = [p for p in NOTICE_DIR.rglob("*") if p.is_file()]
    check(NOTICE_DIR.joinpath("README.md").is_file(), "Missing third-party notices")
    return sorted(files, key=lambda p: p.relative_to(NOTICE_DIR).as_posix())


def verify_bundled_notices(apk):
    with zipfile.ZipFile(apk) as z:
        for p in notice_files():
            name = "assets/third_party_notices/" + p.relative_to(NOTICE_DIR).as_posix()
            check(name in z.namelist(), "Missing bundled notice: " + name)
            check(z.read(name) == p.read_bytes(), "Bundled notice differs: " + name)
    print("Verified third-party notice files in APK match the tracked source files")


def make_notice_archive(dest):
    # Sorted names, fixed timestamps, uncompressed bytes: deterministic on reruns.
    with zipfile.ZipFile(dest, "w", compression=zipfile.ZIP_STORED) as z:
        for p in notice_files():
            info = zipfile.ZipInfo(p.relative_to(NOTICE_DIR).as_posix(), (1980, 1, 1, 0, 0, 0))
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            z.writestr(info, p.read_bytes())
    return sha(dest.read_bytes())


def main(mode):
    if mode == "verify-notices":
        verify_bundled_notices(Path("app/build/outputs/apk/release/app-release-unsigned.apk"))
        return
    version = Path("VERSION").read_text().strip()
    check(re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version), "Invalid VERSION")
    iid = int(env["CI_PIPELINE_IID"])
    check(14 < iid < 2099990001, "Version code outside Android range")
    build = f"{version}-b{iid}"
    apk = Path("dist", f"Waymark-{build}.apk")
    apk.parent.mkdir(exist_ok=True)
    if mode == "sign":
        tools = Path(env.get("ANDROID_HOME") or env["ANDROID_SDK_ROOT"]) / "build-tools/35.0.0"
        os.umask(0o077)
        # Never print key material, pass it on argv, or leave it in job artifacts.
        encoded = env.pop("WAYMARK_SIGNING_PEM_B64", "").strip()
        check(encoded, "Missing original signing identity in release-signing environment")
        pem = base64.b64decode(encoded, validate=True)
        cert = call("openssl", "x509", "-outform", "DER", input=pem)
        check(sha(cert) == CERT, "Wrong Waymark signer; refusing key rotation")
        with tempfile.TemporaryDirectory(dir=env["RUNNER_TEMP"]) as tmp:
            keyfile, certfile = Path(tmp, "key.pk8"), Path(tmp, "cert.der")
            certfile.write_bytes(cert)
            keyfile.write_bytes(call("openssl", "pkcs8", "-topk8", "-nocrypt", "-outform", "DER", input=pem))
            call(tools / "apksigner", "sign", "--key", keyfile, "--cert", certfile,
                 "--v4-signing-enabled", "false", "--out", apk, "input/app-release-unsigned.apk")
        sig = call(tools / "apksigner", "verify", "--print-certs", apk).decode()
        check("certificate SHA-256 digest: " + CERT in sig, "Failed APK signer verification")
        call(tools / "zipalign", "-c", "-P", "16", "4", apk)
        manifest = call(tools / "aapt", "dump", "badging", apk).decode()
        check("application-debuggable" not in manifest and
              f"package: name='{PACKAGE}' versionCode='{10000 + iid}' versionName='{version}'" in manifest,
              "Unexpected release package/version/debug flag")
        verify_bundled_notices(apk)
        print(f"Verified {apk.name}: signer {CERT}, APK SHA256 {sha(apk.read_bytes())}")
        return

    check(mode == "publish", "Expected sign or publish")
    repo, head = env["GITHUB_REPOSITORY"], env["GITHUB_SHA"]
    check(call("git", "rev-parse", "HEAD").decode().strip() == head, "Wrong checkout")
    api = f"repos/{repo}"
    releases = [r for page in json.loads(call("gh", "api", "--paginate", "--slurp",
                                              f"{api}/releases?per_page=100")) for r in page]
    by_tag = {r["tag_name"]: r for r in releases}
    tags = set(call("git", "tag", "--list").decode().splitlines())
    tag = f"v{version}"
    existing = by_tag.get(tag)
    # First release for VERSION gets a short tag; a later build never edits it.
    if (existing and existing["name"] != f"Waymark {version} · Build {iid}") or (tag in tags and not existing):
        tag = f"v{build}"
        existing = by_tag.get(tag)
    digest = sha(apk.read_bytes())
    title = f"Waymark {version} · Build {iid}"
    if existing:
        check(existing["name"] == title and digest in (existing["body"] or ""), "Conflicting release; will not replace it")
    elif tag in tags:
        raise SystemExit("An existing tag already uses this name; refusing to move or replace it")

    if not (existing and not existing["draft"]):
        published = [int(n) for r in releases if not r["draft"] for a in r["assets"]
                     for n in re.findall(r"^Waymark-.*-b([0-9]+)\.apk$", a["name"])]
        check(iid > max(published, default=14), "A newer build is published. Never ship a non-increasing versionCode.")
    checksum = apk.with_suffix(".apk.sha256")
    checksum.write_text(f"{digest}  {apk.name}\n")
    notices = apk.parent / NOTICE_ARCHIVE
    notice_digest = make_notice_archive(notices)
    notes = apk.parent / "notes.md"
    change = re.search(rf"(?ms)^## {re.escape(version)}[ \t]*\n(.*?)(?=^## |\Z)", Path("CHANGELOG.md").read_text())
    check(change and change[1].strip(), "Missing changelog for VERSION")
    changes = change[1].strip()
    prior = call("git", "tag", "--merged", "HEAD", "--list", f"v{version}*",
                 "--sort=-version:refname").decode().splitlines()
    if tag != f"v{version}" and prior:
        matches = [t for t in prior if re.fullmatch(rf"v{re.escape(version)}(?:-b[0-9]+)?", t) and t != tag]
        if matches:
            previous = matches[0]
            log = call("git", "log", "--no-merges", "--format=- %s (%h)", previous + "..HEAD").decode().strip()
            if log:
                changes += f"\n\n### Since {previous}\n\n{log[:5000]}"
    run_link = f"{env['GITHUB_SERVER_URL']}/{repo}/actions/runs/{env['GITHUB_RUN_ID']}"
    notes.write_text(f"## What’s new in Waymark {version}\n\n{changes}\n\n### Build {iid}\n\n"
                     f"Android 8.0+ · Version code {10000 + iid} · [Workflow run]({run_link})\n\n"
                     f"APK SHA-256 \x60{digest}\x60\n\nSigning certificate SHA-256 \x60{CERT}\x60\n\n"
                     f"[Third-party notices ZIP]({env['GITHUB_SERVER_URL']}/{repo}/releases/download/{tag}/{notices.name}) SHA-256 \x60{notice_digest}\x60\n")
    if not existing:
        call("gh", "release", "create", tag, "--repo", repo, "--draft", "--target", head,
             "--title", title, "--notes-file", notes)
    def current():
        return json.loads(call("gh", "release", "view", tag, "--repo", repo, "--json",
                               "tagName,targetCommitish,isDraft,assets,body,name,url"))
    state = current()
    check(state["tagName"] == tag and state["name"] == title and digest in state["body"] and notice_digest in state["body"], "Release metadata mismatch")
    if state["isDraft"]:
        check(state["targetCommitish"] == head, "Draft targets a different commit; stop")
    expected = {apk.name: digest, checksum.name: sha(checksum.read_bytes()), notices.name: notice_digest}
    def verify_assets(state, add_missing):
        present = {a["name"] for a in state["assets"]}
        for name, expected_hash in expected.items():
            if name not in present:
                check(add_missing, "A published release is missing an asset; never silently replace history")
                call("gh", "release", "upload", tag, str(apk.parent / name), "--repo", repo)
            with tempfile.TemporaryDirectory() as tmp:
                call("gh", "release", "download", tag, "--pattern", name, "--repo", repo, "--dir", tmp)
                check(sha(Path(tmp, name).read_bytes()) == expected_hash, f"GitHub download differs: {name}")
    verify_assets(state, state["isDraft"])
    if state["isDraft"]:
        call("gh", "release", "edit", tag, "--repo", repo, "--draft=false")
    state = current()
    check(not state["isDraft"] and state["name"] == title and digest in state["body"] and notice_digest in state["body"], "Release not published correctly")
    resolved = json.loads(call("gh", "api", f"{api}/commits/{tag}"))["sha"]
    check(resolved == head, "Published tag does not match the built commit")
    verify_assets(state, False)
    print("Verified GitHub release, tag, certificate and downloaded artifacts:", state["url"])


if __name__ == "__main__":
    main(sys.argv[1])
