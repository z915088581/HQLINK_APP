package com.hqzl.car;

/** Java-side bridge for the native capability handle and unlock state (also callable from Api.java). */
final class HqGuard {
    private static volatile long session = 0L;

    private HqGuard() {}

    static void setSession(long handle) {
        session = handle;
    }

    static long session() {
        return session;
    }

    static boolean ready() {
        long handle = session;
        if (handle == 0L) return false;
        try {
            return RustAppCore.attestUnlocked() && RustAppCore.secureSessionValid(handle);
        } catch (Throwable ignored) {
            return false;
        }
    }
}