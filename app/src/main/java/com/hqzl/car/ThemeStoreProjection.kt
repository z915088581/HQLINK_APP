package com.hqzl.car

/** Android strings/rendering stay here; Rust selects the rows and category counts. */
internal val themeCategoryLabels = listOf("全部", "天空", "曜石", "杂志", "瑞士", "霓虹", "展厅")

internal data class ThemeStoreProjection(
    val active: Int,
    val counts: IntArray,
    val themes: List<HqTheme>,
)

internal fun projectThemeStore(list: List<HqTheme>, requested: Int): ThemeStoreProjection {
    val count = themeCategoryLabels.size
    val result = try {
        RustAppCore.themeProjection(
            IntArray(list.size) { i -> list[i].let { t -> t.styleCode.takeIf { it in 0..5 } ?: if (t.dark) 1 else 0 } },
            requested,
        )
    } catch (_: LinkageError) {
        null
    }
    // Preserve an unfiltered catalog when an incomplete install cannot load JNI.
    val header = 1 + count
    if (result == null || result.size < header) {
        return ThemeStoreProjection(0, IntArray(count).also { it[0] = list.size }, list)
    }
    return ThemeStoreProjection(
        result[0],
        result.copyOfRange(1, header),
        List(result.size - header) { i -> list[result[header + i]] },
    )
}
