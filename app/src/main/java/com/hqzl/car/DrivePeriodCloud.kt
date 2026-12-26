package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal data class DrivePeriodCloudState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val monthKm: Int? = null,
    val yearKm: Int? = null,
    val monthAvgSpeed: Double? = null,
    val yearAvgSpeed: Double? = null,
    val monthAvgFuel: Double? = null,
    val yearAvgFuel: Double? = null,
    val error: String? = null,
    val updatedAt: Long = 0L,
)

/** 官方本月 / 本年驾驶汇总：getMonthDriveInfos / getYearDriveInfos（与周汇总同一结构）。 */
internal object HqDrivePeriod {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var inFlightFor: String = ""

    var state by mutableStateOf(DrivePeriodCloudState())
        private set

    fun refresh(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            inFlightFor = ""
            if (state != DrivePeriodCloudState()) state = DrivePeriodCloudState()
            return
        }
        val vin = Api.vin(app)
        if (vin.isEmpty()) return
        if (!force && state.loaded && System.currentTimeMillis() - state.updatedAt in 0..5 * 60 * 1000L) return
        if (inFlightFor == vin) return
        inFlightFor = vin
        state = state.copy(loading = true, error = null)
        val lock = Any()
        val pending = intArrayOf(2)
        var month: VehicleResponseParser.DriveWeek? = null
        var year: VehicleResponseParser.DriveWeek? = null
        var failure: String? = null
        fun done() {
            val result: DrivePeriodCloudState
            synchronized(lock) {
                if (--pending[0] > 0) return
                result = DrivePeriodCloudState(
                    loading = false,
                    loaded = month != null || year != null || state.loaded,
                    monthKm = month?.weekKm ?: state.monthKm,
                    yearKm = year?.weekKm ?: state.yearKm,
                    monthAvgSpeed = month?.avgSpeed ?: state.monthAvgSpeed,
                    yearAvgSpeed = year?.avgSpeed ?: state.yearAvgSpeed,
                    monthAvgFuel = month?.avgFuel ?: state.monthAvgFuel,
                    yearAvgFuel = year?.avgFuel ?: state.yearAvgFuel,
                    error = if (month == null && year == null) failure ?: "月度/年度汇总同步失败" else null,
                    updatedAt = if (month != null || year != null) System.currentTimeMillis() else state.updatedAt,
                )
            }
            inFlightFor = ""
            main.post {
                if (Api.token(app).isNotEmpty()) state = result
            }
        }
        Api.driveSummary(app, "month") { r ->
            synchronized(lock) {
                if (r.ok && r.body.orEmpty().isNotEmpty()) {
                    VehicleResponseParser.parseWeek(r.body)?.let { month = it }
                } else if (failure == null) failure = if (r.sessionExpired) "登录已过期，请重新登录" else "本月数据未同步"
            }
            done()
        }
        Api.driveSummary(app, "year") { r ->
            synchronized(lock) {
                if (r.ok && r.body.orEmpty().isNotEmpty()) {
                    VehicleResponseParser.parseWeek(r.body)?.let { year = it }
                } else if (failure == null) failure = if (r.sessionExpired) "登录已过期，请重新登录" else "本年数据未同步"
            }
            done()
        }
    }
}