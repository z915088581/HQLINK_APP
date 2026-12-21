//! Read-only driving summary. Android supplies local calendar boundaries and renders the result.
pub(crate) const WIRE: usize = 19;
pub(crate) const MAX_TRIPS: usize = 20_000;
const DAY_MS: i64 = 86_400_000;
const EMPTY_BAR: f64 = 0.02_f32 as f64;
const MIN_BAR: f32 = 0.06;
const DEMO_BARS: [f32; 7] = [0.35, 0.70, 0.50, 0.92, 0.28, 0.62, 0.80];

fn round_km(km: f64) -> f64 {
    let floor = km.floor();
    (floor + (if km - floor >= 0.5 { 1.0 } else { 0.0 })).min(i32::MAX as f64)
}

pub(crate) fn summary(
    guest: bool, now: i64, bounds: &[i64], supplied: Option<i32>,
    times: &[i64], distances: &[f64],
) -> Option<[f64; WIRE]> {
    if times.len() != distances.len() || bounds.len() != 8
        || bounds.windows(2).any(|b| b[1] < b[0])
        || !(bounds[6]..bounds[7]).contains(&now)
    {
        return None;
    }
    // Total, today, average, longest, seven bars, four source rows, four rounded distances.
    let mut wire = [f64::NAN; WIRE];
    wire[4..11].fill(EMPTY_BAR);
    wire[11..15].fill(-1.0);
    if guest {
        wire[..4].copy_from_slice(&[128.0, 18.2, 24.6, 86.0]);
        for (dst, b) in wire[4..11].iter_mut().zip(DEMO_BARS) { *dst = b as f64; }
        return Some(wire);
    }
    let since = now.saturating_sub(7 * DAY_MS);
    let mut rolling = 0.0;
    let mut has_recent = false;
    let mut today = None;
    let mut longest: Option<f64> = None;
    let mut bucket = [0.0_f64; 7];
    let mut row = 0;
    for (i, (&time, &km)) in times.iter().zip(distances).enumerate() {
        if time <= 0 || time > now || !(0.0..=i32::MAX as f64).contains(&km) {
            continue;
        }
        if time > since {
            has_recent = true;
            rolling += km;
        }
        if time >= bounds[6] {
            *today.get_or_insert(0.0) += km;
        }
        longest = Some(longest.map_or(km, |prev| prev.max(km)));
        if let Some(bin) = bounds.windows(2).position(|b| (b[0]..b[1]).contains(&time)) {
            bucket[bin] += km;
        }
        if row < 4 {
            wire[11 + row] = i as f64;
            wire[15 + row] = round_km(km);
            row += 1;
        }
    }
    if let Some(total) = supplied.filter(|v| *v >= 0).map(f64::from)
        .or_else(|| has_recent.then(|| round_km(rolling)))
    {
        wire[0] = total;
        wire[2] = total / 7.0;
    }
    wire[1] = today.unwrap_or(f64::NAN);
    wire[3] = longest.unwrap_or(f64::NAN);
    let peak = bucket.into_iter().fold(0.0_f64, f64::max);
    if peak > 0.0 {
        for (out, km) in wire[4..11].iter_mut().zip(bucket) {
            *out = ((km / peak) as f32).clamp(MIN_BAR, 1.0) as f64;
        }
    }
    Some(wire)
}

#[cfg(test)]
mod tests {
    use super::*;
    fn normal() -> [i64; 8] { std::array::from_fn(|i| (100 + i as i64) * DAY_MS) }

    #[test]
    fn missing_is_not_zero_or_demo_and_remote_total_wins() {
        let b = normal();
        let u = summary(false, b[6], &b, None, &[], &[]).unwrap();
        assert!(u[..4].iter().all(|x| x.is_nan()));
        assert_eq!(u[4..11], [EMPTY_BAR; 7]);
        assert_eq!(u[11..15], [-1.0; 4]);
        let z = summary(false, b[6], &b, Some(0), &[b[6]], &[0.0]).unwrap();
        assert_eq!(z[..4], [0.0; 4]);
        let d = summary(true, b[6], &b, Some(700), &[b[6]], &[900.0]).unwrap();
        assert_eq!(d[..4], [128.0, 18.2, 24.6, 86.0]);
    }

    #[test]
    fn local_short_day_and_left_boundary_never_bleed_into_another_bucket() {
        let mut b = normal();
        for t in &mut b[3..] { *t -= 3_600_000; }
        let now = b[6] + 1;
        let times = [b[0] - 1, b[2], b[3] - 1, b[3], b[6], now + 1];
        let w = summary(false, now, &b, Some(28), &times, &[100.0, 2.0, 2.0, 8.0, 4.0, 400.0]).unwrap();
        assert_eq!(w[..4], [28.0, 4.0, 4.0, 100.0]);
        assert_eq!([w[4], w[6], w[7], w[10]], [MIN_BAR as f64, 0.5, 1.0, 0.5]);
        assert_eq!(w[11..15], [0.0, 1.0, 2.0, 3.0]);
    }

    #[test]
    fn filters_invalid_records_keeps_order_and_rounds_like_kotlin() {
        let b = normal();
        let now = b[6] + 4;
        let w = summary(false, now, &b, None,
            &[b[6], now + 1, b[6], b[6], b[6], b[6], b[6]],
            &[0.5, 990.0, f64::NAN, 1.49, -1.0, 2.5, f64::INFINITY]).unwrap();
        assert_eq!(w[0], 4.0);
        assert_eq!(w[1], 4.49);
        assert_eq!(w[3], 2.5);
        assert_eq!(w[11..15], [0.0, 3.0, 5.0, -1.0]);
        assert_eq!(w[15..18], [1.0, 1.0, 3.0]);
        assert_eq!(round_km(f64::from_bits(0.5_f64.to_bits()-1)), 0.0);
        assert!(summary(false, now, &b, None, &[now], &[]).is_none());
    }
}
