package com.hqzl.car

import java.io.File

internal data class ThemeImagePlan(
    val source: String,
    val revision: String,
    val stem: String,
    val filename: String,
    val remote: String,
    val bundled: Boolean,
)

internal fun planThemeImage(kind: String, id: String, version: String?): ThemeImagePlan? {
    val plan = try { RustAppCore.imagePlan(kind, id, version) } catch (_: LinkageError) { null }
    if (plan?.size != 6) return null
    return ThemeImagePlan(plan[0], plan[1], plan[2], plan[3], plan[4], plan[5] == "1")
}

internal fun themeCacheCandidates(dir: File, plan: ThemeImagePlan, cleanup: Boolean): List<File> {
    if (plan.bundled) return emptyList()
    // Rust receives basenames and timestamps only. It can select only entries in
    // this snapshot, never manufacture a path for the platform to read/delete.
    // Cheap prefilter avoids querying timestamps for unrelated themes. Rust
    // still applies the exact basename and version rules.
    val files = dir.listFiles()?.filter { it.name.startsWith(plan.stem) && it.isFile } ?: return emptyList()
    if (files.isEmpty()) return emptyList()
    val order = try {
        RustAppCore.imageCandidates(
            plan.stem, plan.filename,
            Array(files.size) { files[it].name },
            if (cleanup) LongArray(files.size) else LongArray(files.size) { files[it].lastModified() },
            cleanup,
        )
    } catch (_: LinkageError) {
        null
    } ?: return emptyList()
    return buildList(order.size) {
        for (i in order) {
            val file = files.getOrNull(i) ?: continue
            if (file.parentFile == dir && (!cleanup || file.name != plan.filename)) add(file)
        }
    }
}
