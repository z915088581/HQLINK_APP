package com.hqzl.car;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Host smoke test for the production Java-to-Rust JNI entry point. */
public final class ThemeManifestJniSmoke {
    public static void main(String[] args) throws Exception {
        byte[] source = Files.readAllBytes(Path.of(args[0]));
        byte[] result = RustThemeManifest.normalize(source);
        if (result == null) throw new AssertionError("Bundled catalog was rejected");
        if (RustAppCore.style("swiss", false) != 3 || RustAppCore.style("新", true) != 1
                || RustAppCore.imageSample(2160, 3840, 1280) != 4
                || RustAppCore.backTarget(true, true) != 1 || RustAppCore.sizeUnit(1048576) != 3
                || RustAppCore.updateNext(5, 15) != 12 || RustAppCore.updateNext(12, 13) != -1) {
            throw new AssertionError("Rust app policy JNI contract mismatch");
        }
        int tab = RustAppCore.navigationNext(0, 0, 2);
        int sheet = RustAppCore.navigationNext(tab, 1, 0);
        int both = RustAppCore.navigationNext(sheet, 3, 0);
        int onlyRadial = RustAppCore.navigationNext(both, 5, 0);
        if (tab != 2 || sheet != 6 || both != 14 || onlyRadial != 10
                || RustAppCore.navigationNext(onlyRadial, 5, 0) != tab
                || RustAppCore.navigationNext(sheet, 0, 1) != -1) {
            throw new AssertionError("Rust navigation reducer contract mismatch");
        }
        if (!Arrays.equals(RustAppCore.themeProjection(new int[]{0, 2, 0, 5, 2}, 3),
                           new int[]{3, 5, 2, 0, 2, 0, 0, 1, 1, 4})
                || !Arrays.equals(RustAppCore.themeProjection(new int[]{0, 2}, 6),
                                  new int[]{0, 2, 1, 0, 1, 0, 0, 0, 0, 1})) {
            throw new AssertionError("Rust theme filter and fallback contract mismatch");
        }
        long[] empty = {0, 0, -1, 0, 0, 0};
        long[] cold = RustAppCore.catalogLoadNext(empty, 0, 100, 0);
        long[] disk = RustAppCore.catalogLoadNext(cold, 2, 101, 1);
        long[] busyForced = RustAppCore.catalogLoadNext(disk, 1, 102, 0);
        long[] stale = RustAppCore.catalogLoadNext(busyForced, 4, 103, 1);
        if (!Arrays.equals(cold, new long[]{2, 0, -1, 1, 0, 1})
                || !Arrays.equals(disk, new long[]{3, 0, -1, 1, 0, 3})
                || !Arrays.equals(busyForced, new long[]{3, 1, -1, 1, 0, 0})
                || !Arrays.equals(stale, new long[]{1, 1, -1, 1, 1, 0})) {
            throw new AssertionError("Rust catalog cold disk navigation or forced refresh mismatch");
        }
        long[] warm = RustAppCore.catalogLoadNext(stale, 0, 104, 0);
        long[] wrongToken = RustAppCore.catalogLoadNext(warm, 3, 105, 1);
        long[] fresh = RustAppCore.catalogLoadNext(warm, 3, 105, 2);
        if (warm[5] != 2 || wrongToken[0] != 3 || wrongToken[5] != 0
                || !Arrays.equals(fresh, new long[]{1, 1, 105, 2, 0, 4})
                || RustAppCore.catalogLoadNext(fresh, 0, 900104, 0)[5] != 0
                || RustAppCore.catalogLoadNext(fresh, 0, 900105, 0)[5] != 2
                || RustAppCore.catalogLoadNext(new long[]{1, 2}, 0, 105, 0) != null) {
            throw new AssertionError("Rust catalog stale callback or success TTL mismatch");
        }
        System.out.println(new String(result, StandardCharsets.UTF_8));
        byte[] malformed = "{\"themes\":[".getBytes(StandardCharsets.UTF_8);
        if (RustThemeManifest.normalize(malformed) != null) {
            throw new AssertionError("Malformed catalog unexpectedly passed");
        }
        if (RustThemeManifest.normalize(new byte[1024 * 1024 + 1]) != null) {
            throw new AssertionError("Oversized catalog unexpectedly passed");
        }
    }
}
