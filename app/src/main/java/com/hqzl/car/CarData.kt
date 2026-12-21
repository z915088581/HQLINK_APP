package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/* ============================================================
   真实车况数据层
   - 登录后从红旗官方接口拉取：车辆信息 / 车况快照 / 车辆位置(逆地理) /
     驾驶统计 / 驾驶报告 / 本周汇总 / 最近行程
   - 未登录（游客）时保持原有本地演示数据，配合「关于」页的模拟数据提示
   ============================================================ */

object HqCar {
    private val main = Handler(Looper.getMainLooper())
    private val emptyView = VehicleReadView()
    private var publishedView by mutableStateOf(emptyView)
    private val readView get() = publishedView.takeIf { it.scope === HqAccount.vehicleScope } ?: emptyView
    private val repository = VehicleRepository { publishedView = it }
    private val transport = VehicleReadTransport(repository)
    private val current get() = readView.data

    internal fun accountChanged(scope: Any?) {
        if (Looper.myLooper() == main.looper) repository.scopeChanged(scope)
        else main.post { repository.scopeChanged(HqAccount.vehicleScope) }
    }

    fun sync(ctx: Context, force: Boolean = false) = transport.sync(AndroidVehicleReadIo(ctx.applicationContext, main), force)

    val loading get() = readView.status == VehicleRefresh.Status.LOADING
    internal val syncNotice get() = if (isGuest) null else readView.notice
    internal val canRetrySync get() = !isGuest &&
        (readView.status == VehicleRefresh.Status.FAILED || readView.status == VehicleRefresh.Status.PARTIAL)
    private val modelFull get() = current.profile?.modelFull.orEmpty()
    val seriesName get() = current.profile?.seriesName.orEmpty()
    val yearTrim get() = current.profile?.yearTrim.orEmpty()
    private val plate get() = current.profile?.plate.orEmpty()
    private val vin get() = (current.profile?.vin ?: current.resolvedVin).orEmpty()
    private val online get() = current.telemetry?.online
    private val mileage get() = current.telemetry?.mileage
    private val battery get() = current.telemetry?.battery
    private val oilPct get() = current.telemetry?.oilPct
    private val oilLiters get() = current.telemetry?.oilLiters
    private val tireAvg get() = current.telemetry?.tireAvg
    private val telemetryUpdatedAtMs get() = current.telemetry?.telemetryUpdatedAtMs
    private val locTitle get() = current.address?.title.orEmpty()
    private val locAddr get() = current.address?.addr ?: current.location?.addr.orEmpty()
    private val locFull get() = current.address?.full ?: current.location?.addr.orEmpty()
    private val locPill get() = current.address?.pill ?: current.location?.addr.orEmpty()
    private val activeDays get() = current.stats?.activeDays
    private val score get() = current.history?.score
    private val weekKm get() = current.week?.weekKm
    private val totalTrips get() = current.history?.totalTrips
    private val avgFuel get() = current.avgFuel
    private val avgSpeed get() = current.avgSpeed
    private val trips get() = current.trips.orEmpty()
    private val tripPlaces get() = current.tripPlaces
    private val isGuest get() = !HqAccount.loggedIn

    /* ---------------- 展示属性（未登录 = 原演示值，登录 = 真实值/—） ---------------- */
    val modelLine: String get() = if (isGuest) "红旗 H5 · 2019 智联享动版" else modelFull.ifEmpty { if (loading) "加载中…" else "—" }
    val seriesShort: String get() = if (isGuest) "H5" else seriesName.replace("红旗", "").trim().ifEmpty { if (loading) "…" else "—" }
    val brandSeries: String get() = if (isGuest) "红旗 H5" else seriesName.ifEmpty { if (loading) "加载中…" else "—" }
    val yearLine: String get() = if (isGuest) "2019 智联版" else yearTrim.ifEmpty { if (loading) "加载中…" else "—" }
    val shortModel: String get() = if (isGuest) "H5 · 2019" else listOf(seriesShort, yearTrim.substringBefore(" ")).filter { it.isNotEmpty() && it != "—" }.joinToString(" · ").ifEmpty { if (loading) "加载中…" else "—" }
    val carName: String get() = if (isGuest) "体验·H5" else plate.ifEmpty { if (loading) "加载中…" else "—" }
    val plateRaw: String get() = if (isGuest) "皖E·8H520" else plate.ifEmpty { "—" }
    val vinText: String get() = if (isGuest) "L••••••••••••1234" else vin.ifEmpty { "—" }
    val onlineText: String get() = when {
        isGuest || online == true -> "车辆在线"
        online == false -> "车辆离线"
        else -> "车辆状态未知"
    }
    val onlineShort: String get() = when {
        isGuest || online == true -> "在线"
        online == false -> "离线"
        else -> "未知"
    }
    val onlineColorGreen: Boolean get() = isGuest || online == true

    @Volatile private var overviewCache: Pair<DrivingOverviewInput, DrivingOverview>? = null

    internal fun overview(): DrivingOverview {
        val input = if (isGuest) DrivingOverviewInput(true, null, null, null, null, null, null)
            else DrivingOverviewInput(false, mileage, activeDays, totalTrips, score, avgFuel, avgSpeed)
        val cached = overviewCache
        if (cached != null && cached.first == input) return cached.second
        return DrivingOverviewPolicy.project(input).also { overviewCache = input to it }
    }

    val mileageText: String get() = overview().mileageText
    val mileageKm: String get() = overview().mileageLabel
    val mileageInt: Int get() = overview().mileage ?: 0
    @Volatile private var displayCache: Pair<VehicleDisplayInput, VehicleDisplay>? = null

    private fun vehicleDisplay(): VehicleDisplay {
        val guest = isGuest
        val input = if (guest) VehicleDisplayInput(true, true, null, null, null, null, null)
            else VehicleDisplayInput(false, online != false, battery, oilPct, oilLiters, tireAvg, avgFuel)
        val cached = displayCache
        if (cached != null && cached.first == input) return cached.second
        return VehicleDisplayPolicy.project(input).also { displayCache = input to it }
    }

    val batteryInt: Int get() = vehicleDisplay().battery ?: 0
    val batteryText: String get() = vehicleDisplay().batteryText
    val batteryPct: String get() = vehicleDisplay().batteryPct
    val batteryPctSpaced: String get() = vehicleDisplay().batterySpaced
    val batteryUnit: String get() = vehicleDisplay().batteryUnit
    val batteryFrac: Float get() = vehicleDisplay().batteryFrac
    val oilPctInt: Int get() = vehicleDisplay().oil ?: 0
    val oilPctText: String get() = vehicleDisplay().oilText
    val oilPctPct: String get() = vehicleDisplay().oilPct
    val oilPctUnit: String get() = vehicleDisplay().oilUnit
    val oilPctFrac: Float get() = vehicleDisplay().oilFrac
    val oilDisplayValue: String get() = vehicleDisplay().oilValue
    val oilComboUnit: String get() = vehicleDisplay().oilDisplayUnit
    val oilPctDash: String get() = vehicleDisplay().oilSpaced
    val tireText: String get() = vehicleDisplay().tireText
    val tireUnit: String get() = vehicleDisplay().tireUnit
    val tireBar: String get() = vehicleDisplay().tireLabel
    val rangeText: String get() = vehicleDisplay().rangeText
    val rangeUnit: String get() = vehicleDisplay().rangeUnit
    val rangeKm: String get() = vehicleDisplay().rangeLabel
    val rangeFrac: Float get() = vehicleDisplay().rangeFrac
    val rangeInt: Int get() = vehicleDisplay().range ?: 0

    val locLine: String get() = if (isGuest) "北京市朝阳区 · 红旗体验中心" else locAddr.ifEmpty { if (loading) "定位中…" else "暂无车辆位置" }
    private fun telemetryTime() = TelemetryTimePolicy.update(isGuest, telemetryUpdatedAtMs, loading)
    val dataTimeLine: String get() = telemetryTime().line
    val locPillText: String get() = if (isGuest) "北京 · 朝阳" else locPill.ifEmpty { if (loading) "定位中…" else "车辆位置" }
    val locName: String get() = if (isGuest) "北京市朝阳区 · 红旗体验中心" else locTitle.ifEmpty { if (loading) "定位中…" else "—" }
    val locFullText: String get() = if (isGuest) "北京市朝阳区金盏路 红旗体验中心" else locFull.ifEmpty { locAddr.ifEmpty { "—" } }
    val locCoord: String get() = if (isGuest) "39.9962, 116.4820" else
        current.location?.let { String.format(Locale.US, "%.4f, %.4f", it.lat, it.lng) } ?: "—"

    val daysInt: Int get() = overview().activeDays ?: 0
    val daysText: String get() = overview().activeDays?.toString() ?: "—"
    val weekKmInt: Int get() = driving().totalKm ?: 0
    val weekKmText: String get() = driving().totalText
    val weekKmLine: String get() = if (weekKmText == "—") "本周里程暂无" else "本周 $weekKmText km"
    val totalTripsText: String get() = overview().tripsText
    val scoreText: String get() = overview().scoreText
    val scoreFrac: Float get() = overview().scoreFrac
    val fuelAvgText: String get() = overview().fuelText
    val fuelAvgLine: String get() = overview().fuelLabel
    val avgSpeedText: String get() = overview().speedText
    val elecAvgText: String get() = overview().electricText
    val carbonText: String get() = if (isGuest) "86" else "—"
    internal fun serviceDisplay(): ServiceDisplay = ServiceDisplayPolicy.resolve(isGuest)
    val maintLeftText: String get() = serviceDisplay().remainingText
    val maintLine: String get() = serviceDisplay().remainingLine
    val maintDistLine: String get() = serviceDisplay().distanceLine
    val oilLifeText: String get() = serviceDisplay().oilText
    val oilLifePct: String get() = serviceDisplay().oilLabel
    val carHealth: String get() = vehicleDisplay().status.label
    val carHealthGood: String get() = vehicleDisplay().status.let {
        if (it == VehicleDisplayStatus.NORMAL) "良好" else it.label
    }
    val tempText: String get() = if (isGuest) "-3" else "—"
    val cabinTempText: String get() = if (isGuest) "24" else "—"
    val outsideTempText: String get() = if (isGuest) "18" else "—"
    val healthNote: String get() = if (isGuest) "3 项正常 · 1 项提醒" else syncNotice ?: if (loading) "正在同步车况…" else if (vehicleDisplay().status == VehicleDisplayStatus.UNKNOWN) "暂无车况数据" else "车况已同步"
    val scoreComment: String get() = if (isGuest) "急加速 1 次 · 急刹 0 次 · 夜间 2 次" else if (overview().speed != null) "平均车速 ${overview().speedLabel}" else "暂无驾驶行为明细"
    val totalKmLine: String get() = mileageKm
    val updateTag: String get() = telemetryTime().tag
    val nowPeriod: String get() = if (isGuest) "近 7 天" else "本周"

    /* ---------------- 行程辅助 ---------------- */
    fun placeOf(key: String?): String {
        if (key == null) return "未记录位置"
        return tripPlaces[key] ?: "解析中…"
    }

    internal class DriveSnapshot(val summary: DrivingSummary, val source: List<HqTrip>, val zone: ZoneId)
    private data class DriveCache(
        val guest: Boolean, val second: Long, val supplied: Int?,
        val result: DriveSnapshot,
    )

    @Volatile private var driveCache: DriveCache? = null

    internal fun driveSnapshot(): DriveSnapshot {
        val guest = isGuest
        val source = if (guest) emptyList() else trips
        val supplied = if (guest) null else weekKm
        val now = System.currentTimeMillis()
        val second = now / 1000
        val zone = ZoneId.systemDefault()
        val cached = driveCache
        if (cached != null && cached.guest == guest && cached.second == second && cached.result.zone == zone
            && cached.supplied == supplied && cached.result.source === source) return cached.result
        return DriveSnapshot(
            DrivingSummaryPolicy.project(guest, now, zone, supplied,
                LongArray(source.size) { source[it].startTime },
                DoubleArray(source.size) { source[it].km }),
            source, zone,
        ).also { driveCache = DriveCache(guest, second, supplied, it) }
    }

    internal fun driving(): DrivingSummary = driveSnapshot().summary
    val weekBars: List<Float> get() = driving().bars
    val weekDaysLabel: List<String> get() = driving().days
    val todayKm: Double get() = driving().todayKm ?: 0.0
    val weekAvgKm: Double get() = driving().averageKm ?: 0.0

    internal fun tripRows(snapshot: DriveSnapshot): List<Pair<String, String>> {
        if (snapshot.summary.guest) return listOf(
            "12-19  北京 → 天津" to "138 km",
            "12-18  朝阳 → 海淀" to "16 km",
            "12-16  望京 → 顺义" to "31 km",
            "12-14  市区通勤" to "24 km"
        )
        return snapshot.summary.rows.map { row ->
            val t = snapshot.source[row.index]
            val md = TelemetryTimePolicy.tripDate(t.startTime, snapshot.zone)
            "$md  ${placeOf(t.startKey)} → ${placeOf(t.endKey)}" to "${row.distanceKm} km"
        }.ifEmpty { listOf("暂无历史行程" to "—") }
    }

    val healthRows: List<Pair<String, String>> get() = if (isGuest) listOf(
        "车辆状态" to "正常", "胎压" to "2.4 bar", "下次保养" to "4,300 km 后"
    ) else listOf(
        "车辆状态" to carHealth, "胎压" to tireBar, "下次保养" to "暂无数据"
    )

    val archiveRows: List<Pair<String, String>> get() = readView.archiveRows(isGuest)

    val storeRows: List<Pair<String, String>> get() = if (serviceDisplay().guest) listOf(
        "门店" to "红旗体验中心（望京店）",
        "地址" to "北京市朝阳区望京街 10 号",
        "距离" to "2.3 km",
        "营业时间" to "09:00 – 18:00"
    ) else listOf(
        "车辆位置" to locFullText,
        // onlineTime comes from the telemetry response, not the location response.
        "车况更新时间" to (TelemetryTimePolicy.update(false, telemetryUpdatedAtMs, loading).timestamp ?: "—"),
        "经纬度" to locCoord,
        "附近门店" to "暂未接入"
    )

    private fun fmtInt(n: Int): String = String.format(Locale.US, "%,d", n)
    fun fmtIntPub(n: Int): String = fmtInt(n)
}

/* ---------------- 系统时钟（分钟级刷新，所有主题共用） ---------------- */
@Composable
fun rememberNow(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val ms = 60000L - (System.currentTimeMillis() % 60000L)
            delay(ms + 30L)
            now = LocalDateTime.now()
        }
    }
    return now
}
