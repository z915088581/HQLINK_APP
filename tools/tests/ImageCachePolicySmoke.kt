package com.hqzl.car

import java.io.File
import java.nio.file.Files

/** Host fixture for the Kotlin file adapter and real Rust JNI planner. */
fun main() {
    val dir = Files.createTempDirectory("hqlink-cache-policy").toFile()
    try {
        fun file(name: String, time: Long) = File(dir, name).apply {
            writeText(name)
            check(setLastModified(time))
        }
        val validOld = file("thumb_a@old.jpg", 1000)
        val current = file("thumb_a@new.jpg", 5000)
        val legacy = file("thumb_a.jpg", 2000)
        val bg = file("bg_a@old.jpg", 7000)
        val unrelated = file("thumb_ab@old.jpg", 9000)
        val badName = file("thumb_a@.jpg", 10000)
        val folder = File(dir, "thumb_a@folder.jpg").apply { mkdir() }
        val plan = checkNotNull(planThemeImage("thumb", "a", "new"))
        check(plan.filename == current.name && plan.revision == "thumb/a/new")
        check(themeCacheCandidates(dir, plan, false) == listOf(current, legacy, validOld))
        val cleanup = themeCacheCandidates(dir, plan, true)
        check(cleanup.toSet() == setOf(legacy, validOld))
        check(cleanup.all { it.exists() }) // planning never deletes
        cleanup.forEach { check(it.delete()) }
        check(listOf(current, bg, unrelated, badName, folder).all { it.exists() })
        check(planThemeImage("thumb", "../bad", null) == null)
        check(themeCacheCandidates(dir, checkNotNull(planThemeImage("thumb", "m2", null)), true).isEmpty())
        println("Rust cache plans preserve old paths, fallback order and unrelated files.")
    } finally {
        dir.deleteRecursively()
    }
}
