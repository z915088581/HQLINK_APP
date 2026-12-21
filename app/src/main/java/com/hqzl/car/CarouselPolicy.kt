package com.hqzl.car

internal data class CarouselSettle(val page: Int, val offset: Float)

internal object CarouselPolicy {
    fun settle(page: Int, count: Int, width: Float, distance: Float, visible: Float): CarouselSettle {
        val wire = try {
            RustAppCore.carouselSettle(page, count, width, distance, visible)
        } catch (_: LinkageError) {
            return fallback(page, count, width, distance, visible)
        }
        val target = (wire ushr 32).toInt()
        val offset = Float.fromBits(wire.toInt())
        if (target !in 0..(count.coerceAtLeast(1) - 1) || !offset.isFinite()) {
            return fallback(page, count, width, distance, visible)
        }
        return CarouselSettle(target, offset)
    }

    private fun fallback(page: Int, count: Int, width: Float, distance: Float, visible: Float): CarouselSettle {
        val last = count.coerceAtLeast(1) - 1
        val current = page.coerceIn(0, last)
        if (count <= 1 || width <= 0f || !width.isFinite() || !distance.isFinite() || !visible.isFinite()) {
            return CarouselSettle(current, 0f)
        }
        val limit = width * 0.2f
        val target = when {
            distance < -limit && current < last -> current + 1
            distance > limit && current > 0 -> current - 1
            else -> current
        }
        val offset = visible + (target - current) * width
        return if (offset.isFinite()) CarouselSettle(target, offset) else CarouselSettle(current, 0f)
    }
}
