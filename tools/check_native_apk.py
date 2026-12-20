#!/usr/bin/env python3
"""Check that the native HQLINK APK has no legacy renderer or WebView types."""
import argparse
import re
import subprocess
import tempfile
from pathlib import Path, PurePosixPath
from zipfile import ZipFile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("apk")
parser.add_argument(
    "--debug-dexdump",
    help="Debug builds may retain AndroidX LinkifyCompat's unused findAddress fallback; "
         "inspect disassembly with the supplied SDK dexdump before allowing it.",
)
args = parser.parse_args()

required = {
    "assets/themes/bg/m2.jpg",
    "assets/themes/thumb/m2.jpg",
}
legacy_types = (
    b"Landroid/webkit/JavascriptInterface;",
    b"Lcom/hqzl/car/HQBridge;",
    b"Lcom/hqzl/car/MainActivity;",
)
with ZipFile(args.apk) as apk:
    names = set(apk.namelist())
    missing = required - names
    if missing:
        raise SystemExit(f"Missing bundled default theme: {sorted(missing)}")
    legacy_assets = sorted(
        name for name in names if name.startswith("assets/")
        and (name.startswith("assets/classic/") or PurePosixPath(name).suffix.lower() in {".js", ".html", ".glb"})
    )
    if legacy_assets:
        raise SystemExit(f"Legacy assets still packaged: {legacy_assets}")
    dex_names = sorted(name for name in names if re.fullmatch(r"classes(?:[0-9]+)?\.dex", name))
    if not dex_names:
        raise SystemExit("APK contains no DEX files")
    allowed_debug_references = 0
    for name in dex_names:
        data = apk.read(name)
        for signature in legacy_types:
            if signature + b"\0" in data:
                raise SystemExit(f"Legacy type in {name}: {signature.decode()}")
        if b"Landroid/webkit/WebView;\0" not in data:
            continue
        if not args.debug_dexdump:
            raise SystemExit(f"WebView reference in {name}; use a shrunk release for the strict check")
        with tempfile.TemporaryDirectory() as folder:
            dex = Path(folder) / name
            dex.write_bytes(data)
            klass, matches = "", 0
            with subprocess.Popen(
                [args.debug_dexdump, "-d", str(dex)], stdout=subprocess.PIPE,
                text=True, errors="replace",
            ) as proc:
                for line in proc.stdout:
                    if "Class descriptor" in line:
                        klass = line
                    if "Landroid/webkit/WebView;" not in line:
                        continue
                    if "Landroidx/core/text/util/LinkifyCompat;" not in klass or (
                            "invoke-static" not in line or "WebView;.findAddress:" not in line):
                        raise SystemExit(f"Unexpected WebView reference: {klass.strip()} {line.strip()}")
                    matches += 1
                if proc.wait() or not matches:
                    raise SystemExit(f"Could not account for WebView references in {name}")
            allowed_debug_references += matches
print(f"Native-only APK check passed ({len(dex_names)} DEX files, bundled default theme present)")
if allowed_debug_references:
    print(f"Debug-only AndroidX findAddress references (no WebView renderer): {allowed_debug_references}")
