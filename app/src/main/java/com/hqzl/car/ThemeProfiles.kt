package com.hqzl.car

internal enum class ThemeDockKind { FAMILY, ROUND, TEXT }
internal data class ThemeProfile(val layoutKey: String, val label: String, val dock: ThemeDockKind)

/** Catalog `dock` strings and the bundled profile table share one decoder. */
internal fun dockKindOf(value: String?): ThemeDockKind? = when (value) {
    "family" -> ThemeDockKind.FAMILY
    "round" -> ThemeDockKind.ROUND
    "text" -> ThemeDockKind.TEXT
    else -> null
}

internal object ThemeProfiles {
    // Normal operation reads one row from Rust. Load the same bundled table only if JNI is unavailable.
    private val fallback by lazy(LazyThreadSafetyMode.PUBLICATION) {
        ThemeProfiles::class.java.getResourceAsStream("/hq-theme-profiles.tsv")
            ?.bufferedReader(Charsets.UTF_8)?.useLines { lines ->
                lines.mapNotNull { decode(it) }.associateBy(ThemeProfile::layoutKey)
            }.orEmpty()
    }

    fun resolve(id: String): ThemeProfile? {
        val row = try { RustAppCore.themeProfile(id) } catch (_: LinkageError) { null }
        if (row == "") return null // Rust verified no custom profile; keep the catalog family.
        return row?.let(::decode)?.takeIf { it.layoutKey == id } ?: fallback[id]
    }

    private fun decode(row: String): ThemeProfile? {
        val parts = row.split('\t', limit = 3)
        if (parts.size != 3 || parts[0].isEmpty() || parts[1].isEmpty()) return null
        val dock = dockKindOf(parts[2]) ?: return null
        return ThemeProfile(parts[0], parts[1], dock)
    }
}
