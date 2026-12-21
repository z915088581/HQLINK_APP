//! Deterministic display strings. Android owns the timezone and clock source.
pub(crate) fn display(month: i32, day: i32, weekday: i32, hour: i32, minute: i32) -> Option<[String; 7]> {
    let days = [31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
    if !(1..=12).contains(&month) || !(1..=7).contains(&weekday)
        || !(0..=23).contains(&hour) || !(0..=59).contains(&minute)
        || !(1..=days[(month - 1) as usize]).contains(&day)
    {
        return None;
    }
    let i = (weekday - 1) as usize;
    let cn = ["周一", "周二", "周三", "周四", "周五", "周六", "周日"][i];
    let en = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"][i];
    let mon = ["JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"]
        [(month - 1) as usize];
    let greeting = match hour {
        0..=4 => "夜深了",
        5..=10 => "早上好",
        11..=12 => "中午好",
        13..=17 => "下午好",
        _ => "晚上好",
    };
    Some([
        format!("{hour:02}:{minute:02}"), cn.to_owned(),
        format!("{month}月{day}日 · {cn}"), format!("{month:02} / {day:02}  {cn}"),
        format!("{month}月{day}日 {cn}"), greeting.to_owned(),
        format!("{mon} · {day:02} · {en}"),
    ])
}

/// Format local Gregorian fields. Timezone rules and raw timestamps stay in Android.
pub(crate) fn trip_date(year: i32, month: i32, day: i32) -> Option<String> {
    let leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0);
    let days = match month {
        1 | 3 | 5 | 7 | 8 | 10 | 12 => 31,
        4 | 6 | 9 | 11 => 30,
        2 if leap => 29,
        2 => 28,
        _ => return None,
    };
    (1..=days).contains(&day).then(|| format!("{month:02}-{day:02}"))
}

/// Wire output: [full line, compact tag, optional timestamp (empty means absent)].
pub(crate) fn telemetry(
    state: i32, year: i32, month: i32, day: i32, hour: i32, minute: i32,
) -> Option<[String; 3]> {
    let (timestamp, date) = match state {
        0 => return Some(["车辆数据尚未同步".into(), "未同步".into(), String::new()]),
        1 => return Some(["正在同步车辆数据…".into(), "同步中".into(), String::new()]),
        2 => ("2026/12/20 03:25".into(), "12-20".into()),
        3 if (0..=23).contains(&hour) && (0..=59).contains(&minute) => (
            format!("{year:04}/{month:02}/{day:02} {hour:02}:{minute:02}"),
            trip_date(year, month, day)?,
        ),
        _ => return None,
    };
    Some([format!("车辆数据更新于 {timestamp}"), format!("{date} 更新"), timestamp])
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn telemetry_preserves_demo_loading_missing_and_real_time() {
        assert_eq!(telemetry(0, 0, 0, 0, 0, 0).unwrap(), ["车辆数据尚未同步", "未同步", ""]);
        assert_eq!(telemetry(1, 0, 0, 0, 0, 0).unwrap(), ["正在同步车辆数据…", "同步中", ""]);
        assert_eq!(telemetry(2, 2024, 2, 29, 23, 59).unwrap(), [
            "车辆数据更新于 2026/12/20 03:25", "12-20 更新", "2026/12/20 03:25"
        ]);
        assert_eq!(telemetry(3, 1970, 1, 1, 0, 0).unwrap(), [
            "车辆数据更新于 1970/01/01 00:00", "01-01 更新", "1970/01/01 00:00"
        ]);
        assert_eq!(telemetry(3, -1, 8, 1, 2, 9).unwrap()[2], "-001/08/01 02:09");
        assert!(telemetry(4, 2000, 1, 1, 0, 0).is_none());
        assert!(telemetry(3, 2024, 1, 1, 24, 0).is_none());
        assert!(telemetry(3, 2024, 1, 1, 0, 60).is_none());
        assert!(telemetry(3, 1900, 2, 29, 0, 0).is_none());
    }

    #[test]
    fn trip_dates_validate_gregorian_calendar() {
        assert_eq!(trip_date(2000, 2, 29).as_deref(), Some("02-29"));
        assert_eq!(trip_date(2024, 9, 1).as_deref(), Some("09-01"));
        for (year, month, day) in [(1900, 2, 29), (2023, 2, 29), (2024, 4, 31), (2024, 1, 0), (2024, 0, 1)] {
            assert!(trip_date(year, month, day).is_none());
        }
    }

    #[test]
    fn preserves_all_seven_existing_formats() {
        assert_eq!(display(2, 9, 1, 0, 7).unwrap(), [
            "00:07", "周一", "2月9日 · 周一", "02 / 09  周一", "2月9日 周一", "夜深了", "FEB · 09 · MONDAY"
        ]);
        assert_eq!(display(12, 20, 7, 23, 59).unwrap()[6], "DEC · 20 · SUNDAY");
        assert!(display(2, 29, 7, 5, 0).is_some());
        assert!(display(4, 31, 7, 5, 0).is_none());
        assert!(display(0, 31, 7, 5, 0).is_none());
        assert!(display(1, 1, 8, 5, 0).is_none());
        assert!(display(1, 1, 4, 24, 0).is_none());
    }

    #[test]
    fn keeps_greeting_at_each_boundary() {
        for (hour, expected) in [(0,"夜深了"),(4,"夜深了"),(5,"早上好"),(10,"早上好"),
            (11,"中午好"),(12,"中午好"),(13,"下午好"),(17,"下午好"),(18,"晚上好"),(23,"晚上好")] {
            assert_eq!(display(12, 20, 7, hour, 0).unwrap()[5], expected);
        }
    }
}
