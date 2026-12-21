package com.hqzl.car

/** Run on a host JVM with the real JNI library, then again with an empty library path. */
fun main(args: Array<String>) {
    val native = args.single() == "native"
    val cases = listOf(
        Triple("", 0, ThemeRestore.KEEP),
        Triple("m2", 1, ThemeRestore.BUILT_IN),
        Triple("M2", 2, ThemeRestore.SAVED),
        Triple("mag_offline-1", 2, ThemeRestore.SAVED),
        Triple("V162-legacy", 3, ThemeRestore.REPAIR),
        Triple("v162", 3, ThemeRestore.REPAIR),
        Triple("../m2", 3, ThemeRestore.REPAIR),
        Triple("m2\n", 3, ThemeRestore.REPAIR),
        Triple("离线🚘", 3, ThemeRestore.REPAIR),
        Triple("x".repeat(80), 2, ThemeRestore.SAVED),
        Triple("x".repeat(81), 3, ThemeRestore.REPAIR),
    )
    if (!native) {
        // Assert that this independent run really has no loaded library.
        check(runCatching { RustAppCore.themeRestore("m2") }.exceptionOrNull() is LinkageError)
    }
    for ((id, code, expected) in cases) {
        if (native) check(RustAppCore.themeRestore(id) == code)
        check(ThemeSelectionPolicy.restore(id) == expected)
        check(ThemeSelectionPolicy.accepts(id) == (code == 1 || code == 2))
        check(ThemeSelectionPolicy.decode(id, 99) == expected)
    }
    println("PASS ${cases.size} theme selection cases (${if (native) "JNI" else "fallback"})")
}
