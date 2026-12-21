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
        val tireAvg: Double?, val online: Boolean?, val telemetryUpdatedAtMs: Long?,
    )
    data class Location(val lat: Double, val lng: Double, val addr: String)
    data class ReverseGeo(val title: String, val addr: String, val full: String, val pill: String)
    data class DriveStats(val activeDays: Int?, val driveTotalKm: Int?)
    data class DriveHistory(val score: Double?, val driveTotalKm: Int?, val totalTrips: Int?,
                            val avgSpeed: Double?, val avgFuel: Double?)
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
        fun value(k: String) = num(data.optJSONObject(k), "val")
        val o299 = value("V299")
        val o176 = value("V176")
        val o054 = value("V054")
        val liters299 = o299?.takeIf { it >= 0 }?.let { (it * 4.0).takeIf { v -> v.isFinite() } }
        val (pct, liters) = when {
            liters299 != null -> pctOf(liters299) to liters299
            o176 != null -> {
                val rounded = o176.roundToInt().coerceIn(0, 100)
                rounded to rounded / 100.0 * 58.0
            }
            o054 != null -> pctOf(o054) to o054
            else -> null to null
        }
        val tires = listOf("V021", "V022", "V023", "V024").mapNotNull { value(it)?.div(100.0) }
        val tireAvg = if (tires.isEmpty()) null else
            ((tires.sum() / tires.size) * 10.0).takeIf { it.isFinite() }?.roundToInt()?.div(10.0)
        val net = data.optJSONObject("V537")?.optString("val", "")?.takeIf { it.isNotBlank() }
        return Snapshot(
            value("V015")?.roundToInt(), value("V536")?.takeIf { it in 0.0..100.0 }?.roundToInt(),
            pct, liters, tireAvg, net?.let { !OFFLINE.containsMatchIn(it) },
            result.optLong("onlineTime", 0L).takeIf { it > 0 },
        ).takeIf { it.mileage != null || it.battery != null || it.oilPct != null ||
            it.oilLiters != null || it.tireAvg != null || it.online != null || it.telemetryUpdatedAtMs != null }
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
        return ReverseGeo(title, addr, full, (if (cs.isNotEmpty()) cs else "车辆") + " · " +
            (if (ds.isNotEmpty()) ds else title))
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
            num(h, "avgSpeed")?.takeIf { it > 0 }, fuelOf(h))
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
