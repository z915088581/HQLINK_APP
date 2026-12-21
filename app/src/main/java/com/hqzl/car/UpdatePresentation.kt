package com.hqzl.car

internal fun updateVersionTag(raw: String?): String {
    val label = raw.orEmpty()
    val native = try { RustAppCore.updateVersionTag(label) } catch (_: LinkageError) { null }
    return native ?: label.trim().let {
        when {
            it.isEmpty() -> "—"
            it.length > 1 && (it[0] == 'v' || it[0] == 'V') && it[1] in '0'..'9' -> it
            else -> "v$it"
        }
    }
}

/** Render metadata only. Never used to decide when a file is usable or installable. */
internal data class UpdateTransfer(
    val bytes: Long = 0,
    val knownTotal: Long = 0,
    val percent: Int? = null,
    val fraction: Float = 0f,
) {
    fun displayed(got: Long, latestTotal: Long): UpdateTransfer {
        val wire = try {
            RustAppCore.updateProgress(got, latestTotal, knownTotal)
        } catch (_: LinkageError) {
            null
        }
        return if (wire?.size == 4) UpdateTransfer(
            wire[0], wire[1], if (wire[2] < 0) null else wire[2].toInt(), wire[3] / 1000f,
        ) else UpdateTransfer(bytes = got.coerceAtLeast(0))
    }
}
