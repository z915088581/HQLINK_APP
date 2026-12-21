//! Root screen and overlay transitions. Android retains route names and geometry.
const TAB_MASK: i32 = 3;
const SUBPAGE: i32 = 4;
const RADIAL: i32 = 8;
const MASK: i32 = TAB_MASK | SUBPAGE | RADIAL;

// Wire ids mirrored by NavigationAction.kt. The return value is the next state,
// or -1 for invalid input. The reducer never dispatches an Android/vehicle action.
pub(crate) fn next(state: i32, event: i32, tab: i32) -> i32 {
    if state & !MASK != 0 || state & TAB_MASK == TAB_MASK {
        return -1;
    }
    match event {
        0 if (0..=2).contains(&tab) && state & SUBPAGE == 0 => (state & !TAB_MASK) | tab,
        1 => state | SUBPAGE,
        2 => state & !SUBPAGE,
        3 => state | RADIAL,
        4 => state & !RADIAL,
        5 => match back_target(state & SUBPAGE != 0, state & RADIAL != 0) {
            1 => state & !SUBPAGE,
            2 => state & !RADIAL,
            _ => state,
        },
        _ => -1,
    }
}

pub(crate) fn back_target(has_subpage: bool, has_radial: bool) -> i32 {
    if has_subpage {
        1
    } else if has_radial {
        2
    } else {
        0
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn restores_root_tab_and_handles_both_overlays_in_order() {
        let mine = next(0, 0, 2);
        assert_eq!(mine, 2);
        let sheet = next(mine, 1, 0);
        assert_eq!(sheet, 6);
        assert_eq!(next(sheet, 0, 1), -1);
        let both = next(sheet, 3, 0);
        assert_eq!(both, 14);
        let radial = next(both, 5, 0);
        assert_eq!(radial, 10);
        assert_eq!(next(radial, 5, 0), mine);
        assert_eq!(next(mine, 5, 0), mine);
        assert_eq!(next(both, 4, 0), sheet);
        assert_eq!(next(sheet, 2, 0), mine);
    }

    #[test]
    fn rejects_invalid_wire_state_and_tab() {
        for bad in [-1, 3, 16, 32] {
            assert_eq!(next(bad, 5, 0), -1);
        }
        assert_eq!(next(0, 0, 3), -1);
        assert_eq!(next(0, 0, -1), -1);
        assert_eq!(next(0, 7, 0), -1);
    }
}
