package com.hqzl.car

/** Independent pre-refactor color oracle. Test once with JNI and once without it. */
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
        2 -> if (dark) 0xE00C0C0E else 0xE6F5F1E8
        3 -> 0xF2FAFAF8
        4 -> 0xCC05060A
        5 -> 0xE6050506
        else -> if (dark) 0x99000000 else 0x4DFFFFFF
    },
    if (dark) 0xB3000000 else 0xA6FFFFFF,
).let { values -> IntArray(values.size) { values[it].toInt() } }

fun main(args: Array<String>) {
    val native = args.single() == "native"
    if (!native) {
        check(runCatching { RustAppCore.themePalette(0, false) }.exceptionOrNull() is LinkageError)
    }
    var checked = 0
    for (style in listOf(Int.MIN_VALUE, -1, 0, 1, 2, 3, 4, 5, 6, Int.MAX_VALUE)) {
        for (dark in listOf(false, true)) {
            val old = legacyPalette(style, dark)
            if (native) check(RustAppCore.themePalette(style, dark).contentEquals(old))
            check(PaletteArgb.resolve(style, dark).contentEquals(old))
            checked += old.size
        }
    }
    println("PASS $checked ARGB values vs old palette (${if (native) "JNI" else "fallback"})")
}
