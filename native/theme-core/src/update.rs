//! Local update presentation state only. All platform effects remain in Android.
pub(crate) const REJECT: i32 = -1;

const IDLE: i32 = 0;
const CHECKING: i32 = 1;
const LATEST: i32 = 2;
const AVAILABLE: i32 = 3;
const DOWNLOADING: i32 = 4;
const READY: i32 = 5;
const INSTALLING: i32 = 6;
const NEED_PERMISSION: i32 = 7;
const ERROR: i32 = 8;
const VALIDATING: i32 = 9;
const RESTORING: i32 = 10;
const RESTORE_ERROR: i32 = 11;
const CANCELLING: i32 = 12;

/// Wire IDs shared with UpdateEvent in UpdateFlow.kt. A rejected event must
/// not mutate Android state or trigger any effect.
pub(crate) fn next(stage: i32, event: i32) -> i32 {
    match (stage, event) {
        (IDLE | RESTORE_ERROR, 0) => RESTORING,
        (RESTORING, 1) => IDLE,
        (RESTORING, 2) => READY,
        (RESTORING, 3) => RESTORE_ERROR,
        // The adapter additionally requires no staged file.
        (IDLE | LATEST | AVAILABLE | READY | INSTALLING | NEED_PERMISSION | ERROR, 4) => CHECKING,
        (CHECKING, 5) => AVAILABLE,
        (CHECKING, 6) => LATEST,
        (CHECKING, 7) => ERROR,
        (AVAILABLE, 8) => DOWNLOADING,
        (DOWNLOADING, 9) => READY,
        (DOWNLOADING, 10) => ERROR,
        (READY | NEED_PERMISSION, 11) => NEED_PERMISSION,
        (READY | NEED_PERMISSION, 12) => VALIDATING,
        (VALIDATING, 13) => INSTALLING,
        (VALIDATING, 14) => READY,
        (READY | NEED_PERMISSION | INSTALLING, 15) => CANCELLING,
        (CANCELLING, 16) => IDLE,
        (CANCELLING, 17) | (INSTALLING, 18) => READY,
        _ => REJECT,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn restart_download_permission_and_installer_paths() {
        assert_eq!(next(IDLE, 0), RESTORING);
        assert_eq!(next(RESTORING, 4), REJECT);
        assert_eq!(next(RESTORING, 2), READY);
        assert_eq!(next(RESTORING, 3), RESTORE_ERROR);
        assert_eq!(next(RESTORE_ERROR, 4), REJECT);
        assert_eq!(next(RESTORE_ERROR, 0), RESTORING);
        assert_eq!(next(RESTORING, 1), IDLE);
        assert_eq!(next(IDLE, 4), CHECKING);
        assert_eq!(next(CHECKING, 5), AVAILABLE);
        assert_eq!(next(CHECKING, 6), LATEST);
        assert_eq!(next(CHECKING, 7), ERROR);
        assert_eq!(next(AVAILABLE, 8), DOWNLOADING);
        assert_eq!(next(DOWNLOADING, 9), READY);
        assert_eq!(next(DOWNLOADING, 10), ERROR);
        assert_eq!(next(READY, 11), NEED_PERMISSION);
        assert_eq!(next(NEED_PERMISSION, 12), VALIDATING);
        assert_eq!(next(VALIDATING, 13), INSTALLING);
        assert_eq!(next(INSTALLING, 18), READY);
        assert_eq!(next(VALIDATING, 14), READY);
        assert_eq!(next(INSTALLING, 15), CANCELLING);
        assert_eq!(next(CANCELLING, 16), IDLE);
        assert_eq!(next(CANCELLING, 17), READY);
    }

    #[test]
    fn no_async_completion_is_accepted_in_an_unrelated_stage() {
        for stage in 0..=12 {
            if stage != CHECKING {
                for event in 5..=7 {
                    assert_eq!(next(stage, event), REJECT);
                }
            }
            if stage != DOWNLOADING {
                assert_eq!(next(stage, 9), REJECT);
                assert_eq!(next(stage, 10), REJECT);
            }
            if stage != VALIDATING {
                for event in [13, 14] {
                    assert_eq!(next(stage, event), REJECT);
                }
            }
            if stage != CANCELLING {
                assert_eq!(next(stage, 16), REJECT);
                assert_eq!(next(stage, 17), REJECT);
            }
            assert_eq!(next(stage, 19), REJECT);
        }
        assert_eq!(next(99, 0), REJECT);
        assert_eq!(next(VALIDATING, 4), REJECT);
        assert_eq!(next(VALIDATING, 15), REJECT);
    }
}
