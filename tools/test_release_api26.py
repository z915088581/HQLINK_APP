#!/usr/bin/env python3
"""Install an isolated, test-signed Release copy and verify production JNI on an offline API 26 AVD."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "tools/tests/android"
TARGET = "com.YUMI.hqlink"
TEST = "com.hqzl.rustsmoke"


def call(command, timeout=60, check=True):
    proc = subprocess.run([str(x) for x in command], timeout=timeout,
                          stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                          encoding="utf-8", errors="replace")
    if check and proc.returncode:
        raise RuntimeError(f"{Path(command[0]).name} failed ({proc.returncode}): {proc.stdout}")
    return proc.stdout


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("apk", type=Path, help="exact R8-minified assembleRelease output")
    p.add_argument("--sdk", type=Path, required=True)
    p.add_argument("--jdk", type=Path, required=True)
    p.add_argument("--serial", required=True)
    p.add_argument("--confirm-disposable-avd", action="store_true", required=True)
    p.add_argument("--keep-test-app", action="store_true", help="leave test-signed app in the disposable AVD for UI smoke")
    args = p.parse_args()
    if not re.fullmatch(r"emulator-[0-9]+", args.serial):
        p.error("Refusing a non-emulator target")
    if not args.apk.is_file():
        p.error("Release APK not found")

    os.environ["JAVA_HOME"] = str(args.jdk.resolve())
    suffix = ".exe" if os.name == "nt" else ""
    build_tools = args.sdk / "build-tools/35.0.0"

    def sdk_tool(name):
        return build_tools / (name + (".bat" if os.name == "nt" and name in {"apksigner", "d8"} else suffix))

    def jdk_tool(name):
        return args.jdk / "bin" / (name + suffix)

    adb = [args.sdk / "platform-tools" / ("adb" + suffix), "-s", args.serial]

    def shell(*cmd):
        return call([*adb, "shell", *cmd]).strip()

    if shell("getprop", "ro.build.version.sdk") != "26":
        p.error("AVD must run Android 8.0 / API 26")
    if shell("getprop", "ro.kernel.qemu") != "1" and shell("getprop", "ro.boot.qemu") != "1":
        p.error("Target does not identify as an emulator")
    if shell("settings", "get", "global", "airplane_mode_on") != "1" or shell("settings", "get", "global", "wifi_on") != "0":
        p.error("Put the disposable emulator offline before running this check")
    for package in (TARGET, TEST):
        if "package:" in call([*adb, "shell", "pm", "path", package], check=False):
            p.error(f"{package} is already installed; use a clean, disposable AVD instead")

    manifest = call([sdk_tool("aapt2"), "dump", "xmltree", "--file", "AndroidManifest.xml", args.apk])
    if TARGET not in manifest or not re.search(r":minSdkVersion[^\n]*=26\b", manifest):
        p.error("APK does not match the target app / minimum SDK")
    print("APK_SHA256=" + hashlib.sha256(args.apk.read_bytes()).hexdigest(), flush=True)
    print("AVD_API=26 ABI=" + shell("getprop", "ro.product.cpu.abi"), flush=True)
    with TemporaryDirectory(prefix="hqlink-release-smoke-") as directory:
        work = Path(directory)
        key = work / "ephemeral.p12"
        pw = "temporary-test-key"
        call([jdk_tool("keytool"), "-genkeypair", "-alias", "hqlink-local", "-keyalg", "RSA",
              "-keysize", "2048", "-validity", "2", "-dname", "CN=HQLINK disposable AVD",
              "-keystore", key, "-storetype", "PKCS12", "-storepass", pw, "-keypass", pw, "-noprompt"])

        def prepare(source, name):
            aligned, signed = work / (name + "-aligned.apk"), work / (name + "-signed.apk")
            call([sdk_tool("zipalign"), "-f", "4", source, aligned])
            call([sdk_tool("apksigner"), "sign", "--ks", key, "--ks-pass", "pass:" + pw,
                  "--key-pass", "pass:" + pw, "--out", signed, aligned])
            call([sdk_tool("apksigner"), "verify", "--min-sdk-version", "26", signed])
            return signed

        app = prepare(args.apk, "app")
        with ZipFile(args.apk) as original, ZipFile(app) as signed:
            for name in original.namelist():
                if re.fullmatch(r"classes[0-9]*\.dex", name) or name.startswith("lib/"):
                    if original.read(name) != signed.read(name):
                        raise RuntimeError("Signing changed executable contents: " + name)

        android_jar = args.sdk / "platforms/android-35/android.jar"
        classes, dex = work / "classes", work / "dex"
        classes.mkdir()
        dex.mkdir()
        call([jdk_tool("javac"), "--release", "8", "-encoding", "UTF-8", "-cp", android_jar,
              "-d", classes, SRC / "ReleaseRustSmoke.java"])
        call([sdk_tool("d8"), "--lib", android_jar, "--min-api", "26", "--output", dex,
              *classes.rglob("*.class")])
        raw_test = work / "test.apk"
        call([sdk_tool("aapt2"), "link", "-o", raw_test, "-I", android_jar,
              "--manifest", SRC / "AndroidManifest.xml", "--min-sdk-version", "26",
              "--target-sdk-version", "34"])
        with ZipFile(raw_test, "a") as archive:
            archive.write(dex / "classes.dex", "classes.dex")
        test = prepare(raw_test, "test")
        passed = False
        installed = []
        try:
            for package, apk in ((TARGET, app), (TEST, test)):
                print(call([*adb, "install", "--no-streaming", apk], timeout=160), flush=True)
                installed.append(package)
            report = call([*adb, "shell", "am", "instrument", "-w", "-r",
                           TEST + "/.ReleaseRustSmoke"], timeout=150)
            print(report, flush=True)
            passed = ("hq_rust_result=PASS_API26_RELEASE_DIRECT_JNI" in report
                      and "INSTRUMENTATION_CODE: -1" in report
                      and "INSTRUMENTATION_FAILED" not in report)
            if not passed:
                raise SystemExit("The installed Release did not prove direct production JNI")
        finally:
            for package in reversed(installed):
                if passed and args.keep_test_app and package == TARGET:
                    continue
                call([*adb, "uninstall", package], check=False)


if __name__ == "__main__":
    main()
