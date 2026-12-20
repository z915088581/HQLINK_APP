package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* ============================================================
   真实车况数据层
   - 登录后从红旗官方接口拉取：车辆信息 / 车况快照 / 车辆位置(逆地理) /
     驾驶统计 / 驾驶报告 / 本周汇总 / 最近行程
   - 未登录（游客）时保持原有本地演示数据，配合「关于」页的模拟数据提示
   ============================================================ */

data class HqTrip(
    val startTime: Long,
    val endTime: Long,
    val km: Double,
    val score: Int?,
    val durationSec: Long,
    val startKey: String?,
    val endKey: String?
)

object HqCar {
    private val main = Handler(Looper.getMainLooper())

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf("")
        private set
    private var loadedKey = ""
    private var loadingKey = ""

    // ---- 车辆 ----
    var modelFull by mutableStateOf("")
        private set
    var seriesName by mutableStateOf("")
        private set
    var yearTrim by mutableStateOf("")
        private set
    var plate by mutableStateOf("")
        private set
    var vin by mutableStateOf("")
        private set
    var online by mutableStateOf(true)
        private set
    var mileage by mutableStateOf<Int?>(null)
        private set
    var battery by mutableStateOf<Int?>(null)
        private set
    var oilPct by mutableStateOf<Int?>(null)
        private set
    var oilLiters by mutableStateOf<Double?>(null)
        private set
    var tireAvg by mutableStateOf<Double?>(null)
        private set
    var dataTime by mutableStateOf<Long?>(null)
        private set

    // ---- 位置 ----
    var locTitle by mutableStateOf("")
        private set
    var locAddr by mutableStateOf("")
        private set
    var locFull by mutableStateOf("")
        private set
    var locPill by mutableStateOf("")
        private set
    var locLat by mutableStateOf<Double?>(null)
        private set
    var locLng by mutableStateOf<Double?>(null)
        private set

    // ---- 驾驶 ----
    var activeDays by mutableStateOf<Int?>(null)
        private set
    var driveTotalKm by mutableStateOf<Int?>(null)
        private set
    var score by mutableStateOf<Double?>(null)
        private set
    var weekKm by mutableStateOf<Int?>(null)
        private set
    var totalTrips by mutableStateOf<Int?>(null)
        private set
    var avgFuel by mutableStateOf<Double?>(null)
        private set
    var avgSpeed by mutableStateOf<Double?>(null)
        private set
    var trips by mutableStateOf<List<HqTrip>>(emptyList())
        private set
    var tripPlaces by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    private val isGuest: Boolean get() = !HqAccount.loggedIn

    /** 账号切换/进入页面/切主题时调用：登录则拉取真实数据，未登录则清空真实数据回退演示值 */
    fun sync(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        HqAccount.refresh(app)
        if (!HqAccount.loggedIn) {
            loadedKey = ""
            loadingKey = ""
            main.post { clearReal(); loading = false; error = "" }
            return
        }
        val key = HqAccount.phone + "|" + Api.token(app).takeLast(12) + "|" + Api.vin(app)
        if (!force && (key == loadedKey || key == loadingKey)) return
        loadingKey = key
        main.post {
            clearReal()
            loading = true
            error = ""
        }
        Api.resolveVin(app) {
            main.post {
                Api.vehicleInfo(app) { rv ->
                    main.post {
                        if (rv.ok) parseVehicle(rv.body)
                        else if (rv.body.isNotEmpty()) parseVehicle(rv.body)
                        Api.snapshot(app) { r -> main.post { onSnapshot(app, key, r) } }
                        Api.location(app) { r -> main.post { onLocation(app, r) } }
                        Api.driveSta(app) { r -> main.post { onDriveSta(r) } }
                        Api.driveHistory(app) { r -> main.post { if (r.ok) onDriveHist(r.body) } }
                        Api.driveSummary(app, "week") { r -> main.post { if (r.ok) onWeek(r.body) } }
                        Api.driveList(app, 1, 10) { r ->
                            main.post {
                                if (r.ok) onDriveList(app, r.body, key)
                                loadingKey = ""
                                if (loading) { loading = false; loadedKey = key }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun clearReal() {
        modelFull = ""; seriesName = ""; yearTrim = ""; plate = ""; vin = ""
        online = true; mileage = null; battery = null; oilPct = null; oilLiters = null
        tireAvg = null; dataTime = null
        locTitle = ""; locAddr = ""; locFull = ""; locPill = ""; locLat = null; locLng = null
        activeDays = null; driveTotalKm = null; score = null; weekKm = null; totalTrips = null
        avgFuel = null; avgSpeed = null
        trips = emptyList(); tripPlaces = emptyMap()
        error = ""
    }

    /* ---------------- 解析 ---------------- */
    private fun numOf(o: JSONObject?, k: String): Double? {
        if (o == null || !o.has(k)) return null
        return when (val v = o.opt(k)) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull()
            else -> null
        }
    }

    private fun mapVal(map: JSONObject?, k: String): Double? {
        val cell = map?.optJSONObject(k) ?: return null
        return when (val v = cell.opt("val")) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull()
            else -> null
        }
    }

    private fun sigAny(map: JSONObject?, keys: List<String>): Boolean? {
        var found = false
        for (k in keys) {
            val v = mapVal(map, k) ?: continue
            found = true
            if (v != 0.0) return true
        }
        return if (found) false else null
    }

    private fun parseVehicle(body: String) {
        try {
            val data = JSONObject(body).optJSONObject("data") ?: return
            val vo = data.optJSONArray("vehicleInfoVO") ?: return
            val item = vo.optJSONObject(0) ?: return
            val vi = item.optJSONObject("vehicleInfo") ?: return
            val brand = vi.optString("brandName", "红旗").ifBlank { "红旗" }
            val series = vi.optString("seriesName", "").trim()
            val year = vi.optString("modelYear", "").trim()
            val trim = vi.optString("modelShortName", "").ifBlank { vi.optString("tdsModelName", "") }
                .replace(Regex("^[A-Za-z0-9\\s\\-]+"), "").trim()
            val base = (brand + " " + series).trim()
            seriesName = base
            yearTrim = listOf(year, trim).filter { it.isNotEmpty() }.joinToString(" ")
            modelFull = buildString {
                append(base)
                if (year.isNotEmpty()) append(" · ").append(year)
                if (trim.isNotEmpty()) append(" ").append(trim)
            }
            val rel = item.optJSONObject("vehAccRelVo")
            val p = rel?.optString("vehicleNumber", "")?.trim().orEmpty()
            if (p.isNotEmpty()) plate = p
            val v = vi.optString("vin", "").trim()
            if (v.length == 17) vin = v
        } catch (_: Exception) {
        }
    }

    private fun onSnapshot(app: Context, key: String, r: Api.Result) {
        try {
            val body = JSONObject(r.body)
            val result = body.optJSONObject("result")
            val map = result?.optJSONObject("mapData")
            if (map == null || map.length() == 0) {
                if (!r.ok) error = HqAccount.errMsg(r)
                if (loadingKey == key) { loadingKey = ""; loading = false }
                return
            }
            mapVal(map, "V015")?.let { mileage = it.roundToInt() }
            mapVal(map, "V536")?.let { if (it in 0.0..100.0) battery = it.roundToInt() }
            val o299 = mapVal(map, "V299")
            val o176 = mapVal(map, "V176")
            val o054 = mapVal(map, "V054")
            if (o299 != null && o299 >= 0) {
                val liters = o299 * 4.0
                oilLiters = liters
                oilPct = (liters / 58.0 * 100.0).roundToInt().coerceIn(0, 100)
            } else if (o176 != null) {
                val pct = o176.roundToInt().coerceIn(0, 100)
                oilPct = pct
                oilLiters = pct / 100.0 * 58.0
            } else if (o054 != null) {
                oilLiters = o054
                oilPct = (o054 / 58.0 * 100.0).roundToInt().coerceIn(0, 100)
            }
            val tires = ArrayList<Double>()
            for (k in listOf("V021", "V022", "V023", "V024")) {
                mapVal(map, k)?.let { tires.add(it / 100.0) }
            }
            if (tires.isNotEmpty()) {
                tireAvg = ((tires.sum() / tires.size) * 10.0).roundToInt() / 10.0
            }
            val net = map.optJSONObject("V537")?.optString("val", "").orEmpty()
            online = !Regex("离线|不在线|offline", RegexOption.IGNORE_CASE).containsMatchIn(net)
            val ot = result.optLong("onlineTime", 0L)
            if (ot > 0) dataTime = ot
            // 快照里也有 VIN/型号时可兜底
            if (vin.isEmpty()) Api.vin(app).takeIf { it.length == 17 }?.let { vin = it }
            if (error.isNotEmpty() && r.ok) error = ""
        } catch (_: Exception) {
        }
    }

    private fun onLocation(app: Context, r: Api.Result) {
        if (!r.ok) return
        try {
            val loc = JSONObject(r.body).optJSONObject("location") ?: return
            val lat = numOf(loc, "latitude") ?: return
            val lng = numOf(loc, "longitude") ?: return
            locLat = lat; locLng = lng
            val addr = loc.optString("address", "").trim()
            if (addr.isNotEmpty() && locAddr.isEmpty()) { locAddr = addr; locFull = addr }
            val g = wgs2gcj(lat, lng)
            Api.reverseGeocode(String.format(Locale.US, "%.6f", g.first), String.format(Locale.US, "%.6f", g.second)) { rg ->
                val txt = if (rg.ok) parseRegeo(rg.body) else null
                main.post {
                    if (txt != null && txt.second.isNotEmpty()) {
                        locTitle = txt.first
                        locAddr = txt.second
                        locFull = txt.third
                        locPill = txt.fourth
                    } else if (locPill.isEmpty()) {
                        locPill = addr.ifEmpty { "车辆位置" }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    /** 返回 title(地标/道路) / addr(省市区 · 地标) / full / pill(城市 · 区县) */
    private fun parseRegeo(body: String): Quad? {
        try {
            val d = JSONObject(body).optJSONObject("data") ?: return null
            val prov = d.optString("province", "").trim()
            val city = d.optString("city", "").trim()
            val dist = d.optString("district", "").trim()
            val sb = StringBuilder()
            sb.append(prov)
            if (city.isNotEmpty() && city != prov) sb.append(city)
            if (dist.isNotEmpty() && dist != city) sb.append(dist)
            if (sb.isEmpty()) d.optString("desc", "").trim()
            val roads = d.optJSONArray("road_list")
            val road = if (roads != null && roads.length() > 0) roads.optJSONObject(0)?.optString("name", "")?.removePrefix("在")?.trim().orEmpty() else ""
            val pos = d.optString("pos", "").split(Regex("[,，]")).firstOrNull()?.replace(Regex("^在"), "")?.removeSuffix("附近")?.trim().orEmpty()
            val near = if (pos.isNotEmpty() && pos.length <= 14) pos else road
            val town = d.optString("township", "").ifBlank { d.optString("town", "") }.trim()
            if (town.isNotEmpty() && !sb.endsWith(town)) sb.append(town)
            val base = sb.toString()
            val addr = base + if (near.isNotEmpty()) " · $near" else ""
            val full = base + near
            val title = near.ifEmpty { road.ifEmpty { dist.ifEmpty { city.ifEmpty { "车辆位置" } } } }
            val cs = city.ifEmpty { prov }.removeSuffix("市")
            val ds = dist.removeSuffix("区")
            val pill = (if (cs.isNotEmpty()) cs else "车辆") + " · " + (if (ds.isNotEmpty()) ds else title)
            return Quad(title, addr, full, pill)
        } catch (_: Exception) {
            return null
        }
    }

    private data class Quad(val first: String, val second: String, val third: String, val fourth: String)

    private fun firstResult(body: String): JSONObject? {
        return try {
            val res = JSONObject(body).opt("result") ?: return null
            when (res) {
                is JSONArray -> if (res.length() > 0) res.optJSONObject(0) else null
                is JSONObject -> res
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun onDriveSta(r: Api.Result) {
        try {
            val d = JSONObject(r.body).optJSONObject("data") ?: return
            numOf(d, "activeDays")?.let { activeDays = it.roundToInt() }
            numOf(d, "totalMileage")?.let { driveTotalKm = it.roundToInt() }
        } catch (_: Exception) {
        }
    }

    private fun fuelOf(o: JSONObject?): Double? {
        if (o == null) return null
        val direct = numOf(o, "avgFuelConsumer")
        if (direct != null && direct > 0) return direct
        val tot = numOf(o, "totalFuelConsumer")
        val km = numOf(o, "travelOdograph")
        if (tot != null && tot > 0 && km != null && km > 0) return tot * 100.0 / km
        val st = numOf(o, "fuelConsumerStats")
        if (st != null && st > 0) return st
        return null
    }

    private fun onDriveHist(body: String) {
        val h = firstResult(body) ?: return
        numOf(h, "score")?.let { score = it }
        numOf(h, "travelOdograph")?.let { if (it > 0) driveTotalKm = it.roundToInt() }
        numOf(h, "travelNum")?.let { if (it > 0) totalTrips = it.roundToInt() }
        numOf(h, "avgSpeed")?.let { if (it > 0) avgSpeed = it }
        fuelOf(h)?.let { avgFuel = it }
    }

    private fun onWeek(body: String) {
        val w = firstResult(body) ?: return
        numOf(w, "travelOdograph")?.let { weekKm = it.roundToInt() }
        numOf(w, "avgSpeed")?.let { if (avgSpeed == null && it > 0) avgSpeed = it }
        fuelOf(w)?.let { if (avgFuel == null) avgFuel = it }
    }

    private fun onDriveList(app: Context, body: String, key: String) {
        try {
            val arr = JSONObject(body).optJSONArray("result") ?: return
            val list = ArrayList<HqTrip>()
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val st = numOf(t, "startTime")?.toLong() ?: 0L
                val et = numOf(t, "endTime")?.toLong() ?: 0L
                val km = numOf(t, "travelOdograph") ?: 0.0
                val sc = numOf(t, "score")?.roundToInt()
                val dur = numOf(t, "travelTime")?.toLong() ?: 0L
                val slat = numOf(t, "startlatitude"); val slng = numOf(t, "startlongitude")
                val elat = numOf(t, "endlatitude"); val elng = numOf(t, "endlongitude")
                val sk = if (slat != null && slng != null) "${"%.4f".format(Locale.US, slat)},${"%.4f".format(Locale.US, slng)}" else null
                val ek = if (elat != null && elng != null) "${"%.4f".format(Locale.US, elat)},${"%.4f".format(Locale.US, elng)}" else null
                list.add(HqTrip(st, et, km, sc, dur, sk, ek))
                if (i < 4) {
                    if (sk != null) resolvePlace(app, slat!!, slng!!, key)
                    if (ek != null) resolvePlace(app, elat!!, elng!!, key)
                }
            }
            if (list.isNotEmpty()) trips = list
        } catch (_: Exception) {
        }
    }

    private fun resolvePlace(app: Context, lat: Double, lng: Double, key: String) {
        val k = "%.4f,%.4f".format(Locale.US, lat, lng)
        if (tripPlaces.containsKey(k)) return
        val g = wgs2gcj(lat, lng)
        Api.reverseGeocode(String.format(Locale.US, "%.6f", g.first), String.format(Locale.US, "%.6f", g.second)) { rg ->
            val q = if (rg.ok) parseRegeo(rg.body) else null
            main.post {
                if (loadingKey == key || loadedKey == key) {
                    val name = q?.first?.ifEmpty { null } ?: q?.second?.substringAfterLast(" · ")?.ifEmpty { null }
                    tripPlaces = tripPlaces + (k to (name ?: "未知地点"))
                }
            }
        }
    }

    /* ---------------- WGS84 → GCJ-02 ---------------- */
    private fun tLat(x: Double, y: Double): Double {
        var r = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        r += (20.0 * sin(6.0 * x * Math.PI) + 20.0 * sin(2.0 * x * Math.PI)) * 2.0 / 3.0
        r += (20.0 * sin(y * Math.PI) + 40.0 * sin(y / 3.0 * Math.PI)) * 2.0 / 3.0
        r += (160.0 * sin(y / 12.0 * Math.PI) + 320.0 * sin(y * Math.PI / 30.0)) * 2.0 / 3.0
        return r
    }

    private fun tLng(x: Double, y: Double): Double {
        var r = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        r += (20.0 * sin(6.0 * x * Math.PI) + 20.0 * sin(2.0 * x * Math.PI)) * 2.0 / 3.0
        r += (20.0 * sin(x * Math.PI) + 40.0 * sin(x / 3.0 * Math.PI)) * 2.0 / 3.0
        r += (150.0 * sin(x / 12.0 * Math.PI) + 300.0 * sin(x / 30.0 * Math.PI)) * 2.0 / 3.0
        return r
    }

    private fun wgs2gcj(lat: Double, lng: Double): Pair<Double, Double> {
        if (lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271) return lat to lng
        val a = 6378245.0
        val ee = 0.00669342162296594323
        val x = lng - 105.0
        val y = lat - 35.0
        var dLat = tLat(x, y)
        var dLng = tLng(x, y)
        val radLat = lat / 180.0 * Math.PI
        var magic = sin(radLat)
        magic = 1 - ee * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((a * (1 - ee)) / (magic * sqrtMagic) * Math.PI)
        dLng = (dLng * 180.0) / (a / sqrtMagic * cos(radLat) * Math.PI)
        return (lat + dLat) to (lng + dLng)
    }

    /* ---------------- 展示属性（未登录 = 原演示值，登录 = 真实值/—） ---------------- */
    val modelLine: String get() = if (isGuest) "红旗 H5 · 2019 智联享动版" else modelFull.ifEmpty { if (loading) "加载中…" else "—" }
    val seriesShort: String get() = if (isGuest) "H5" else seriesName.replace("红旗", "").trim().ifEmpty { if (loading) "…" else "—" }
    val brandSeries: String get() = if (isGuest) "红旗 H5" else seriesName.ifEmpty { if (loading) "加载中…" else "—" }
    val yearLine: String get() = if (isGuest) "2019 智联版" else yearTrim.ifEmpty { if (loading) "加载中…" else "—" }
    val shortModel: String get() = if (isGuest) "H5 · 2019" else listOf(seriesShort, yearTrim.substringBefore(" ")).filter { it.isNotEmpty() && it != "—" }.joinToString(" · ").ifEmpty { if (loading) "加载中…" else "—" }
    val carName: String get() = if (isGuest) "体验·H5" else plate.ifEmpty { if (loading) "加载中…" else "—" }
    val plateRaw: String get() = if (isGuest) "皖E·8H520" else plate.ifEmpty { "—" }
    val vinText: String get() = if (isGuest) "L••••••••••••1234" else vin.ifEmpty { "—" }
    val onlineText: String get() = if (isGuest) "车辆在线" else if (online) "车辆在线" else "车辆离线"
    val onlineShort: String get() = if (isGuest) "在线" else if (online) "在线" else "离线"
    val onlineColorGreen: Boolean get() = isGuest || online

    val mileageText: String get() = if (isGuest) "12,860" else mileage?.let { fmtInt(it) } ?: "—"
    val mileageKm: String get() = mileageText + " km"
    val mileageInt: Int get() = if (isGuest) 12860 else mileage ?: 0
    val batteryInt: Int get() = if (isGuest) 86 else battery ?: 0
    val batteryText: String get() = if (isGuest) "86" else battery?.toString() ?: "—"
    val batteryPct: String get() = batteryText + "%"
    val batteryFrac: Float get() = (if (isGuest) 86 else battery ?: 0) / 100f
    val oilPctInt: Int get() = if (isGuest) 72 else oilPct ?: 0
    val oilPctText: String get() = if (isGuest) "72" else oilPct?.toString() ?: "—"
    val oilPctPct: String get() = oilPctText + "%"
    val oilPctFrac: Float get() = (if (isGuest) 72 else oilPct ?: 0) / 100f
    val oilLitersText: String get() = if (isGuest) "41.8" else oilLiters?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
    val oilLitersL: String get() = oilLitersText + " L"
    val oilCombo: String get() = if (isGuest) "41.8 L · 72%" else if (oilLiters != null) "$oilLitersText L · $oilPctPct" else oilPctPct
    val oilComboUnit: String get() = if (isGuest) "L · 72%" else when {
        oilLiters != null && oilPct != null -> "L · $oilPctPct"
        oilLiters != null -> "L"
        oilPct != null -> oilPctPct
        else -> ""
    }
    val oilPctDash: String get() = if (isGuest) "72 %" else if (oilPct != null) "$oilPctText %" else "—"
    val tireText: String get() = if (isGuest) "2.4" else tireAvg?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
    val tireBar: String get() = if (isGuest) "2.4 bar" else if (tireAvg != null) "$tireText bar" else "—"
    val rangeText: String get() {
        if (isGuest) return "520"
        val l = oilLiters ?: return "—"
        val f = avgFuel ?: return "—"
        if (f <= 0.0) return "—"
        return (l / f * 100.0).roundToInt().coerceAtLeast(0).let { fmtInt(it) }
    }
    val rangeKm: String get() = rangeText + " km"
    val rangeFrac: Float get() = if (isGuest) 520f / 600f else ((rangeText.replace(",", "").toIntOrNull() ?: 0) / 600f).coerceIn(0.02f, 1f)
    val rangeInt: Int get() = rangeText.replace(",", "").toIntOrNull() ?: 0

    val locLine: String get() = if (isGuest) "北京市朝阳区 · 红旗体验中心" else locAddr.ifEmpty { if (loading) "定位中…" else "暂无车辆位置" }
    val dataTimeLine: String get() = when {
        isGuest -> "车辆数据更新于 2026/12/20 03:25"
        dataTime != null -> "车辆数据更新于 " + fmtTimeCn(dataTime!!)
        loading -> "正在同步车辆数据…"
        else -> "车辆数据尚未同步"
    }
    val locPillText: String get() = if (isGuest) "北京 · 朝阳" else locPill.ifEmpty { if (loading) "定位中…" else "车辆位置" }
    val locName: String get() = if (isGuest) "北京市朝阳区 · 红旗体验中心" else locTitle.ifEmpty { if (loading) "定位中…" else "—" }
    val locFullText: String get() = if (isGuest) "北京市朝阳区金盏路 红旗体验中心" else locFull.ifEmpty { locAddr.ifEmpty { "—" } }
    val locCoord: String get() = if (isGuest) "39.9962, 116.4820" else if (locLat != null && locLng != null) String.format(Locale.US, "%.4f, %.4f", locLat, locLng) else "—"

    val daysInt: Int get() = if (isGuest) 128 else activeDays ?: 0
    val daysText: String get() = if (isGuest) "128" else activeDays?.toString() ?: "—"
    val weekKmInt: Int get() = if (isGuest) 128 else weekKm ?: trips.filter { it.startTime > System.currentTimeMillis() - 7L * 86400000L }.sumOf { it.km }.roundToInt()
    val weekKmText: String get() = if (isGuest) "128" else weekKm?.toString() ?: trips.filter { it.startTime > System.currentTimeMillis() - 7L * 86400000L }.sumOf { it.km }.roundToInt().takeIf { trips.isNotEmpty() }?.toString() ?: "—"
    val weekKmLine: String get() = if (isGuest) "本周 128 km" else if (weekKmText == "—") "本周里程暂无" else "本周 $weekKmText km"
    val totalTripsText: String get() = if (isGuest) "1,024" else totalTrips?.let { fmtInt(it) } ?: "—"
    val scoreInt: Int get() = if (isGuest) 92 else score?.roundToInt() ?: 0
    val scoreText: String get() = if (isGuest) "92" else score?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
    val scoreFrac: Float get() = (scoreInt.coerceIn(0, 100)) / 100f
    val fuelAvgText: String get() = if (isGuest) "6.8" else avgFuel?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
    val fuelAvgLine: String get() = "$fuelAvgText L/100km"
    val avgSpeedText: String get() = if (isGuest) "32" else avgSpeed?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
    val elecAvgText: String get() = if (isGuest) "14.2" else "—"
    val carbonText: String get() = if (isGuest) "86" else "—"
    val maintLeftText: String get() = if (isGuest) "4,300" else "—"
    val maintLine: String get() = if (isGuest) "剩余 4,300 km" else "暂无保养数据"
    val maintDistLine: String get() = if (isGuest) "距下次保养 4,300 km" else "保养数据暂无"
    val oilLifeText: String get() = if (isGuest) "72" else "—"
    val oilLifePct: String get() = if (isGuest) "72%" else "—"
    val carHealth: String get() = if (isGuest) "正常" else when {
        battery != null && battery!! < 20 -> "亏电"
        oilPct != null && oilPct!! < 15 -> "低油"
        !online -> "离线"
        else -> "正常"
    }
    val carHealthGood: String get() = if (isGuest) "良好" else if (carHealth == "正常") "良好" else carHealth
    val tempText: String get() = if (isGuest) "-3" else "—"
    val cabinTempText: String get() = if (isGuest) "24" else "—"
    val outsideTempText: String get() = if (isGuest) "18" else "—"
    val healthNote: String get() = if (isGuest) "3 项正常 · 1 项提醒" else if (loading) "正在同步车况…" else "实时车况已同步"
    val scoreComment: String get() = if (isGuest) "急加速 1 次 · 急刹 0 次 · 夜间 2 次" else if (avgSpeed != null) "平均车速 $avgSpeedText km/h" else "暂无驾驶行为明细"
    val totalKmLine: String get() = mileageKm
    val updateTag: String get() = when {
        isGuest -> "12-20 更新"
        dataTime != null -> {
            val c = Calendar.getInstance(); c.timeInMillis = dataTime!!
            String.format(Locale.US, "%02d-%02d 更新", c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        }
        loading -> "同步中"
        else -> "未同步"
    }
    val nowPeriod: String get() = if (isGuest) "近 7 天" else "本周"
    val monthKmText: String get() = if (isGuest) "1,024" else "—"
    val yearKmText: String get() = if (isGuest) "12,860" else driveTotalKm?.let { fmtInt(it) } ?: mileage?.let { fmtInt(it) } ?: "—"

    /* ---------------- 行程辅助 ---------------- */
    fun placeOf(key: String?): String {
        if (key == null) return "未记录位置"
        return tripPlaces[key] ?: "解析中…"
    }

    /** 近 7 天（含今日）每日里程柱状值，按最大值归一化；游客保留原演示柱状图 */
    val weekBars: List<Float> get() {
        if (isGuest) return listOf(0.35f, 0.7f, 0.5f, 0.92f, 0.28f, 0.62f, 0.8f)
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis
        val dayMs = 86400000L
        val sums = DoubleArray(7)
        for (t in trips) {
            val idx = ((t.startTime - (todayStart - 6 * dayMs)) / dayMs).toInt()
            if (idx in 0..6) sums[idx] += t.km
        }
        val max = sums.maxOrNull() ?: 0.0
        if (max <= 0.0) return List(7) { 0.02f }
        return sums.map { (it / max).toFloat().coerceIn(0.06f, 1f) }
    }

    val weekDaysLabel: List<String> get() {
        val cal = Calendar.getInstance()
        val names = listOf("日", "一", "二", "三", "四", "五", "六")
        return (6 downTo 0).map {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -it)
            names[c.get(Calendar.DAY_OF_WEEK) - 1]
        }
    }

    val todayKm: Double get() {
        if (isGuest) return 18.2
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val s = cal.timeInMillis
        return trips.filter { it.startTime >= s }.sumOf { it.km }
    }

    val weekAvgKm: Double get() = if (isGuest) 24.6 else (weekKmText.replace(",", "").toDoubleOrNull() ?: 0.0) / 7.0
    val maxTripKm: Double get() = if (isGuest) 86.0 else trips.maxOfOrNull { it.km } ?: 0.0

    val tripRows: List<Pair<String, String>> get() {
        if (isGuest) return listOf(
            "12-19  北京 → 天津" to "138 km",
            "12-18  朝阳 → 海淀" to "16 km",
            "12-16  望京 → 顺义" to "31 km",
            "12-14  市区通勤" to "24 km"
        )
        return trips.take(4).map { t ->
            val md = if (t.startTime > 0) {
                val c = Calendar.getInstance(); c.timeInMillis = t.startTime
                String.format(Locale.US, "%02d-%02d", c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            } else "--"
            "$md  ${placeOf(t.startKey)} → ${placeOf(t.endKey)}" to "${t.km.roundToInt()} km"
        }.ifEmpty { listOf("暂无历史行程" to "—") }
    }

    val healthRows: List<Pair<String, String>> get() = if (isGuest) listOf(
        "车辆状态" to "正常", "胎压" to "2.4 bar", "下次保养" to "4,300 km 后"
    ) else listOf(
        "车辆状态" to carHealth, "胎压" to tireBar, "下次保养" to "暂无数据"
    )

    val archiveRows: List<Pair<String, String>> get() = if (isGuest) listOf(
        "车牌号" to "皖E · H5·192",
        "车型" to "红旗 H5 2019 智联享动版",
        "VIN 码" to "L••••••••••••1234",
        "购车日期" to "2024-03-18",
        "质保到期" to "2027-03-18",
        "年检到期" to "2028-03",
        "保险到期" to "2027-01-12"
    ) else listOf(
        "车牌号" to plateRaw,
        "车型" to modelFull.ifEmpty { "—" },
        "VIN 码" to vin.ifEmpty { "—" },
        "购车日期" to "暂无数据",
        "质保到期" to "暂无数据",
        "年检到期" to "暂无数据",
        "保险到期" to "暂无数据"
    )

    val storeRows: List<Pair<String, String>> get() = if (isGuest) listOf(
        "门店" to "红旗体验中心（望京店）",
        "地址" to "北京市朝阳区望京街 10 号",
        "距离" to "2.3 km",
        "营业时间" to "09:00 – 18:00"
    ) else listOf(
        "车辆位置" to locFullText,
        "定位时间" to (dataTime?.let { fmtTimeCn(it) } ?: "—"),
        "经纬度" to locCoord,
        "附近门店" to "暂未接入"
    )

    val recordRows: List<Pair<String, String>> get() = if (isGuest) listOf(
        "2026-06-12 · 基础保养" to "￥480",
        "2025-12-02 · 首保" to "￥0",
        "2025-08-20 · 轮胎动平衡" to "￥120",
        "2025-03-18 · 购车交付检查" to "￥0"
    ) else listOf("暂无服务记录" to "—")

    private fun fmtInt(n: Int): String = String.format(Locale.US, "%,d", n)
    fun fmtIntPub(n: Int): String = fmtInt(n)

    private fun fmtTimeCn(ts: Long): String {
        val c = Calendar.getInstance(); c.timeInMillis = ts
        return String.format(Locale.US, "%04d/%02d/%02d %02d:%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }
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

fun hqHM(t: LocalDateTime): String = String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
fun hqWeekCn(t: LocalDateTime): String = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[t.dayOfWeek.value - 1]
fun hqDateCn(t: LocalDateTime): String = "${t.monthValue}月${t.dayOfMonth}日 · ${hqWeekCn(t)}"
fun hqDateSlash(t: LocalDateTime): String = String.format(Locale.US, "%02d / %02d  %s", t.monthValue, t.dayOfMonth, hqWeekCn(t))
fun hqDatePill(t: LocalDateTime): String = "${t.monthValue}月${t.dayOfMonth}日 ${hqWeekCn(t)}"
fun hqGreeting(t: LocalDateTime): String = when (t.hour) {
    in 0..4 -> "夜深了"
    in 5..10 -> "早上好"
    in 11..12 -> "中午好"
    in 13..17 -> "下午好"
    else -> "晚上好"
}
fun hqDateEn(t: LocalDateTime): String {
    val mon = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")[t.monthValue - 1]
    val wd = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")[t.dayOfWeek.value - 1]
    return String.format(Locale.US, "%s · %02d · %s", mon, t.dayOfMonth, wd)
}