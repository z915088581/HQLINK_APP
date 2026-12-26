//! Theme store projection: selected major category, counts and original row indices.
pub(crate) const MAX_ROWS: usize = 65_536;
/// [all, sky, obsidian, magazine, swiss, neon, hall]
pub(crate) const CATEGORIES: usize = 7;

// Output: [selected, all, sky, obsidian, magazine, swiss, neon, hall, ...rows].
// Category codes are 1..=6 and assigned by the Rust manifest parser. An
// out-of-range code still appears in "all", but must not masquerade as a named
// category.
pub(crate) fn projection(categories: &[i32], requested: i32) -> Option<Vec<i32>> {
    if categories.len() > MAX_ROWS {
        return None;
    }
    let mut counts = [0i32; CATEGORIES];
    counts[0] = categories.len() as i32;
    for &cat in categories {
        if (1..CATEGORIES as i32).contains(&cat) {
            counts[cat as usize] += 1;
        }
    }
    let selected = usize::try_from(requested)
        .ok()
        .filter(|&i| counts.get(i).is_some_and(|&count| count > 0))
        .unwrap_or(0);
    let mut out = Vec::with_capacity(1 + CATEGORIES + counts[selected] as usize);
    out.push(selected as i32);
    out.extend_from_slice(&counts);
    out.extend(categories.iter().enumerate().filter_map(|(index, &cat)| {
        (selected == 0 || cat == selected as i32).then_some(index as i32)
    }));
    Some(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn one_projection_preserves_counts_and_original_order() {
        let result = projection(&[1, 3, 1, 6, 3, 0, 99], 3).unwrap();
        assert_eq!(result, [3, 7, 2, 0, 2, 0, 0, 1, 1, 4]);
    }

    #[test]
    fn vanished_or_unknown_category_resets_and_empty_input_is_valid() {
        let all = [0, 2, 1, 0, 1, 0, 0, 0, 0, 1];
        for requested in [-10, 0, 2, 16] {
            assert_eq!(projection(&[1, 3], requested).unwrap(), all);
        }
        assert_eq!(projection(&[], 6).unwrap(), [0; 8]);
        assert!(projection(&vec![0; MAX_ROWS + 1], 0).is_none());
    }
}