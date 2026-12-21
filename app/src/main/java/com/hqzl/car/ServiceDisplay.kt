package com.hqzl.car

import java.time.DateTimeException
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

internal data class ServiceDisplay(
    val guest: Boolean,
    val remainingKm: Int?,
    val oilLifePercent: Int?,
    val progressPercent: Int?,
    val dueMonth: YearMonth?,
    val cabinFilterKm: Int?,
    val planRows: List<Pair<String, String>>,
    val recordRows: List<Pair<String, String>>,
) {
    val remainingText get() = remainingKm?.let(::group) ?: "—"
    val remainingLine get() = remainingKm?.let { "剩余 ${group(it)} km" } ?: "暂无保养数据"
    val distanceLine get() = remainingKm?.let { "距下次保养 ${group(it)} km" } ?: "保养数据暂无"
    val oilText get() = oilLifePercent?.toString() ?: "—"
    val oilLabel get() = oilLifePercent?.let { "$it%" } ?: "—"
    val oilSpaced get() = oilLifePercent?.let { "$it %" } ?: "—"
    val oilUnit get() = if (oilLifePercent != null) "%" else ""
    val oilFraction get() = (oilLifePercent ?: 0) / 100f
    val planFraction get() = progressPercent?.div(100f)
    val completionNote get() = dueMonth?.let { "预计 $it 前完成" } ?: "保养数据暂未接入云端"
    val cabinFilterLine get() = cabinFilterKm?.let { "剩余 ${group(it)} km" } ?: "—"
    val planNote get() = if (guest) "游客演示 · 非实车保养数据" else "暂无车辆保养数据"
    val recordsNote get() = if (guest) "游客演示 · 非真实服务记录" else "服务记录暂未接入"
    val storeNote get() = if (guest) "游客演示 · 非实时门店信息" else "附近门店暂未接入，下方仅显示车辆位置"
    private fun group(v: Int) = String.format(Locale.US, "%,d", v)
}

internal object ServiceDisplayPolicy {
    private val items = listOf("机油机滤", "空气滤芯", "空调滤芯", "刹车油", "轮胎换位")
    private val status = listOf("暂无数据", "待保养", "已更换", "正常")
    private val kinds = listOf("基础保养", "首保", "轮胎动平衡", "购车交付检查")
    private val absent = intArrayOf(1, -1, -1, -1, -1, -1, 0, 0, 0, 0, 0, 0)
    private val guestFixture = intArrayOf(1, 4300, 72, 32, 202703, 1200, 1, 2, 1, 3, 3, 4,
        20260612, 0, 480, 20251202, 1, 0, 20250820, 2, 120, 20250318, 3, 0)

    // These built-in views have no real service feed; resolve at most once per mode.
    private val guest by lazy { load(true) }
    private val unavailable by lazy { load(false) }
    fun resolve(demo: Boolean): ServiceDisplay = if (demo) guest else unavailable

    private fun load(demo: Boolean): ServiceDisplay {
        val rows = try { RustAppCore.serviceDisplay(demo) } catch (_: LinkageError) { null }
        return rows?.let { decode(demo, it) } ?: requireNotNull(decode(demo, if (demo) guestFixture else absent))
    }

    internal fun decode(demo: Boolean, wire: IntArray): ServiceDisplay? {
        if (wire.size < 12 || wire[0] != 1 || wire[11] !in 0..4 || wire.size != 12 + wire[11] * 3) return null
        // Safety invariant: even an incompatible native library cannot publish example values as real.
        if (!demo && !wire.contentEquals(absent)) return null
        if ((6..10).any { wire[it] !in status.indices } || wire[2] !in -1..100 || wire[3] !in -1..100) return null
        val m = try { wire[4].takeIf { it >= 0 }?.let { YearMonth.of(it / 100, it % 100) } }
            catch (_: DateTimeException) { return null }
        val records = ArrayList<Pair<String, String>>(wire[11])
        for (row in 0 until wire[11]) {
            val ix = 12 + row * 3
            val day = wire[ix]
            val date = try { LocalDate.of(day / 10000, day / 100 % 100, day % 100) }
                catch (_: DateTimeException) { return null }
            val name = kinds.getOrNull(wire[ix + 1]) ?: return null
            val price = wire[ix + 2].takeIf { it >= 0 } ?: return null
            records += "$date · $name" to "￥$price"
        }
        return ServiceDisplay(demo, wire[1].takeIf { it >= 0 }, wire[2].takeIf { it >= 0 },
            wire[3].takeIf { it >= 0 }, m, wire[5].takeIf { it >= 0 },
            items.mapIndexed { i, name -> name to status[wire[6 + i]] },
            records.ifEmpty { listOf("暂无服务记录" to "—") })
    }
}
