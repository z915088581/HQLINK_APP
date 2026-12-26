package com.hqzl.car

/**
 * Android strings/rendering stay here. Major categories come from the manifest (`HqThemeStore.categories`):
 * index 0 is the synthetic 「全部」 bucket, `cat` is a 1-based index into that list.
 */
internal data class ThemeStoreProjection(
    val active: Int,
    val counts: IntArray,
    val themes: List<HqTheme>,
)

/** Second level: sub-categories of the currently opened major category, in catalog order. */
internal data class ThemeSubGroup(val label: String, val count: Int)

internal fun themeSubGroups(list: List<HqTheme>): List<ThemeSubGroup> {
    val order = LinkedHashMap<String, Int>()
    for (t in list) {
        val label = t.sub.trim()
        if (label.isNotEmpty()) order[label] = (order[label] ?: 0) + 1
    }
    return order.map { (label, count) -> ThemeSubGroup(label, count) }
}

/** 合并后的一级分类：把清单里的 7 个原始分类整理成 4 个大类，点击大类再展开。 */
internal data class ThemeMergedGroup(val key: String, val name: String, val themes: List<HqTheme>) {
    val subs: List<ThemeSubGroup> get() = themeSubGroups(themes)
}

private data class MergeSpec(val key: String, val name: String, val sourceKeys: List<String>)

private val MERGED_GROUPS = listOf(
    MergeSpec("sky", "天空", listOf("sky")),
    MergeSpec("dark", "暗色", listOf("obsidian", "neon", "hall")),
    MergeSpec("magazine", "杂志", listOf("magazine", "swiss")),
    MergeSpec("concept", "概念", listOf("concept")),
)

/**
 * 把原始分类按键合并到 4 个大类；清单新增的未知分类按原顺序单独成组，未匹配的主题归入「其他」。
 * 组内保留原始小区分（sub）顺序，供点击大类后再展开选择。
 */
internal fun mergedThemeGroups(list: List<HqTheme>, categories: List<HqCategory>): List<ThemeMergedGroup> {
    if (categories.isEmpty()) return emptyList()
    val keyByIndex = HashMap<Int, String>()
    categories.forEachIndexed { i, c -> keyByIndex[i + 1] = c.key }
    val sourceToGroup = HashMap<String, Int>()
    MERGED_GROUPS.forEachIndexed { gi, spec -> spec.sourceKeys.forEach { sourceToGroup[it] = gi } }
    val buckets = Array(MERGED_GROUPS.size) { ArrayList<HqTheme>() }
    val unknownOrder = ArrayList<Pair<String, String>>()
    val unknownBuckets = HashMap<String, ArrayList<HqTheme>>()
    val others = ArrayList<HqTheme>()
    categories.forEach { c ->
        if (c.key !in sourceToGroup && unknownBuckets[c.key] == null) {
            unknownOrder += c.key to c.name
            unknownBuckets[c.key] = ArrayList()
        }
    }
    for (t in list) {
        val sourceKey = keyByIndex[t.cat]
        val groupIndex = sourceKey?.let { sourceToGroup[it] }
        when {
            groupIndex != null -> buckets[groupIndex].add(t)
            sourceKey != null && unknownBuckets[sourceKey] != null -> unknownBuckets.getValue(sourceKey).add(t)
            else -> others.add(t)
        }
    }
    val out = ArrayList<ThemeMergedGroup>()
    MERGED_GROUPS.forEachIndexed { gi, spec ->
        if (buckets[gi].isNotEmpty()) out += ThemeMergedGroup(spec.key, spec.name, buckets[gi])
    }
    for ((key, name) in unknownOrder) {
        val bucket = unknownBuckets.getValue(key)
        if (bucket.isNotEmpty()) out += ThemeMergedGroup(key, name, bucket)
    }
    if (others.isNotEmpty()) out += ThemeMergedGroup("other", "其他", others)
    return out
}

/**
 * @param categoryCount number of major categories declared by the manifest; 0 infers it from `cat`.
 * The returned `counts` always has `categoryCount + 1` entries (index 0 = 全部).
 */
internal fun projectThemeStore(list: List<HqTheme>, requested: Int, categoryCount: Int = 0): ThemeStoreProjection {
    val count = categoryCount.takeIf { it > 0 } ?: list.maxOfOrNull { it.cat }?.coerceAtLeast(0) ?: 0
    val counts = IntArray(count + 1)
    counts[0] = list.size
    for (t in list) if (t.cat in 1..count) counts[t.cat]++
    // 请求的分类越界或已空（例如刷新后条目减少）时回落到「全部」。
    val active = if (requested in 1..count && counts[requested] > 0) requested else 0
    val shown = if (active == 0) list else list.filter { it.cat == active }
    return ThemeStoreProjection(active, counts, shown)
}