package com.hqzl.car

/** Run against the host JNI library and in a second JVM with no native library. */
fun main(args: Array<String>) {
    val native = args.single() == "native"
    if (!native) {
        check(runCatching { RustAppCore.carouselSettle(0, 3, 500f, 0f, 0f) }.exceptionOrNull() is LinkageError)
    }
    var checked = 0
    fun test(page: Int, count: Int, width: Float, drag: Float, offset: Float, target: Int, snap: Float) {
        val expected = CarouselSettle(target, snap)
        check(CarouselPolicy.settle(page, count, width, drag, offset) == expected) {
            "page=$page count=$count width=$width drag=$drag offset=$offset expected=$expected"
        }
        if (native) {
            val raw = RustAppCore.carouselSettle(page, count, width, drag, offset)
            check(raw == ((target.toLong() shl 32) or (snap.toRawBits().toLong() and 0xffffffffL)))
        }
        checked++
    }
    val edge = Float.fromBits(100f.toRawBits() + 1)
    test(1, 3, 500f, 100f, 100f, 1, 100f)
    test(1, 3, 500f, -100f, -100f, 1, -100f)
    test(1, 3, 500f, edge, 100f, 0, -400f)
    test(1, 3, 500f, -edge, -100f, 2, 400f)
    test(1, 3, 500f, 15f, 280f, 1, 280f)
    test(1, 3, 500f, 160f, -10f, 0, -510f)
    test(0, 3, 500f, -2000f, -2000f, 1, -1500f)
    test(0, 3, 500f, 400f, 400f, 0, 400f)
    test(2, 3, 500f, -400f, -400f, 2, -400f)
    test(1, 3, 900f, -140f, -140f, 1, -140f)
    test(1, 3, 500f, -140f, -140f, 2, 360f)
    test(1, 3, Float.NaN, 140f, 140f, 1, 0f)
    test(0, 3, 500f, 500f, Float.POSITIVE_INFINITY, 0, 0f)
    test(9, 0, 500f, 140f, 140f, 0, 0f)
    test(-1, 1, 500f, -140f, -140f, 0, 0f)
    for (width in listOf(80f, 360.5f, 500f, 1370.25f)) {
        for (p in 0..2) {
            for (direction in listOf(-1, 1)) {
                val d = width * direction
                val target = (p - direction).coerceIn(0, 2)
                test(p, 3, width, d, d, target, if (target == p) d else 0f)
            }
        }
    }
    println("PASS $checked carousel cases (${if (native) "JNI" else "fallback"})")
}
