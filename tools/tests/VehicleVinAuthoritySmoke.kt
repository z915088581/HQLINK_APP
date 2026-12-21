package com.hqzl.car

import com.hqzl.car.VehicleReadEndpoint.*

private const val A = "SYNTHETIC00000001"
private const val B = "SYNTHETIC00000002"

private fun vehicles(vararg records: String) =
    """{"data":{"records":[${records.joinToString(",")}]}}"""

private fun record(vin: String, flag: String = "") = """{"vin":"$vin"$flag}"""

private fun profile(prefix: String, vararg vins: String): String {
    val rows = vins.joinToString(",") { """{"vehicleInfo":{"vin":"$it","seriesName":"Series-$it"}}""" }
    return """{$prefix"data":{"vehicleInfoVO":[$rows]}}"""
}

private class VinIo(
    var resolution: String,
    var profile: String,
) : VehicleReadIo {
    val writes = mutableListOf<String>()
    val fanOut = mutableMapOf<VehicleReadEndpoint, String>()
    private val account = Any()
    var stored = ""
    var resolveOk = true
    override fun scope() = account
    override fun vin() = stored
    override fun setVin(value: String) { stored = value; writes += value }
    override fun onDispatchThread() = true
    override fun post(task: () -> Unit) = task()
    override fun postDelayed(delayMs: Long, task: () -> Unit) = Unit
    override fun nowMillis() = 1_800_000_000_000L
    override fun request(endpoint: VehicleReadEndpoint, callback: (VehicleReadResponse) -> Unit) {
        val result = when (endpoint) {
            RESOLVE -> {
                val found = VehicleVinLookup.parse(resolution)
                VehicleReadHttp.response(endpoint, 200, resolution, resolveOk && found != null, false,
                    found?.vin.orEmpty(), found?.preferred == true)
            }
            PROFILE -> VehicleReadHttp.response(endpoint, 200, profile, false, false, "")
            else -> {
                fanOut[endpoint] = stored
                VehicleReadResponse()
            }
        }
        callback(result)
    }
    override fun reverseGeocode(lat: String, lng: String, callback: (VehicleReadResponse) -> Unit) = Unit

    fun assertVin(expected: String) {
        check(writes.last() == expected && fanOut.size == 6 && fanOut.values.all { it == expected })
    }
}

fun main() {
    val preferred = vehicles(record(B, ""","defaultFlag":true"""), record(A, ""","isCurrent":true"""))
    check(VehicleVinLookup.parse(preferred) == VehicleVinLookup.Match(A, true))
    check(VehicleVinLookup.parse(vehicles(record(B), record(A, ""","current":1"""))) == VehicleVinLookup.Match(A, true))
    check(VehicleVinLookup.parse(vehicles(record(B), record(A, ""","defaultFlag":true"""))) == VehicleVinLookup.Match(A, true))
    check(VehicleVinLookup.parse(vehicles(record(A), record(B))) == VehicleVinLookup.Match(A, false))
    check(VehicleVinLookup.parse("invalid") == null)

    val repo = VehicleRepository()
    val io = VinIo(preferred, profile(""""statusCode": 0,""", B, A))
    val transport = VehicleReadTransport(repo)
    transport.sync(io, force = false)
    io.assertVin(A)
    check(repo.view.data.profile?.vin == A && repo.view.data.profile?.seriesName == "红旗 Series-$A")

    val fresh = VehicleRepository()
    val mismatched = VinIo(preferred, profile(""""statusCode": "0",""", B))
    VehicleReadTransport(fresh).sync(mismatched, force = false)
    mismatched.assertVin(A)
    check(fresh.view.data.profile == null && fresh.view.data.resolvedVin == A)

    val unflagged = VinIo(vehicles(record(A), record(B)), profile(""""statusCode": 0,""", B))
    VehicleReadTransport(VehicleRepository()).sync(unflagged, force = false)
    unflagged.assertVin(B)

    val failed = VinIo(preferred, profile(""""statusCode": 0,""", B)).apply { resolveOk = false }
    VehicleReadTransport(VehicleRepository()).sync(failed, force = false)
    failed.assertVin(B)

    io.stored = B // A new, explicit choice from elsewhere in the app.
    io.profile = profile(""""statusCode": "0",""", A, B)
    transport.sync(io, force = true)
    io.assertVin(B)
    check(repo.view.data.profile?.vin == B)
    println("PASS VIN authority: current vs default, mismatched profile, unflagged/failed lookup, explicit choice")
}
