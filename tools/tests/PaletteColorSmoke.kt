package com.hqzl.car

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.toArgb

/** Compare Compose's actual packed representation, including a wide-gamut accent. */
fun checkPaletteColors() {
    for (style in -1..6) for (dark in listOf(false, true)) {
        val p = PaletteColors(PaletteArgb.resolve(style, dark), Color(0x1285ADDD))
        val colors = listOf(p.bg0, p.bg1, p.card, p.cardLine, p.chip, p.track,
            p.pillOn, p.pillOnInk, p.ink, p.ink2, p.ink3, p.hair, p.wallpaperScrim, p.topScrim)
        val expected = legacyPalette(style, dark)
        colors.forEachIndexed { i, c ->
            check(c.value == Color(expected[i]).value)
            check(c.colorSpace == ColorSpaces.Srgb && c.toArgb() == expected[i])
        }
    }
    val accents = listOf(Color(0), Color(0x80123456), Color(0xFF85ADDD),
        Color(0.4f, 0.7f, 0.1f, 0.25f, ColorSpaces.DisplayP3))
    for (accent in accents) {
        val p = PaletteColors(PaletteArgb.resolve(0, false), accent)
        check(p.gold.value == accent.value)
        check(p.gold2.value == accent.copy(alpha = 0.72f).value)
        check(p.gold2.colorSpace == accent.colorSpace)
    }
    println("PASS Compose packed colors and alpha replacement, including Display P3")
}

// A distinct class entry point permits this file and PaletteSmoke.kt to share a test compilation.
object PaletteColorSmoke {
    @JvmStatic fun main(args: Array<String>) = checkPaletteColors()
}
