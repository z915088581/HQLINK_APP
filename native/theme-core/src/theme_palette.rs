//! Semantic theme colors, expressed as invariant sRGB ARGB bit patterns.
pub(crate) const SIZE: usize = 14;

// Ordered as in PaletteColors.kt:
// background 0/1, card, card outline, chip, track, selected pill,
// pill text, primary/muted/secondary ink, divider, wallpaper scrim, top scrim.
const LIGHT: [u32; SIZE] = [
    0xFFF2_F4F8, 0xFFE8_ECF2, 0xE6FF_FFFF, 0x1400_0000, 0xFFF2_F4F7, 0xFFDD_E2EA,
    0xFF17_191C, 0xFFFF_FFFF, 0xFF17_191C, 0xFF5E_6572, 0xFF9A_A1AD, 0x1400_0000,
    0x4DFF_FFFF, 0xA6FF_FFFF,
];
const DARK: [u32; SIZE] = [
    0xFF0F_1014, 0xFF17_181E, 0xD91D_1F27, 0x33FF_FFFF, 0xFF22_242C, 0xFF26_282F,
    0xFFF2_F3F5, 0xFF17_181E, 0xFFF2_F3F5, 0xFF9B_A0AB, 0xFF5C_6270, 0x14FF_FFFF,
    0x9900_0000, 0xB300_0000,
];

pub(crate) fn argb(style: i32, dark: bool) -> [i32; SIZE] {
    let mut colors = if dark { DARK } else { LIGHT };
    colors[12] = match style {
        2 if dark => 0xE00C_0C0E,
        2 => 0xE6F5_F1E8,
        3 => 0xF2FA_FAF8,
        4 => 0xCC05_060A,
        5 => 0xE605_0506,
        _ => colors[12],
    };
    colors.map(|argb| argb as i32)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn base_colors_keep_full_alpha_and_signed_bit_patterns() {
        assert_eq!(argb(0, false), LIGHT.map(|c| c as i32));
        assert_eq!(argb(1, true), DARK.map(|c| c as i32));
        assert_eq!(argb(i32::MIN, false), argb(0, false));
        assert_eq!(argb(i32::MAX, true), argb(1, true));
    }
    #[test]
    fn custom_families_only_change_the_wallpaper_scrim() {
        for (style, light, dark) in [
            (2, 0xE6F5_F1E8, 0xE00C_0C0E), (3, 0xF2FA_FAF8, 0xF2FA_FAF8),
            (4, 0xCC05_060A, 0xCC05_060A), (5, 0xE605_0506, 0xE605_0506),
        ] {
            for (is_dark, expected) in [(false, light), (true, dark)] {
                let mut colors = argb(style, is_dark);
                assert_eq!(colors[12] as u32, expected);
                colors[12] = argb(0, is_dark)[12];
                assert_eq!(colors, argb(0, is_dark));
            }
        }
    }
}
