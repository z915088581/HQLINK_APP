#!/usr/bin/env python3
"""Check that the native HQLINK APK has no legacy renderer or WebView types."""
import argparse
import platform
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
parser.add_argument("--require-rust-theme", action="store_true",
                    help="Require the Android JNI parser for all four supported ABIs.")
parser.add_argument("--ndk", type=Path, help="Verify all declared JNI symbols against the actual APK libraries.")
args = parser.parse_args()
if args.ndk and not args.require_rust_theme:
    parser.error("--ndk requires --require-rust-theme")
nm = None
expected_symbols = set()
if args.ndk:
    root = Path(__file__).resolve().parents[1]
    host = {"Linux": "linux-x86_64", "Darwin": "darwin-x86_64", "Windows": "windows-x86_64"}.get(platform.system())
    if not host:
        parser.error("Unsupported NDK host")
    nm_name = "llvm-nm.exe" if platform.system() == "Windows" else "llvm-nm"
    nm = args.ndk / "toolchains/llvm/prebuilt" / host / "bin" / nm_name
    if not nm.is_file():
        parser.error(f"Missing NDK llvm-nm: {nm}")
    registered = 0
    for bridge in ("RustAppCore", "RustThemeManifest"):
        java = root / "app/src/main/java/com/hqzl/car" / (bridge + ".java")
        methods = re.findall(r"\bstatic\s+native\s+[\w\[\]]+\s+(\w+)\s*\(", java.read_text(encoding="utf-8"))
        if not methods or len(set(methods)) != len(methods):
            parser.error(f"Missing native declarations or unsupported overloaded JNI methods in {bridge}")
        registered += len(methods)
    # All methods are registered by JNI_OnLoad via RegisterNatives; no Java_* wrapper may be exported.
    expected_symbols.add("JNI_OnLoad")
    forbidden_jni_prefix = "Java_com_hqzl_car_"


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
    if args.require_rust_theme:
        # ELF class and e_machine distinguish 32/64-bit ARM and x86.
        machines = {"arm64-v8a": (2, 183), "armeabi-v7a": (1, 40),
                    "x86": (1, 3), "x86_64": (2, 62)}
        for abi, (elf_class, machine) in machines.items():
            path = f"lib/{abi}/libhqlink_theme.so"
            if path not in names:
                raise SystemExit(f"Missing Rust library: {path}")
            with apk.open(path) as lib:
                header = lib.read(20)
            if (len(header) != 20 or header[:4] != b"\x7fELF"
                    or header[4:6] != bytes((elf_class, 1))
                    or int.from_bytes(header[16:18], "little") != 3
                    or int.from_bytes(header[18:20], "little") != machine):
                raise SystemExit(f"Unexpected ELF type/architecture: {path}")
            if nm:
                with tempfile.TemporaryDirectory() as folder:
                    lib_path = Path(folder) / "libhqlink_theme.so"
                    lib_path.write_bytes(apk.read(path))
                    exported = subprocess.check_output(
                        [str(nm), "-D", "--defined-only", str(lib_path)], text=True, timeout=20)
                names_exported = {line.split()[-1] for line in exported.splitlines() if line.split()}
                absent = expected_symbols - names_exported
                if absent:
                    raise SystemExit(f"Missing JNI exports in {path}: {sorted(absent)}")
                leaked = sorted(name for name in names_exported if name.startswith(forbidden_jni_prefix))
                if leaked:
                    raise SystemExit(f"Legacy JNI wrapper symbols still exported in {path}: {leaked[:6]}")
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
    rust_bridges = {b"Lcom/hqzl/car/RustThemeManifest;", b"Lcom/hqzl/car/RustAppCore;"}
    seen_bridges = set()
    for name in dex_names:
        data = apk.read(name)
        seen_bridges.update(bridge for bridge in rust_bridges if bridge + b"\0" in data)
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
if args.require_rust_theme:
    if seen_bridges != rust_bridges:
        raise SystemExit(f"Rust JNI bridge missing or renamed: {sorted(rust_bridges - seen_bridges)}")
    print(f"Rust theme JNI verified in APK (4 Android ABIs"
          + (f", RegisterNatives for {registered} methods, JNI_OnLoad only" if nm else "") + ")")
print(f"Native-only APK check passed ({len(dex_names)} DEX files, bundled default theme present)")
if allowed_debug_references:
    print(f"Debug-only AndroidX findAddress references (no WebView renderer): {allowed_debug_references}")
