//! Release policy for the visual home carousel. No vehicle actions or UI effects.
#[derive(Debug, PartialEq)]
pub(crate) struct Settle {
    pub(crate) page: i32,
    pub(crate) offset: f32,
}

pub(crate) fn settle(
    page: i32, count: i32, width: f32, distance: f32, visible: f32,
) -> Settle {
    let last = count.saturating_sub(1).max(0);
    let page = page.clamp(0, last);
    if count <= 1 || width <= 0.0 || !width.is_finite() || !distance.is_finite()
        || !visible.is_finite()
    {
        return Settle { page, offset: 0.0 };
    }
    let limit = width * 0.2;
    let target = if distance < -limit && page < last {
        page + 1
    } else if distance > limit && page > 0 {
        page - 1
    } else {
        page
    };
    // Subtract at most one page of movement. Avoid multiplying by the page index.
    let offset = visible + (target - page) as f32 * width;
    if offset.is_finite() {
        Settle { page: target, offset }
    } else {
        Settle { page, offset: 0.0 }
    }
}

impl Settle {
    pub(crate) fn pack(&self) -> i64 {
        (i64::from(self.page) << 32) | i64::from(self.offset.to_bits())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn strict_threshold_and_single_step_with_no_wrap() {
        let just_over = f32::from_bits(100.0_f32.to_bits() + 1);
        for (page, drag, expected) in [
            (1, 100.0, 1), (1, -100.0, 1), (1, just_over, 0), (1, -just_over, 2),
            (0, 5000.0, 0), (2, -5000.0, 2), (0, -5000.0, 1), (2, 5000.0, 1),
        ] {
            assert_eq!(settle(page, 3, 500.0, drag, drag).page, expected);
        }
    }

    #[test]
    fn settling_preserves_visible_position_and_ignores_prior_animation_for_threshold() {
        let r = settle(1, 3, 500.0, 101.0, 250.0);
        assert_eq!(r, Settle { page: 0, offset: -250.0 });
        assert_eq!(-500.0 + 250.0, -(r.page as f32 * 500.0) + r.offset);
        assert_eq!(settle(1, 3, 500.0, 15.0, 250.0), Settle { page: 1, offset: 250.0 });
        assert_eq!(r.pack() as u32, (-250.0f32).to_bits());
    }

    #[test]
    fn bad_geometry_and_card_counts_have_a_stable_position() {
        for width in [0.0, -1.0, f32::NAN, f32::INFINITY] {
            assert_eq!(settle(1, 3, width, -300.0, -300.0), Settle { page: 1, offset: 0.0 });
        }
        assert_eq!(settle(2, 0, 100.0, 20.0, 20.0), Settle { page: 0, offset: 0.0 });
        assert_eq!(settle(-1, 1, 100.0, -20.0, -20.0), Settle { page: 0, offset: 0.0 });
        assert_eq!(settle(5, 3, 100.0, f32::NAN, 0.0), Settle { page: 2, offset: 0.0 });
        assert_eq!(settle(1, 3, 100.0, 50.0, f32::INFINITY), Settle { page: 1, offset: 0.0 });
    }
}
