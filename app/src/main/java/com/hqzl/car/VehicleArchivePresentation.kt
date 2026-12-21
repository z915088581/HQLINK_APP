package com.hqzl.car

internal fun VehicleReadView.archiveRows(isGuest: Boolean): List<Pair<String, String>> = if (isGuest) listOf(
        "车牌号" to "皖E · H5·192",
        "车型" to "红旗 H5 2019 智联享动版",
        "VIN 码" to "L••••••••••••1234",
        "累计里程" to mileageLabel(isGuest),
        "购车日期" to "2024-03-18",
        "质保到期" to "2027-03-18",
        "年检到期" to "2028-03",
        "保险到期" to "2027-01-12"
    ) else listOf(
        "车牌号" to (data.profile?.plate ?: "—"),
        "车型" to (data.profile?.modelFull?.ifEmpty { "—" } ?: "—"),
        "VIN 码" to (data.profile?.vin ?: data.resolvedVin ?: "—"),
        "累计里程" to mileageLabel(isGuest),
        "购车日期" to "暂无数据",
        "质保到期" to "暂无数据",
        "年检到期" to "暂无数据",
        "保险到期" to "暂无数据"
    )


private fun VehicleReadView.mileageLabel(guest: Boolean): String {
    val mileage = data.telemetry?.mileage
    return DrivingOverviewPolicy.project(DrivingOverviewInput(guest, mileage, null, null, null, null, null)).mileageLabel
}
