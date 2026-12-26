#!/usr/bin/env python3
"""Patch a deployed moibox 1.0.11 server.mjs to 1.0.12-web (attestation v2).

Adds:
  * device binding (Android Keystore P-256 public key + ECDSA challenge signature)
  * 4h token for current versions, 30min low-tier token for 180..201
  * device/jti/minVersion revocations read from attest-revocations.json
  * per-device challenge/attest rate limit + per-IP rate limit
  * POST /api/hq/attest/verify for online token/revocation checks
The master key (attest.key) is not touched.
"""
import argparse
from pathlib import Path
import re
import sys

NEW_CONSTANTS = """const VERSION = '1.0.12-web';
const ATTEST_KEY_FILE = process.env.ATTEST_KEY_FILE ? path.resolve(process.env.ATTEST_KEY_FILE) : path.join(__dirname, 'attest.key');
const ATTEST_REVOKE_FILE = process.env.ATTEST_REVOKE_FILE ? path.resolve(process.env.ATTEST_REVOKE_FILE) : path.join(__dirname, 'attest-revocations.json');
const ATTEST_OFFICIAL_PACKAGE = 'com.YUMI.hqlink';
const ATTEST_OFFICIAL_CERT = 'c3891b2f78ae591f3c5d08b91a867ea4eebe711f9cc4f3273b1c43c13123e214';
const ATTEST_TOKEN_TTL_MS = 4 * 60 * 60 * 1000;
const ATTEST_LEGACY_TTL_MS = 30 * 60 * 1000;
const ATTEST_CURRENT_MIN_VERSION = 202;
const ATTEST_MIN_ALLOWED_VERSION = 180;
const ATTEST_CLOCK_SKEW_MS = 5 * 60 * 1000;
const ATTEST_CHALLENGE_TTL_MS = 2 * 60 * 1000;
const ATTEST_MAX_VERSION_AGE = 24 * 60 * 60 * 1000;"""

NEW_HELPERS = r"""/* ---------------- 云端安装包认证 v2（设备绑定 + 短时令牌 + 吊销/风控） ---------------- */
let ATTEST_MASTER = null;
try {
  const keyHex = fs.readFileSync(ATTEST_KEY_FILE, 'utf8').trim();
  if (/^[0-9a-f]{64}$/i.test(keyHex)) ATTEST_MASTER = Buffer.from(keyHex, 'hex');
  else console.error('[认证] attest.key 必须是 64 位十六进制');
} catch (e) {
  console.error('[认证] 读取 attest.key 失败，云端校验接口不可用：', e && e.message ? e.message : e);
}
const attestChallenges = new Map();
const attestRate = new Map();
const attestDeviceRate = new Map();
let attestRevocations = { mtimeMs: -1, devices: new Set(), jtis: new Set(), minVersion: 0 };

function attestKey(purpose) {
  if (!ATTEST_MASTER) return null;
  return crypto.createHash('sha256').update(ATTEST_MASTER).update('hq-attest-' + purpose + '-v1').digest();
}
function hmacHex(key, data) {
  return crypto.createHmac('sha256', key).update(data).digest('hex');
}
function safeEqualHex(a, b) {
  try {
    const ba = Buffer.from(String(a || ''), 'hex');
    const bb = Buffer.from(String(b || ''), 'hex');
    return ba.length > 0 && ba.length === bb.length && crypto.timingSafeEqual(ba, bb);
  } catch (e) { return false; }
}
function loadAttestRevocations() {
  try {
    const st = fs.statSync(ATTEST_REVOKE_FILE);
    if (st.mtimeMs !== attestRevocations.mtimeMs) {
      const raw = JSON.parse(fs.readFileSync(ATTEST_REVOKE_FILE, 'utf8'));
      const devices = new Set((Array.isArray(raw.devices) ? raw.devices : [])
        .map((x) => String(x).toLowerCase()).filter((x) => /^[0-9a-f]{64}$/.test(x)));
      const jtis = new Set((Array.isArray(raw.jtis) ? raw.jtis : []).map((x) => String(x)).filter(Boolean));
      const minVersion = Number.isInteger(raw.minVersion) && raw.minVersion > 0 ? raw.minVersion : 0;
      attestRevocations = { mtimeMs: st.mtimeMs, devices, jtis, minVersion };
    }
  } catch (e) {
    if (e && e.code === 'ENOENT') {
      attestRevocations = { mtimeMs: -1, devices: new Set(), jtis: new Set(), minVersion: 0 };
    }
    // Corrupt file: keep the previous (possibly restrictive) cache.
  }
  return attestRevocations;
}
function pruneAttestChallenges(now) {
  for (const [k, exp] of attestChallenges) if (exp <= now) attestChallenges.delete(k);
  if (attestChallenges.size > 4000) {
    const it = attestChallenges.keys();
    for (let i = 0; i < 800; i++) {
      const n = it.next();
      if (n.done) break;
      attestChallenges.delete(n.value);
    }
  }
}
function issueAttestChallenge() {
  const now = Date.now();
  pruneAttestChallenges(now);
  const c = crypto.randomBytes(24).toString('hex');
  attestChallenges.set(c, now + ATTEST_CHALLENGE_TTL_MS);
  return c;
}
function consumeAttestChallenge(c, now) {
  const exp = attestChallenges.get(c);
  if (!exp) return false;
  attestChallenges.delete(c);
  return exp > now;
}
function bumpRate(map, key, limit, maxKeys) {
  const now = Date.now();
  let r = map.get(key);
  if (!r || now - r.start > 60000) {
    r = { start: now, count: 0 };
    map.set(key, r);
  }
  r.count += 1;
  if (map.size > maxKeys) map.clear();
  return r.count <= limit;
}
function attestRateAllowed(ip) {
  return bumpRate(attestRate, ip, 60, 600);
}
function attestDeviceRateAllowed(deviceId) {
  return bumpRate(attestDeviceRate, deviceId, 12, 2000);
}
function decodeBase64Strict(text, minLen, maxLen) {
  if (typeof text !== 'string' || text.length < minLen || text.length > maxLen || text.length % 4 !== 0) return null;
  if (!/^[A-Za-z0-9+/]+={0,2}$/.test(text)) return null;
  try {
    const buf = Buffer.from(text, 'base64');
    return buf.length > 0 ? buf : null;
  } catch (e) { return null; }
}
function verifyDeviceProof(challenge, deviceId, devicePub, deviceSig) {
  if (!/^[0-9a-f]{64}$/.test(deviceId)) return false;
  const der = decodeBase64Strict(devicePub, 80, 2048);
  const sig = decodeBase64Strict(deviceSig, 64, 512);
  if (!der || !sig || der.length < 60 || der.length > 1024) return false;
  const id = crypto.createHash('sha256').update(der).digest('hex');
  if (id !== deviceId) return false;
  try {
    const keyObj = crypto.createPublicKey({ key: der, format: 'der', type: 'spki' });
    if (keyObj.asymmetricKeyType !== 'ec') return false;
    const msg = Buffer.from('hq-attest-device-v1|' + challenge + '|' + id, 'utf8');
    return crypto.verify('sha256', msg, keyObj, sig) === true;
  } catch (e) { return false; }
}
function attestTierFor(versionCode) {
  return versionCode >= ATTEST_CURRENT_MIN_VERSION ? 'current' : 'legacy';
}
function attestTtlFor(versionCode) {
  return versionCode >= ATTEST_CURRENT_MIN_VERSION ? ATTEST_TOKEN_TTL_MS : ATTEST_LEGACY_TTL_MS;
}
function parseAttestToken(token) {
  const parts = String(token || '').trim().split('.');
  if (parts.length !== 3 || parts[0] !== 'hqt1' || !parts[1] || parts[1].length > 8192 || !/^[0-9a-f]{64}$/i.test(parts[2])) return null;
  const body = 'hqt1.' + parts[1];
  const expected = hmacHex(attestKey('token'), body);
  if (!safeEqualHex(parts[2], expected)) return null;
  try {
    const payload = JSON.parse(Buffer.from(parts[1], 'hex').toString('utf8'));
    if (!payload || payload.v !== 2) return null;
    return payload;
  } catch (e) { return null; }
}"""

NEW_ROUTES = r"""  if (pathname === '/api/hq/ping') {
    sendJson(res, {
      ok: true, service: 'hongqilink-web', version: VERSION, node: process.version,
      cert: !!(P12 && PINNED_FP), attest: !!ATTEST_MASTER, attestV2: true,
      minVersion: ATTEST_CURRENT_MIN_VERSION
    });
    return true;
  }

  /* 云端安装包认证 v2：挑战下发（每 IP 60 次/分钟限流） */
  if (pathname === '/api/hq/attest/challenge' && method === 'GET') {
    if (!ATTEST_MASTER) { sendJson(res, { ok: false, code: 'ATTEST_OFFLINE', msg: '安全校验服务未配置' }, 503); return true; }
    const clientIp = clientIpOf(req);
    if (!attestRateAllowed(clientIp)) { sendJson(res, { ok: false, code: 'RATE_LIMIT', msg: '请求过于频繁，请稍后重试' }, 429); return true; }
    sendJson(res, { ok: true, v: 2, challenge: issueAttestChallenge(), ttlMs: ATTEST_CHALLENGE_TTL_MS, serverTime: Date.now() });
    return true;
  }

  /* 云端安装包认证 v2：设备公钥证明 + 原生挑战签名，签发绑定设备的短时令牌 */
  if (pathname === '/api/hq/attest' && method === 'POST') {
    if (!ATTEST_MASTER) { sendJson(res, { ok: false, code: 'ATTEST_OFFLINE', msg: '安全校验服务未配置' }, 503); return true; }
    const clientIp = clientIpOf(req);
    if (!attestRateAllowed(clientIp)) { sendJson(res, { ok: false, code: 'RATE_LIMIT', msg: '请求过于频繁，请稍后重试' }, 429); return true; }
    let b;
    try { b = await readBody(req, 24 * 1024); }
    catch (e) { sendJson(res, { ok: false, code: 'BAD_REQUEST', msg: '请求无效' }, 400); return true; }
    const now = Date.now();
    const deny = (code, msg) => sendJson(res, { ok: false, code, msg }, 403);
    const challenge = String(b.challenge || '').trim().toLowerCase();
    const pkg = String(b.package || '').trim();
    const cert = String(b.certSha256 || '').trim().toLowerCase();
    const versionCode = Number(b.versionCode);
    const versionName = String(b.versionName == null ? '' : b.versionName).trim();
    const nonce = String(b.nonce || '').trim().toLowerCase();
    const ts = Number(b.ts);
    const sig = String(b.sig || '').trim().toLowerCase();
    const deviceId = String(b.deviceId || '').trim().toLowerCase();
    const devicePub = String(b.devicePub || '').trim();
    const deviceSig = String(b.deviceSig || '').trim();
    const consumed = /^[0-9a-f]{48}$/.test(challenge) && consumeAttestChallenge(challenge, now);
    if (!consumed) { deny('ATTEST_CHALLENGE', '安全校验已过期，请重试'); return true; }
    if (Number(b.v) !== 2) { deny('ATTEST_UPGRADE_REQUIRED', '客户端认证协议过旧，请更新应用'); return true; }
    if (pkg !== ATTEST_OFFICIAL_PACKAGE || cert !== ATTEST_OFFICIAL_CERT) { deny('ATTEST_DENIED', '安装包校验失败'); return true; }
    if (!Number.isInteger(versionCode) || versionCode < ATTEST_MIN_ALLOWED_VERSION || versionCode > 999999 ||
        !versionName || versionName.length > 64 ||
        !/^[0-9a-f]{16,128}$/.test(nonce) || !Number.isFinite(ts) || Math.abs(now - ts) > ATTEST_CLOCK_SKEW_MS ||
        !/^[0-9a-f]{64}$/.test(sig) || !/^[0-9a-f]{64}$/.test(deviceId)) {
      deny('ATTEST_DENIED', '安装包校验失败'); return true;
    }
    if (!attestDeviceRateAllowed(deviceId)) { sendJson(res, { ok: false, code: 'RATE_LIMIT', msg: '该设备认证过于频繁，请稍后重试' }, 429); return true; }
    const rev = loadAttestRevocations();
    if (rev.minVersion && versionCode < rev.minVersion) { deny('ATTEST_UPDATE_REQUIRED', '当前版本已停止认证，请安装最新版本'); return true; }
    if (rev.devices.has(deviceId)) { deny('ATTEST_REVOKED', '当前设备授权已被吊销'); return true; }
    if (!verifyDeviceProof(challenge, deviceId, devicePub, deviceSig)) { deny('ATTEST_DENIED', '设备密钥校验失败'); return true; }
    const canonical = ['v2', challenge, cert, pkg, String(versionCode), versionName, nonce, String(Math.trunc(ts)), deviceId].join('|');
    const expected = hmacHex(attestKey('req'), canonical);
    if (!safeEqualHex(sig, expected)) { deny('ATTEST_DENIED', '安装包校验失败'); return true; }
    const tier = attestTierFor(versionCode);
    const ttl = attestTtlFor(versionCode);
    const iat = now;
    const exp = iat + ttl;
    const jti = crypto.randomBytes(9).toString('hex');
    const payload = {
      v: 2, pkg, cert, ver: versionCode, name: versionName,
      dev: deviceId, iat, exp, jti, tier
    };
    const payloadHex = Buffer.from(JSON.stringify(payload), 'utf8').toString('hex');
    const body = 'hqt1.' + payloadHex;
    const token = body + '.' + hmacHex(attestKey('token'), body);
    sendJson(res, { ok: true, token, exp, ttlMs: ttl, serverTime: iat, tier, access: tier });
    return true;
  }

  /* 在线复核令牌（吊销/版本策略/过期），供关键操作前主动检查或红队自测 */
  if (pathname === '/api/hq/attest/verify' && method === 'POST') {
    if (!ATTEST_MASTER) { sendJson(res, { ok: false, code: 'ATTEST_OFFLINE', msg: '安全校验服务未配置' }, 503); return true; }
    const clientIp = clientIpOf(req);
    if (!attestRateAllowed(clientIp)) { sendJson(res, { ok: false, code: 'RATE_LIMIT', msg: '请求过于频繁，请稍后重试' }, 429); return true; }
    let b;
    try { b = await readBody(req, 16 * 1024); }
    catch (e) { sendJson(res, { ok: false, code: 'BAD_REQUEST', msg: '请求无效' }, 400); return true; }
    const payload = parseAttestToken(b.token);
    const deny = (code, msg) => sendJson(res, { ok: false, code, msg }, 403);
    if (!payload) { deny('ATTEST_DENIED', '令牌无效'); return true; }
    const now = Date.now();
    if (!(payload.exp > now) || !(payload.iat <= now + ATTEST_CLOCK_SKEW_MS) || payload.exp <= payload.iat ||
        payload.exp - payload.iat > ATTEST_TOKEN_TTL_MS) { deny('ATTEST_EXPIRED', '令牌已过期'); return true; }
    const rev = loadAttestRevocations();
    const dev = String(payload.dev || '').toLowerCase();
    if (!/^[0-9a-f]{64}$/.test(dev)) { deny('ATTEST_DENIED', '令牌无效'); return true; }
    if (rev.minVersion && Number(payload.ver) < rev.minVersion) { deny('ATTEST_UPDATE_REQUIRED', '当前版本已停止认证，请安装最新版本'); return true; }
    if (rev.devices.has(dev) || rev.jtis.has(String(payload.jti || ''))) { deny('ATTEST_REVOKED', '当前设备或令牌已被吊销'); return true; }
    sendJson(res, { ok: true, exp: payload.exp, serverTime: now, tier: payload.tier || attestTierFor(Number(payload.ver) || 0) });
    return true;
  }"""


def patch(text: str) -> str:
    if "const VERSION = '1.0.12-web';" in text and "function verifyDeviceProof(" in text:
        return text
    if "const VERSION = '1.0.11-web';" not in text:
        raise SystemExit("Unsupported server version: expected VERSION = '1.0.11-web'")
    # 1) version + constants
    pat_const = re.compile(
        r"const VERSION = '1\.0\.11-web';\nconst ATTEST_KEY_FILE = [^\n]+\nconst ATTEST_OFFICIAL_PACKAGE = [^\n]+\n"
        r"const ATTEST_OFFICIAL_CERT = [^\n]+\nconst ATTEST_TOKEN_TTL_MS = [^\n]+\nconst ATTEST_CLOCK_SKEW_MS = [^\n]+\n"
        r"const ATTEST_CHALLENGE_TTL_MS = [^\n]+\nconst ATTEST_MAX_VERSION_AGE = [^\n]+"
    )
    text, n = pat_const.subn(NEW_CONSTANTS, text, count=1)
    if n != 1:
        raise SystemExit("Could not locate 1.0.11 constants block")
    # 2) helpers: from auth comment through attestRateAllowed closing brace
    start = text.find("/* ---------------- 云端安装包认证")
    if start < 0:
        raise SystemExit("Could not locate auth helpers comment")
    anchor = text.find("function attestRateAllowed(ip) {", start)
    if anchor < 0:
        raise SystemExit("Could not locate attestRateAllowed")
    end = text.find("\n}\n", anchor)
    if end < 0:
        raise SystemExit("Could not locate end of attestRateAllowed")
    end += 3
    text = text[:start] + NEW_HELPERS + "\n" + text[end:]
    # 3) routes: ping + challenge + attest (server uses 2-space body indentation)
    mstart = re.search(r"(?m)^[ \t]*if \(pathname === '/api/hq/ping'\) \{", text)
    if not mstart:
        raise SystemExit("Could not locate ping route")
    rstart = mstart.start()
    mend = re.search(
        r"(?m)^[ \t]*sendJson\(res, \{ ok: true, token, exp, ttlMs: ATTEST_TOKEN_TTL_MS, serverTime: iat \}\);\n"
        r"[ \t]*return true;\n[ \t]*\}",
        text[rstart:],
    )
    if not mend:
        raise SystemExit("Could not locate end of 1.0.11 attest route")
    rend = rstart + mend.end()
    text = text[:rstart] + NEW_ROUTES + text[rend:]
    return text


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("server", type=Path)
    ap.add_argument("--check-only", action="store_true")
    args = ap.parse_args()
    original = args.server.read_text(encoding="utf-8")
    patched = patch(original)
    if patched == original:
        print("already patched: 1.0.12-web attest v2")
        return
    if args.check_only:
        print("patch can be applied")
        return
    tmp = args.server.with_suffix(args.server.suffix + ".v2tmp")
    tmp.write_text(patched, encoding="utf-8")
    tmp.replace(args.server)
    print("patched to 1.0.12-web attest v2:", args.server)


if __name__ == "__main__":
    main()
