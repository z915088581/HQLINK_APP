package com.hqzl.car

internal enum class ThemeRestore { KEEP, BUILT_IN, SAVED, REPAIR }

internal object ThemeSelectionPolicy {
    private val legacyId = Regex("[A-Za-z0-9_-]{1,80}")

    fun restore(id: String): ThemeRestore =
        decode(id, try { RustAppCore.themeRestore(id) } catch (_: LinkageError) { -1 })

    // The fallback preserves existing settings on a missing/incompatible native library.
    internal fun decode(id: String, nativeCode: Int): ThemeRestore = when (nativeCode) {
        0 -> ThemeRestore.KEEP
        1 -> ThemeRestore.BUILT_IN
        2 -> ThemeRestore.SAVED
        3 -> ThemeRestore.REPAIR
        else -> when {
            id.isEmpty() -> ThemeRestore.KEEP
            id == "m2" -> ThemeRestore.BUILT_IN
            id.startsWith("v162", ignoreCase = true) || !legacyId.matches(id) -> ThemeRestore.REPAIR
            else -> ThemeRestore.SAVED
        }
    }

    fun accepts(id: String): Boolean = when (restore(id)) {
        ThemeRestore.BUILT_IN, ThemeRestore.SAVED -> true
        else -> false
    }
}
