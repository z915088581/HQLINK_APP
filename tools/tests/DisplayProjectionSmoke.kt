package com.hqzl.car

import java.time.LocalDateTime
import java.util.Locale

/** Host fixture that calls the production Kotlin adapters through the real JNI library. */
fun main() {
    Locale.setDefault(Locale.forLanguageTag("ar"))
    val leap = LocalDateTime.of(2024, 2, 29, 5, 7)
    check(listOf(hqHM(leap), hqWeekCn(leap), hqDateCn(leap), hqDateSlash(leap), hqDatePill(leap),
        hqGreeting(leap), hqDateEn(leap)) ==
        listOf("05:07", "周四", "2月29日 · 周四", "02 / 29  周四", "2月29日 周四", "早上好", "FEB · 29 · THURSDAY"))
    val sunday = LocalDateTime.of(2026, 12, 20, 23, 59)
    check(hqDateCn(sunday) == "12月20日 · 周日" && hqWeekCn(sunday.plusMinutes(1)) == "周一")
    check(updateVersionTag("v1.2.3") == "v1.2.3")
    check(updateVersionTag("  β 测试 🚗 ") == "vβ 测试 🚗")
    check(updateVersionTag(null) == "—")
    val unknown = UpdateTransfer().displayed(53, -1)
    check(unknown.bytes == 53L && unknown.knownTotal == 0L && unknown.percent == null)
    val known = unknown.displayed(53, 100)
    check(known.percent == 53 && known.fraction == .53f)
    check(known.displayed(59, -1).percent == 59)
    check(known.displayed(101, 100).bytes == 100L)
    check(known.displayed(Long.MAX_VALUE - 1, Long.MAX_VALUE).percent == 99)
    println("PASS clock, version labels, unknown sizes and exact transfer percentages.")
}
