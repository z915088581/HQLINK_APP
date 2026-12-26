#!/usr/bin/env python3
"""Build the Rust theme library for all supported Android ABIs."""
import argparse
import os
from pathlib import Path
import platform
import shutil
import subprocess

PROJECT = Path(__file__).resolve().parents[1]
TARGETS = (
    ("arm64-v8a", "aarch64-linux-android", "aarch64-linux-android"),
    ("armeabi-v7a", "armv7-linux-androideabi", "armv7a-linux-androideabi"),
    ("x86", "i686-linux-android", "i686-linux-android"),
    ("x86_64", "x86_64-linux-android", "x86_64-linux-android"),
)
NDK_VERSION = "28.2.13676358"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ndk", type=Path, required=True)
    parser.add_argument("--api", type=int, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--target-dir", type=Path, required=True)
    arg = parser.parse_args()

    props = arg.ndk / "source.properties"
    if not props.is_file() or not any(
        line.partition("=")[2].strip() == NDK_VERSION
        for line in props.read_text(encoding="utf-8").splitlines()
        if line.split("=")[0].strip() == "Pkg.Revision"
    ):
        parser.error(f"install Android NDK {NDK_VERSION}; not found in {arg.ndk}")
    system = platform.system()
    host = {"Linux": "linux-x86_64", "Darwin": "darwin-x86_64",
            "Windows": "windows-x86_64"}.get(system)
    if host is None:
        parser.error(f"NDK host is not supported: {system}")
    clang = arg.ndk / "toolchains" / "llvm" / "prebuilt" / host / "bin" / (
        "clang.exe" if system == "Windows" else "clang")
    if not clang.is_file():
        parser.error(f"Android NDK compiler not found: {clang}")
    cargo = shutil.which("cargo")
    if not cargo:
        parser.error("cargo not found on PATH; install Rust with rustup and add Android targets")
    for abi, rust_target, clang_target in TARGETS:
        env = os.environ.copy()
        prefix = f"CARGO_TARGET_{rust_target.upper().replace('-', '_')}"
        env[f"{prefix}_LINKER"] = str(clang.resolve())
        env[f"{prefix}_RUSTFLAGS"] = (
            f"-C link-arg=--target={clang_target}{arg.api} "
            "-C codegen-units=1 -C strip=symbols"
        )
        subprocess.run([cargo, "build", "--locked", "--release", "--target", rust_target,
                        "--target-dir", str(arg.target_dir.resolve())],
                       cwd=PROJECT / "native" / "theme-core", env=env, check=True)
        library = arg.target_dir / rust_target / "release" / "libhqlink_theme.so"
        dest = arg.out / abi / library.name
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(library, dest)


if __name__ == "__main__":
    main()
