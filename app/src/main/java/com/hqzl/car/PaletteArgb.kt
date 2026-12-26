package com.hqzl.car

/** Fixed sRGB tokens only. Theme accent and gradient rendering remain in Compose. */
internal object PaletteArgb {
    private const val SIZE = 14

    fun resolve(style: Int, dark: Boolean): IntArray {
        val session = HqSessionHandle.active
        val colors = try {
            RustAppCore.themePalette(session, style, dark)
        } catch (_: LinkageError) {
            null
        }
        // A missing native library may use the old palette; an invalid capability handle
        // returns a zeroed palette instead of falling back, so a patched session gate
        // cannot silently render the normal UI.
        if (colors != null && colors.size == SIZE) return colors
        return if (session != 0L || colors != null) IntArray(SIZE) else fallback(style, dark)
    }

    // Entire previous palette, used only when the original library cannot provide a complete palette.
    private fun fallback(style: Int, dark: Boolean): IntArray {
        val base = if (dark) {
            longArrayOf(0xFF0F1014, 0xFF17181E, 0xD91D1F27, 0x33FFFFFF, 0xFF22242C, 0xFF26282F,
                0xFFF2F3F5, 0xFF17181E, 0xFFF2F3F5, 0xFF9BA0AB, 0xFF5C6270, 0x14FFFFFF,
                0x9E000000, 0x80000000)
        } else {
            longArrayOf(0xFFF2F4F8, 0xFFE8ECF2, 0xE6FFFFFF, 0x14000000, 0xFFF2F4F7, 0xFFDDE2EA,
                0xFF17191C, 0xFFFFFFFF, 0xFF17191C, 0xFF5E6572, 0xFF9AA1AD, 0x14000000,
                0x80FFFFFF, 0x80FFFFFF)
        }
        base[12] = when (style) {
            2 -> if (dark) 0xA60C0C0E else 0x99F5F1E8
            3 -> 0xADFAFAF8
            4 -> 0x9905060A
            5 -> 0x99050506
            else -> base[12]
        }
        return IntArray(SIZE) { base[it].toInt() }
    }
}
