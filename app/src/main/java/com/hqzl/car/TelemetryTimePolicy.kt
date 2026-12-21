package com.hqzl.car

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

internal data class TelemetryUpdateText(val line: String, val tag: String, val timestamp: String?)

internal object TelemetryTimePolicy {
    // Wire ids mirrored in clock_display.rs. Only calendar fields cross JNI.
    private const val MISSING = 0
    private const val LOADING = 1
    private const val GUEST = 2
    private const val UPDATED = 3

    fun update(
        guest: Boolean, updatedAtMs: Long?, loading: Boolean, zone: ZoneId = ZoneId.systemDefault(),
    ): TelemetryUpdateText {
        val state = when {
            guest -> GUEST
            updatedAtMs != null -> UPDATED
            loading -> LOADING
            else -> MISSING
        }
        val time = updatedAtMs?.takeIf { state == UPDATED }?.let { Instant.ofEpochMilli(it).atZone(zone) }
        val wire = try {
            RustAppCore.telemetryTimeDisplay(state, time?.year ?: 0, time?.monthValue ?: 0,
                time?.dayOfMonth ?: 0, time?.hour ?: 0, time?.minute ?: 0)
        } catch (_: LinkageError) {
            null
        }
        if (wire?.size == 3) return TelemetryUpdateText(wire[0], wire[1], wire[2].ifEmpty { null })

        return when {
            state == GUEST -> updatedText("2026/12/20 03:25", "12-20")
            time != null -> updatedText(
                String.format(Locale.US, "%04d/%02d/%02d %02d:%02d",
                    time.year, time.monthValue, time.dayOfMonth, time.hour, time.minute),
                monthDay(time.monthValue, time.dayOfMonth),
            )
            state == LOADING -> TelemetryUpdateText("正在同步车辆数据…", "同步中", null)
            else -> TelemetryUpdateText("车辆数据尚未同步", "未同步", null)
        }
    }

    fun tripDate(epochMs: Long, zone: ZoneId): String {
        val day = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
        return try {
            RustAppCore.telemetryTripDate(day.year, day.monthValue, day.dayOfMonth)
        } catch (_: LinkageError) {
            null
        } ?: monthDay(day.monthValue, day.dayOfMonth)
    }

    private fun updatedText(timestamp: String, date: String) =
        TelemetryUpdateText("车辆数据更新于 $timestamp", "$date 更新", timestamp)

    private fun monthDay(month: Int, day: Int) = String.format(Locale.US, "%02d-%02d", month, day)
}
