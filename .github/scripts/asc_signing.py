#!/usr/bin/env python3
"""Manual App Store signing for a launchd (no-GUI) build Mac, through the App Store Connect API.

Xcode's automatic signing cannot install the certificate it creates when the runner is a launchd daemon
(DVTSecErrorDomain -61 "Write permissions error"), so this script does the signing setup itself:

1. Make sure this Mac's signing keychain holds an Apple Distribution identity that is still valid on the
   account. If not: new RSA key + CSR (openssl), DISTRIBUTION certificate from the API, imported with
   `security import` (which works without a GUI session). The key never leaves the Mac.
2. Find (or register) the bundle ID, create a fresh IOS_APP_STORE profile for that certificate (old CI
   profiles for the bundle are deleted), and install it in ~/Library/MobileDevice/Provisioning Profiles.
3. Write SIGN_PROFILE_NAME and SIGN_IDENTITY_SHA1 to $GITHUB_ENV for xcodebuild archive/export.

Stdlib + /usr/bin/openssl + security only. Env: ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_PATH, RELEASE_KEYCHAIN,
KEYCHAIN_PASS_FILE, BUNDLE_ID, GITHUB_ENV, RUNNER_TEMP. Never prints secrets.
"""
from __future__ import annotations

import base64
import json
import os
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

OPENSSL = "/usr/bin/openssl"  # LibreSSL: its PKCS#12 output is what `security import` accepts
API = "https://api.appstoreconnect.apple.com"
KC = os.environ["RELEASE_KEYCHAIN"]
TMP = Path(os.environ["RUNNER_TEMP"])
HOST = socket.gethostname().split(".")[0]


def b64url(b: bytes) -> str:
    return base64.urlsafe_b64encode(b).rstrip(b"=").decode()


def der_to_raw(der: bytes) -> bytes:
    i = 2 if der[1] < 0x80 else 2 + (der[1] & 0x7F)
    out = b""
    for _ in range(2):
        n = der[i + 1]
        out += der[i + 2 : i + 2 + n].lstrip(b"\x00").rjust(32, b"\x00")
        i += 2 + n
    return out


def token() -> str:
    head = b64url(json.dumps({"alg": "ES256", "kid": os.environ["ASC_KEY_ID"], "typ": "JWT"}).encode())
    now = int(time.time())
    body = b64url(json.dumps({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 900,
                              "aud": "appstoreconnect-v1"}).encode())
    der = subprocess.run([OPENSSL, "dgst", "-sha256", "-sign", os.environ["ASC_KEY_PATH"]],
                         input=f"{head}.{body}".encode(), capture_output=True, check=True).stdout
    return f"{head}.{body}.{b64url(der_to_raw(der))}"


def api(method: str, path: str, payload: dict | None = None) -> dict:
    data = json.dumps(payload).encode() if payload is not None else None
    req = urllib.request.Request(API + path, data=data, method=method,
                                 headers={"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            raw = r.read()
    except urllib.error.HTTPError as e:
        sys.exit(f"ASC API {method} {path.split('?')[0]} -> {e.code}: {e.read().decode()[:600]}")
    return json.loads(raw) if raw else {}


def run(*cmd: str, inp: bytes | None = None) -> str:
    return subprocess.run(cmd, input=inp, capture_output=True, check=True).stdout.decode()


def keychain_identities() -> dict[str, str]:
    """serial (upper hex, no leading zeros) -> SHA-1 for every Apple Distribution identity in KC."""
    out = run("security", "find-identity", "-v", "-p", "codesigning", KC)
    ids = {}
    for line in out.splitlines():
        parts = line.split()
        if len(parts) > 2 and '"Apple Distribution' in line:
            sha1 = parts[1]
            pem = run("security", "find-certificate", "-a", "-Z", "-p", KC)
            for block in pem.split("SHA-1 hash: ")[1:]:
                h, _, rest = block.partition("\n")
                if h.strip().upper() == sha1.upper():
                    serial = run(OPENSSL, "x509", "-noout", "-serial", inp=rest.encode()).strip().split("=", 1)[1]
                    ids[serial.upper().lstrip("0")] = sha1
    return ids


def ensure_certificate() -> tuple[str, str]:
    local = keychain_identities()
    certs = api("GET", "/v1/certificates?filter[certificateType]=DISTRIBUTION&limit=200")["data"]
    for c in certs:
        serial = (c["attributes"].get("serialNumber") or "").upper().lstrip("0")
        if serial in local:
            print(f"certificate: reusing Apple Distribution …{serial[-6:]} on {HOST}")
            return c["id"], local[serial]
    print(f"certificate: none usable on {HOST}; creating one ({len(certs)} distribution certs on the account)")
    key, csr, crt, p12 = (TMP / n for n in ("dist.key", "dist.csr", "dist.cer", "dist.p12"))
    try:
        run(OPENSSL, "genrsa", "-out", str(key), "2048")
        run(OPENSSL, "req", "-new", "-key", str(key), "-out", str(csr), "-subj", f"/CN=CI {HOST}/O=code7")
        res = api("POST", "/v1/certificates", {"data": {"type": "certificates", "attributes": {
            "certificateType": "DISTRIBUTION", "csrContent": csr.read_text()}}})["data"]
        crt.write_bytes(base64.b64decode(res["attributes"]["certificateContent"]))
        p12pass = b64url(os.urandom(18))
        run(OPENSSL, "pkcs12", "-export", "-inkey", str(key), "-in", str(crt), "-inform", "DER",
            "-out", str(p12), "-passout", "pass:" + p12pass)
        kcpass = Path(os.environ["KEYCHAIN_PASS_FILE"]).read_text().strip()
        run("security", "import", str(p12), "-k", KC, "-P", p12pass, "-f", "pkcs12",
            "-T", "/usr/bin/codesign", "-T", "/usr/bin/security", "-T", "/usr/bin/productbuild")
        run("security", "set-key-partition-list", "-S", "apple-tool:,apple:,codesign:", "-s", "-k", kcpass, KC)
    finally:
        for f in (key, csr, crt, p12):
            f.unlink(missing_ok=True)
    serial = (res["attributes"].get("serialNumber") or "").upper().lstrip("0")
    sha1 = keychain_identities().get(serial)
    if not sha1:
        sys.exit("certificate imported but no matching identity in the keychain")
    print(f"certificate: created Apple Distribution …{serial[-6:]} for {HOST}")
    return res["id"], sha1


def ensure_bundle_id(bundle: str) -> str:
    found = api("GET", f"/v1/bundleIds?filter[identifier]={bundle}&limit=50")["data"]
    for b in found:
        if b["attributes"]["identifier"] == bundle:
            return b["id"]
    print(f"bundle ID {bundle}: registering")
    return api("POST", "/v1/bundleIds", {"data": {"type": "bundleIds", "attributes": {
        "identifier": bundle, "name": bundle.replace(".", " "), "platform": "IOS"}}})["data"]["id"]


def make_profile(bundle: str, bundle_rid: str, cert_id: str) -> str:
    prefix = f"CI {bundle} {HOST}"
    old = api("GET", f"/v1/bundleIds/{bundle_rid}/profiles?limit=200").get("data", [])
    for p in old:
        if p["attributes"]["name"].startswith(prefix):
            api("DELETE", f"/v1/profiles/{p['id']}")
    name = f"{prefix} {time.strftime('%Y%m%d-%H%M%S')}"
    res = api("POST", "/v1/profiles", {"data": {"type": "profiles",
        "attributes": {"name": name, "profileType": "IOS_APP_STORE"},
        "relationships": {"bundleId": {"data": {"type": "bundleIds", "id": bundle_rid}},
                          "certificates": {"data": [{"type": "certificates", "id": cert_id}]}}}})["data"]
    d = Path.home() / "Library/MobileDevice/Provisioning Profiles"
    d.mkdir(parents=True, exist_ok=True)
    for f in d.glob("*.mobileprovision"):  # drop this host's older CI profiles for the bundle
        if prefix.encode() in f.read_bytes():
            f.unlink()
    (d / f"{res['attributes']['uuid']}.mobileprovision").write_bytes(
        base64.b64decode(res["attributes"]["profileContent"]))
    print(f"profile: {name}")
    return name


def main() -> int:
    bundle = os.environ["BUNDLE_ID"]
    cert_id, sha1 = ensure_certificate()
    profile = make_profile(bundle, ensure_bundle_id(bundle), cert_id)
    with open(os.environ["GITHUB_ENV"], "a") as f:
        f.write(f"SIGN_PROFILE_NAME={profile}\nSIGN_IDENTITY_SHA1={sha1}\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
