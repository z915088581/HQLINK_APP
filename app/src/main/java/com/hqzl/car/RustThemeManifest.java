package com.hqzl.car;

/** The sole JNI boundary for theme catalogs. Input/output are standard UTF-8. */
final class RustThemeManifest {
    static {
        System.loadLibrary("hqlink_theme");
    }

    private RustThemeManifest() {}

    /** Returns a normalized JSON array, or null if no valid cloud themes exist. */
    static native byte[] normalize(byte[] input);
}
