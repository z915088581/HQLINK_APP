package com.hqzl.car

import androidx.compose.ui.graphics.Color

/** Immutable platform colors decoded once for a theme snapshot, not once per composable. */
internal class PaletteColors(argb: IntArray, val gold: Color) {
    val bg0 = Color(argb[0])
    val bg1 = Color(argb[1])
    val card = Color(argb[2])
    val cardLine = Color(argb[3])
    val chip = Color(argb[4])
    val track = Color(argb[5])
    val pillOn = Color(argb[6])
    val pillOnInk = Color(argb[7])
    val ink = Color(argb[8])
    val ink2 = Color(argb[9])
    val ink3 = Color(argb[10])
    val hair = Color(argb[11])
    val wallpaperScrim = Color(argb[12])
    val topScrim = Color(argb[13])
    // Preserve the original color space and replace (not multiply) the alpha.
    val gold2 = gold.copy(alpha = 0.72f)
}
