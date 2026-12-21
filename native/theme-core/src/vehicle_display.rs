//! Read-only projection for already-normalized telemetry, not vehicle diagnostics or control.
pub(crate) const WIRE: usize = 9;
const UNKNOWN: f64 = f64::NAN;

fn percent(n: f64) -> f64 {
    if (0.0..=100.0).contains(&n) && n.fract() == 0.0 { n } else { UNKNOWN }
}
fn magnitude(n: f64) -> f64 {
    if n == 0.0 { 0.0 } else if n.is_finite() && n > 0.0 { n } else { UNKNOWN }
}
fn fraction(n: f64, scale: f32) -> f64 {
    if n.is_nan() { 0.0 } else { ((n as f32) / scale).clamp(0.0, 1.0) as f64 }
}
fn estimate(liters: f64, consumption: f64) -> f64 {
    if liters.is_nan() || !consumption.is_finite() || consumption <= 0.0 { return UNKNOWN; }
    let km = liters / consumption * 100.0;
    if !(0.0..=i32::MAX as f64).contains(&km) { return UNKNOWN; }
    km.round()
}

pub(crate) fn project(guest: bool, online: bool, bat: f64, oil: f64, liters: f64,
                      tire: f64, consumption: f64) -> [f64; WIRE] {
    let (bat, oil, liters, tire, range) = if guest {
        (86.0, 72.0, 41.8, 2.4, 520.0)
    } else {
        let fuel = magnitude(liters);
        (percent(bat), percent(oil), fuel, magnitude(tire), estimate(fuel, consumption))
    };
    // Display priority only; never override the platform's actual online state.
    let health = if guest { 0.0 }
        else if bat < 20.0 { 1.0 }
        else if oil < 15.0 { 2.0 }
        else if !online { 3.0 }
        else if bat.is_nan() && oil.is_nan() { 4.0 }
        else { 0.0 };
    [bat, oil, liters, tire, range, health,
        fraction(bat, 100.0), fraction(oil, 100.0), fraction(range, 600.0)]
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn guest_values_do_not_depend_on_vehicle_input() {
        let v = project(true, false, 0.0, 0.0, 500.0, 0.0, 12.0);
        assert_eq!(v[..6], [86.0, 72.0, 41.8, 2.4, 520.0, 0.0]);
        assert_eq!(v[8], (520_f32 / 600.0) as f64);
    }
    #[test]
    fn missing_invalid_and_measured_zero_are_distinct() {
        let v = project(false, true, -1.0, 101.0, -1.0, f64::INFINITY, 6.8);
        assert!(v[..5].iter().all(|x| x.is_nan()));
        assert_eq!(v[5..], [4.0, 0.0, 0.0, 0.0]);
        let z = project(false, true, 0.0, 0.0, 0.0, 0.0, 6.8);
        assert_eq!(z[..6], [0.0, 0.0, 0.0, 0.0, 0.0, 1.0]);
        assert!(project(false, true, 100.0, 99.5, 1.0, 2.4, 0.0)[4].is_nan());
        assert!(project(false, true, 100.0, 90.0, f64::MAX, 2.4, 6.0)[4].is_nan());
    }
    #[test]
    fn status_priority_and_estimated_range() {
        for (online, bat, oil, expected) in [
            (false, 19.0, 14.0, 1.0), (false, 20.0, 14.0, 2.0),
            (false, 20.0, 15.0, 3.0), (true, 20.0, 15.0, 0.0),
            (false, UNKNOWN, UNKNOWN, 3.0),
        ] {
            let v = project(false, online, bat, oil, 0.125, 2.45, 5.0);
            assert_eq!(v[4..6], [3.0, expected]);
        }
        let v = project(false, true, 50.0, 50.0, 60.0, 2.45, 6.0);
        assert_eq!(v[4], 1000.0);
        assert_eq!(v[8], 1.0);
    }
}
