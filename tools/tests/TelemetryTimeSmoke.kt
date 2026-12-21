package com.hqzl.car

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Runs once with the built library and once with an empty native library path. */
fun main(args: Array<String>) {
    require(args.size == 1 && args[0] in setOf("native", "fallback"))
    val native = args[0] == "native"
    val probe = runCatching { RustAppCore.telemetryTimeDisplay(0, 0, 0, 0, 0, 0) }
    if (native) {
        check(probe.getOrThrow().contentEquals(arrayOf("车辆数据尚未同步", "未同步", "")))
        check(RustAppCore.telemetryTripDate(2000, 2, 29) == "02-29")
        check(RustAppCore.telemetryTripDate(1900, 2, 29) == null)
        check(RustAppCore.telemetryTripDate(2024, 4, 31) == null)
    } else {
        check(probe.exceptionOrNull() is UnsatisfiedLinkError) { "The no-library process loaded JNI" }
    }

    val originalLocale = Locale.getDefault()
    try {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        val utc = ZoneId.of("UTC")
        val shanghai = ZoneId.of("Asia/Shanghai")
        val newYork = ZoneId.of("America/New_York")
        fun millis(value: String) = Instant.parse(value).toEpochMilli()
        fun expect(guest: Boolean, ms: Long?, loading: Boolean, zone: ZoneId,
                   line: String, tag: String, timestamp: String?) {
            val result = TelemetryTimePolicy.update(guest, ms, loading, zone)
            check(listOf(result.line, result.tag, result.timestamp) == listOf(line, tag, timestamp)) {
                "$guest/$ms/$loading/$zone returned $result"
            }
        }
        expect(false, null, false, utc, "车辆数据尚未同步", "未同步", null)
        expect(false, null, true, utc, "正在同步车辆数据…", "同步中", null)
        expect(true, 0L, true, newYork, "车辆数据更新于 2026/12/20 03:25", "12-20 更新", "2026/12/20 03:25")
        expect(false, 0L, true, utc, "车辆数据更新于 1970/01/01 00:00", "01-01 更新", "1970/01/01 00:00")
        val rollover = millis("2024-02-28T16:07:00Z")
        expect(false, rollover, false, utc, "车辆数据更新于 2024/02/28 16:07", "02-28 更新", "2024/02/28 16:07")
        expect(false, rollover, false, shanghai, "车辆数据更新于 2024/02/29 00:07", "02-29 更新", "2024/02/29 00:07")
        check(TelemetryTimePolicy.tripDate(rollover, utc) == "02-28")
        check(TelemetryTimePolicy.tripDate(rollover, shanghai) == "02-29")
        expect(false, millis("2024-03-10T06:59:00Z"), false, newYork,
            "车辆数据更新于 2024/03/10 01:59", "03-10 更新", "2024/03/10 01:59")
        expect(false, millis("2024-03-10T07:00:00Z"), false, newYork,
            "车辆数据更新于 2024/03/10 03:00", "03-10 更新", "2024/03/10 03:00")
        for (instant in listOf("2024-11-03T05:30:00Z", "2024-11-03T06:30:00Z")) {
            expect(false, millis(instant), false, newYork,
                "车辆数据更新于 2024/11/03 01:30", "11-03 更新", "2024/11/03 01:30")
        }
    } finally {
        Locale.setDefault(originalLocale)
    }
    println("PASS telemetry presentation in ${args[0]} mode: null, epoch zero, guest, leap day, timezone and DST")
}
