package com.hqzl.car

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

internal data class DrivePeriodCloudState(
    val loading: Boolean = false, val loaded: Boolean = false,
    val monthKm: Int? = null, val yearKm: Int? = null, val error: String? = null,
)
internal object HqDrivePeriod { val state = DrivePeriodCloudState() }


fun main(args: Array<String>) {
    val native = args.single() == "native"
    val empty = DrivingOverviewInput(false, null, null, null, null, null, null)
    fun projection(i: DrivingOverviewInput) = DrivingOverviewPolicy.project(i)
    if (native) {
        val raw = RustAppCore.drivingOverview(false, 12860.0, 0.0, 1000.0, 99.5, 6.25, 62.5)
        check(raw.size == 10 && raw[0] == 12860.0 && raw[9] == 1.0 && raw[8].isNaN())
    } else {
        check(runCatching { RustAppCore.drivingOverview(true, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0) }.exceptionOrNull() is LinkageError)
    }
    val previousLocale = Locale.getDefault()
    Locale.setDefault(Locale.GERMANY)
    try {
        val zero = projection(empty.copy(mileage = 0, activeDays = 0, trips = 0, score = 0.0, fuel = 0.0, speed = -0.0))
        check(zero.mileageLabel == "0 km" && zero.tripsText == "0" && zero.activeDays == 0)
        check(zero.scoreText == "0" && zero.scoreFrac == 0f && zero.fuelLabel == "0.0 L/100km" && zero.speedLabel == "0 km/h")
        val missing = projection(empty.copy(mileage = -1, score = 101.0, fuel = Double.NaN, speed = Double.POSITIVE_INFINITY))
        check(missing.mileageLabel == "—" && missing.scoreText == "—" && missing.scoreFrac == 0f)
        check(missing.fuelLabel == "—" && missing.speedLabel == "—" && missing.electricLabel == "—")
        val real = projection(empty.copy(mileage = 12860, trips = 1000, score = 99.5, fuel = 6.25, speed = 62.5))
        check(real.mileageLabel == "12,860 km" && real.tripsText == "1,000")
        check(real.scoreText == "100" && real.scoreFrac == 1f)
        check(real.fuelLabel == "6.3 L/100km" && real.speedLabel == "63 km/h")
        check(real.month == null && real.year == null)
        val demo = projection(empty.copy(guest = true, score = 0.0))
        check(demo.mileageLabel == "12,860 km" && demo.tripsText == "1,024" && demo.scoreText == "92")

        val now = Instant.parse("2026-12-20T12:00:00Z").toEpochMilli()
        val zone = ZoneId.of("Asia/Shanghai")
        val week = DrivingSummaryPolicy.project(false, now, zone, 31, longArrayOf(now), doubleArrayOf(31.0))
        val realWeek = drivingPeriodPanel(0, week, real)
        check(realWeek.total == "31" && realWeek.bars.last() == 1f && realWeek.labels.size == 7)
        val realMonth = drivingPeriodPanel(1, week, real)
        val realYear = drivingPeriodPanel(2, week, real)
        check(realMonth.total == "—" && realMonth.bars.isEmpty() && realMonth.labels.isEmpty())
        check(realMonth.emptyNote == "暂无本月数据" && realYear.emptyNote == "暂无本年数据")
        check(drivingPeriodPanel(99, week, real) == realWeek)
        val guestWeek = DrivingSummaryPolicy.project(true, now, zone, null, longArrayOf(), doubleArrayOf())
        check(drivingPeriodPanel(1, guestWeek, demo).let { it.total == "1,024" && it.labels.first() == "W1" && it.bars[4] == 0.9f })
        check(drivingPeriodPanel(2, guestWeek, demo).let { it.total == "12,860" && it.labels.first() == "1月" && it.bars[3] == 0.85f })
    } finally { Locale.setDefault(previousLocale) }
    println("PASS overview: overview numbers, signed zero, format, week/month/year isolation, demo (${args.single()})")
}
