package com.hqzl.car

import java.util.Locale
import kotlin.math.roundToInt

internal data class VehicleDisplayInput(
    val guest: Boolean, val online: Boolean, val battery: Int?, val oil: Int?,
    val liters: Double?, val tireBar: Double?, val consumption: Double?,
    val officialRangeKm: Int? = null,
)

internal enum class VehicleDisplayStatus(val label: String) {
    NORMAL("正常"), LOW_BATTERY("亏电"), LOW_FUEL("低油"), OFFLINE("离线"), UNKNOWN("暂无车况"),
}

internal data class VehicleDisplay(
    val battery: Int?, val oil: Int?, val liters: Double?, val tire: Double?, val range: Int?,
    val status: VehicleDisplayStatus, val batteryFrac: Float, val oilFrac: Float, val rangeFrac: Float,
) {
    val batteryText get() = battery?.toString() ?: "—"
    val batteryPct get() = battery?.let { "$it%" } ?: "—"
    val batterySpaced get() = battery?.let { "$it %" } ?: "—"
    val batteryUnit get() = if (battery == null) "" else "%"
    val oilText get() = oil?.toString() ?: "—"
    val oilPct get() = oil?.let { "$it%" } ?: "—"
    val oilSpaced get() = oil?.let { "$it %" } ?: "—"
    val oilUnit get() = if (oil == null) "" else "%"
    val litersText get() = oneDecimal(liters)
    val oilValue get() = if (liters == null) oilText else litersText
    val oilDisplayUnit get() = when {
        liters == null -> oilUnit
        oil == null -> "L"
        else -> "L · $oilPct"
    }
    val tireText get() = oneDecimal(tire)
    val tireUnit get() = if (tire == null) "" else "bar"
    val tireLabel get() = if (tire == null) "—" else "$tireText bar"
    val rangeText get() = range?.let { String.format(Locale.US, "%,d", it) } ?: "—"
    val rangeUnit get() = if (range == null) "" else "km"
    val rangeLabel get() = if (range == null) "—" else "$rangeText km"

    private fun oneDecimal(value: Double?) = value?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
}

internal object VehicleDisplayPolicy {
    fun project(input: VehicleDisplayInput): VehicleDisplay {
        val w = try {
            RustAppCore.vehicleDisplay(input.guest, input.online,
                input.battery?.toDouble() ?: Double.NaN, input.oil?.toDouble() ?: Double.NaN,
                input.liters ?: Double.NaN, input.tireBar ?: Double.NaN, input.consumption ?: Double.NaN)
        } catch (_: LinkageError) { null }
        val base = fillMissing(w?.let(::decode) ?: fallback(input), input.guest)
        // 官方快照直接下发续航时原样显示，优先于按油量/油耗推算
        val official = input.officialRangeKm?.takeIf { !input.guest && it in 0..5000 }
        return if (official != null) base.copy(range = official, rangeFrac = (official / 600f).coerceIn(0f, 1f))
        else base
    }

    // 登录后不再用示例值补齐：官方缺字段/未同步时显示「—」，由页面顶部提示同步状态。
    private fun fillMissing(v: VehicleDisplay, guest: Boolean): VehicleDisplay = v

    private fun decode(w: DoubleArray): VehicleDisplay? {
        if (w.size != 9 || (0..4).any { !w[it].isNaN() && (!w[it].isFinite() || w[it] < 0) }
            || w[0] > 100.0 || w[1] > 100.0 || w[4] > Int.MAX_VALUE.toDouble()
            || (6..8).any { w[it] !in 0.0..1.0 }) return null
        val i = w[5].toInt()
        if (w[5] != i.toDouble()) return null
        val status = VehicleDisplayStatus.entries.getOrNull(i) ?: return null
        return VehicleDisplay(w[0].takeIf { it.isFinite() }?.toInt(), w[1].takeIf { it.isFinite() }?.toInt(),
            w[2].takeIf { it.isFinite() }, w[3].takeIf { it.isFinite() }, w[4].takeIf { it.isFinite() }?.toInt(),
            status, w[6].toFloat(), w[7].toFloat(), w[8].toFloat())
    }

    private fun fallback(i: VehicleDisplayInput): VehicleDisplay {
        val b = if (i.guest) null else i.battery?.takeIf { it in 0..100 }
        val o = if (i.guest) null else i.oil?.takeIf { it in 0..100 }
        val l = if (i.guest) null else i.liters?.takeIf { it.isFinite() && it >= 0.0 }?.let { if (it == 0.0) 0.0 else it }
        val t = if (i.guest) null else i.tireBar?.takeIf { it.isFinite() && it >= 0.0 }?.let { if (it == 0.0) 0.0 else it }
        val r = if (i.guest) null else i.consumption?.takeIf { it.isFinite() && it > 0.0 }?.let { f ->
            l?.let { (it / f * 100.0).takeIf { km -> km in 0.0..Int.MAX_VALUE.toDouble() }?.roundToInt() }
        }
        val status = when {
            i.guest -> VehicleDisplayStatus.UNKNOWN
            b != null && b < 20 -> VehicleDisplayStatus.LOW_BATTERY
            o != null && o < 15 -> VehicleDisplayStatus.LOW_FUEL
            !i.online -> VehicleDisplayStatus.OFFLINE
            b == null && o == null -> VehicleDisplayStatus.UNKNOWN
            else -> VehicleDisplayStatus.NORMAL
        }
        return VehicleDisplay(b, o, l, t, r, status,
            (b ?: 0) / 100f, (o ?: 0) / 100f, ((r ?: 0) / 600f).coerceIn(0f, 1f))
    }
}
