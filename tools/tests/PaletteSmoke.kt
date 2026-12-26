package com.hqzl.car

/** Independent color oracle for the v184 wallpaper scrims (50% light / 62% dark). */
internal fun legacyPalette(style: Int, dark: Boolean): IntArray = longArrayOf(
    if (dark) 0xFF0F1014 else 0xFFF2F4F8,
    if (dark) 0xFF17181E else 0xFFE8ECF2,
    if (dark) 0xD91D1F27 else 0xE6FFFFFF,
    if (dark) 0x33FFFFFF else 0x14000000,
    if (dark) 0xFF22242C else 0xFFF2F4F7,
    if (dark) 0xFF26282F else 0xFFDDE2EA,
    if (dark) 0xFFF2F3F5 else 0xFF17191C,
    if (dark) 0xFF17181E else 0xFFFFFFFF,
    if (dark) 0xFFF2F3F5 else 0xFF17191C,
    if (dark) 0xFF9BA0AB else 0xFF5E6572,
    if (dark) 0xFF5C6270 else 0xFF9AA1AD,
    if (dark) 0x14FFFFFF else 0x14000000,
    when (style) {
        2 -> if (dark) 0xA60C0C0E else 0x99F5F1E8
        3 -> 0xADFAFAF8
        4 -> 0x9905060A
        5 -> 0x99050506
        else -> if (dark) 0x9E000000 else 0x80FFFFFF
    },
    if (dark) 0x80000000 else 0x80FFFFFF,
).let { values -> IntArray(values.size) { values[it].toInt() } }

fun main(args: Array<String>) {
    val native = args.single() == "native"
    if (!native) {
        check(runCatching { RustAppCore.themePalette(0L, 0, false) }.exceptionOrNull() is LinkageError)
    }
    var checked = 0
    for (style in listOf(Int.MIN_VALUE, -1, 0, 1, 2, 3, 4, 5, 6, Int.MAX_VALUE)) {
        for (dark in listOf(false, true)) {
            val old = legacyPalette(style, dark)
            // With the native library loaded, a missing capability handle must yield the
            // zeroed palette (no silent fallback); host-only mode keeps the legacy oracle.
            val expected = if (native) IntArray(old.size) else old
            if (native) check(RustAppCore.themePalette(0L, style, dark).contentEquals(expected))
            check(PaletteArgb.resolve(style, dark).contentEquals(expected))
            checked += old.size
        }
    }
    println("PASS $checked ARGB values (${if (native) "JNI capability gate" else "fallback"})")
}
