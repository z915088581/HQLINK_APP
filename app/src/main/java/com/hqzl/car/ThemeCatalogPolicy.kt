package com.hqzl.car

// Stable JNI event and effect ids defined by native/theme-core/src/catalog_load.rs.
internal enum class CatalogEvent(val code: Int) {
    Load(0), ForceRefresh(1), DiskValid(2), NetworkValid(3), NetworkUnavailable(4), IoFailure(5), ParserUnavailable(6),
}

internal object CatalogEffect {
    const val NONE = 0
    const val START_COLD = 1
    const val START_WARM = 2
    const val RENDER_DISK = 3
    const val RENDER_FRESH = 4
}

internal data class CatalogState(
    val flags: Int = 0,
    val generation: Int = 0,
    val lastFreshAt: Long = -1,
    val request: Long = 0,
    val status: Int = 0,
) {
    val loaded get() = flags and 1 != 0
    val loading get() = flags and 2 != 0
    val error get() = when (status) {
        1 -> "正在使用上次的主题列表"
        2 -> "无法加载主题清单，请检查网络后重试"
        3 -> "读取主题清单失败，请重试"
        4 -> "原生主题模块无法加载"
        else -> null
    }

    fun change(event: CatalogEvent, now: Long, token: Long = 0L): CatalogDecision {
        val wire = longArrayOf(flags.toLong(), generation.toLong(), lastFreshAt, request, status.toLong(), 0L)
        val next = try {
            RustAppCore.catalogLoadNext(wire, event.code, now, token)
        } catch (_: LinkageError) {
            null
        }
        // Keep the displayed list usable if a damaged installation lacks native code.
        if (next?.size != 6) return CatalogDecision(copy(flags = flags and 1, status = 4), CatalogEffect.NONE)
        return CatalogDecision(
            CatalogState(next[0].toInt(), next[1].toInt(), next[2], next[3], next[4].toInt()),
            next[5].toInt(),
        )
    }
}

internal data class CatalogDecision(val state: CatalogState, val effect: Int)
