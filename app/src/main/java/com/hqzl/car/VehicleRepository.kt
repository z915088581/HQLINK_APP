package com.hqzl.car

import com.hqzl.car.VehicleRefresh.Batch
import com.hqzl.car.VehicleRefresh.Section
import com.hqzl.car.VehicleRefresh.Status
import com.hqzl.car.VehicleResponseParser as Parser

internal const val UNKNOWN_TRIP_PLACE = "未知地点"

/** Immutable latest-successful state per independently fetched section. */
internal data class VehicleReadData(
    val profile: Parser.VehicleInfo? = null,
    val resolvedVin: String? = null,
    val telemetry: Parser.Snapshot? = null,
    val location: Parser.Location? = null,
    val address: Parser.ReverseGeo? = null,
    val stats: Parser.DriveStats? = null,
    val history: Parser.DriveHistory? = null,
    val week: Parser.DriveWeek? = null,
    val trips: List<HqTrip>? = null,
    val tripPlaces: Map<String, String> = emptyMap(),
    val pendingTripPlaces: Set<String> = emptySet(),
    val failedVisibleTripPlaceKeys: Set<String> = emptySet(),
) {
    fun tripPlaceLabel(key: String?): String = when {
        key == null -> "未记录位置"
        key in pendingTripPlaces -> "解析中…"
        else -> tripPlaces[key] ?: UNKNOWN_TRIP_PLACE
    }

    val driveTotalKm get() = history?.driveTotalKm ?: stats?.driveTotalKm
    val avgFuel get() = history?.avgFuel ?: week?.avgFuel
    val avgSpeed get() = history?.avgSpeed ?: week?.avgSpeed
    val hasData get() = listOf(profile, telemetry, location, stats, history, week, trips).any { it != null }
}

internal data class VehicleReadView(
    val data: VehicleReadData = VehicleReadData(),
    val status: Status = Status.IDLE,
    val retained: Set<Section> = emptySet(),
    val scope: Any? = null,
) {
    val canRetryTripPlaces get() = status == Status.CURRENT &&
        data.failedVisibleTripPlaceKeys.isNotEmpty()

    val notice: String? get() = when (status) {
        Status.CURRENT -> if (canRetryTripPlaces) "部分行程地点未解析" else null
        Status.PARTIAL -> if (retained.isNotEmpty()) "部分数据未更新，保留上次结果" else "部分车辆数据未同步"
        Status.FAILED -> if (retained.isNotEmpty()) "刷新失败，显示上次车辆数据" else "未能同步实车数据，官方数据暂不可用"
        Status.LOADING -> if (data.hasData) "正在刷新，暂显示已取得的数据" else null
        else -> null
    }
}

/** Read-side coordination shared by the live callback adapter and offline fixture tests. */
internal class VehicleRepository(private val publish: (VehicleReadView) -> Unit = {}) {
    private val refresh = VehicleRefresh()
    private var scope: Any? = null
    private var vehicle: String? = null
    private var vehicleChosen = false
    private var data = VehicleReadData()
    private val retained = mutableSetOf<Section>()
    val view get() = VehicleReadView(data, refresh.status, retained.toSet(), scope)

    fun scopeChanged(scope: Any?) {
        if (this.scope == scope) return
        this.scope = scope
        vehicle = null
        vehicleChosen = false
        refresh.begin(null, false)
        data = VehicleReadData()
        retained.clear()
        publish(view)
    }

    fun begin(scope: Any?, force: Boolean): Batch? {
        scopeChanged(scope)
        return refresh.begin(scope, force)?.also {
            vehicleChosen = false
            if (data.pendingTripPlaces.isNotEmpty()) data = data.copy(pendingTripPlaces = emptySet())
            retained.clear()
            publish(view)
        }
    }

    fun accepts(batch: Batch) = refresh.accepts(batch)
    fun activeVehicle() = vehicle

    /** A newly discovered vehicle must not inherit data from the previous vehicle. */
    fun chooseVehicle(batch: Batch, vin: String): Boolean {
        if (!accepts(batch) || vehicleChosen) return false
        vehicleChosen = true
        if (vehicle != vin) {
            vehicle = vin
            data = VehicleReadData(resolvedVin = vin)
            retained.clear()
            publish(view)
        }
        return true
    }

    class Derived(
        val location: Parser.Location? = null,
        val trips: List<Parser.TripEntry> = emptyList(),
    )

    fun receive(batch: Batch, section: Section, ok: Boolean, body: String): Derived? {
        if (!accepts(batch) || refresh.finished(section)) return null
        var derived = Derived()
        fun <T : Any> complete(parse: (String) -> T?, update: (T) -> VehicleReadData): Boolean {
            val value = if (ok) parse(body) else null
            val taken = refresh.finish(batch, section, value != null) {
                if (value != null) data = update(value)
            }
            if (taken && value == null && hasPrior(section)) retained.add(section)
            return taken
        }
        val taken = when (section) {
            Section.PROFILE -> complete({ Parser.parseVehicle(it, vehicle) }) { data.copy(profile = it) }
            Section.SNAPSHOT -> complete(Parser::parseSnapshot) { data.copy(telemetry = it) }
            Section.LOCATION -> complete(Parser::parseLocation) { location ->
                derived = Derived(location = location)
                val samePoint = data.location?.let { it.lat == location.lat && it.lng == location.lng } == true
                data.copy(location = location, address = data.address.takeIf { samePoint })
            }
            Section.STATS -> complete(Parser::parseDriveSta) { data.copy(stats = it) }
            Section.HISTORY -> complete(Parser::parseDriveHist) { data.copy(history = it) }
            Section.WEEK -> complete(Parser::parseWeek) { data.copy(week = it) }
            Section.TRIPS -> complete(Parser::parseDriveList) { trips ->
                derived = Derived(trips = trips)
                val activeKeys = trips.flatMap { listOfNotNull(it.trip.startKey, it.trip.endKey) }.toSet()
                data.copy(
                    trips = trips.map { it.trip },
                    tripPlaces = data.tripPlaces.filterKeys { it in activeKeys },
                    failedVisibleTripPlaceKeys = emptySet(),
                )
            }
        }
        if (!taken) return null
        publish(view)
        return derived
    }

    fun address(batch: Batch, location: Parser.Location, body: String) {
        if (!accepts(batch) || data.location != location) return
        val address = Parser.parseRegeo(body)?.takeIf { it.addr.isNotEmpty() } ?: return
        data = data.copy(address = address)
        publish(view)
    }

    fun beginTripPlace(batch: Batch, key: String): Boolean {
        if (!accepts(batch) || key in data.pendingTripPlaces ||
            data.trips?.any { it.startKey == key || it.endKey == key } != true
        ) return false
        if (key in data.tripPlaces) return false
        data = data.copy(
            pendingTripPlaces = data.pendingTripPlaces + key,
            failedVisibleTripPlaceKeys = data.failedVisibleTripPlaceKeys - key,
        )
        publish(view)
        return true
    }

    fun place(batch: Batch, key: String, body: String?) {
        if (!accepts(batch) || key !in data.pendingTripPlaces) return
        val address = body?.let(Parser::parseRegeo)?.takeIf { it.addr.isNotEmpty() }
        val name = address?.title?.takeIf { it.isNotEmpty() }
            ?: address?.addr?.substringAfterLast(" · ")?.takeIf { it.isNotEmpty() }
        // Only real addresses enter the cache. Record failures only for attempted visible rows.
        data = data.copy(
            tripPlaces = if (name != null) data.tripPlaces + (key to name) else data.tripPlaces,
            pendingTripPlaces = data.pendingTripPlaces - key,
            failedVisibleTripPlaceKeys = if (name == null) data.failedVisibleTripPlaceKeys + key
            else data.failedVisibleTripPlaceKeys - key,
        )
        publish(view)
    }

    fun timeout(batch: Batch) {
        val unfinished = Section.entries.filterNot { refresh.finished(it) }
        if (!refresh.timeout(batch)) return
        retained += unfinished.filter(::hasPrior)
        if (data.pendingTripPlaces.isNotEmpty()) {
            data = data.copy(
                failedVisibleTripPlaceKeys = data.failedVisibleTripPlaceKeys + data.pendingTripPlaces,
                pendingTripPlaces = emptySet(),
            )
        }
        publish(view)
    }

    private fun hasPrior(section: Section) = when (section) {
        Section.PROFILE -> data.profile != null
        Section.SNAPSHOT -> data.telemetry != null
        Section.LOCATION -> data.location != null
        Section.STATS -> data.stats != null
        Section.HISTORY -> data.history != null
        Section.WEEK -> data.week != null
        Section.TRIPS -> data.trips != null
    }
}
