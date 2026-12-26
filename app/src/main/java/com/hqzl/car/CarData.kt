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
        (readView.status == VehicleRefresh.Status.FAILED || readView.status == VehicleRefresh.Status.PARTIAL ||
            readView.canRetryTripPlaces)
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
    private val directRangeKm get() = current.telemetry?.rangeKm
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
    private val isGuest get() = !HqAccount.loggedIn

    /* ---------------- 展示属性（未登录 = 未同步占位，不展示演示/写死数据） ---------------- */
    val modelLine: String get() = if (isGuest) "—" else modelFull.ifEmpty { if (loading) "加载中…" else "—" }
    val seriesShort: String get() = if (isGuest) "—" else seriesName.replace("红旗", "").trim().ifEmpty { if (loading) "…" else "—" }
    val brandSeries: String get() = if (isGuest) "—" else seriesName.ifEmpty { if (loading) "加载中…" else "—" }
    val yearLine: String get() = if (isGuest) "—" else yearTrim.ifEmpty { if (loading) "加载中…" else "—" }
    val shortModel: String get() = if (isGuest) "—" else listOf(seriesShort, yearTrim.substringBefore(" ")).filter { it.isNotEmpty() && it != "—" }.joinToString(" · ").ifEmpty { if (loading) "加载中…" else "—" }
    val carName: String get() = if (isGuest) "未登录" else plate.ifEmpty { if (loading) "加载中…" else "—" }
    val plateRaw: String get() = if (isGuest) "—" else plate.ifEmpty { "—" }
    val vinText: String get() = if (isGuest) "—" else vin.ifEmpty { "—" }
    val onlineText: String get() = when (online) {
        true -> "车辆在线"
        false -> "车辆离线"
        null -> if (isGuest) "未登录" else "在线状态未上报"
    }
    val onlineShort: String get() = when (online) {
        true -> "在线"
        false -> "离线"
        null -> if (isGuest) "—" else "—"
    }
    val onlineColorGreen: Boolean get() = if (isGuest) false else online == true

    @Volatile private var overviewCache: Pair<DrivingOverviewInput, DrivingOverview>? = null

    internal fun overview(): DrivingOverview {
        val input = if (isGuest) DrivingOverviewInput(false, null, null, null, null, null, null)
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
        val input = if (guest) VehicleDisplayInput(false, false, null, null, null, null, null, null)
            else VehicleDisplayInput(false, online != false, battery, oilPct, oilLiters, tireAvg, avgFuel, directRangeKm)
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
    val tireFrac: Float get() = tireText.toFloatOrNull()?.let { (it / 3f).coerceIn(0f, 1f) } ?: 0f
    val rangeText: String get() = vehicleDisplay().rangeText
    val rangeUnit: String get() = vehicleDisplay().rangeUnit
    val rangeKm: String get() = vehicleDisplay().rangeLabel
    val rangeFrac: Float get() = vehicleDisplay().rangeFrac
    val rangeInt: Int get() = vehicleDisplay().range ?: 0

    val locLine: String get() = if (isGuest) "未登录 · 登录后同步车辆位置" else locAddr.ifEmpty { if (loading) "定位中…" else "—" }
    private fun telemetryTime() = TelemetryTimePolicy.update(isGuest, telemetryUpdatedAtMs, loading)
    val dataTimeLine: String get() = telemetryTime().let { if (it.timestamp == null && !loading) "未同步" else it.line }
    val locPillText: String get() = if (isGuest) "未登录" else locPill.ifEmpty { if (loading) "定位中…" else "—" }
    val locName: String get() = if (isGuest) "登录后同步车辆位置" else locTitle.ifEmpty { if (loading) "定位中…" else "—" }
    val locFullText: String get() = if (isGuest) "登录后同步红旗官方车辆位置" else locFull.ifEmpty { locAddr.ifEmpty { if (loading) "定位中…" else "—" } }
    val locCoord: String get() = if (isGuest) "—" else
        current.location?.let { String.format(Locale.US, "%.4f, %.4f", it.lat, it.lng) } ?: "—"
    internal val locAdcode: String get() = if (isGuest) "" else current.address?.adcode.orEmpty()

    /** 仅真实同步到的位置/地址（不包含北京示例兜底），用于匹配官方门店城市。 */
    internal val realLocHints: String get() = if (isGuest) "" else listOf(
        locTitle, locFull, locAddr, locPill, current.location?.addr.orEmpty(),
    ).filter { it.isNotBlank() }.distinct().joinToString(" ")

    internal val locLatLng: Pair<Double, Double>? get() = if (isGuest) null else
        current.location?.let { it.lat to it.lng }

    /* ---------------- 官方快照车控状态（未登录用演示） ---------------- */
    private val snap get() = current.telemetry
    val locked: Boolean? get() = if (isGuest) null else snap?.locked
    val doorsOpen: Boolean? get() = if (isGuest) null else snap?.doorsOpen
    val doorLF: Boolean? get() = if (isGuest) null else snap?.doorLF
    val doorRF: Boolean? get() = if (isGuest) null else snap?.doorRF
    val doorLR: Boolean? get() = if (isGuest) null else snap?.doorLR
    val doorRR: Boolean? get() = if (isGuest) null else snap?.doorRR
    val windowsOpen: Boolean? get() = if (isGuest) null else snap?.windowsOpen
    val sunroofOpen: Boolean? get() = if (isGuest) null else snap?.sunroofOpen
    val trunkOpen: Boolean? get() = if (isGuest) null else snap?.trunkOpen
    val engineOn: Boolean? get() = if (isGuest) null else snap?.engineOn
    val acOn: Boolean? get() = if (isGuest) null else snap?.acOn
    val hostHeat: Boolean? get() = if (isGuest) null else snap?.hostHeat
    val viceHeat: Boolean? get() = if (isGuest) null else snap?.viceHeat
    val driverVent: Boolean? get() = if (isGuest) null else snap?.driverVent
    val passengerVent: Boolean? get() = if (isGuest) null else snap?.passengerVent
    val mirrorHeat: Boolean? get() = if (isGuest) null else snap?.mirrorHeat

    val carStateLine: String get() {
        if (isGuest) return "车况未同步 · 登录后查看"
        val parts = ArrayList<String>(5)
        doorsOpen?.let { parts += if (it) "车门未关" else "车门已关" }
        windowsOpen?.let { parts += if (it) "车窗未关" else "车窗已关" }
        locked?.let { parts += if (it) "已锁车" else "未锁车" }
        trunkOpen?.takeIf { it }?.let { parts += "后备箱开启" }
        return parts.joinToString(" · ").ifEmpty { "车况信号未上报" }
    }
    val lockStateText: String get() = when (locked) {
        true -> "车辆已闭锁"
        false -> "车辆已解锁"
        null -> "车锁状态未上报"
    }
    val lockShort: String get() = when (locked) {
        true -> "已闭锁"
        false -> "已解锁"
        null -> "车锁未上报"
    }
    val windowsStateText: String get() = when (windowsOpen) {
        true -> "未关"
        false -> "已关闭"
        null -> "—"
    }
    val sunroofStateText: String get() = when (sunroofOpen) {
        true -> "已开启"
        false -> "已关闭"
        null -> "—"
    }
    val trunkStateText: String get() = when (trunkOpen) {
        true -> "已开启"
        false -> "已关闭"
        null -> "—"
    }
    val acStateText: String get() = when (acOn) {
        true -> "已开启"
        false -> "已关闭"
        null -> "—"
    }
    val engineStateText: String get() = when (engineOn) {
        true -> "已启动"
        false -> "已熄火"
        null -> "—"
    }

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
    val carbonText: String get() = "—"
    internal fun serviceDisplay(): ServiceDisplay =
        if (isGuest) ServiceDisplayPolicy.guestPlaceholder()
        else ServiceDisplayPolicy.resolve(false, current.telemetry?.mileage, HqMaintenance.state)
    val maintLeftText: String get() = serviceDisplay().remainingText
    val maintLine: String get() = serviceDisplay().remainingLine
    val maintDistLine: String get() = serviceDisplay().distanceLine
    val oilLifeText: String get() = serviceDisplay().oilText
    val oilLifePct: String get() = serviceDisplay().oilLabel
    val carHealth: String get() = vehicleDisplay().status.label
    val carHealthGood: String get() = vehicleDisplay().status.let {
        if (it == VehicleDisplayStatus.NORMAL) "良好" else it.label
    }
    private fun fmtTemp(v: Double): String =
        if (v == v.toLong().toDouble()) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
    internal val sensorOutsideTempText: String get() = if (isGuest) "—" else snap?.outsideTemp?.let { fmtTemp(it) } ?: "—"
    val tempText: String get() = HqWeather.tempText
    val cabinTempText: String get() = if (isGuest) "—" else snap?.cabinTemp?.let { fmtTemp(it) } ?: "—"
    val outsideTempText: String get() = HqWeather.tempText
    val healthNote: String get() {
        if (isGuest) return "登录后同步车辆健康状态"
        val alarm = HqAlarms.state
        if (alarm.loaded) return if (alarm.faults.isEmpty()) "未发现车辆故障" else "车辆故障 ${alarm.faults.size} 项提醒"
        if (loading || alarm.loading) return "正在同步车况…"
        alarm.error?.let { return "车况故障未同步：$it" }
        return "车况已同步"
    }
    val scoreComment: String get() {
        if (isGuest) return "登录后同步驾驶行为"
        val h = current.history
        if (h == null || (h.rapidAccel == null && h.rapidBrake == null)) {
            return if (loading) "正在同步驾驶行为…" else "暂无驾驶行为明细"
        }
        val extra = h.sharpTurn?.takeIf { it > 0 }?.let { " · 急转 $it 次" }.orEmpty()
        return "急加速 ${h.rapidAccel ?: 0} 次 · 急刹 ${h.rapidBrake ?: 0} 次$extra"
    }
    val totalKmLine: String get() = mileageKm
    val updateTag: String get() = telemetryTime().tag
    val nowPeriod: String get() = "本周"

    /* ---------------- 行程辅助 ---------------- */
    fun placeOf(key: String?): String = current.tripPlaceLabel(key)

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
            DrivingSummaryPolicy.project(false, now, zone, supplied,
                LongArray(source.size) { source[it].startTime },
                DoubleArray(source.size) { source[it].km }),
            source, zone,
        ).also { driveCache = DriveCache(guest, second, supplied, it) }
    }

    internal fun driving(): DrivingSummary = driveSnapshot().summary
    val weekBars: List<Float> get() = driving().bars
    val weekDaysLabel: List<String> get() = driving().days
    val todayKm: Double get() = driving().todayKm ?: 0.0
    val todayKmText: String get() = driving().todayKm?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
    val weekAvgKm: Double get() = driving().averageKm ?: 0.0
    val weekAvgText: String get() = driving().averageKm?.let { String.format(Locale.US, "%.1f", it) } ?: "—"

    internal fun tripRows(snapshot: DriveSnapshot): List<Pair<String, String>> {
        return snapshot.summary.rows.map { row ->
            val t = snapshot.source[row.index]
            val md = TelemetryTimePolicy.tripDate(t.startTime, snapshot.zone)
            "$md  ${placeOf(t.startKey)} → ${placeOf(t.endKey)}" to "${row.distanceKm} km"
        }
    }

    val healthRows: List<Pair<String, String>> get() {
        if (isGuest) return listOf(
            "车辆状态" to "未登录", "胎压" to "—", "下次保养" to "—", "故障提醒" to "—"
        )
        val alarm = HqAlarms.state
        val faultText = when {
            alarm.loaded -> if (alarm.faults.isEmpty()) "无故障" else alarm.faults.joinToString("、").let {
                if (it.length > 26) it.take(26) + "…" else it
            }
            alarm.loading -> "同步中…"
            alarm.error != null -> alarm.error ?: "—"
            else -> "—"
        }
        return listOf(
            "车辆状态" to carHealth, "胎压" to tireBar, "下次保养" to maintLine, "故障提醒" to faultText
        )
    }

    val archiveRows: List<Pair<String, String>> get() =
        readView.archiveRows(isGuest, mileageKm, modelLine, HqArchiveCloud.state)

    val storeRows: List<Pair<String, String>> get() {
        val service = serviceDisplay()
        if (service.guest) return listOf(
            "门店" to "未登录",
            "地址" to "登录后同步附近红旗体验中心",
            "距离" to "—",
            "营业时间" to "—",
            "联系电话" to "—"
        )
        val dealer = HqDealer.state.primary
        if (dealer == null) {
            val ds = HqDealer.state
            val msg = when {
                ds.loading -> "正在匹配附近红旗体验中心…"
                ds.error != null -> ds.error
                ds.loaded -> "所在城市暂无红旗体验中心"
                else -> "同步定位后匹配附近门店"
            }
            return listOf(
                "附近门店" to msg,
                "车辆位置" to locFullText,
                // onlineTime comes from the telemetry response, not the location response.
                "车况更新" to (TelemetryTimePolicy.update(false, telemetryUpdatedAtMs, loading).timestamp ?: dataTimeLine),
                "经纬度" to locCoord
            )
        }
        val rawLocation = locTitle.ifEmpty { locFull }.ifEmpty { locAddr }
        val locText = if (realLocHints.isNotBlank()) rawLocation.ifEmpty { locFullText } else "定位后计算"
        val coordText = current.location?.let { String.format(Locale.US, "%.4f, %.4f", it.lat, it.lng) } ?: "定位后计算"
        val rows = ArrayList<Pair<String, String>>(8)
        rows += "门店" to dealer.name
        rows += "地址" to dealer.address
        rows += "距离" to (dealer.distanceLabel ?: "定位后计算")
        if (dealer.servicePhone.isNotEmpty()) rows += "服务电话" to dealer.servicePhone
        if (dealer.salesPhone.isNotEmpty() && dealer.salesPhone != dealer.servicePhone) rows += "销售热线" to dealer.salesPhone
        if (dealer.dealerType.isNotEmpty()) rows += "门店类型" to dealer.dealerType
        rows += "车辆位置" to locText
        rows += "车况更新" to (TelemetryTimePolicy.update(false, telemetryUpdatedAtMs, loading).timestamp ?: dataTimeLine)
        rows += "经纬度" to coordText
        return rows
    }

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
