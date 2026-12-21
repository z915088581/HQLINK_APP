package com.hqzl.car

import java.io.File

/** Test the production profile resolver with real JNI, then with neither JNI nor a .so on the path. */
fun main(args: Array<String>) {
    val native = args[0] == "native"
    val rows = File(args[1]).readLines(Charsets.UTF_8)
    val renders = Regex("""(?m)^        "([^"]+)" -> TH\w+\(onOpen\)$""")
        .findAll(File(args[2]).readText()).map { it.groupValues[1] }.toList()
    if (!native) {
        check(runCatching { RustAppCore.themeProfile("sky2") }.exceptionOrNull() is LinkageError)
    }
    val expected = rows.map { row ->
        val (key, label, dock) = row.split('\t')
        check(ThemeProfiles.resolve(key) == ThemeProfile(key, label, ThemeDockKind.valueOf(dock.uppercase())))
        if (native) check(RustAppCore.themeProfile(key) == row)
        key
    }
    check(expected.size == 40 && expected.toSet().size == 40)
    check(renders.sorted() == expected.sorted()) { "Each ID must have exactly one Android renderer" }
    for (key in listOf("Sky2", "m2", "m1", "unknown_dark", " sky2", "v162_sky2", "sky2🚗", "", "a".repeat(81))) {
        check(ThemeProfiles.resolve(key) == null)
        if (native) check(RustAppCore.themeProfile(key) == "")
    }
    check(ThemeProfiles.resolve("sky2") == ThemeProfile("sky2", "海岸时钟", ThemeDockKind.ROUND))
    check(ThemeProfiles.resolve("sky3") == ThemeProfile("sky3", "晴空测距", ThemeDockKind.TEXT))
    check(ThemeProfiles.resolve("dawn_r")?.label == "晨曦·车先")
    println("PASS 40 custom profiles, renderer coverage, 9 defaults (${if (native) "JNI" else "fallback"})")
}
