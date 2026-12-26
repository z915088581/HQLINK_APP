//! Semantic theme colors, expressed as invariant sRGB ARGB bit patterns.
pub(crate) const SIZE: usize = 14;

// Ordered as in PaletteColors.kt:
// background 0/1, card, card outline, chip, track, selected pill,
// pill text, primary/muted/secondary ink, divider, wallpaper scrim, top scrim.
// The wallpaper scrim keeps labels readable on the blurred promo backdrop
// without turning the wallpaper into a flat panel (light 50%, dark 62%).
const LIGHT: [u32; SIZE] = [
    0xFFF2_F4F8, 0xFFE8_ECF2, 0xE6FF_FFFF, 0x1400_0000, 0xFFF2_F4F7, 0xFFDD_E2EA,
    0xFF17_191C, 0xFFFF_FFFF, 0xFF17_191C, 0xFF5E_6572, 0xFF9A_A1AD, 0x1400_0000,
    0x80FF_FFFF, 0x80FF_FFFF,
];
const DARK: [u32; SIZE] = [
    0xFF0F_1014, 0xFF17_181E, 0xD91D_1F27, 0x33FF_FFFF, 0xFF22_242C, 0xFF26_282F,
    0xFFF2_F3F5, 0xFF17_181E, 0xFFF2_F3F5, 0xFF9B_A0AB, 0xFF5C_6270, 0x14FF_FFFF,
    0x9E00_0000, 0x8000_0000,
];

pub(crate) fn argb(style: i32, dark: bool) -> [i32; SIZE] {
    let mut colors = if dark { DARK } else { LIGHT };
    colors[12] = match style {
        2 if dark => 0xA60C_0C0E,
        2 => 0x99F5_F1E8,
        3 => 0xADFA_FAF8,
        4 => 0x9905_060A,
        5 => 0x9905_0506,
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
            (2, 0x99F5_F1E8, 0xA60C_0C0E), (3, 0xADFA_FAF8, 0xADFA_FAF8),
            (4, 0x9905_060A, 0x9905_060A), (5, 0x9905_0506, 0x9905_0506),
        ] {
            for (is_dark, expected) in [(false, light), (true, dark)] {
                let mut colors = argb(style, is_dark);
                assert_eq!(colors[12] as u32, expected);
                colors[12] = argb(0, is_dark)[12];
                assert_eq!(colors, argb(0, is_dark));
            }
        }
    }
    #[test]
    fn wallpaper_scrims_never_hide_the_promo_wallpaper() {
        for style in -1..=9 {
            for dark in [false, true] {
                let colors = argb(style, dark);
                let wallpaper_alpha = (colors[12] as u32) >> 24;
                let top_alpha = (colors[13] as u32) >> 24;
                assert!(wallpaper_alpha <= 0xAD, "style {style} dark {dark}");
                assert!(top_alpha <= 0x80, "style {style} dark {dark}");
            }
        }
    }
}