package com.hqzl.car

import com.hqzl.car.VehicleRefresh.Section
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class VehicleReadEndpoint { RESOLVE, PROFILE, SNAPSHOT, LOCATION, STATS, HISTORY, WEEK, TRIPS }

internal data class VehicleReadResponse(
    val ok: Boolean = false, val body: String = "", val resolvedVin: String = "",
    val resolvedVinPreferred: Boolean = false,
)

/** OS and gateway boundary. Only opaque session identity reaches the coordinator. */
internal interface VehicleReadIo {
    fun scope(): Any?
    fun vin(): String
    fun setVin(value: String)
    fun onDispatchThread(): Boolean
    fun post(task: () -> Unit)
    fun postDelayed(delayMs: Long, task: () -> Unit)
    fun nowMillis(): Long
    fun request(endpoint: VehicleReadEndpoint, callback: (VehicleReadResponse) -> Unit)
    fun reverseGeocode(lat: String, lng: String, callback: (VehicleReadResponse) -> Unit)
}

/** Production read orchestration, serialized by its dispatch queue. */
internal class VehicleReadTransport(private val repository: VehicleRepository) {
    private var selectionScope: Any? = null
    private var explicitVin: String? = null
    private var lastStoredVin: String? = null

    fun sync(io: VehicleReadIo, force: Boolean) = start(io, force, explicitSelection = null)

    private fun start(io: VehicleReadIo, force: Boolean, explicitSelection: String?) {
        if (!io.onDispatchThread()) {
            io.post { start(io, force, explicitSelection) }
            return
        }
        val scope = io.scope()
        if (selectionScope !== scope) {
            selectionScope = scope
            explicitVin = null
            lastStoredVin = null
        }
        if (scope == null) {
            repository.scopeChanged(null)
            return
        }
        val knownVehicle = repository.activeVehicle()
        val storedVin = io.vin()
        val vehicleChangedElsewhere = lastStoredVin?.let { it != storedVin } == true
        lastStoredVin = storedVin
        if (vehicleChangedElsewhere || explicitSelection != null) {
            explicitVin = explicitSelection ?: storedVin.takeIf { it.length == 17 }
        }
        val requested = explicitVin
        if (vehicleChangedElsewhere || explicitSelection != null) repository.scopeChanged(null)
        val batch = repository.begin(scope, force || vehicleChangedElsewhere) ?: return
        val selection = VehicleSelectionFence(storedVin)

        fun valid(): Boolean {
            // Read current credentials at callback time, not Compose's last observer notification.
            val currentScope = io.scope()
            if (currentScope !== scope) {
                repository.scopeChanged(currentScope)
                return false
            }
            if (!repository.accepts(batch)) return false
            val observed = io.vin()
            if (selection.matches(observed)) return true
            // A choice made while discovery was pending wins over its older callback.
            repository.scopeChanged(null)
            explicitVin = observed.takeIf { it.length == 17 }
            start(io, force = true, explicitSelection = explicitVin)
            return false
        }
        fun request(endpoint: VehicleReadEndpoint, callback: (VehicleReadResponse) -> Unit) {
            try { io.request(endpoint, callback) }
            catch (_: RuntimeException) { callback(VehicleReadResponse()) }
        }
        fun fetch(section: Section, endpoint: VehicleReadEndpoint, after: (VehicleRepository.Derived) -> Unit = {}) {
            request(endpoint) { result ->
                io.post {
                    if (valid() && io.vin() == repository.activeVehicle()) {
                        repository.receive(batch, section, result.ok, result.body)?.let(after)
                    }
                }
            }
        }
        fun lookupGeo(lat: Double, lng: Double, timeoutMs: Long? = null, callback: (String?) -> Unit) {
            val (x, y) = wgs2gcj(lat, lng)
            var delivered = false
            fun complete(body: String?) {
                if (!delivered && valid() && io.vin() == repository.activeVehicle()) {
                    delivered = true
                    callback(body)
                }
            }
            val apply: (VehicleReadResponse) -> Unit = { result ->
                io.post { complete(result.body.takeIf { result.ok }) }
            }
            if (timeoutMs != null) io.postDelayed(timeoutMs) { complete(null) }
            try { io.reverseGeocode(String.format(Locale.US, "%.6f", x), String.format(Locale.US, "%.6f", y), apply) }
            catch (_: RuntimeException) { apply(VehicleReadResponse()) }
        }

        io.postDelayed(30_000) { if (valid()) repository.timeout(batch) }
        var resolvedOnce = false
        request(VehicleReadEndpoint.RESOLVE) { resolved ->
            io.post root@{
                if (resolvedOnce || !valid()) return@root
                resolvedOnce = true
                var profileOnce = false
                request(VehicleReadEndpoint.PROFILE) { profileResult ->
                    io.post profile@{
                        if (profileOnce || !valid()) return@profile
                        profileOnce = true
                        val body = profileResult.body
                        val profile = body.takeIf { profileResult.ok }?.let { VehicleResponseParser.parseVehicle(it, requested) }
                        val resolvedVin = resolved.resolvedVin.takeIf { resolved.ok }
                        val vin = chooseReadVehicle(requested, profile?.vin, resolvedVin,
                            knownVehicle.takeUnless { vehicleChangedElsewhere }, resolved.resolvedVinPreferred)
                        if (vin == null) {
                            repository.receive(batch, Section.PROFILE, false, "")
                            for (section in Section.entries) if (section != Section.PROFILE) {
                                repository.receive(batch, section, false, "")
                            }
                            return@profile
                        }
                        if (!repository.chooseVehicle(batch, vin)) return@profile
                        // Only the live read batch can publish the resolved vehicle. API callbacks no longer write it.
                        io.setVin(vin)
                        selection.published(vin)
                        lastStoredVin = vin
                        repository.receive(batch, Section.PROFILE, profileResult.ok, body)
                        fetch(Section.SNAPSHOT, VehicleReadEndpoint.SNAPSHOT)
                        fetch(Section.LOCATION, VehicleReadEndpoint.LOCATION) { derived ->
                            derived.location?.let { location ->
                                lookupGeo(location.lat, location.lng) { address ->
                                    address?.let { repository.address(batch, location, it) }
                                }
                            }
                        }
                        fetch(Section.STATS, VehicleReadEndpoint.STATS)
                        fetch(Section.HISTORY, VehicleReadEndpoint.HISTORY)
                        fetch(Section.WEEK, VehicleReadEndpoint.WEEK)
                        fetch(Section.TRIPS, VehicleReadEndpoint.TRIPS) { derived ->
                            val seen = hashSetOf<String>()
                            fun place(key: String?, point: VehicleResponseParser.Coordinates?) {
                                if (key == null || point == null || !seen.add(key)) return
                                if (!repository.beginTripPlace(batch, key)) return
                                lookupGeo(point.lat, point.lng, timeoutMs = 15_000L) {
                                    repository.place(batch, key, it)
                                }
                            }
                            for (entry in recentTripPlaces(derived.trips, io.nowMillis())) {
                                place(entry.trip.startKey, entry.start)
                                place(entry.trip.endKey, entry.end)
                            }
                        }
                    }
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

}
