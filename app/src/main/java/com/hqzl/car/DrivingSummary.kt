package com.hqzl.car

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

internal data class DrivingSourceRow(val index: Int, val distanceKm: Int)

internal data class DrivingSummary(
    val guest: Boolean,
    val totalKm: Int?,
    val todayKm: Double?,
    val averageKm: Double?,
    val longestKm: Double?,
    val bars: List<Float>,
    val days: List<String>,
    val rows: List<DrivingSourceRow>,
) {
    val totalText: String get() = totalKm?.toString() ?: "—"
}

internal fun drivingKmLabel(km: Double?): String =
    km?.let { String.format(Locale.US, "%.1f km", it) } ?: "—"

internal object DrivingSummaryPolicy {
    private const val WEEK_MS = 604_800_000L
    private const val WIRE = 19
    private val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    private val demoBars = listOf(0.35f, 0.70f, 0.50f, 0.92f, 0.28f, 0.62f, 0.80f)

    fun project(
        guest: Boolean, now: Long, zone: ZoneId, supplied: Int?,
        times: LongArray, distances: DoubleArray,
    ): DrivingSummary {
        require(times.size == distances.size) { "Mismatched driving observations" }
        val date: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val first = date.minusDays(6)
        val bounds = LongArray(8) { first.plusDays(it.toLong()).atStartOfDay(zone).toInstant().toEpochMilli() }
        val days = List(7) { dayNames[first.plusDays(it.toLong()).dayOfWeek.value - 1] }
        val wire = try {
            RustAppCore.drivingSummary(guest, now, bounds, supplied?.toLong() ?: Long.MIN_VALUE, times, distances)
        } catch (_: LinkageError) { null }
        return fillMissing(wire?.let { decode(it, guest, days, times.size) }
            ?: fallback(guest, now, bounds, days, supplied, times, distances))
    }

    // 登录后不补示例周数据：无官方行程时保持空/「—」。
    private fun fillMissing(s: DrivingSummary): DrivingSummary = s

    private fun decode(w: DoubleArray, guest: Boolean, days: List<String>, count: Int): DrivingSummary? {
        if (w.size != WIRE || (0..3).any { !w[it].isNaN() && (!w[it].isFinite() || w[it] < 0) }
            || (4..10).any { w[it] !in 0.0..1.0 }) return null
        val rows = ArrayList<DrivingSourceRow>(4)
        for (j in 0..3) {
            val raw = w[11 + j]
            if (raw == -1.0) break
            val i = raw.toInt()
            val km = w[15 + j]
            if (i !in 0 until count || raw != i.toDouble() || km !in 0.0..Int.MAX_VALUE.toDouble()) return null
            rows += DrivingSourceRow(i, km.toInt())
        }
        return DrivingSummary(guest, w[0].takeIf { it.isFinite() }?.toInt(),
            w[1].takeIf { it.isFinite() }, w[2].takeIf { it.isFinite() }, w[3].takeIf { it.isFinite() },
            List(7) { w[4 + it].toFloat() }, days, rows)
    }

    private fun fallback(
        guest: Boolean, now: Long, bounds: LongArray, days: List<String>, supplied: Int?,
        times: LongArray, distances: DoubleArray,
    ): DrivingSummary {
        if (guest) return DrivingSummary(true, null, null, null, null, List(7) { 0.02f }, days, emptyList())
        var recent = 0.0
        var hasRecent = false
        var today: Double? = null
        var longest: Double? = null
        val buckets = DoubleArray(7)
        val rows = ArrayList<DrivingSourceRow>(4)
        val since = if (now < Long.MIN_VALUE + WEEK_MS) Long.MIN_VALUE else now - WEEK_MS
        for (i in times.indices) {
            val t = times[i]
            val km = distances[i]
            if (t <= 0 || t > now || km !in 0.0..Int.MAX_VALUE.toDouble()) continue
            if (t > since) { recent += km; hasRecent = true }
            if (t >= bounds[6]) today = (today ?: 0.0) + km
            longest = maxOf(longest ?: km, km)
            for (day in buckets.indices) {
                if (t >= bounds[day] && t < bounds[day + 1]) {
                    buckets[day] += km
                    break
                }
            }
            if (rows.size < 4) rows += DrivingSourceRow(i, km.roundToInt())
        }
        val max = buckets.maxOrNull() ?: 0.0
        val total = supplied?.takeIf { it >= 0 } ?: if (hasRecent) recent.roundToInt() else null
        val bars = if (max <= 0.0) List(7) { 0.02f }
            else buckets.map { (it / max).toFloat().coerceIn(0.06f, 1f) }
        return DrivingSummary(false, total, today, total?.div(7.0), longest, bars, days, rows)
    }
}
