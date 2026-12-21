//! The update card's display projection, never a download or verification input.

pub(crate) fn version_tag(raw: &str) -> String {
    let label = raw.trim();
    match label.as_bytes() {
        [] => "—".to_owned(),
        [b'v' | b'V', digit, ..] if digit.is_ascii_digit() => label.to_owned(),
        _ => format!("v{label}"),
    }
}

// Wire: bytes shown, known total or 0, percentage or -1, permille.
// The previous authoritative transport length survives an omitted length, but
// offer metadata alone is not treated as an authoritative transfer total.
pub(crate) fn progress(received: i64, incoming_total: i64, prior_total: i64) -> [i64; 4] {
    let total = if incoming_total > 0 { incoming_total } else { prior_total.max(0) };
    if total == 0 {
        return [received.max(0), 0, -1, 0];
    }
    let shown = received.clamp(0, total);
    // Wide intermediate computes exact integer percentages without wraparound.
    let permille = (i128::from(shown) * 1000 / i128::from(total)) as i64;
    [shown, total, permille / 10, permille]
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn version_prefix_is_display_only() {
        assert_eq!(version_tag("  0.0.0.180  "), "v0.0.0.180");
        assert_eq!(version_tag("v2.0"), "v2.0");
        assert_eq!(version_tag("V8"), "V8");
        assert_eq!(version_tag("测试版本"), "v测试版本");
        assert_eq!(version_tag(" "), "—");
    }

    #[test]
    fn progress_has_no_false_percentage_or_overflow() {
        assert_eq!(progress(12, -1, 0), [12, 0, -1, 0]);
        assert_eq!(progress(12, 0, 24), [12, 24, 50, 500]);
        assert_eq!(progress(12, 20, 24), [12, 20, 60, 600]);
        assert_eq!(progress(53, 100, 0), [53, 100, 53, 530]);
        assert_eq!(progress(1, 3, 0), [1, 3, 33, 333]);
        assert_eq!(progress(40, 30, 0), [30, 30, 100, 1000]);
        assert_eq!(progress(-20, 30, 0), [0, 30, 0, 0]);
        assert_eq!(progress(i64::MAX-1, i64::MAX, 0)[2], 99);
        assert_eq!(progress(i64::MAX, i64::MAX, 0)[2], 100);
    }
}
