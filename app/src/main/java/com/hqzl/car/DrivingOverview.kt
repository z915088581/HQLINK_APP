package com.hqzl.car

import java.util.Locale
import kotlin.math.roundToInt

internal data class DrivingOverviewInput(
    val guest: Boolean, val mileage: Int?, val activeDays: Int?, val trips: Int?,
    val score: Double?, val fuel: Double?, val speed: Double?,
)

internal data class DrivingOverview(
    val mileage: Int?, val activeDays: Int?, val trips: Int?, val score: Double?,
    val fuel: Double?, val speed: Double?, val electricity: Double?, val month: Int?, val year: Int?,
    val scoreFrac: Float,
) {
    val mileageText get() = group(mileage)
    val mileageLabel get() = if (mileage == null) "—" else "$mileageText km"
    val tripsText get() = group(trips)
    val scoreText get() = decimal(score, "%.0f")
    val fuelText get() = decimal(fuel, "%.1f")
    val fuelLabel get() = if (fuel == null) "—" else "$fuelText L/100km"
    val speedText get() = decimal(speed, "%.0f")
    val speedLabel get() = if (speed == null) "—" else "$speedText km/h"
    val electricText get() = decimal(electricity, "%.1f")
    val electricLabel get() = if (electricity == null) "—" else "$electricText kWh/100km"
    val monthText get() = group(month)
    val yearText get() = group(year)

    private fun group(v: Int?) = v?.let { String.format(Locale.US, "%,d", it) } ?: "—"
    private fun decimal(v: Double?, fmt: String) = v?.let { String.format(Locale.US, fmt, it) } ?: "—"
}

internal object DrivingOverviewPolicy {
    fun project(input: DrivingOverviewInput): DrivingOverview {
        val w = try {
            RustAppCore.drivingOverview(input.guest, input.mileage?.toDouble() ?: Double.NaN,
                input.activeDays?.toDouble() ?: Double.NaN, input.trips?.toDouble() ?: Double.NaN,
                input.score ?: Double.NaN, input.fuel ?: Double.NaN, input.speed ?: Double.NaN)
        } catch (_: LinkageError) { null }
        return w?.let(::decode) ?: fallback(input)
    }

    private fun decode(w: DoubleArray): DrivingOverview? {
        if (w.size != 10 || w[9] !in 0.0..1.0
            || (0..8).any { !w[it].isNaN() && (!w[it].isFinite() || w[it] < 0.0) }
            || w[3] > 100.0 || listOf(0, 1, 2, 7, 8).any { w[it] > Int.MAX_VALUE.toDouble() }) return null
        fun get(i: Int): Double? = w[i].takeIf { it.isFinite() }
        return DrivingOverview(get(0)?.toInt(), get(1)?.toInt(), get(2)?.toInt(), get(3), get(4),
            get(5), get(6), get(7)?.toInt(), get(8)?.toInt(), w[9].toFloat())
    }

    private fun fallback(i: DrivingOverviewInput): DrivingOverview {
        if (i.guest) return DrivingOverview(12860, 128, 1024, 92.0, 6.8, 32.0, 14.2, 1024, 12860, 0.92f)
        val score = i.score?.takeIf { it in 0.0..100.0 }?.let { if (it == 0.0) 0.0 else it }
        return DrivingOverview(i.mileage?.takeIf { it >= 0 }, i.activeDays?.takeIf { it >= 0 },
            i.trips?.takeIf { it >= 0 }, score, magnitude(i.fuel), magnitude(i.speed), null, null, null,
            (score?.roundToInt() ?: 0) / 100f)
    }

    private fun magnitude(value: Double?) = value?.takeIf { it.isFinite() && it >= 0.0 }?.let { if (it == 0.0) 0.0 else it }
}

internal data class DrivingPeriodPanel(
    val title: String, val total: String, val bars: List<Float>, val labels: List<String>, val emptyNote: String? = null,
)

internal fun drivingPeriodPanel(period: Int, summary: DrivingSummary, overview: DrivingOverview): DrivingPeriodPanel {
    val month = period == 1
    if (!month && period != 2) return DrivingPeriodPanel("本周里程", summary.totalText, summary.bars, summary.days)
    val title = if (month) "本月里程" else "本年里程"
    if (!summary.guest) return DrivingPeriodPanel(
        title, "—", emptyList(), emptyList(), if (month) "暂无本月分段数据" else "暂无本年分段数据")
    return if (month) {
        DrivingPeriodPanel(title, overview.monthText, listOf(0.55f, 0.42f, 0.78f, 0.66f, 0.9f, 0.3f, 0.58f),
            listOf("W1", "W2", "W3", "W4", "W5", "W6", "W7"))
    } else {
        DrivingPeriodPanel(title, overview.yearText, listOf(0.62f, 0.74f, 0.48f, 0.85f, 0.7f, 0.52f, 0.38f),
            listOf("1月", "2月", "3月", "4月", "5月", "6月", "7月"))
    }
}
