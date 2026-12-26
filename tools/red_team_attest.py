#!/usr/bin/env python3
"""Red-team checks for the moibox attestation v3 endpoints.

Default target is the public moibox gateway. The script only sends negative /
unauthenticated probes and never needs the master key. Pass --token to also
check an existing token through /api/hq/attest/verify.
"""
import argparse
import json
import re
import sys
import time
import urllib.error
import urllib.request

DEFAULT_BASE = "https://moibox.fnos.net/hqapi"
OFFICIAL_PACKAGE = "com.YUMI.hqlink"
OFFICIAL_CERT = "c3891b2f78ae591f3c5d08b91a867ea4eebe711f9cc4f3273b1c43c13123e214"
PASS = 0
FAIL = 0


def check(name, cond, detail=""):
    global PASS, FAIL
    if cond:
        PASS += 1
        print(f"[PASS] {name}")
    else:
        FAIL += 1
        print(f"[FAIL] {name} {detail}")


def call(base, path, method="GET", body=None, timeout=15):
    data = None if body is None else json.dumps(body).encode("utf-8")
    req = urllib.request.Request(
        base.rstrip("/") + path,
        data=data,
        method=method,
        headers={"Accept": "application/json", "Content-Type": "application/json", "User-Agent": "HQLINK-redteam/1"},
    )
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read().decode("utf-8", "replace")
            try:
                return r.status, json.loads(raw)
            except Exception:
                return r.status, {"raw": raw}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw}


def challenge(base):
    code, obj = call(base, "/api/hq/attest/challenge")
    return code, obj


def bad_attest(base, **overrides):
    code, ch = challenge(base)
    if code != 200 or not ch.get("ok"):
        return code, ch
    body = {
        "v": 3,
        "challenge": ch.get("challenge", ""),
        "package": OFFICIAL_PACKAGE,
        "certSha256": OFFICIAL_CERT,
        "versionCode": 202,
        "versionName": "0.0.0.202",
        "nonce": "ab" * 16,
        "ts": int(time.time() * 1000),
        "sig": "cd" * 32,
        "deviceId": "11" * 32,
        "devicePub": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE" + "AA" * 40,
        "deviceSig": "MEUCIQD" + "A" * 80,
    }
    body.update(overrides)
    return call(base, "/api/hq/attest", "POST", body)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--base", default=DEFAULT_BASE)
    ap.add_argument("--token", default="", help="optional valid v3 token for /api/hq/attest/verify")
    ap.add_argument("--expect-old-deny", action="store_true", help="also verify that v1 payloads are rejected")
    args = ap.parse_args()
    base = args.base

    code, ping = call(base, "/api/hq/ping")
    check("ping reachable", code == 200 and ping.get("ok") is True, f"{code} {ping}")
    check("attest v3 advertised", ping.get("attestV3") is True, str(ping))
    check("server version >= 1.0.14", str(ping.get("version", "")) >= "1.0.14-web", str(ping.get("version")))
    check("min allowed version is 162", int(ping.get("minAllowedVersion", 0)) == 162, str(ping.get("minAllowedVersion")))
    check("backup Ed25519 key published", bool(re.fullmatch(r"[0-9a-f]{64}", str(ping.get("ed25519Next", "")))), str(ping.get("ed25519Next")))

    code, ch = challenge(base)
    c = ch.get("challenge", "")
    check("challenge ok & v3", code == 200 and ch.get("ok") is True and ch.get("v") == 3, f"{code} {ch}")
    check("challenge is 48 hex", bool(re.fullmatch(r"[0-9a-f]{48}", c)), c)

    code, obj = call(base, "/api/hq/attest/verify", "POST", {"token": "hqt1.00.00"})
    check("verify rejects garbage token", code == 403 and obj.get("ok") is False, f"{code} {obj}")

    code, obj = bad_attest(base)
    check("attest rejects forged request signature", code == 403 and obj.get("code") == "ATTEST_DENIED", f"{code} {obj}")

    # A rejected request still consumes its challenge; replaying it must hit the replay gate.
    code, ch2 = challenge(base)
    replay_body = {
        "v": 3, "challenge": ch2.get("challenge", ""), "package": OFFICIAL_PACKAGE, "certSha256": OFFICIAL_CERT,
        "versionCode": 202, "versionName": "0.0.0.202", "nonce": "ab" * 16,
        "ts": int(time.time() * 1000), "sig": "cd" * 32, "deviceId": "11" * 32,
        "devicePub": "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE" + "AA" * 40, "deviceSig": "A" * 88,
    }
    first_code, first_obj = call(base, "/api/hq/attest", "POST", replay_body)
    code, obj = call(base, "/api/hq/attest", "POST", replay_body)
    check("attest consumes challenge on rejected request",
          first_code == 403 and first_obj.get("code") == "ATTEST_DENIED", f"{first_code} {first_obj}")
    check("attest rejects replayed challenge", code == 403 and obj.get("code") == "ATTEST_CHALLENGE", f"{code} {obj}")

    code, obj = bad_attest(base, versionCode=161)
    check("attest rejects version below min allowed", code == 403, f"{code} {obj}")

    code, obj = bad_attest(base, certSha256="0" * 64)
    check("attest rejects wrong certificate", code == 403, f"{code} {obj}")

    if args.expect_old_deny:
        code, obj = bad_attest(base, v=1)
        check("attest rejects legacy v1 protocol", code == 403 and obj.get("code") == "ATTEST_UPGRADE_REQUIRED", f"{code} {obj}")

    if args.token:
        code, obj = call(base, "/api/hq/attest/verify", "POST", {"token": args.token})
        check("supplied token verifies online", code == 200 and obj.get("ok") is True, f"{code} {obj}")

    print(f"\n{FAIL} failed, {PASS} passed")
    return 1 if FAIL else 0


if __name__ == "__main__":
    sys.exit(main())
