#!/usr/bin/env python3
"""Scan source tree / git history / optional APK for leaked signing or attestation secrets."""
import argparse
from pathlib import Path
import re
import subprocess
import sys
from zipfile import ZipFile

SECRET_NAME_RE = re.compile(r"(^|/)(attest\.key|attest-ed25519\.key|[^/]*\.(jks|keystore|p12|pfx))$", re.I)
PRIVATE_KEY_RE = re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----")
SKIP_DIRS = {".git", "build", ".gradle", "target", ".idea", "node_modules"}
# v3: no client certificate or private key may be checked into the repository / packaged into the APK.
ALLOWED_SECRET_PATHS = set()


def run(cmd, cwd):
    return subprocess.run(cmd, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)


def scan_tree(root):
    bad = []
    for path in root.rglob("*"):
        if not path.is_file() or any(part in SKIP_DIRS for part in path.relative_to(root).parts):
            continue
        rel = path.relative_to(root).as_posix()
        if SECRET_NAME_RE.search(rel) and rel not in ALLOWED_SECRET_PATHS:
            bad.append(f"secret-like file in tree: {rel}")
            continue
        if path.stat().st_size > 2 * 1024 * 1024:
            continue
        try:
            text = path.read_text(encoding="utf-8")
        except Exception:
            continue
        if PRIVATE_KEY_RE.search(text):
            bad.append(f"private key block in file: {rel}")
    return bad


def scan_git(root):
    bad = []
    if not (root / ".git").exists():
        return bad
    names = run(["git", "log", "--all", "--pretty=format:", "--name-only"], root).stdout.splitlines()
    for name in sorted(set(names)):
        if SECRET_NAME_RE.search(name.strip()):
            bad.append(f"secret-like path in git history: {name.strip()}")
    commits = run(["git", "rev-list", "--all", "--max-count=300"], root).stdout.splitlines()
    for commit in commits:
        found = run(["git", "grep", "-I", "-l", "-E", r"-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----", commit], root).stdout.strip()
        if found:
            for line in found.splitlines():
                bad.append(f"private key block in git commit {commit[:10]}: {line}")
    return sorted(set(bad))


def scan_apk(apk, key_file, token_key_file=None):
    bad = []
    key_materials = []
    if key_file:
        text = Path(key_file).read_text(encoding="utf-8").strip()
        if not re.fullmatch(r"[0-9a-fA-F]{64}", text):
            bad.append("attest key file is not 64 hex chars")
        else:
            key_materials.append(("master key", bytes.fromhex(text), [text.lower().encode(), text.upper().encode()]))
    if token_key_file:
        text = Path(token_key_file).read_text(encoding="utf-8").strip()
        if not re.fullmatch(r"[0-9a-fA-F]{64}", text):
            bad.append("ed25519 key file is not 64 hex chars")
        else:
            key_materials.append(("ed25519 private seed", bytes.fromhex(text), [text.lower().encode(), text.upper().encode()]))
    with ZipFile(apk) as z:
        for name in z.namelist():
            if name.endswith("/"):
                continue
            if name.lower().endswith((".p12", ".pfx", ".jks", ".keystore")) or "client.p12" in name.lower():
                bad.append(f"forbidden certificate/keystore entry in APK: {name}")
            data = z.read(name)
            for label, raw, ascii_forms in key_materials:
                if raw and raw in data:
                    bad.append(f"{label} RAW bytes found in APK entry: {name}")
                for needle in ascii_forms:
                    if needle in data:
                        bad.append(f"{label} ASCII found in APK entry: {name}")
            # Public certificate digest must remain masked in native code and absent from DEX/assets.
            if b"c3891b2f78ae591f3c5d08b91a867ea4eebe711f9cc4f3273b1c43c13123e214" in data.lower():
                bad.append(f"official certificate digest plaintext in APK entry: {name}")
    return bad


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    ap.add_argument("--apk", type=Path, help="optional built APK to inspect")
    ap.add_argument("--attest-key-file", type=Path, help="master key file used for the APK build")
    ap.add_argument("--token-key-file", type=Path, help="Ed25519 token signing seed used for the APK build")
    ap.add_argument("--no-history", action="store_true")
    args = ap.parse_args()
    problems = scan_tree(args.root.resolve())
    if not args.no_history:
        problems += scan_git(args.root.resolve())
    if args.apk:
        problems += scan_apk(args.apk, args.attest_key_file, args.token_key_file)
    if problems:
        print("SECURITY SCAN FAILED")
        for item in problems:
            print(" -", item)
        return 1
    print("SECURITY SCAN PASSED: no key material, client certificate, keystore, or plaintext cert digest found")
    return 0


if __name__ == "__main__":
    sys.exit(main())