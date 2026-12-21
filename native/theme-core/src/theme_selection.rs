//! Startup restoration and live selection share the catalog's theme ID rules.
use crate::valid_id;

#[derive(Debug, PartialEq, Eq)]
#[repr(i32)]
pub(crate) enum Restore {
    NoSelection = 0,
    BuiltIn = 1,
    Saved = 2,
    RepairToBuiltIn = 3,
}

pub(crate) fn restore(id: &str) -> Restore {
    match id {
        "" => Restore::NoSelection,
        "m2" => Restore::BuiltIn,
        _ if accepts(id) => Restore::Saved,
        _ => Restore::RepairToBuiltIn,
    }
}

pub(crate) fn accepts(id: &str) -> bool {
    valid_id(id)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn distinguishes_first_start_builtin_and_saved_offline_theme() {
        assert_eq!(restore(""), Restore::NoSelection);
        assert_eq!(restore("m2"), Restore::BuiltIn);
        assert_eq!(restore("M2"), Restore::Saved);
        assert_eq!(restore("magazine_31-x"), Restore::Saved);
        assert_eq!(restore(&"a".repeat(80)), Restore::Saved);
    }

    #[test]
    fn repairs_legacy_and_invalid_ids_without_accepting_them_for_new_selection() {
        for id in ["v162_old", "V162x", "v162", " m2", "m2/", "中", "a\0b", "../m2"] {
            assert_eq!(restore(id), Restore::RepairToBuiltIn);
            assert!(!accepts(id));
        }
        assert_eq!(restore(&"A".repeat(81)), Restore::RepairToBuiltIn);
        assert!(!accepts(""));
        assert!(accepts("m2"));
        assert!(accepts("V161-X"));
    }
}
