//! Theme-image cache keys and candidate selection. No filesystem or HTTP access.
use crate::{valid_id, valid_version};
use std::cmp::Reverse;

pub(crate) const MAX_ENTRIES: usize = 65_536;

#[derive(Debug, PartialEq, Eq)]
pub(crate) struct Plan {
    pub source: String,
    pub revision: String,
    pub stem: String,
    pub filename: String,
    pub remote: String,
    pub bundled: bool,
}

pub(crate) fn plan(kind: &str, id: &str, version: Option<&str>) -> Option<Plan> {
    if !matches!(kind, "bg" | "thumb") || !valid_id(id) {
        return None;
    }
    if version.is_some_and(|v| !valid_version(v)) {
        return None;
    }
    let bundled = id == "m2";
    let version = if bundled { None } else { version };
    let source = format!("{kind}/{id}");
    let stem = format!("{kind}_{id}");
    let filename = match version {
        Some(v) => format!("{stem}@{v}.jpg"),
        None => format!("{stem}.jpg"),
    };
    let remote = match version {
        Some(v) => format!("{source}.jpg?assetVersion={v}"),
        None => format!("{source}.jpg"),
    };
    Some(Plan {
        revision: format!("{source}/{}", version.unwrap_or("-")),
        source,
        stem,
        filename,
        remote,
        bundled,
    })
}

fn belongs(stem: &str, name: &str) -> bool {
    let Some(suffix) = name.strip_prefix(stem) else {
        return false;
    };
    suffix == ".jpg"
        || suffix
            .strip_prefix('@')
            .and_then(|s| s.strip_suffix(".jpg"))
            .is_some_and(valid_version)
}

/// In fallback mode prefer the freshest file, preserving input order on ties.
/// In cleanup mode exclude the published file and return only related old images.
pub(crate) fn candidates(
    stem: &str,
    current: &str,
    names: &[String],
    modified: &[i64],
    cleanup: bool,
) -> Option<Vec<i32>> {
    let id = stem.strip_prefix("thumb_").or_else(|| stem.strip_prefix("bg_"))?;
    if !valid_id(id) || !belongs(stem, current) || names.len() > MAX_ENTRIES
        || names.len() != modified.len()
    {
        return None;
    }
    let mut indices: Vec<_> = names.iter().enumerate()
        .filter(|(_, name)| belongs(stem, name) && (!cleanup || name.as_str() != current))
        .map(|(index, _)| index)
        .collect();
    if !cleanup {
        indices.sort_by_key(|&index| Reverse(modified[index]));
    }
    Some(indices.into_iter().map(|i| i as i32).collect())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn legacy_versioned_and_bundled_paths_stay_compatible() {
        let unversioned = plan("bg", "aurora", None).unwrap();
        assert_eq!(unversioned.source, "bg/aurora");
        assert_eq!(unversioned.revision, "bg/aurora/-");
        assert_eq!(unversioned.filename, "bg_aurora.jpg");
        assert_eq!(unversioned.remote, "bg/aurora.jpg");
        let p = plan("thumb", "mag1", Some("v2.1")).unwrap();
        assert_eq!(p.filename, "thumb_mag1@v2.1.jpg");
        assert_eq!(p.revision, "thumb/mag1/v2.1");
        assert_eq!(p.remote, "thumb/mag1.jpg?assetVersion=v2.1");
        let bundled = plan("thumb", "m2", Some("ignored")).unwrap();
        assert!(bundled.bundled && bundled.remote == "thumb/m2.jpg");
    }

    #[test]
    fn invalid_ids_versions_and_names_are_rejected() {
        for (kind, id, version) in [
            ("other", "m2", None), ("bg", "../m2", None), ("bg", "v162x", None),
            ("bg", "m2", Some("?x=y")), ("thumb", "a", Some("../v")),
        ] {
            assert!(plan(kind, id, version).is_none());
        }
        assert!(candidates("../thumb_a", "a.jpg", &[], &[], true).is_none());
        assert!(candidates("thumb_a", "thumb_b.jpg", &[], &[], true).is_none());
        assert!(!belongs("thumb_a", "thumb_a@.jpg"));
        assert!(!belongs("thumb_a", "thumb_a@../a.jpg"));
    }

    #[test]
    fn cleans_only_old_matching_versions_and_preserves_fallback_order() {
        let names = ["bg_a@2.jpg", "thumb_a.jpg", "thumb_a@2.jpg", "thumb_ab.jpg",
                     "thumb_a@3.jpg", "thumb_a@4.jpg", "thumb_a@.jpg", "theme-tmp.jpg"]
            .map(str::to_owned);
        let modified = [400, 10, 20, 500, 20, 0, 500, 500];
        let stem = "thumb_a";
        let current = "thumb_a@3.jpg";
        assert_eq!(candidates(stem, current, &names, &modified, false).unwrap(), [2, 4, 1, 5]);
        assert_eq!(candidates(stem, current, &names, &modified, true).unwrap(), [1, 2, 5]);
        assert!(candidates(stem, current, &names, &modified[..1], false).is_none());
    }
}
