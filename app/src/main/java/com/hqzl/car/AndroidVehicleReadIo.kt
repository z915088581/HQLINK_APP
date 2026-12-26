package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper

/** Keeps Android preference reads, main-thread dispatch and the existing gateway together. */
internal class AndroidVehicleReadIo(private val app: Context, private val main: Handler) : VehicleReadIo {
    override fun scope(): Any? {
        HqAccount.refresh(app)
        return HqAccount.vehicleScope
    }

    override fun vin(): String = Api.vin(app)
    override fun setVin(value: String) {
        Api.setVin(app, value)
        if (value.isNotEmpty()) HqMaintenance.refresh(app)
    }
    override fun onDispatchThread(): Boolean = Looper.myLooper() == main.looper
    override fun post(task: () -> Unit) { main.post { task() } }
    override fun postDelayed(delayMs: Long, task: () -> Unit) { main.postDelayed({ task() }, delayMs) }
    override fun nowMillis(): Long = System.currentTimeMillis()

    override fun request(endpoint: VehicleReadEndpoint, callback: (VehicleReadResponse) -> Unit) {
        val cb = Api.Cb {
            callback(VehicleReadHttp.response(
                endpoint, it.code, it.body.orEmpty(), it.ok, it.sessionExpired, it.resolvedVehicleVin.orEmpty(),
                it.resolvedVehiclePreferred,
            ))
        }
        when (endpoint) {
            VehicleReadEndpoint.RESOLVE -> Api.resolveVin(app, cb)
            VehicleReadEndpoint.PROFILE -> Api.vehicleInfo(app, cb)
            VehicleReadEndpoint.SNAPSHOT -> Api.snapshot(app, cb)
            VehicleReadEndpoint.LOCATION -> Api.location(app, cb)
            VehicleReadEndpoint.STATS -> Api.driveSta(app, cb)
            VehicleReadEndpoint.HISTORY -> Api.driveHistory(app, cb)
            VehicleReadEndpoint.WEEK -> Api.driveSummary(app, "week", cb)
            VehicleReadEndpoint.TRIPS -> Api.driveList(app, 1, 10, cb)
        }
    }

    override fun reverseGeocode(lat: String, lng: String, callback: (VehicleReadResponse) -> Unit) {
        Api.reverseGeocode(lat, lng) { callback(VehicleReadResponse(it.ok, it.body.orEmpty())) }
    }
}
