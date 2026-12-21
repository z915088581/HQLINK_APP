//! Native theme presentation registry shared with the Android fallback.
const REGISTRY: &str = include_str!("../registry/hq-theme-profiles.tsv");

/// Return ID, visible style label, and Dock selector as one row.
pub(crate) fn row(id: &str) -> Option<&'static str> {
    if !crate::valid_id(id) {
        return None;
    }
    REGISTRY.lines().find(|line| {
        line.split_once('\t').is_some_and(|(key, _)| key == id)
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashSet;

    #[test]
    fn registry_rows_are_unique_and_well_formed() {
        let mut keys = HashSet::new();
        let mut round = Vec::new();
        let mut text = Vec::new();
        for entry in REGISTRY.lines() {
            let record: Vec<_> = entry.split('\t').collect();
            assert_eq!(record.len(), 3);
            assert!(!record[1].is_empty());
            assert!(keys.insert(record[0]));
            assert_eq!(row(record[0]), Some(entry));
            match record[2] {
                "round" => round.push(record[0]),
                "text" => text.push(record[0]),
                "family" => (),
                _ => panic!("invalid Dock kind"),
            }
        }
        assert_eq!(keys.len(), 40);
        assert_eq!(round, ["sky2", "mist", "door1", "status1"]);
        assert_eq!(text, ["sky3", "snow", "archive1", "plan1"]);
    }

    #[test]
    fn exact_lookup_never_rewrites_unknown_theme_or_default_family() {
        assert_eq!(row("sky2"), Some("sky2\t海岸时钟\tround"));
        assert_eq!(row("dawn_r"), Some("dawn_r\t晨曦·车先\tfamily"));
        for id in ["sky", "Sky2", "sky20", " sky2", "m2", "m1", "unknown_theme", "v162_sky2"] {
            assert_eq!(row(id), None);
        }
    }
}
