package com.hqzl.car

import com.hqzl.car.VehicleReadEndpoint.*
import com.hqzl.car.VehicleRefresh.Section

private fun result(
    endpoint: VehicleReadEndpoint,
    body: String,
    code: Int = 200,
    legacyOk: Boolean = false,
    expired: Boolean = false,
) = VehicleReadHttp.response(endpoint, code, body, legacyOk, expired, "")

private fun snapshot(prefix: String, mileage: Int) =
    """{${prefix}"result":{"mapData":{"V015":{"val":$mileage}}}}"""

fun main() {
    val scope = Any()
    val repo = VehicleRepository()
    val vin = "SYNTHETIC00000001"

    fun deliver(prefix: String, mileage: Int, code: Int = 200, legacyOk: Boolean = false, expired: Boolean = false): Boolean {
        val batch = checkNotNull(repo.begin(scope, force = true))
        check(repo.chooseVehicle(batch, vin))
        val response = result(SNAPSHOT, snapshot(prefix, mileage), code, legacyOk, expired)
        repo.receive(batch, Section.SNAPSHOT, response.ok, response.body)
        return response.ok
    }

    for ((index, prefix) in listOf(
        """"statusCode":"0",""",
        """"statusCode": "0",""",
        """"statusCode":0,""",
        """"status":"SUCCEED",""",
        "",
    ).withIndex()) {
        val mileage = index * 100 // Includes a real zero, not a missing reading.
        check(deliver(prefix, mileage))
        check(repo.view.data.telemetry?.mileage == mileage)
    }
    val retained = repo.view.data.telemetry
    check(!deliver(""""statusCode":1,"message":"SUCCEED",""", 999, legacyOk = true))
    check(!deliver(""""statusCode":0,"success":false,""", 999, legacyOk = true))
    check(!deliver(""""statusCode":0,"status":"FAILED",""", 999, legacyOk = true))
    check(!deliver(""""code":"user.0032",""", 999))
    check(!deliver(""""statusCode":0,""", 999, code = 503, legacyOk = true))
    check(!deliver(""""statusCode":0,""", 999, legacyOk = true, expired = true))
    check(repo.view.data.telemetry == retained)
    check(!result(SNAPSHOT, """not JSON""", legacyOk = true).ok)
    check(VehicleResponseParser.parseSnapshot("""{"result":{"mapData":{"unknown":{"val":9}}}}""") == null)
    check(VehicleResponseParser.parseDriveSta("""{"data":{"message":"failed"}}""") == null)

    val profile = result(PROFILE, """{"statusCode": 0,"data":{"vehicleInfoVO":[{"vehicleInfo":{"vin":"$vin"}}]}}""")
    check(profile.ok && VehicleResponseParser.parseVehicle(profile.body, vin)?.vin == vin)
    val stats = result(STATS, """{"data":{"activeDays":0,"totalMileage":7}}""")
    check(stats.ok && VehicleResponseParser.parseDriveSta(stats.body)?.driveTotalKm == 7)
    check(!result(HISTORY, """{"result":[{}]}""").ok)
    check(result(HISTORY, """{"result":[{}]}""", legacyOk = true).ok)
    println("PASS production read-only HTTP classification: JSON variants, real zero, explicit errors, and retained data")
}
