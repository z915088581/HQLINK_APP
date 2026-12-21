package com.hqzl.car

fun main(args: Array<String>) {
    val native = args.single() == "native"
    if (native) {
        val example = RustAppCore.serviceDisplay(true)
        val absent = RustAppCore.serviceDisplay(false)
        check(example.size == 24 && example[1] == 4300 && example[17] == 0)
        check(absent.contentEquals(intArrayOf(1, -1, -1, -1, -1, -1, 0, 0, 0, 0, 0, 0)))
        check(ServiceDisplayPolicy.decode(false, example) == null)
        check(ServiceDisplayPolicy.decode(true, example.copyOf(23)) == null)
        val badDate = example.copyOf().apply { this[12] = 20260230 }
        check(ServiceDisplayPolicy.decode(true, badDate) == null)
    } else {
        check(runCatching { RustAppCore.serviceDisplay(true) }.exceptionOrNull() is LinkageError)
    }
    val demo = ServiceDisplayPolicy.resolve(true)
    val missing = ServiceDisplayPolicy.resolve(false)
    check(demo.remainingText == "4,300" && demo.remainingLine == "剩余 4,300 km")
    check(demo.oilLabel == "72%" && demo.planFraction == 0.32f && demo.oilFraction == 0.72f)
    check(demo.completionNote == "预计 2027-03 前完成" && demo.cabinFilterLine == "剩余 1,200 km")
    check(demo.planRows == listOf("机油机滤" to "待保养", "空气滤芯" to "已更换", "空调滤芯" to "待保养",
        "刹车油" to "正常", "轮胎换位" to "正常"))
    check(demo.recordRows == listOf("2026-06-12 · 基础保养" to "￥480", "2025-12-02 · 首保" to "￥0",
        "2025-08-20 · 轮胎动平衡" to "￥120", "2025-03-18 · 购车交付检查" to "￥0"))
    check(missing.remainingKm == null && missing.oilLifePercent == null && missing.planFraction == null)
    check(missing.remainingLine == "暂无保养数据" && missing.oilLabel == "—" && missing.cabinFilterLine == "—")
    check(missing.planRows.size == 5 && missing.planRows.all { it.second == "暂无数据" })
    check(missing.recordRows == listOf("暂无服务记录" to "—"))
    check(missing.storeNote == "附近门店暂未接入，下方仅显示车辆位置")
    check(demo.storeNote.startsWith("游客演示") && demo.recordsNote.startsWith("游客演示"))
    println("PASS service display: fixed demo, unavailable, real zero price vs no record, date guards (${args.single()})")
}
