"""One-time setup inside the protected GitLab runner. Never print key material."""
import hashlib
import json
import os
import subprocess
import tempfile
from pathlib import Path

os.umask(0o077)
env = os.environ
if env["CI_COMMIT_REF_PROTECTED"] != "true" or env["CI_COMMIT_BRANCH"] != env["CI_DEFAULT_BRANCH"]:
    raise SystemExit("Release setup requires the protected default branch")
if env.get("CI_DEBUG_TRACE", "").lower() == "true":
    raise SystemExit("Disable debug trace before handling signing material")
api = f'{env["CI_API_V4_URL"]}/projects/{env["CI_PROJECT_ID"]}/secure_files'
name = "waymark-release.pem"


def request(suffix="", *args):
    return subprocess.check_output(["curl", "-fsS", "--max-time", "60", "--header",
                                    "JOB-TOKEN: " + env["CI_JOB_TOKEN"], *args, api + suffix])


with tempfile.TemporaryDirectory() as temp:
    key = Path(temp, "key.pem")
    cert = Path(temp, "cert.pem")
    bundle = Path(temp, name)
    found = [row for row in json.loads(request("?per_page=100")) if row["name"] == name]
    if not found:
        subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:4096", "-sha256",
                        "-nodes", "-days", "14600", "-subj", "/CN=Waymark Android Release/",
                        "-keyout", key, "-out", cert], check=True, stderr=subprocess.DEVNULL)
        bundle.write_bytes(cert.read_bytes() + key.read_bytes())
        request("", "--form", "name=" + name, "--form", "file=@" + str(bundle))
        found = [row for row in json.loads(request("?per_page=100")) if row["name"] == name]
    if len(found) != 1:
        raise SystemExit("Expected exactly one release key")
    entry = found[0]
    pem = request(f'/{entry["id"]}/download')
    if hashlib.sha256(pem).hexdigest() != entry["checksum"]:
        raise SystemExit("Secure File checksum mismatch")
    der = subprocess.check_output(["openssl", "x509", "-outform", "DER"], input=pem)
    print("Verified public release certificate SHA256", hashlib.sha256(der).hexdigest())
