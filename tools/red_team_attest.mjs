#!/usr/bin/env node
// Red-team checks for moibox attestation v3 + signed update manifest (Node 18+ standard library only).
// Without --key-dir it only sends negative / unauthenticated probes.
// With --key-dir <dir containing attest.key and attest-ed25519.pub> it also exercises a
// valid compat-tier attestation, token verification and the Ed25519 manifest signature.
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

const args = process.argv.slice(2);
function arg(name, fallback = '') {
  const i = args.indexOf(name);
  return i >= 0 && i + 1 < args.length ? args[i + 1] : fallback;
}
const BASE = arg('--base', 'https://moibox.fnos.net/hqapi').replace(/\/$/, '');
const KEY_DIR = arg('--key-dir', '');
const APK = arg('--apk', '');
const OFFICIAL_PACKAGE = 'com.YUMI.hqlink';
const OFFICIAL_CERT = 'c3891b2f78ae591f3c5d08b91a867ea4eebe711f9cc4f3273b1c43c13123e214';
let pass = 0, fail = 0;
function check(name, cond, detail = '') {
  if (cond) { pass++; console.log('[PASS]', name); }
  else { fail++; console.log('[FAIL]', name, detail); }
}
async function call(pathname, method = 'GET', body = null) {
  const data = body === null ? null : Buffer.from(JSON.stringify(body));
  const res = await fetch(BASE + pathname, {
    method,
    headers: Object.assign({ Accept: 'application/json', 'User-Agent': 'HQLINK-redteam/3' },
      data ? { 'Content-Type': 'application/json', 'Content-Length': data.length } : {}),
    body: data,
    signal: AbortSignal.timeout(15000),
  });
  const raw = await res.text();
  try { return { status: res.status, obj: JSON.parse(raw) }; }
  catch { return { status: res.status, obj: { raw } }; }
}
function sha256hex(buf) { return crypto.createHash('sha256').update(buf).digest('hex'); }
async function challenge() { return call('/api/hq/attest/challenge'); }

let requestKey = null;
let edPub = null;
if (KEY_DIR) {
  const master = Buffer.from(fs.readFileSync(path.join(KEY_DIR, 'attest.key'), 'utf8').trim(), 'hex');
  requestKey = crypto.createHash('sha256').update(master).update('hq-attest-req-v1').digest();
  const pubHex = fs.readFileSync(path.join(KEY_DIR, 'attest-ed25519.pub'), 'utf8').trim();
  const spki = Buffer.from('302a300506032b6570032100' + pubHex, 'hex');
  edPub = crypto.createPublicKey({ key: spki, format: 'der', type: 'spki' });
}

const ec = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
const pubDer = ec.publicKey.export({ format: 'der', type: 'spki' });
const devicePub = pubDer.toString('base64');
const deviceId = sha256hex(pubDer);
const rsa = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
const wrapKey = rsa.publicKey.export({ format: 'der', type: 'spki' }).toString('base64');

async function makeBody(versionCode = 203, versionName = '0.0.0.203', overrides = {}) {
  const ch = await challenge();
  if (ch.status !== 200 || !ch.obj.ok) throw new Error('challenge failed: ' + JSON.stringify(ch.obj));
  const c = ch.obj.challenge;
  const deviceSig = crypto.sign('sha256', Buffer.from('hq-attest-device-v1|' + c + '|' + deviceId), ec.privateKey).toString('base64');
  const nonce = crypto.randomBytes(16).toString('hex');
  const ts = Date.now();
  const installFp = crypto.randomBytes(32).toString('hex');
  const risk = 0;
  const kaHash = sha256hex('');
  let sig = 'ab'.repeat(32);
  if (requestKey) {
    const canonical = ['v3', c, OFFICIAL_CERT, OFFICIAL_PACKAGE, String(versionCode), versionName, nonce, String(ts), deviceId, installFp, String(risk), kaHash].join('|');
    sig = crypto.createHmac('sha256', requestKey).update(canonical).digest('hex');
  }
  return Object.assign({
    v: 3, challenge: c, package: OFFICIAL_PACKAGE, certSha256: OFFICIAL_CERT,
    versionCode, versionName, nonce, ts, sig, deviceId, devicePub, deviceSig,
    installFp, wrapKey, risk, kaHash,
  }, overrides);
}

(async () => {
  const ping = await call('/api/hq/ping');
  check('ping reachable & v3 advertised', ping.status === 200 && ping.obj.ok === true && ping.obj.attestV3 === true, JSON.stringify(ping.obj));
  check('legacy v2 attestation disabled', ping.obj.attestV2 === false, JSON.stringify(ping.obj));
  check('server version >= 1.0.13-web', String(ping.obj.version || '') >= '1.0.13-web', String(ping.obj.version));
  check('minimum client version >= 203', Number(ping.obj.minVersion) >= 203, String(ping.obj.minVersion));
  check('hardware attestation roots loaded', Number(ping.obj.hardwareRoots) >= 6, String(ping.obj.hardwareRoots));
  if (edPub) {
    const pubHex = fs.readFileSync(path.join(KEY_DIR, 'attest-ed25519.pub'), 'utf8').trim().toLowerCase();
    check('server Ed25519 public key matches build key', String(ping.obj.ed25519 || '').toLowerCase() === pubHex, String(ping.obj.ed25519));
  }

  const ch = await challenge();
  check('challenge v3', ch.status === 200 && ch.obj.ok === true && ch.obj.v === 3, JSON.stringify(ch.obj));
  check('challenge is 48 hex', /^[0-9a-f]{48}$/.test(String(ch.obj.challenge || '')), String(ch.obj.challenge));

  for (const badToken of ['hqt1.00.00', 'hqt2.' + '00'.repeat(32) + '.' + '11'.repeat(64), 'garbage']) {
    const v = await call('/api/hq/attest/verify', 'POST', { token: badToken });
    check('verify rejects forged token ' + badToken.slice(0, 12), v.status === 403 && v.obj.ok === false, JSON.stringify(v.obj));
  }

  const bad = await makeBody();
  bad.sig = 'ab'.repeat(32);
  const badRes = await call('/api/hq/attest', 'POST', bad);
  check('attest rejects forged request signature', badRes.status === 403 && badRes.obj.code === 'ATTEST_DENIED', JSON.stringify(badRes.obj));

  const replay = await makeBody();
  replay.sig = 'ab'.repeat(32);
  const first = await call('/api/hq/attest', 'POST', replay);
  const second = await call('/api/hq/attest', 'POST', replay);
  check('attest consumes challenge on rejected request', first.status === 403 && first.obj.code === 'ATTEST_DENIED', JSON.stringify(first.obj));
  check('attest rejects replayed challenge', second.status === 403 && second.obj.code === 'ATTEST_CHALLENGE', JSON.stringify(second.obj));

  const v2 = await makeBody();
  v2.v = 2;
  const v2Res = await call('/api/hq/attest', 'POST', v2);
  check('attest rejects legacy v2 protocol', v2Res.status === 403 && v2Res.obj.code === 'ATTEST_UPGRADE_REQUIRED', JSON.stringify(v2Res.obj));

  for (const oldVer of [162, 202]) {
    const old = await makeBody(oldVer, '0.0.0.' + oldVer);
    const oldRes = await call('/api/hq/attest', 'POST', old);
    check('attest rejects old client version ' + oldVer, oldRes.status === 403, JSON.stringify(oldRes.obj));
  }

  const wrongCert = await makeBody();
  wrongCert.certSha256 = '0'.repeat(64);
  const wrongCertRes = await call('/api/hq/attest', 'POST', wrongCert);
  check('attest rejects wrong signing certificate', wrongCertRes.status === 403, JSON.stringify(wrongCertRes.obj));

  if (requestKey) {
    const good = await makeBody();
    const att = await call('/api/hq/attest', 'POST', good);
    check('valid compat attestation accepted', att.status === 200 && att.obj.ok === true && att.obj.att === 'compat', JSON.stringify(att.obj).slice(0, 300));
    check('token uses hqt2 prefix', String(att.obj.token || '').startsWith('hqt2.'), String(att.obj.token || '').slice(0, 24));
    check('wrapped P12 uses hybrid envelope', String(att.obj.wrappedP12 || '').startsWith('hqwrap1.'), String(att.obj.wrappedP12 || '').slice(0, 24));
    if (att.obj.ok) {
      const verify = await call('/api/hq/attest/verify', 'POST', { token: att.obj.token });
      check('valid token verifies online', verify.status === 200 && verify.obj.ok === true && verify.obj.att === 'compat', JSON.stringify(verify.obj));
      const tampered = String(att.obj.token).slice(0, -2) + (String(att.obj.token).endsWith('00') ? '11' : '00');
      const tv = await call('/api/hq/attest/verify', 'POST', { token: tampered });
      check('tampered token rejected', tv.status === 403 && tv.obj.ok === false, JSON.stringify(tv.obj));
      const replayGood = await call('/api/hq/attest', 'POST', good);
      check('valid challenge cannot be replayed', replayGood.status === 403 && replayGood.obj.code === 'ATTEST_CHALLENGE', JSON.stringify(replayGood.obj));
    }
  }

  const man = await call('/api/hq/update/manifest');
  check('signed update manifest served', man.status === 200 && man.obj.ok === true && man.obj.payload && /^[0-9a-f]{128}$/i.test(String(man.obj.sig || '')), JSON.stringify(man.obj).slice(0, 200));
  if (edPub && man.obj.ok) {
    check('manifest Ed25519 signature valid', crypto.verify(null, Buffer.from('hq-update-v1|' + man.obj.payload), edPub, Buffer.from(man.obj.sig, 'hex')));
    let payload = null;
    try { payload = JSON.parse(Buffer.from(man.obj.payload, 'hex').toString('utf8')); } catch {}
    check('manifest payload is JSON with version 203+', !!payload && Number(payload.versionCode) >= 203, JSON.stringify(payload));
    check('manifest uses HTTPS url and sha256', !!payload && /^https:\/\//.test(String(payload.url || '')) && /^[0-9a-f]{64}$/i.test(String(payload.sha256 || '')), JSON.stringify(payload));
    if (APK && payload) {
      const buf = fs.readFileSync(APK);
      check('manifest sha256/size matches local APK', sha256hex(buf) === String(payload.sha256 || '').toLowerCase() && buf.length === Number(payload.size), `local=${buf.length}/${sha256hex(buf)}`);
    }
  }

  console.log(`\n${fail} failed, ${pass} passed`);
  process.exit(fail ? 1 : 0);
})().catch((e) => { console.error('[ERROR]', e && e.message ? e.message : e); process.exit(2); });