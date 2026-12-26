package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** 官方云端红旗体验中心（fawcshop/hqService/api/thirdparty/dealer/getDealerListByPostion）。 */
internal data class CloudDealer(
    val name: String,
    val shortName: String,
    val address: String,
    val dealerCode: String,
    val dealerType: String,
    val latitude: Double?,
    val longitude: Double?,
    val salesPhone: String,
    val servicePhone: String,
    val distanceKm: Double?,
) {
    val phone: String get() = servicePhone.ifEmpty { salesPhone }
    val distanceLabel: String? get() = distanceKm?.let { String.format(Locale.US, "%.1f km", it) }
}

internal data class DealerCloudState(
    val cityName: String = "",
    val cityCode: String = "",
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val dealers: List<CloudDealer> = emptyList(),
    val error: String? = null,
    val updatedAt: Long = 0L,
) {
    val primary: CloudDealer? get() = dealers.firstOrNull()
}

/**
 * 附近门店：车辆定位/云端保养门店名 -> 官方城市编码 -> 官方门店列表；带 10 分钟内存/本地缓存。
 */
internal object HqDealer {
    private const val PREFS = "hq_dealer"
    private val main = Handler(Looper.getMainLooper())

    var state by mutableStateOf(DealerCloudState())
        private set

    @Volatile private var inFlightFor: String = ""
    private var tries = 0
    private var lastHints = ""
    private var scheduled = false

    fun refresh(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            inFlightFor = ""
            tries = 0
            lastHints = ""
            if (state != DealerCloudState()) state = DealerCloudState()
            return
        }
        val hints = buildHints()
        if (hints != lastHints) {
            tries = 0
            lastHints = hints
        }
        val match = matchCity(hints)
        if (match == null) {
            if (tries < 10) {
                if (!state.loading) state = state.copy(loading = true, error = null)
                if (!scheduled) {
                    scheduled = true
                    tries++
                    main.postDelayed({
                        scheduled = false
                        refresh(app)
                    }, 2000)
                }
            } else {
                state = state.copy(loading = false, error = "未获取到车辆所在城市，暂无法匹配附近门店")
            }
            return
        }
        val (cityName, cityCode) = match
        val known = state.cityCode == cityCode && state.loaded
        val fresh = known && System.currentTimeMillis() - state.updatedAt in 0..10 * 60 * 1000L
        if (!force && known && fresh) return
        if (inFlightFor == cityCode) return
        inFlightFor = cityCode
        tries = 0
        val cached = if (known) null else loadCache(app, cityCode, cityName)
        if (cached != null) {
            state = cached.copy(loading = true, error = null)
        } else {
            state = DealerCloudState(
                cityName = cityName, cityCode = cityCode, loading = true,
                dealers = if (known) state.dealers else emptyList(),
            )
        }
        val vehicle = HqCar.locLatLng
        Api.dealerList(app, cityCode) { r ->
            inFlightFor = ""
            val parsed = if (r.ok && r.body.orEmpty().isNotEmpty()) parseDealers(r.body, vehicle) else null
            main.post {
                if (Api.token(app).isEmpty() || Api.vin(app).isEmpty()) return@post
                if (parsed != null) {
                    state = DealerCloudState(
                        cityName = cityName, cityCode = cityCode, loading = false, loaded = true,
                        dealers = parsed, updatedAt = System.currentTimeMillis(),
                    )
                    saveCache(app, state)
                } else {
                    val msg = if (r.sessionExpired) "登录已过期，请重新登录"
                    else HqAccount.errMsg(r).ifEmpty { "附近门店云端同步失败" }
                    state = state.copy(loading = false, error = msg)
                }
            }
        }
    }

    private fun buildHints(): String {
        val parts = ArrayList<String>(4)
        if (HqCar.realLocHints.isNotBlank()) parts += HqCar.realLocHints
        HqMaintenance.state.plan?.lastDealer?.takeIf { it.isNotBlank() }?.let { parts += it }
        HqMaintenance.state.records.firstOrNull()?.dealer?.takeIf { it.isNotBlank() }?.let { parts += it }
        return parts.joinToString(" ")
    }

    /** 在地址 / 保养门店名中匹配官方城市名，优先出现位置更靠前、名字更长的城市。 */
    internal fun matchCity(text: String): Pair<String, String>? {
        if (text.isBlank()) return null
        var bestKey: String? = null
        var bestIndex = Int.MAX_VALUE
        for (key in DealerCityMap.byName.keys) {
            if (key.length < 2) continue
            val idx = text.indexOf(key)
            if (idx < 0) continue
            if (idx < bestIndex || (idx == bestIndex && key.length > (bestKey?.length ?: 0))) {
                bestKey = key
                bestIndex = idx
            }
        }
        val key = bestKey ?: return null
        val code = DealerCityMap.byName[key] ?: return null
        val display = if (key.endsWith("市")) key else "$key 市"
        return display.replace(" 市", "市") to code
    }

    private fun str(o: JSONObject, key: String): String {
        if (!o.has(key) || o.isNull(key)) return ""
        return o.optString(key, "").trim()
    }

    internal fun parseDealers(body: String, vehicle: Pair<Double, Double>?): List<CloudDealer>? {
        return try {
            val root = JSONObject(body)
            if (root.optString("code", "") != "000000") return null
            val arr = root.optJSONObject("data")?.optJSONArray("result") ?: return emptyList()
            val list = ArrayList<CloudDealer>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = str(o, "dealerName")
                val address = str(o, "address").ifEmpty { str(o, "mainbusinessAddress") }
                if (name.isEmpty() || name.contains("没有服务网点") || address == "-") continue
                val lat = str(o, "latitude").toDoubleOrNull()
                val lng = str(o, "longitude").toDoubleOrNull()
                val dist = if (vehicle != null && lat != null && lng != null) {
                    haversineKm(vehicle.first, vehicle.second, lat, lng)
                } else null
                list += CloudDealer(
                    name = name,
                    shortName = str(o, "dealerShortName").ifEmpty { name },
                    address = address,
                    dealerCode = str(o, "dealerCode"),
                    dealerType = str(o, "dealerType"),
                    latitude = lat,
                    longitude = lng,
                    salesPhone = str(o, "salesHotline"),
                    servicePhone = str(o, "serviceCall"),
                    distanceKm = dist,
                )
            }
            list.sortedWith(compareBy({ it.distanceKm ?: Double.MAX_VALUE }, { it.name }))
        } catch (_: Exception) {
            null
        }
    }

    private fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return r * 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
    }

    private fun saveCache(app: Context, s: DealerCloudState) {
        try {
            val arr = JSONArray()
            s.dealers.forEach { d ->
                arr.put(JSONObject().put("name", d.name).put("shortName", d.shortName)
                    .put("address", d.address).put("dealerCode", d.dealerCode).put("dealerType", d.dealerType)
                    .put("latitude", d.latitude ?: JSONObject.NULL).put("longitude", d.longitude ?: JSONObject.NULL)
                    .put("salesPhone", d.salesPhone).put("servicePhone", d.servicePhone)
                    .put("distanceKm", d.distanceKm ?: JSONObject.NULL))
            }
            val o = JSONObject().put("dealers", arr).put("updatedAt", s.updatedAt)
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("cache_${s.cityCode}", o.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadCache(app: Context, cityCode: String, cityName: String): DealerCloudState? {
        try {
            val raw = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("cache_$cityCode", null) ?: return null
            val o = JSONObject(raw)
            val arr = o.optJSONArray("dealers") ?: return null
            val dealers = ArrayList<CloudDealer>()
            for (i in 0 until arr.length()) {
                val d = arr.optJSONObject(i) ?: continue
                dealers += CloudDealer(
                    name = d.optString("name", ""), shortName = d.optString("shortName", ""),
                    address = d.optString("address", ""), dealerCode = d.optString("dealerCode", ""),
                    dealerType = d.optString("dealerType", ""),
                    latitude = if (d.isNull("latitude")) null else d.optDouble("latitude"),
                    longitude = if (d.isNull("longitude")) null else d.optDouble("longitude"),
                    salesPhone = d.optString("salesPhone", ""), servicePhone = d.optString("servicePhone", ""),
                    distanceKm = if (d.isNull("distanceKm")) null else d.optDouble("distanceKm"),
                )
            }
            if (dealers.isEmpty()) return null
            return DealerCloudState(
                cityName = cityName, cityCode = cityCode, loading = false, loaded = true,
                dealers = dealers, updatedAt = o.optLong("updatedAt", 0L),
            )
        } catch (_: Exception) {
            return null
        }
    }
}