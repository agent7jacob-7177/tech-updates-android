#!/usr/bin/env python3
"""Revoke signing certificates that Xcode created through the App Store Connect API key ("Created via API")
and whose private key is NOT in this Mac's signing keychain. Used once to clear certificates orphaned by
failed runs (Xcode then refuses: "already has a certificate for this machine, but its private key is not
installed"). Certificates made by hand in Xcode or the portal are never touched.

Stdlib only; signs the ES256 JWT with openssl. Env: ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_PATH, RELEASE_KEYCHAIN.
"""
import base64
import json
import os
import subprocess
import sys
import time
import urllib.request


def b64url(b: bytes) -> str:
    return base64.urlsafe_b64encode(b).rstrip(b"=").decode()


def der_to_raw(der: bytes) -> bytes:
    # ECDSA-Sig-Value ::= SEQUENCE { r INTEGER, s INTEGER }
    i = 2 if der[1] < 0x80 else 2 + (der[1] & 0x7F)
    out = b""
    for _ in range(2):
        assert der[i] == 0x02
        n = der[i + 1]
        v = der[i + 2 : i + 2 + n].lstrip(b"\x00")
        out += v.rjust(32, b"\x00")
        i += 2 + n
    return out


def token() -> str:
    head = b64url(json.dumps({"alg": "ES256", "kid": os.environ["ASC_KEY_ID"], "typ": "JWT"}).encode())
    now = int(time.time())
    body = b64url(json.dumps({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 600,
                              "aud": "appstoreconnect-v1"}).encode())
    msg = f"{head}.{body}".encode()
    der = subprocess.run(["openssl", "dgst", "-sha256", "-sign", os.environ["ASC_KEY_PATH"]],
                         input=msg, capture_output=True, check=True).stdout
    return f"{head}.{body}.{b64url(der_to_raw(der))}"


def api(method: str, path: str):
    req = urllib.request.Request("https://api.appstoreconnect.apple.com" + path, method=method,
                                 headers={"Authorization": "Bearer " + token()})
    with urllib.request.urlopen(req, timeout=30) as r:
        data = r.read()
    return json.loads(data) if data else None


def local_serials() -> set[str]:
    pem = subprocess.run(["security", "find-certificate", "-a", "-p", os.environ["RELEASE_KEYCHAIN"]],
                         capture_output=True, text=True).stdout
    idents = subprocess.run(["security", "find-identity", "-v", "-p", "codesigning",
                             os.environ["RELEASE_KEYCHAIN"]], capture_output=True, text=True).stdout
    serials = set()
    for block in pem.split("-----END CERTIFICATE-----"):
        if "BEGIN CERTIFICATE" not in block:
            continue
        out = subprocess.run(["openssl", "x509", "-noout", "-serial"], input=block + "-----END CERTIFICATE-----\n",
                             capture_output=True, text=True).stdout
        if "=" in out:
            serials.add(out.strip().split("=", 1)[1].upper().lstrip("0"))
    return serials if idents.strip() else set()  # serials only count when an identity (private key) exists


def main() -> int:
    have = local_serials()
    certs = api("GET", "/v1/certificates?limit=200")["data"]
    revoked = 0
    for c in certs:
        a = c["attributes"]
        name = a.get("name") or ""
        serial = (a.get("serialNumber") or "").upper().lstrip("0")
        if "Created via API" not in name and "Created via API" not in (a.get("displayName") or ""):
            continue
        if serial in have:
            print(f"keep   {a.get('certificateType')} {serial[-6:]} (key on this Mac)")
            continue
        api("DELETE", f"/v1/certificates/{c['id']}")
        revoked += 1
        print(f"revoke {a.get('certificateType')} {serial[-6:]} {a.get('expirationDate', '')[:10]}")
    print(f"{revoked} revoked, {len(certs)} certificates on the account")
    return 0


if __name__ == "__main__":
    sys.exit(main())
