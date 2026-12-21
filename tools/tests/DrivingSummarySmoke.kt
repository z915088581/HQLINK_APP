package com.hqzl.car

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun main(args: Array<String>) {
    val native = args.single() == "native"
    val zone = ZoneId.of("America/New_York")
    val now = Instant.parse("2026-03-08T20:00:00Z").toEpochMilli()
    val first = LocalDate.of(2026, 3, 2)
    val bounds = LongArray(8) { first.plusDays(it.toLong()).atStartOfDay(zone).toInstant().toEpochMilli() }
    check(bounds[7] - bounds[6] == 23 * 3_600_000L)
    val times = longArrayOf(bounds[0]-1, bounds[0], bounds[6]-1, bounds[6], now, now+1, now)
    val data = doubleArrayOf(200.0, 4.0, 8.0, 2.5, 1.25, 999.0, Double.NaN)
    fun view(guest: Boolean, supplied: Int?, t: LongArray = times, km: DoubleArray = data) =
        DrivingSummaryPolicy.project(guest, now, zone, supplied, t, km)
    if (native) {
        val w = RustAppCore.drivingSummary(false, now, bounds, 70, times, data)
        check(w.size == 19 && w[0] == 70.0 && w[1] == 3.75 && w[9] == 1.0)
        check(RustAppCore.drivingSummary(false, now, bounds, 70, times, doubleArrayOf()) == null)
    } else {
        check(runCatching { RustAppCore.drivingSummary(false, now, bounds, 70, times, data) }.exceptionOrNull() is LinkageError)
    }
    val s = view(false, 70)
    check(s.totalKm == 70 && s.averageKm == 10.0 && s.todayKm == 3.75 && s.longestKm == 200.0)
    check(s.bars == listOf(0.5f, 0.06f, 0.06f, 0.06f, 0.06f, 1.0f, 0.46875f))
    check(s.days == listOf("一", "二", "三", "四", "五", "六", "日"))
    check(s.rows == listOf(DrivingSourceRow(0, 200), DrivingSourceRow(1, 4),
        DrivingSourceRow(2, 8), DrivingSourceRow(3, 3)))
    val e = view(false, null, longArrayOf(), doubleArrayOf())
    check(e.totalText == "—" && e.todayKm == null && e.longestKm == null)
    check(e.bars == List(7) { 0.02f } && e.rows.isEmpty())
    val zero = view(false, null, longArrayOf(now), doubleArrayOf(0.0))
    check(zero.totalText == "0" && drivingKmLabel(zero.todayKm) == "0.0 km")
    val old = view(false, null, longArrayOf(now - 604_800_000L), doubleArrayOf(40.0))
    check(old.totalKm == null && old.todayKm == null && old.longestKm == 40.0)
    val rolling = view(false, null, longArrayOf(now - 1, now - 1), doubleArrayOf(3.2, 4.3))
    check(rolling.totalKm == 8 && rolling.averageKm == 8.0 / 7.0)
    val future = view(false, null, longArrayOf(now+1, now, now), doubleArrayOf(999.0, Double.POSITIVE_INFINITY, -1.0))
    check(future.rows.isEmpty() && future.totalKm == null)
    val demo = view(true, 800)
    check(demo.guest && demo.totalKm == 128 && demo.todayKm == 18.2 && demo.averageKm == 24.6)
    check(demo.longestKm == 86.0 && demo.bars.last() == 0.8f && demo.rows.isEmpty())
    check(drivingKmLabel(null) == "—" && drivingKmLabel(3.75) == "3.8 km")
    println("PASS driving fixtures: demo, missing, true zero, rolling total, future/invalid data, DST and row order (${args.single()})")
}
