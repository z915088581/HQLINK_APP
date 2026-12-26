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
        return fillMissing(w?.let(::decode) ?: fallback(input))
    }

    // 登录后不补示例值：官方缺字段/未同步时显示「—」。
    private fun fillMissing(o: DrivingOverview): DrivingOverview = o

    private fun decode(w: DoubleArray): DrivingOverview? {
        if (w.size != 10 || w[9] !in 0.0..1.0
            || (0..8).any { !w[it].isNaN() && (!w[it].isFinite() || w[it] < 0.0) }
            || w[3] > 100.0 || listOf(0, 1, 2, 7, 8).any { w[it] > Int.MAX_VALUE.toDouble() }) return null
        fun get(i: Int): Double? = w[i].takeIf { it.isFinite() }
        return DrivingOverview(get(0)?.toInt(), get(1)?.toInt(), get(2)?.toInt(), get(3), get(4),
            get(5), get(6), get(7)?.toInt(), get(8)?.toInt(), w[9].toFloat())
    }

    private fun fallback(i: DrivingOverviewInput): DrivingOverview {
        if (i.guest) return DrivingOverview(null, null, null, null, null, null, null, null, null, 0f)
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
    if (!summary.guest) {
        val cloud = HqDrivePeriod.state
        val km = if (month) cloud.monthKm else cloud.yearKm
        if (km != null) return DrivingPeriodPanel(
            title, groupInt(km), emptyList(), emptyList(),
            if (month) "官方本月累计里程（仅汇总，无分段明细）" else "官方本年累计里程（仅汇总，无分段明细）",
        )
        val note = when {
            cloud.loading -> "正在同步官方${if (month) "本月" else "本年"}数据…"
            cloud.error != null -> cloud.error ?: "官方数据未同步"
            else -> if (month) "暂无本月数据" else "暂无本年数据"
        }
        return DrivingPeriodPanel(title, "—", emptyList(), emptyList(), note)
    }
    return if (month) {
        DrivingPeriodPanel(title, overview.monthText, listOf(0.55f, 0.42f, 0.78f, 0.66f, 0.9f, 0.3f, 0.58f),
            listOf("W1", "W2", "W3", "W4", "W5", "W6", "W7"))
    } else {
        DrivingPeriodPanel(title, overview.yearText, listOf(0.62f, 0.74f, 0.48f, 0.85f, 0.7f, 0.52f, 0.38f),
            listOf("1月", "2月", "3月", "4月", "5月", "6月", "7月"))
    }
}

private fun groupInt(v: Int) = String.format(Locale.US, "%,d", v)
