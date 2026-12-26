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
    check("server version >= 1.0.16", str(ping.get("version", "")) >= "1.0.16-web", str(ping.get("version")))
    check("min allowed version is 162", int(ping.get("minAllowedVersion", 0)) == 162, str(ping.get("minAllowedVersion")))
    check("backup Ed25519 key published", bool(re.fullmatch(r"[0-9a-f]{64}", str(ping.get("ed25519Next", "")))), str(ping.get("ed25519Next")))
    check("gateway proxy min version is 162", int(ping.get("gatewayProxyMinVersion", 0)) == 162, str(ping.get("gatewayProxyMinVersion")))
    check("attest metrics persisted in ping", isinstance(ping.get("attestMetrics"), dict) and "gwOk" in ping.get("attestMetrics", {}), str(ping.get("attestMetrics")))

    # 1.0.16：遗留无鉴权接口全部下线，反馈写入必须带设备令牌。
    for legacy_path in ("/api/hq/parkPhotos", "/api/hq/netCode", "/api/hq/hqRequest", "/api/hq/control", "/api/hq/sendCode"):
        code, obj = call(base, legacy_path, "POST" if legacy_path.endswith("sendCode") else "GET")
        check("legacy endpoint retired " + legacy_path, code == 410, f"{code} {obj}")
    code, obj = call(base, "/api/hq/feedback", "POST", {"type": "其他", "content": "redteam-noauth"})
    check("feedback write requires device token", code == 403 and obj.get("code") == "ATTEST_DENIED", f"{code} {obj}")
    code, obj = call(base, "/api/hq/admin/feedback/delete", "POST", {"id": "none"})
    check("feedback admin delete requires admin token", code == 403, f"{code} {obj}")

    # 1.0.15 新增：受认证业务网关代理与两条签名清单。
    code, gw = call(base, "/api/hq/gw", "POST", {"method": "GET", "path": "/", "headers": {}})
    check("gw proxy rejects missing token", code == 403 and gw.get("ok") is False, f"{code} {gw}")
    # 伪造令牌也必须被拒绝。
    req = urllib.request.Request(
        base.rstrip("/") + "/api/hq/gw",
        data=json.dumps({"method": "GET", "path": "/", "headers": {}}).encode("utf-8"),
        method="POST",
        headers={"Accept": "application/json", "Content-Type": "application/json", "X-Hq-Attest": "hqt2." + "ab" * 16 + "." + "cd" * 64},
    )
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            code, obj = r.status, {}
    except urllib.error.HTTPError as e:
        code, obj = e.code, {}
    check("gw proxy rejects forged token", code == 403, f"{code} {obj}")

    code, hist = call(base, "/api/hq/history/manifest")
    ok_hist = (code == 200 and hist.get("ok") is True
               and bool(re.fullmatch(r"[0-9a-f]{64,}", str(hist.get("payload", ""))))
               and bool(re.fullmatch(r"[0-9a-f]{128}", str(hist.get("sig", ""))))
               and bool(re.fullmatch(r"[0-9a-f]{128}", str(hist.get("sigNext", "")))))
    check("history manifest signed by current & next keys", ok_hist, f"{code} {str(hist)[:120]}")

    code, upd = call(base, "/api/hq/update/manifest")
    ok_upd = (code == 200 and upd.get("ok") is True
              and bool(re.fullmatch(r"[0-9a-f]{64,}", str(upd.get("payload", ""))))
              and bool(re.fullmatch(r"[0-9a-f]{128}", str(upd.get("sig", "")))))
    check("update manifest signed", ok_upd, f"{code} {str(upd)[:120]}")

    code, fb = call(base, "/api/hq/feedback")
    fb_items = fb.get("items", []) if isinstance(fb, dict) else []
    bad_ip = [it.get("ip") for it in fb_items
              if it.get("ip") and not (str(it.get("ip")).endswith(".*.*") or str(it.get("ip")).endswith(":*"))]
    check("feedback list returns masked IP only", code == 200 and len(bad_ip) == 0, f"bad={bad_ip[:3]}")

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
