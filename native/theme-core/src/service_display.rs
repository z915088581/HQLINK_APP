//! Display-only service fixtures. No actual service integration or booking.
const VERSION: i32 = 1;
const MISSING: i32 = -1;
// version, remaining km, oil %, plan progress %, finish YYYYMM, cabin-filter km,
// five ordered plan status codes, record count, then (YYYYMMDD, kind, CNY) per record.
const DEMO: [i32; 24] = [
    VERSION, 4300, 72, 32, 202703, 1200, 1, 2, 1, 3, 3, 4,
    20260612, 0, 480, 20251202, 1, 0, 20250820, 2, 120, 20250318, 3, 0,
];
const UNAVAILABLE: [i32; 12] = [
    VERSION, MISSING, MISSING, MISSING, MISSING, MISSING, 0, 0, 0, 0, 0, 0,
];

pub(crate) fn project(guest: bool) -> &'static [i32] {
    if guest { &DEMO } else { &UNAVAILABLE }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn demo_fields_are_consistent_and_zero_price_is_an_observation() {
        let data = project(true);
        assert_eq!(data[0], VERSION);
        assert_eq!(&data[1..6], &[4300, 72, 32, 202703, 1200]);
        assert_eq!(&data[6..11], &[1, 2, 1, 3, 3]);
        assert_eq!(data[11] as usize, (data.len() - 12) / 3);
        let rows: Vec<_> = data[12..].chunks_exact(3).collect();
        assert!(rows.windows(2).all(|p| p[0][0] > p[1][0]));
        assert_eq!(rows[1], &[20251202, 1, 0]);
        assert_eq!(rows[3], &[20250318, 3, 0]);
    }
    #[test]
    fn non_demo_never_returns_a_demo_record_or_progress() {
        assert_eq!(project(false), &[1, -1, -1, -1, -1, -1, 0, 0, 0, 0, 0, 0]);
    }
}
