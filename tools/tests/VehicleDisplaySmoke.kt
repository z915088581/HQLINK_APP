package com.hqzl.car

fun main(args: Array<String>) {
    val native = args.single() == "native"
    val missing = VehicleDisplayInput(false, true, null, null, null, null, null)
    fun show(i: VehicleDisplayInput) = VehicleDisplayPolicy.project(i)
    if (native) {
        val expected = RustAppCore.vehicleDisplay(false, false, 19.0, 14.0, 60.0, 2.45, 6.0)
        check(expected.contentEquals(doubleArrayOf(19.0, 14.0, 60.0, 2.45, 1000.0, 1.0,
            0.19f.toDouble(), 0.14f.toDouble(), 1.0)))
    } else {
        check(runCatching { RustAppCore.vehicleDisplay(false, true, 0.0, 0.0, 0.0, 0.0, 0.0) }.exceptionOrNull() is LinkageError)
    }
    val demo = show(missing.copy(guest = true, online = false, battery = 0))
    check(demo.batteryPct == "86%" && demo.oilPct == "72%" && demo.oilValue == "41.8")
    check(demo.oilDisplayUnit == "L · 72%" && demo.tireLabel == "2.4 bar" && demo.rangeLabel == "520 km")
    check(demo.status == VehicleDisplayStatus.NORMAL)
    val blank = show(missing)
    check(blank.batteryPct == "—" && blank.batteryUnit == "" && blank.oilValue == "—")
    check(blank.oilDisplayUnit == "" && blank.tireLabel == "—" && blank.rangeLabel == "—")
    check(blank.status == VehicleDisplayStatus.UNKNOWN && blank.rangeFrac == 0f)
    val zero = show(missing.copy(battery = 0, oil = 0, liters = -0.0, tireBar = -0.0, consumption = 6.0))
    check(zero.batteryPct == "0%" && zero.oilValue == "0.0" && zero.tireLabel == "0.0 bar")
    check(zero.rangeLabel == "0 km" && zero.status == VehicleDisplayStatus.LOW_BATTERY)
    check(show(missing.copy(oil = 33)).let { it.oilValue == "33" && it.oilDisplayUnit == "%" })
    check(show(missing.copy(liters = 41.8)).let { it.oilValue == "41.8" && it.oilDisplayUnit == "L" })
    check(show(missing.copy(battery = 19, oil = 14, online = false)).status == VehicleDisplayStatus.LOW_BATTERY)
    check(show(missing.copy(battery = 20, oil = 14, online = false)).status == VehicleDisplayStatus.LOW_FUEL)
    check(show(missing.copy(battery = 20, oil = 15, online = false)).status == VehicleDisplayStatus.OFFLINE)
    check(show(missing.copy(battery = 20, oil = 15)).status == VehicleDisplayStatus.NORMAL)
    check(show(missing.copy(liters = 60.0, consumption = 6.0, tireBar = 2.45)).let {
        it.rangeLabel == "1,000 km" && it.rangeFrac == 1f && it.tireLabel == "2.5 bar"
    })
    check(show(missing.copy(liters = 0.125, consumption = 5.0)).range == 3)
    check(show(missing.copy(battery = 101, oil = -1, liters = Double.NaN, tireBar = Double.POSITIVE_INFINITY)).let {
        it.battery == null && it.oil == null && it.liters == null && it.tire == null
    })
    for (f in listOf(null, -1.0, 0.0, Double.POSITIVE_INFINITY)) {
        check(show(missing.copy(liters = 10.0, consumption = f)).range == null)
    }
    println("PASS read-only telemetry: guest, missing vs zero, oil units, range, invalid input, priority (${args.single()})")
}
