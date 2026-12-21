package com.hqzl.car

import com.hqzl.car.VehicleReadEndpoint.*
import com.hqzl.car.VehicleRefresh.Status

private typealias Reply = (VehicleReadResponse) -> Unit

private class QueuedReadIo : VehicleReadIo {
    var currentScope: Any? = Any()
    var selectedVin = ""
    var vinReads = 0
    var broken: VehicleReadEndpoint? = null
    val writes = mutableListOf<String>()
    val requests = mutableListOf<Pair<VehicleReadEndpoint, Reply>>()
    val geo = mutableListOf<Reply>()
    private val posted = ArrayDeque<() -> Unit>()
    private val delayed = mutableListOf<Pair<Long, () -> Unit>>()
    private var dispatching = false
    private var now = 1_800_000_000_000L

    override fun scope() = currentScope
    override fun vin(): String { vinReads++; return selectedVin }
    override fun setVin(value: String) { selectedVin = value; writes += value }
    override fun onDispatchThread() = dispatching
    override fun post(task: () -> Unit) { posted.addLast(task) }
    override fun postDelayed(delayMs: Long, task: () -> Unit) { delayed += now + delayMs to task }
    override fun nowMillis() = now
    override fun request(endpoint: VehicleReadEndpoint, callback: Reply) {
        check(dispatching)
        requests += endpoint to callback
        if (endpoint == broken) throw IllegalStateException("synthetic transport failure")
    }
    override fun reverseGeocode(lat: String, lng: String, callback: Reply) {
        check(dispatching && lat.contains('.') && lng.contains('.'))
        geo += callback
    }
    fun count(endpoint: VehicleReadEndpoint) = requests.count { it.first == endpoint }
    fun last(endpoint: VehicleReadEndpoint) = requests.last { it.first == endpoint }.second
    fun drain() {
        check(!dispatching)
        dispatching = true
        try {
            var left = 500
            while (posted.isNotEmpty()) { check(left-- > 0); posted.removeFirst()() }
        } finally { dispatching = false }
    }
    fun advance(ms: Long) {
        now += ms
        val due = delayed.filter { it.first <= now }
        delayed.removeAll(due.toSet())
        due.sortedBy { it.first }.forEach { post(it.second) }
        drain()
    }
}

private const val A = "SYNTHETIC00000001"
private const val B = "SYNTHETIC00000002"
private fun lookup(vin: String) = VehicleReadResponse(ok = true, resolvedVin = vin)
private fun profile(vin: String) = VehicleReadResponse(ok = true,
    body = """{"data":{"vehicleInfoVO":[{"vehicleInfo":{"vin":"$vin"}}]}}""")
private fun location(addr: String) = VehicleReadResponse(ok = true,
    body = """{"location":{"latitude":39.9,"longitude":116.4,"address":"$addr"}}""")
private val geoResponse = VehicleReadResponse(ok = true, body = """{"data":{"city":"Synthetic city"}}""")

private fun tripAddressTimeouts() {
    for (settlePrimary in listOf(true, false)) {
        val repo = VehicleRepository()
        val io = QueuedReadIo()
        val transport = VehicleReadTransport(repo)
        fun reply(callback: Reply, result: VehicleReadResponse) { callback(result); io.drain() }
        fun reply(endpoint: VehicleReadEndpoint, body: String) =
            reply(io.last(endpoint), VehicleReadResponse(ok = true, body = body))
        fun discover(force: Boolean) {
            transport.sync(io, force); io.drain()
            reply(io.last(RESOLVE), lookup(A))
            reply(io.last(PROFILE), profile(A))
        }
        fun trips() = reply(TRIPS, """{"result":[{"startTime":1799999990000,"travelOdograph":4,"startlatitude":39.9,"startlongitude":116.4,"endlatitude":39.8,"endlongitude":116.3}]}""")
        fun settle() {
            reply(SNAPSHOT, """{"result":{"mapData":{"V015":{"val":500}}}}""")
            reply(STATS, """{"data":{"activeDays":1}}""")
            reply(HISTORY, """{"result":{"score":90}}""")
            reply(WEEK, """{"result":{"travelOdograph":4}}""")
            reply(io.last(LOCATION), location("known"))
        }
        discover(false)
        if (!settlePrimary) io.advance(25_000)
        trips()
        val trip = repo.view.data.trips!!.single()
        val start = checkNotNull(trip.startKey)
        val end = checkNotNull(trip.endKey)
        fun label(key: String) = repo.view.data.tripPlaceLabel(key)
        check(io.geo.size == 2 && label(start) == "解析中…" && label(end) == "解析中…")
        val late = io.geo[1]
        reply(io.geo[0], geoResponse)
        if (settlePrimary) settle()
        check(repo.view.status == if (settlePrimary) Status.CURRENT else Status.LOADING)
        io.advance(if (settlePrimary) 14_999 else 4_999)
        check(label(start) == "Synthetic city" && label(end) == "解析中…")
        io.advance(1)
        check(label(start) == "Synthetic city" && label(end) == UNKNOWN_TRIP_PLACE)
        check(repo.view.data.pendingTripPlaces.isEmpty())
        check(repo.view.status == if (settlePrimary) Status.CURRENT else Status.PARTIAL)
        check(!settlePrimary || (repo.view.canRetryTripPlaces && repo.view.notice != null))
        reply(late, geoResponse) // Timed-out callbacks cannot rescue or overwrite a label.
        check(label(end) == UNKNOWN_TRIP_PLACE)

        discover(true)
        val beforeRetry = io.geo.size
        trips()
        check(io.geo.size == beforeRetry + 1 && label(start) == "Synthetic city" && label(end) == "解析中…")
        reply(late, geoResponse) // Still fenced when the same key is pending in a newer batch.
        if (!settlePrimary) io.advance(10_000) // The previous batch's timer fires before the new one.
        check(label(end) == "解析中…")
        reply(io.geo.last(), VehicleReadResponse(ok = true, body = """{"data":{"city":"Retried city"}}"""))
        io.advance(15_000)
        check(label(end) == "Retried city" && repo.view.data.pendingTripPlaces.isEmpty())
    }
}

private fun tripRetryFollowsVisibleRows() {
    val repo = VehicleRepository()
    val io = QueuedReadIo()
    val transport = VehicleReadTransport(repo)
    fun reply(cb: Reply, response: VehicleReadResponse) { cb(response); io.drain() }
    fun reply(endpoint: VehicleReadEndpoint, body: String) =
        reply(io.last(endpoint), VehicleReadResponse(ok = true, body = body))

    fun refresh(rows: List<Int>, force: Boolean): List<Reply> {
        transport.sync(io, force); io.drain()
        reply(io.last(RESOLVE), lookup(A))
        reply(io.last(PROFILE), profile(A))
        val beforeTrips = io.geo.size
        val trips = rows.joinToString(",") { row ->
            """{"startTime":${1_799_999_990_000L - row},"travelOdograph":4,"startlatitude":39.$row,"startlongitude":116.4}"""
        }
        reply(TRIPS, """{"result":[$trips]}""")
        val lookups = io.geo.drop(beforeTrips)
        reply(SNAPSHOT, """{"result":{"mapData":{"V015":{"val":500}}}}""")
        reply(STATS, """{"data":{"activeDays":1}}""")
        reply(HISTORY, """{"result":{"score":90}}""")
        reply(WEEK, """{"result":{"travelOdograph":4}}""")
        reply(io.last(LOCATION), location("known"))
        check(repo.view.status == Status.CURRENT)
        return lookups
    }

    val initial = refresh(listOf(1, 2, 3, 4, 5), force = false)
    check(initial.size == 4)
    val successfulKey = checkNotNull(repo.view.data.trips!![0].startKey)
    val failedKey = checkNotNull(repo.view.data.trips!![3].startKey)
    initial.take(3).forEach { reply(it, geoResponse) }
    reply(initial.last(), VehicleReadResponse())
    check(repo.view.canRetryTripPlaces && repo.view.notice != null)

    // One new trip pushes the failed fourth row offscreen, but the trip is still retained.
    val shifted = refresh(listOf(0, 1, 2, 3, 4, 5), force = true)
    reply(shifted.single(), geoResponse)
    check(repo.view.data.trips!![4].startKey == failedKey)
    check(repo.view.data.tripPlaceLabel(failedKey) == UNKNOWN_TRIP_PLACE)
    check(repo.view.data.tripPlaces[successfulKey] == "Synthetic city")
    check(!repo.view.canRetryTripPlaces && repo.view.notice == null)

    // If the same row becomes visible again, retry and expose a failure normally.
    val visibleAgain = refresh(listOf(1, 2, 3, 4, 5), force = true)
    check(repo.view.data.tripPlaceLabel(failedKey) == "解析中…")
    reply(visibleAgain.single(), VehicleReadResponse())
    check(repo.view.canRetryTripPlaces && repo.view.notice != null)
    val retried = refresh(listOf(1, 2, 3, 4, 5), force = true)
    // The real response can have the same text as the UI fallback; it is still a resolved place.
    reply(retried.single(), VehicleReadResponse(ok = true, body = """{"data":{"city":"未知地点"}}"""))
    check(repo.view.data.tripPlaceLabel(failedKey) == UNKNOWN_TRIP_PLACE)
    check(repo.view.data.tripPlaces[failedKey] == UNKNOWN_TRIP_PLACE)
    check(!repo.view.canRetryTripPlaces && repo.view.notice == null)
    check(refresh(listOf(1, 2, 3, 4, 5), force = true).isEmpty())
}

fun main() {
    tripAddressTimeouts()
    tripRetryFollowsVisibleRows()
    val repo = VehicleRepository()
    val io = QueuedReadIo()
    val transport = VehicleReadTransport(repo)
    fun sync(force: Boolean = false) { transport.sync(io, force); io.drain() }
    fun reply(callback: Reply, result: VehicleReadResponse) { callback(result); io.drain() }

    sync()
    val afterLogout = io.last(RESOLVE)
    afterLogout(lookup(A))
    io.currentScope = null // The reply is already queued, but Android has not dispatched it.
    io.drain()
    check(io.count(PROFILE) == 0 && io.writes.isEmpty())
    val guestVinReads = io.vinReads
    sync()
    check(repo.view.status == Status.IDLE && io.vinReads == guestVinReads)

    io.currentScope = Any()
    sync()
    val afterLoginSwitch = io.last(RESOLVE)
    io.currentScope = Any()
    sync()
    reply(afterLoginSwitch, lookup(A))
    check(io.count(PROFILE) == 0 && io.writes.isEmpty())
    val liveResolve = io.last(RESOLVE)
    liveResolve(lookup(A))
    liveResolve(lookup(B))
    io.drain()
    check(io.count(PROFILE) == 1) { "duplicate lookup queued another profile" }

    val oldProfile = io.last(PROFILE)
    io.selectedVin = B
    reply(oldProfile, profile(A))
    check(io.writes.isEmpty() && io.count(LOCATION) == 0)
    reply(io.last(RESOLVE), lookup(B))
    val selectedProfile = io.last(PROFILE)
    selectedProfile(profile(B))
    selectedProfile(profile(A))
    io.drain()
    check(io.writes == listOf(B))
    check(repo.activeVehicle() == B && io.count(LOCATION) == 1)

    val oldLocation = io.last(LOCATION)
    val oldSnapshot = io.last(SNAPSHOT)
    oldLocation(location("first"))
    oldLocation(location("duplicate"))
    io.drain()
    check(repo.view.data.location?.addr == "first" && io.geo.size == 1)
    val oldGeo = io.geo.single()

    io.selectedVin = A
    sync()
    reply(oldSnapshot, VehicleReadResponse(ok = true, body = """{"result":{"onlineTime":123,"mapData":{"V015":{"val":500}}}}"""))
    reply(oldGeo, geoResponse)
    check(repo.activeVehicle() == null)
    check(!repo.view.data.hasData && repo.view.data.address == null)
    reply(io.last(RESOLVE), lookup(A))
    reply(io.last(PROFILE), profile(A))
    val pending = io.last(LOCATION)
    val lookupCount = io.count(RESOLVE)
    io.advance(29_999)
    check(repo.view.status == Status.LOADING)
    io.advance(1)
    check(repo.view.status == Status.PARTIAL)
    reply(pending, location("after-timeout"))
    check(repo.view.data.location == null && io.geo.size == 1)
    sync(force = true)
    check(io.count(RESOLVE) == lookupCount + 1 && repo.view.status == Status.LOADING)
    reply(io.last(RESOLVE), lookup(A))
    reply(io.last(PROFILE), profile(A))
    reply(io.last(LOCATION), location("fresh"))
    check(repo.view.data.location?.addr == "fresh" && io.geo.size == 2)
    reply(oldGeo, geoResponse)
    check(repo.view.data.address == null)
    val freshGeo = io.geo.last()
    reply(freshGeo, geoResponse)
    check(repo.view.data.address?.addr == "Synthetic city")
    reply(freshGeo, VehicleReadResponse(ok = true, body = """{"data":{"city":"duplicate"}}"""))
    check(repo.view.data.address?.addr == "Synthetic city")
    check(io.writes == listOf(B, A, A)) { "Unexpected VIN writes: ${io.writes}" }
    // Synchronous I/O failure is settled like a failed response. It cannot poison siblings.
    val brokenIo = QueuedReadIo()
    val brokenRepo = VehicleRepository()
    val brokenTransport = VehicleReadTransport(brokenRepo)
    brokenIo.broken = RESOLVE
    brokenTransport.sync(brokenIo, false)
    brokenIo.drain()
    check(brokenIo.count(PROFILE) == 1)
    brokenIo.last(PROFILE)(VehicleReadResponse())
    brokenIo.drain()
    check(brokenRepo.view.status == Status.FAILED && brokenIo.writes.isEmpty())
    check(brokenIo.count(SNAPSHOT) == 0)

    brokenIo.broken = SNAPSHOT
    brokenTransport.sync(brokenIo, true)
    brokenIo.drain()
    brokenIo.last(RESOLVE)(lookup(B))
    brokenIo.drain()
    brokenIo.last(PROFILE)(profile(B))
    brokenIo.drain()
    brokenIo.last(TRIPS)(VehicleReadResponse(ok = true, body = """{"result":[]}"""))
    brokenIo.drain()
    check(brokenRepo.view.status == Status.LOADING) { "early trip result closed sibling requests" }
    brokenIo.last(SNAPSHOT)(VehicleReadResponse(ok = true, body = """{"result":{"mapData":{"V015":{"val":1}}}}"""))
    brokenIo.last(STATS)(VehicleReadResponse(ok = true, body = """{"data":{"activeDays":0}}"""))
    brokenIo.last(HISTORY)(VehicleReadResponse())
    brokenIo.last(WEEK)(VehicleReadResponse())
    brokenIo.last(LOCATION)(VehicleReadResponse())
    brokenIo.drain()
    check(brokenRepo.view.status == Status.PARTIAL && brokenRepo.view.data.stats?.activeDays == 0)
    check(brokenRepo.view.data.telemetry == null && brokenIo.writes == listOf(B))
    brokenIo.advance(30_000)
    check(brokenRepo.view.status == Status.PARTIAL && brokenRepo.view.data.stats?.activeDays == 0)

    println("PASS offline production read transport: account/VIN fences, duplicate callbacks, stale section & geocode, timeout/retry and VIN writes")
}
