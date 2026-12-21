//! Pure catalog load reducer. Inputs are monotonic milliseconds and outcomes;
//! HTTP, AtomicFile, threads and theme values belong to the Android adapter.
pub(crate) const WIRE: usize = 6;
const LOADED: i64 = 1;
const BUSY: i64 = 2;
const COOLDOWN_MS: i64 = 900_000;

// [flags, image generation, last fresh (-1 = none), request, status, effect]
// Status: clear=0, stale=1, unavailable=2, I/O=3, native module=4.
// Effect: none=0, start cold=1, start warm=2, render disk=3, render fresh=4.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
struct State {
    flags: i64,
    generation: i64,
    fresh_at: i64,
    request: i64,
    status: i64,
}

impl State {
    fn decode(wire: &[i64; WIRE]) -> Option<Self> {
        let &[flags, generation, fresh_at, request, status, _] = wire;
        if !(0..=3).contains(&flags) || !(0..=i64::from(i32::MAX)).contains(&generation)
            || fresh_at < -1 || request < 0 || !(0..=4).contains(&status)
        {
            return None;
        }
        Some(Self { flags, generation, fresh_at, request, status })
    }

    fn encode(self, effect: i64) -> [i64; WIRE] {
        [self.flags, self.generation, self.fresh_at, self.request, self.status, effect]
    }
}

// Event: request=0, force=1, validated disk=2, valid network=3,
// unavailable network=4, unexpected I/O=5, missing native catalog parser=6.
pub(crate) fn next(wire: &[i64; WIRE], event: i32, now: i64, token: i64) -> Option<[i64; WIRE]> {
    let mut state = State::decode(wire)?;
    let busy = state.flags & BUSY != 0;
    let loaded = state.flags & LOADED != 0;
    if !(0..=6).contains(&event) || now < 0 {
        return None;
    }
    if event <= 1 {
        let forced = event == 1;
        if forced {
            state.generation = if state.generation == i64::from(i32::MAX) { 1 }
                else { state.generation + 1 };
        }
        // A forced tap refreshes images even while the catalog request is busy,
        // but never creates a second worker.
        if busy || (!forced && state.fresh_at >= 0 && now >= state.fresh_at
            && now - state.fresh_at < COOLDOWN_MS)
        {
            return Some(state.encode(0));
        }
        state.flags |= BUSY;
        state.request = state.request.checked_add(1).unwrap_or(1);
        state.status = 0;
        return Some(state.encode(if loaded { 2 } else { 1 }));
    }
    if !busy || token != state.request {
        return Some(state.encode(0));
    }
    if event == 2 {
        if loaded {
            return Some(state.encode(0));
        }
        state.flags |= LOADED;
        return Some(state.encode(3));
    }

    state.flags &= !BUSY;
    let effect = match event {
        3 => {
            state.flags |= LOADED;
            state.fresh_at = now;
            state.status = 0;
            4
        }
        4 => { state.status = if loaded { 1 } else { 2 }; 0 }
        5 => { state.status = 3; 0 }
        6 => { state.status = 4; 0 }
        _ => unreachable!(),
    };
    Some(state.encode(effect))
}

#[cfg(test)]
mod tests {
    use super::*;
    const EMPTY: [i64; WIRE] = [0, 0, -1, 0, 0, 0];

    fn send(s: [i64; WIRE], e: i32, now: i64, token: i64) -> [i64; WIRE] {
        next(&s, e, now, token).unwrap()
    }

    #[test]
    fn cold_disk_first_keeps_loading_and_falls_back_without_advancing_time() {
        let cold = send(EMPTY, 0, 5, 0);
        assert_eq!(cold, [2, 0, -1, 1, 0, 1]);
        let cached = send(cold, 2, 6, 1);
        assert_eq!(cached, [3, 0, -1, 1, 0, 3]);
        assert_eq!(send(cached, 2, 6, 1), [3, 0, -1, 1, 0, 0]);
        let offline = send(cached, 4, 7, 1);
        assert_eq!(offline, [1, 0, -1, 1, 1, 0]);
        assert_eq!(send(offline, 0, 8, 0), [3, 0, -1, 2, 0, 2]);
        assert_eq!(send(cold, 4, 7, 1), [0, 0, -1, 1, 2, 0]);
    }

    #[test]
    fn single_worker_force_and_exact_success_cooldown() {
        let cold = send(EMPTY, 0, 1, 0);
        let forced = send(cold, 1, 2, 0);
        assert_eq!(forced, [2, 1, -1, 1, 0, 0]);
        assert_eq!(send(forced, 0, 2, 0), forced);
        let fresh = send(forced, 3, 100, 1);
        assert_eq!(fresh, [1, 1, 100, 1, 0, 4]);
        assert_eq!(send(fresh, 0, 900_099, 0), [1, 1, 100, 1, 0, 0]);
        assert_eq!(send(fresh, 0, 900_100, 0), [3, 1, 100, 2, 0, 2]);
        let warm = send(fresh, 1, 101, 0);
        assert_eq!(warm, [3, 2, 100, 2, 0, 2]);
        let failed_force = send(warm, 4, 102, 2);
        assert_eq!(send(failed_force, 0, 103, 0), [1, 2, 100, 2, 1, 0]);
        assert_eq!(send(fresh, 0, 99, 0)[5], 2); // monotonic source reset
    }

    #[test]
    fn stale_duplicate_and_invalid_callbacks_do_not_publish() {
        let cold = send(EMPTY, 0, 11, 0);
        assert_eq!(send(cold, 3, 12, 33), [2, 0, -1, 1, 0, 0]);
        let fresh = send(cold, 3, 12, 1);
        assert_eq!(send(fresh, 4, 20, 1), [1, 0, 12, 1, 0, 0]);
        let warm = send(fresh, 1, 13, 0);
        assert_eq!(send(warm, 3, 14, 1), [3, 1, 12, 2, 0, 0]);
        assert_eq!(send(warm, 2, 14, 2), [3, 1, 12, 2, 0, 0]);
        assert_eq!(send(warm, 5, 14, 2), [1, 1, 12, 2, 3, 0]);
        assert_eq!(send(warm, 6, 14, 2), [1, 1, 12, 2, 4, 0]);
        assert!(next(&warm, 42, 0, 2).is_none());
        assert!(next(&warm, 0, -1, 0).is_none());
    }
}
