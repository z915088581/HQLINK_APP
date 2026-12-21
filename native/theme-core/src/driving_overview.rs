//! Sanitized numeric display only. Odometer is never treated as period mileage.
pub(crate) const WIRE: usize = 10;
const MISSING: f64 = f64::NAN;

fn count(v: f64) -> f64 {
    if (0.0..=i32::MAX as f64).contains(&v) && v.fract() == 0.0 { v.abs() } else { MISSING }
}

fn magnitude(v: f64) -> f64 {
    if v.is_finite() && v >= 0.0 { v.abs() } else { MISSING }
}

pub(crate) fn project(
    guest: bool, mileage: f64, active_days: f64, trips: f64, score: f64, fuel: f64, speed: f64,
) -> [f64; WIRE] {
    if guest {
        return [12_860.0, 128.0, 1024.0, 92.0, 6.8, 32.0, 14.2, 1024.0, 12_860.0,
            (92.0_f32 / 100.0) as f64];
    }
    let score = if (0.0..=100.0).contains(&score) { score.abs() } else { MISSING };
    let ring = if score.is_nan() { 0.0 } else { (score.round() as f32 / 100.0) as f64 };
    [count(mileage), count(active_days), count(trips), score, magnitude(fuel), magnitude(speed),
        MISSING, MISSING, MISSING, ring]
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn odometer_and_zero_do_not_fabricate_month_or_year() {
        let p = project(false, 12_000.0, 0.0, 0.0, 0.0, 0.0, -0.0);
        assert_eq!(p[..6], [12_000.0, 0.0, 0.0, 0.0, 0.0, 0.0]);
        assert_eq!(p[5].to_bits(), 0_u64);
        assert!(p[6..9].iter().all(|x| x.is_nan()));
        assert_eq!(p[9], 0.0);
    }
    #[test]
    fn display_validates_score_and_does_not_use_guest_values_on_missing_input() {
        let p = project(false, -1.0, 1.5, MISSING, 101.0, -1.0, f64::INFINITY);
        assert!(p[..9].iter().all(|x| x.is_nan()));
        assert_eq!(p[9], 0.0);
        assert_eq!(project(false, 0.0, 0.0, 0.0, 99.5, 0.0, 0.0)[9], 1.0);
        assert_eq!(project(true, -1.0, -1.0, -1.0, -1.0, -1.0, -1.0)[7..9], [1024.0, 12_860.0]);
    }
}
