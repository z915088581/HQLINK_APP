#!/usr/bin/env python3
"""Run native unit tests and production JNI adapters on the host."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SOURCES = ROOT / "app/src/main/java/com/hqzl/car"
TESTS = ROOT / "tools/tests"
RUST = ROOT / "native/theme-core"
REGISTRY = RUST / "registry"
ANDROID_STUBS = TESTS / "android_stubs"

# Group sources explicitly; do not compile Android code (the UI smoke suite owns that).
SOURCES_KOTLIN = (
    "NavigationAction", "ThemeStoreProjection", "ThemeCatalogPolicy", "ThemeImageCachePolicy",
    "ClockPresentation", "UpdatePresentation", "CarouselPolicy", "DrivingOverview", "DrivingSummary",
    "HqTrip", "VehicleResponseParser", "VehicleRepository", "VehicleReadTransport", "VehicleReadHttp", "VehicleVinLookup",
    "PaletteArgb", "HqSessionHandle", "ServiceDisplay", "TelemetryTimePolicy", "ThemeProfiles", "ThemeSelectionPolicy", "VehicleDisplay", "VehicleRefresh",
)
NATIVE_ONLY = ("CatalogPolicySmoke", "ImageCachePolicySmoke", "DisplayProjectionSmoke")
HOST_ONLY = ("VehicleRefreshSmoke", "VehicleReadTransportSmoke", "VehicleReadHttpSmoke", "VehicleVinAuthoritySmoke")
DUAL = (
    "CarouselPolicySmoke", "DrivingOverviewSmoke", "DrivingSummarySmoke", "PaletteSmoke",
    "ServiceDisplaySmoke", "TelemetryTimeSmoke", "ThemeProfilesSmoke", "ThemeSelectionSmoke", "VehicleDisplaySmoke", "UiPolicyAdapterSmoke",
)


def run(command, *, cwd=ROOT):
    subprocess.run([str(x) for x in command], cwd=cwd, check=True, timeout=600)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--compiler-classpath", required=True)
    p.add_argument("--jdk", type=Path, required=True)
    p.add_argument("--cargo-target", type=Path, required=True)
    args = p.parse_args()
    cargo_target = args.cargo_target.resolve()
    suffix = ".exe" if os.name == "nt" else ""
    java, javac = (args.jdk / "bin" / (x + suffix) for x in ("java", "javac"))
    stdlibs = [x for x in args.compiler_classpath.split(os.pathsep)
               if re.fullmatch(r"kotlin-stdlib-[0-9]+\.[0-9]+\.[0-9]+\.jar", Path(x).name)]
    json_jars = [x for x in args.compiler_classpath.split(os.pathsep)
                 if Path(x).name == "json-20240303.jar"]
    if len(json_jars) != 1:
        p.error("Expected the pinned host-only org.json JAR")
    if len(stdlibs) != 1:
        p.error("Expected exactly one resolved kotlin-stdlib JAR")
    cargo = ["cargo", "test", "--locked", "--manifest-path", RUST / "Cargo.toml",
             "--target-dir", cargo_target]
    # The manifest path does not affect rustup selection; its CWD does.
    run(cargo, cwd=RUST)
    cargo[1] = "build"
    run(cargo, cwd=RUST)
    native = cargo_target / "debug"
    with tempfile.TemporaryDirectory(prefix="hq-rust-host-") as temp:
        out, empty = Path(temp) / "classes", Path(temp) / "empty"
        out.mkdir()
        empty.mkdir()
        run([javac, "-encoding", "UTF-8", "-d", out, ANDROID_STUBS / "android/content/Context.java",
             SOURCES / "RustAppCore.java", SOURCES / "HqGuard.java", SOURCES / "RustThemeManifest.java",
             TESTS / "ThemeManifestJniSmoke.java"])
        kotlin = [SOURCES / (name + ".kt") for name in SOURCES_KOTLIN]
        fixtures = [TESTS / (name + ".kt") for name in (*NATIVE_ONLY, *HOST_ONLY, *DUAL)]
        classpath = os.pathsep.join((stdlibs[0], json_jars[0], str(out), str(REGISTRY)))
        run([java, "-cp", args.compiler_classpath, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
             "-no-stdlib", "-no-reflect", "-classpath", classpath, "-d", out, *kotlin, *fixtures])

        def check(mode, test, *values):
            print(f"[{mode}] {test}", flush=True)
            lib = native if mode == "native" else empty
            run([java, "-Xcheck:jni", f"-Djava.library.path={lib}", "-cp", classpath, f"com.hqzl.car.{test}", *values])

        check("native", "ThemeManifestJniSmoke", ROOT / "cloud/themes/themes.json")
        for name in NATIVE_ONLY:
            check("native", name + "Kt")
        for name in HOST_ONLY:
            check("host-only", name + "Kt")
        for name in DUAL:
            extra = (REGISTRY / "hq-theme-profiles.tsv", SOURCES / "ThemeHomes.kt") if name == "ThemeProfilesSmoke" else ()
            for mode in ("native", "fallback"):
                check(mode, name + "Kt", mode, *extra)
    print(f"PASS {1 + len(NATIVE_ONLY) + len(HOST_ONLY) + len(DUAL)} host suites, including {len(DUAL)} independent fallback runs")


if __name__ == "__main__":
    main()
