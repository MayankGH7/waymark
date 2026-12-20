"""Sign the tested release and verify its permanent GitLab assets. No private files in dist."""
import hashlib
import json
import os
import re
import subprocess
import tempfile
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

CERT = "43be999d7ecb5ad69b7ec0a9e0a0f7664473b47f88b6dbf39a92694ab7684f76"
KEYFILE = "waymark-release.pem"
env = os.environ
os.umask(0o077)
if (env.get("CI_COMMIT_REF_PROTECTED") != "true" or
        env.get("CI_COMMIT_BRANCH") != env["CI_DEFAULT_BRANCH"] or
        env.get("CI_DEBUG_TRACE", "").lower() == "true"):
    raise SystemExit("Publishing requires a protected default branch without debug tracing")
api = f'{env["CI_API_V4_URL"]}/projects/{env["CI_PROJECT_ID"]}'
iid = int(env["CI_PIPELINE_IID"])
version = Path("VERSION").read_text().strip()
if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version):
    raise SystemExit("VERSION must be a numeric major.minor.patch")
build = f"{version}-b{iid}"
name = f"Waymark-{build}.apk"
sdk = Path(env.get("ANDROID_HOME") or env["ANDROID_SDK_ROOT"]) / "build-tools" / "35.0.0"
apk = Path("dist", name)
apk.parent.mkdir(exist_ok=True)
unsigned = Path("app/build/outputs/apk/release/app-release-unsigned.apk")


def request(path, data=None, method="GET", missing=False):
    headers = {}
    if isinstance(data, dict):
        data = json.dumps(data).encode()
        headers["Content-Type"] = "application/json"
    elif data is not None:
        headers["Content-Type"] = "application/octet-stream"
    req = Request(api + path, data=data, method=method, headers=headers)
    # Object storage redirects must never receive GitLab credentials.
    req.add_unredirected_header("JOB-TOKEN", env["CI_JOB_TOKEN"])
    try:
        with urlopen(req, timeout=120) as response:
            return response.read()
    except HTTPError as error:
        if missing and error.code == 404:
            return None
        raise SystemExit(f"GitLab {method} {path} failed with HTTP {error.code}") from None


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def run(*command, data=None):
    return subprocess.check_output(command, input=data)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def sign():
    files = json.loads(request("/secure_files?per_page=100"))
    records = [item for item in files if item["name"] == KEYFILE]
    check(len(records) == 1, "Missing or ambiguous signing key. Restore the original Secure File.")
    record = records[0]
    pem = request(f'/secure_files/{record["id"]}/download')
    check(sha(pem) == record["checksum"], "Secure File checksum mismatch")
    cert = run("openssl", "x509", "-outform", "DER", data=pem)
    check(sha(cert) == CERT, "Wrong signing identity. Refusing to rotate the key.")
    with tempfile.TemporaryDirectory() as tmp:
        keyfile = Path(tmp, "signer.pk8")
        certfile = Path(tmp, "cert.der")
        certfile.write_bytes(cert)
        keyfile.write_bytes(run("openssl", "pkcs8", "-topk8", "-nocrypt", "-outform", "DER", data=pem))
        run(sdk / "apksigner", "sign", "--key", keyfile, "--cert", certfile,
            "--v4-signing-enabled", "false", "--out", apk, unsigned)
    result = run(sdk / "apksigner", "verify", "--print-certs", apk).decode()
    check("certificate SHA-256 digest: " + CERT in result, "Signature verification failed")
    run(sdk / "zipalign", "-c", "-P", "16", "4", apk)
    manifest = run(sdk / "aapt", "dump", "badging", apk).decode()
    check("application-debuggable" not in manifest and
          f"package: name='dev.mynk.waymark' versionCode='{10000 + iid}' versionName='{version}'" in manifest,
          "Unexpected package, version or debug flag")
    print("Verified non-debuggable release and public certificate SHA256", CERT, flush=True)


def notes(tag, digest):
    changelog = Path("CHANGELOG.md").read_text()
    heading = "## " + version + "\n"
    check(heading in changelog, "Add a changelog section for the version being released")
    changes = changelog.split(heading, 1)[1].split("\n## ", 1)[0].strip()
    check(changes, "Changelog cannot be empty")
    if tag != "v" + version:
        last = run("git", "describe", "--tags", "--abbrev=0", "--match", "v" + version + "*",
                   "--always", "HEAD").decode().strip()
        if last.startswith("v"):
            commits = run("git", "log", "--no-merges", "--format=- %s (%h)", last + "..HEAD").decode().strip()
            if commits:
                changes += "\n\n### Since " + last + "\n\n" + commits[:5000]
    return (f"## What’s new in Waymark {version}\n\n{changes}\n\n"
            f"### Build {iid}\n\nAndroid 8.0+ · Version code {10000 + iid} · "
            f"[Pipeline]({env['CI_PIPELINE_URL']})\n\n"
            f"APK SHA-256 `{digest}`\n\nSigning certificate SHA-256 `{CERT}`")


def publish():
    data = apk.read_bytes()
    digest = sha(data)
    path = f"/packages/generic/waymark/{build}/{name}"
    downloaded = request(path, missing=True)
    if downloaded is None:
        request(path, data, "PUT")
        downloaded = request(path)
    check(sha(downloaded) == digest, "Registry APK differs from the signed file")
    print("Verified registry download", name, digest, flush=True)
    # The first build for a version has a short tag. Rebuilds receive distinct tags.
    tag = "v" + version
    previous = request("/releases/" + tag, missing=True)
    if previous and name not in [x["name"] for x in json.loads(previous)["assets"]["links"]]:
        tag = "v" + build
        previous = request("/releases/" + tag, missing=True)
    url = api + path
    if not previous:
        link = {"name": name, "url": url, "link_type": "package", "direct_asset_path": "/" + name}
        request("/releases", {"name": f"Waymark {version} · Build {iid}", "tag_name": tag,
                "ref": env["CI_COMMIT_SHA"], "description": notes(tag, digest),
                "assets": {"links": [link]}}, "POST")
    release = json.loads(request("/releases/" + tag))
    check(release["commit"]["id"] == env["CI_COMMIT_SHA"] and digest in release["description"],
          "Release commit or checksum mismatch")
    check(any(item["url"] == url and item["name"] == name for item in release["assets"]["links"]),
          "APK missing from release assets")
    print("Published", tag, name, digest)


if __name__ == "__main__":
    sign()
    publish()
