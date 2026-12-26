package com.hqzl.car

import android.content.Context

/**
 * Opaque native session capability. Gate decisions return a random handle from
 * Rust; gated native calls (theme palette, future sensitive APIs) require that
 * handle to still be alive, so patching a Kotlin boolean alone is not enough.
 */
internal object HqSecureSession {
    private var active: Long
        get() = HqSessionHandle.active
        set(value) { HqSessionHandle.active = value }

    fun open(context: Context): Boolean {
        val handle = try {
            RustAppCore.openSecureSession(context.applicationContext)
        } catch (_: Throwable) {
            0L
        }
        active = handle
        return handle != 0L
    }

    fun currentHandle(): Long {
        val handle = active
        if (handle == 0L) return 0L
        return try {
            if (RustAppCore.secureSessionValid(handle)) handle else 0L
        } catch (_: Throwable) {
            0L
        }
    }

    fun valid(): Boolean = currentHandle() != 0L

    fun close() {
        val handle = active
        active = 0L
        if (handle != 0L) {
            try {
                RustAppCore.closeSecureSession(handle)
            } catch (_: Throwable) {
            }
        }
    }
}