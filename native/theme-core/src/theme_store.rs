//! Theme store projection: selected category, counts and original row indices.
pub(crate) const MAX_ROWS: usize = 65_536;
const CATEGORIES: usize = 7;

// Output: [selected, all, sky, obsidian, magazine, swiss, neon, hall, ...rows].
// Class 0..5 is assigned in the Rust manifest parser. An out-of-range code still
// appears in "all", but must not masquerade as a named category.
pub(crate) fn projection(styles: &[i32], requested: i32) -> Option<Vec<i32>> {
    if styles.len() > MAX_ROWS {
        return None;
    }
    let mut counts = [0i32; CATEGORIES];
    counts[0] = styles.len() as i32;
    for &style in styles {
        if (0..CATEGORIES as i32 - 1).contains(&style) {
            counts[style as usize + 1] += 1;
        }
    }
    let selected = usize::try_from(requested)
        .ok()
        .filter(|&i| counts.get(i).is_some_and(|&count| count > 0))
        .unwrap_or(0);
    let mut out = Vec::with_capacity(1 + CATEGORIES + counts[selected] as usize);
    out.push(selected as i32);
    out.extend_from_slice(&counts);
    out.extend(styles.iter().enumerate().filter_map(|(index, &style)| {
        (selected == 0 || style == selected as i32 - 1).then_some(index as i32)
    }));
    Some(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn one_projection_preserves_counts_and_original_order() {
        let result = projection(&[0, 2, 0, 5, 2, -1, 999], 3).unwrap();
        assert_eq!(result, [3, 7, 2, 0, 2, 0, 0, 1, 1, 4]);
    }

    #[test]
    fn vanished_or_unknown_category_resets_and_empty_input_is_valid() {
        let all = [0, 2, 1, 0, 1, 0, 0, 0, 0, 1];
        for requested in [-10, 0, 2, 16] {
            assert_eq!(projection(&[0, 2], requested).unwrap(), all);
        }
        assert_eq!(projection(&[], 6).unwrap(), [0; 8]);
        assert!(projection(&vec![0; MAX_ROWS + 1], 0).is_none());
    }
}
