package com.hqzl.car

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/** Parsing only: transport success, snapshot ownership and state updates belong to the caller. */
internal object VehicleResponseParser {
    data class VehicleInfo(
        val seriesName: String, val yearTrim: String, val modelFull: String,
        val plate: String?, val vin: String?,
    )
    data class Snapshot(
        val mileage: Int?, val battery: Int?, val oilPct: Int?, val oilLiters: Double?,
        val tireAvg: Double?, val rangeKm: Int? = null, val online: Boolean?, val telemetryUpdatedAtMs: Long?,
        val locked: Boolean? = null,
        val doorLF: Boolean? = null, val doorRF: Boolean? = null,
        val doorLR: Boolean? = null, val doorRR: Boolean? = null,
        val doorsOpen: Boolean? = null, val windowsOpen: Boolean? = null, val sunroofOpen: Boolean? = null,
        val trunkOpen: Boolean? = null, val engineOn: Boolean? = null, val acOn: Boolean? = null,
        val hostHeat: Boolean? = null, val viceHeat: Boolean? = null,
        val driverVent: Boolean? = null, val passengerVent: Boolean? = null, val mirrorHeat: Boolean? = null,
        val outsideTemp: Double? = null, val cabinTemp: Double? = null,
    )
    data class Location(val lat: Double, val lng: Double, val addr: String)
    data class ReverseGeo(val title: String, val addr: String, val full: String, val pill: String, val adcode: String = "")
    data class DriveStats(val activeDays: Int?, val driveTotalKm: Int?)
    data class DriveHistory(val score: Double?, val driveTotalKm: Int?, val totalTrips: Int?,
                            val avgSpeed: Double?, val avgFuel: Double?,
                            val rapidAccel: Int? = null, val rapidBrake: Int? = null,
                            val sharpTurn: Int? = null, val exceedSpeed: Int? = null,
                            val comment: String? = null)
    data class DriveWeek(val weekKm: Int?, val avgSpeed: Double?, val avgFuel: Double?)
    data class Coordinates(val lat: Double, val lng: Double)
    data class TripEntry(val trip: HqTrip, val start: Coordinates?, val end: Coordinates?)

    private fun root(body: String): JSONObject? = try {
        JSONObject(body)
    } catch (_: org.json.JSONException) {
        null
    }

    private fun num(o: JSONObject?, key: String): Double? {
        val n = when (val v = o?.opt(key)) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull()
            else -> null
        }
        return n?.takeIf { it.isFinite() }
    }

    fun parseVehicle(body: String, selectedVin: String? = null): VehicleInfo? {
        val rows = root(body)?.optJSONObject("data")?.optJSONArray("vehicleInfoVO") ?: return null
        for (i in 0 until rows.length()) {
            val item = rows.optJSONObject(i) ?: continue
            val vehicle = item.optJSONObject("vehicleInfo") ?: continue
            val vin = vehicle.optString("vin", "").trim()
            if (vin.length == 17 && (selectedVin == null || selectedVin == vin)) {
                return vehicleInfo(item, vehicle, vin)
            }
        }
        return null
    }

    private fun vehicleInfo(item: JSONObject, vehicle: JSONObject, vin: String): VehicleInfo {
        val brand = vehicle.optString("brandName", "红旗").ifBlank { "红旗" }
        val series = vehicle.optString("seriesName", "").trim()
        val year = vehicle.optString("modelYear", "").trim()
        val trim = vehicle.optString("modelShortName", "").ifBlank { vehicle.optString("tdsModelName", "") }
            .replace(Regex("^[A-Za-z0-9\\s\\-]+"), "").trim()
        val base = (brand + " " + series).trim()
        val yearTrim = listOf(year, trim).filter { it.isNotEmpty() }.joinToString(" ")
        val full = buildString {
            append(base)
            if (year.isNotEmpty()) append(" · ").append(year)
            if (trim.isNotEmpty()) append(" ").append(trim)
        }
        val plate = item.optJSONObject("vehAccRelVo")?.optString("vehicleNumber", "")?.trim()
        return VehicleInfo(base, yearTrim, full, plate?.takeIf { it.isNotEmpty() }, vin)
    }

    fun parseSnapshot(body: String): Snapshot? {
        val result = root(body)?.optJSONObject("result") ?: return null
        val data = result.optJSONObject("mapData")?.takeIf { it.length() > 0 } ?: return null
        fun looseNum(v: Any?): Double? {
            val n = when (v) {
                is Number -> v.toDouble()
                is String -> v.trim().toDoubleOrNull()
                    ?: Regex("-?\\d+(?:\\.\\d+)?").find(v)?.value?.toDoubleOrNull()
                else -> null
            }
            return n?.takeIf { it.isFinite() }
        }
        fun value(k: String) = looseNum(data.optJSONObject(k)?.opt("val"))
        // 官方信号口径（红旗车况 SDK）：
        // RemainingOilPercent = 剩余油量百分比；V175 = 剩余油量；V299 = 剩余油量（旧口径，正值×4L）
        // V176 = 蓄电池（旧车机常作油量百分比兜底）；V054 = 空调温度，不能当油量。
        val pctDirect = value("RemainingOilPercent")?.roundToInt()?.takeIf { it in 0..100 }
        val liters175 = value("V175")?.takeIf { it > 0.0 && it <= 200.0 }
        val liters299 = value("V299")?.takeIf { it > 0.0 }
            ?.let { (it * 4.0).takeIf { v -> v.isFinite() && v <= 200.0 } }
        val pct176 = value("V176")?.roundToInt()?.takeIf { it in 1..100 }
        val (pct, liters) = when {
            pctDirect != null && pctDirect > 0 -> pctDirect to (liters175 ?: liters299)
            liters175 != null -> pctOf(liters175) to liters175
            liters299 != null -> pctOf(liters299) to liters299
            pct176 != null -> pct176 to (pct176 / 100.0 * 58.0)
            pctDirect != null -> pctDirect to null
            else -> null to null
        }
        // 官方直接下发的续航里程信号（有则优先原样使用，不靠油量/油耗推算）
        fun plainNum(k: String): Double? = looseNum(result.opt(k))
            ?: looseNum(root(body)?.optJSONObject("result")?.opt(k))
        val directRange = listOf(
            "endurance", "V552", "fuelCltcRemainingMileage", "fuelWltcRemainingMileage",
            "fuelNedcRemainingMileage", "fuelSumRemainingMileage", "V133",
        ).firstNotNullOfOrNull { k ->
            (value(k) ?: plainNum(k))?.takeIf { it > 0.0 && it < 2000.0 }?.roundToInt()
        }
        val tires = listOf("V021", "V022", "V023", "V024").mapNotNull { value(it)?.div(100.0) }
        val tireAvg = if (tires.isEmpty()) null else
            ((tires.sum() / tires.size) * 10.0).takeIf { it.isFinite() }?.roundToInt()?.div(10.0)
        val net = data.optJSONObject("V537")?.optString("val", "")?.takeIf { it.isNotBlank() }
        fun sigOn(k: String): Boolean? = value(k)?.let { it != 0.0 }
        fun sigAny(vararg keys: String): Boolean? {
            var found = false
            var on = false
            for (k in keys) {
                val v = value(k)
                if (v != null) {
                    found = true
                    if (v != 0.0) on = true
                }
            }
            return if (found) on else null
        }
        fun tempOf(k: String): Double? = value(k)?.takeIf { it > -39.0 && it < 100.0 }
        val doorLF = sigOn("V003")
        val doorRF = sigOn("V004")
        val doorLR = sigOn("V005")
        val doorRR = sigOn("V006")
        val doorsOpen = sigAny("V003", "V004", "V005", "V006")
        val lockAny = sigAny("V143", "V173", "V172", "V174")
        val locked = if (lockAny != null) (!lockAny && doorsOpen != true) else null
        val batteryPct = value("V536")?.takeIf { it in 0.0..100.0 }
            ?: value("V176")?.takeIf { it in 0.0..100.0 }
        return Snapshot(
            value("V015")?.roundToInt(), batteryPct?.roundToInt(),
            pct, liters, tireAvg, directRange, net?.let { !OFFLINE.containsMatchIn(it) },
            result.optLong("onlineTime", 0L).takeIf { it > 0 },
            locked = locked,
            doorLF = doorLF, doorRF = doorRF, doorLR = doorLR, doorRR = doorRR,
            doorsOpen = doorsOpen,
            windowsOpen = sigAny("V148", "V147", "V146", "V145"),
            sunroofOpen = sigOn("V149"),
            trunkOpen = sigOn("V002"),
            engineOn = sigAny("P001", "V399", "V400", "V059"),
            acOn = sigAny("V046"),
            hostHeat = sigOn("V317"), viceHeat = sigOn("V316"),
            driverVent = sigOn("V573"), passengerVent = sigOn("V574"),
            mirrorHeat = sigAny("V504", "V505"),
            outsideTemp = tempOf("V544"), cabinTemp = tempOf("V543"),
        ).takeIf { it.mileage != null || it.battery != null || it.oilPct != null ||
            it.oilLiters != null || it.tireAvg != null || it.rangeKm != null || it.online != null ||
            it.telemetryUpdatedAtMs != null || it.locked != null || it.acOn != null }
    }

    private fun pctOf(liters: Double): Int? =
        (liters / 58.0 * 100.0).takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 100)

    fun parseLocation(body: String): Location? {
        val loc = root(body)?.optJSONObject("location") ?: return null
        return Location(num(loc, "latitude")?.takeIf { it in -90.0..90.0 } ?: return null,
            num(loc, "longitude")?.takeIf { it in -180.0..180.0 } ?: return null,
            loc.optString("address", "").trim())
    }

    fun parseRegeo(body: String): ReverseGeo? {
        val d = root(body)?.optJSONObject("data") ?: return null
        val prov = d.optString("province", "").trim()
        val city = d.optString("city", "").trim()
        val dist = d.optString("district", "").trim()
        val sb = StringBuilder().append(prov)
        if (city.isNotEmpty() && city != prov) sb.append(city)
        if (dist.isNotEmpty() && dist != city) sb.append(dist)
        val road = d.optJSONArray("road_list")?.optJSONObject(0)?.optString("name", "")
            ?.removePrefix("在")?.trim().orEmpty()
        val pos = d.optString("pos", "").split(Regex("[,，]")).firstOrNull()
            ?.replace(Regex("^在"), "")?.removeSuffix("附近")?.trim().orEmpty()
        val near = if (pos.isNotEmpty() && pos.length <= 14) pos else road
        val town = d.optString("township", "").ifBlank { d.optString("town", "") }.trim()
        if (town.isNotEmpty() && !sb.endsWith(town)) sb.append(town)
        val base = sb.toString()
        val addr = base + if (near.isNotEmpty()) " · $near" else ""
        val full = base + near
        val title = near.ifEmpty { road.ifEmpty { dist.ifEmpty { city.ifEmpty { "车辆位置" } } } }
        val cs = city.ifEmpty { prov }.removeSuffix("市")
        val ds = dist.removeSuffix("区")
        val adcode = d.optString("adcode", "").ifBlank { d.optString("districtadcode", "") }.trim()
        return ReverseGeo(title, addr, full, (if (cs.isNotEmpty()) cs else "车辆") + " · " +
            (if (ds.isNotEmpty()) ds else title), adcode)
    }

    private fun firstResult(body: String): JSONObject? = when (val result = root(body)?.opt("result")) {
        is JSONArray -> result.optJSONObject(0)
        is JSONObject -> result
        else -> null
    }

    fun parseDriveSta(body: String): DriveStats? {
        val d = root(body)?.optJSONObject("data") ?: return null
        return DriveStats(num(d, "activeDays")?.roundToInt(), num(d, "totalMileage")?.roundToInt())
            .takeIf { it.activeDays != null || it.driveTotalKm != null }
    }

    private fun fuelOf(o: JSONObject): Double? {
        num(o, "avgFuelConsumer")?.takeIf { it > 0 }?.let { return it }
        val tot = num(o, "totalFuelConsumer")?.takeIf { it > 0 }
        val km = num(o, "travelOdograph")?.takeIf { it > 0 }
        if (tot != null && km != null) (tot * 100.0 / km).takeIf { it.isFinite() }?.let { return it }
        return num(o, "fuelConsumerStats")?.takeIf { it > 0 }
    }

    fun parseDriveHist(body: String): DriveHistory? {
        val h = firstResult(body) ?: return null
        return DriveHistory(num(h, "score"), num(h, "travelOdograph")?.takeIf { it > 0 }?.roundToInt(),
            num(h, "travelNum")?.takeIf { it > 0 }?.roundToInt(),
            num(h, "avgSpeed")?.takeIf { it > 0 }, fuelOf(h),
            rapidAccel = num(h, "rapidAccelerateNum")?.roundToInt(),
            rapidBrake = num(h, "rapidDecelerationNum")?.roundToInt(),
            sharpTurn = num(h, "sharpTurnNum")?.roundToInt(),
            exceedSpeed = num(h, "exceedSpeedNum")?.roundToInt(),
            comment = h.optString("comment", "").trim().takeIf { it.isNotEmpty() })
    }

    fun parseWeek(body: String): DriveWeek? {
        val w = firstResult(body) ?: return null
        return DriveWeek(num(w, "travelOdograph")?.roundToInt(),
            num(w, "avgSpeed")?.takeIf { it > 0 }, fuelOf(w))
    }

    fun parseDriveList(body: String): List<TripEntry>? {
        val arr = root(body)?.optJSONArray("result") ?: return null
        val rows = ArrayList<TripEntry>()
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            fun coords(prefix: String): Coordinates? {
                val lat = num(t, prefix + "latitude")?.takeIf { it in -90.0..90.0 } ?: return null
                val lng = num(t, prefix + "longitude")?.takeIf { it in -180.0..180.0 } ?: return null
                return Coordinates(lat, lng)
            }
            val startTime = num(t, "startTime")?.toLong()?.takeIf { it > 0L } ?: continue
            val distance = num(t, "travelOdograph")?.takeIf { it in 0.0..Int.MAX_VALUE.toDouble() } ?: continue
            val start = coords("start")
            val end = coords("end")
            fun key(c: Coordinates?) = c?.let { String.format(Locale.US, "%.4f,%.4f", it.lat, it.lng) }
            rows += TripEntry(HqTrip(
                startTime, num(t, "endTime")?.toLong() ?: 0L,
                distance, num(t, "score")?.roundToInt(),
                num(t, "travelTime")?.toLong() ?: 0L, key(start), key(end),
            ), start, end)
        }
        // An actual empty array is an authoritative empty response; malformed rows are not.
        return rows.takeIf { it.isNotEmpty() || arr.length() == 0 }
    }

    private val OFFLINE = Regex("离线|不在线|offline", RegexOption.IGNORE_CASE)
}

/** Match the visible recent rows: start from validated trips in source order and skip future entries. */
internal fun recentTripPlaces(trips: List<VehicleResponseParser.TripEntry>, now: Long) =
    trips.asSequence().filter { it.trip.startTime <= now }.take(4)
