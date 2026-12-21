package com.hqzl.car

/** Fixed sRGB tokens only. Theme accent and gradient rendering remain in Compose. */
internal object PaletteArgb {
    private const val SIZE = 14

    fun resolve(style: Int, dark: Boolean): IntArray {
        val colors = try { RustAppCore.themePalette(style, dark) } catch (_: LinkageError) { null }
        return colors?.takeIf { it.size == SIZE } ?: fallback(style, dark)
    }

    // Entire previous palette, used only when the original library cannot provide a complete palette.
    private fun fallback(style: Int, dark: Boolean): IntArray {
        val base = if (dark) {
            longArrayOf(0xFF0F1014, 0xFF17181E, 0xD91D1F27, 0x33FFFFFF, 0xFF22242C, 0xFF26282F,
                0xFFF2F3F5, 0xFF17181E, 0xFFF2F3F5, 0xFF9BA0AB, 0xFF5C6270, 0x14FFFFFF,
                0x99000000, 0xB3000000)
        } else {
            longArrayOf(0xFFF2F4F8, 0xFFE8ECF2, 0xE6FFFFFF, 0x14000000, 0xFFF2F4F7, 0xFFDDE2EA,
                0xFF17191C, 0xFFFFFFFF, 0xFF17191C, 0xFF5E6572, 0xFF9AA1AD, 0x14000000,
                0x4DFFFFFF, 0xA6FFFFFF)
        }
        base[12] = when (style) {
            2 -> if (dark) 0xE00C0C0E else 0xE6F5F1E8
            3 -> 0xF2FAFAF8
            4 -> 0xCC05060A
            5 -> 0xE6050506
            else -> base[12]
        }
        return IntArray(SIZE) { base[it].toInt() }
    }
}
