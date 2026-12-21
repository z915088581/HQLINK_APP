//! Portable display policy. Android owns resources, localization and rendering.
pub(crate) fn theme_style(id: &str, dark: bool) -> i32 {
    match id {
        "m1" | "dawn1" | "dawn_r" | "dawn0" | "aurora" | "_dbg_right" | "_dbg_strip" => 1,
        "m2" => 0,
        "m3" | "mag1" | "mag2" | "mag3" | "night" | "b" | "d" | "g" | "i" | "k" | "l" | "o" | "p" => 2,
        "swiss" | "c" | "j" | "n" => 3,
        "neon" | "f" => 4,
        "hall" | "a" | "h" | "m" => 5,
        _ => i32::from(dark),
    }
}

pub(crate) fn image_sample(width: i32, height: i32, target: i32) -> i32 {
    if width <= 0 || height <= 0 || target <= 0 {
        return 0;
    }
    let edge = i64::from(width.max(height));
    let cap = if target <= 640 { 640 } else { 1280 };
    let mut factor = 1i64;
    while edge / (factor * 2) >= i64::from(target) {
        factor *= 2;
    }
    while edge / factor > cap {
        factor *= 2;
    }
    factor as i32
}

// The platform keeps locale-specific formatting; Rust chooses the unit.
pub(crate) fn size_unit(bytes: i64) -> i32 {
    match bytes {
        i64::MIN..=0 => 0,
        1..=1023 => 1,
        1024..=1048575 => 2,
        _ => 3,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn format_categories() {
        for (id, style) in [
            ("m2", 0), ("m1", 1), ("_dbg_strip", 1), ("p", 2), ("night", 2),
            ("c", 3), ("f", 4), ("h", 5), ("m3", 2), ("swiss", 3),
        ] {
            assert_eq!(theme_style(id, false), style);
            assert_eq!(theme_style(id, true), style);
        }
        assert_eq!(theme_style("M2", true), 1);
        assert_eq!(theme_style("新主题", false), 0);
    }

    #[test]
    fn scale_and_size_boundaries() {
        for (w, h, edge, factor) in [
            (0, 10, 216, 0), (1, 1, 0, 0), (640, 639, 640, 1),
            (641, 1, 640, 2), (1279, 641, 1280, 1), (1281, 1, 1280, 2),
            (1, 431, 216, 1), (432, 1, 216, 2), (3840, 2160, 1280, 4),
            (i32::MAX, 1, 1280, 2097152), (1, i32::MAX, 1, 1073741824),
        ] {
            assert_eq!(image_sample(w, h, edge), factor);
        }
        for (bytes, unit) in [(-1, 0), (0, 0), (1, 1), (1023, 1), (1024, 2),
                              (1048575, 2), (1048576, 3), (i64::MAX, 3)] {
            assert_eq!(size_unit(bytes), unit);
        }
    }
}
