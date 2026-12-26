package com.hqzl.car

import java.time.LocalDate

internal fun VehicleReadView.archiveRows(
    isGuest: Boolean,
    mileageText: String = mileageLabel(isGuest),
    modelFallback: String = "",
    cloud: ArchiveCloudState = HqArchiveCloud.state,
): List<Pair<String, String>> {
    if (isGuest) return listOf(
        "车牌号" to "—",
        "车型" to "—",
        "VIN 码" to "—",
        "累计里程" to "—",
        "出厂年份" to "—",
        "行驶证有效期" to "—",
        "年检有效期" to "—"
    )
    val vin = data.profile?.vin?.ifEmpty { null } ?: data.resolvedVin
    val yearText = vinModelYear(vin) ?: yearFromModel(data.profile?.yearTrim) ?: yearFromModel(data.profile?.modelFull)
    val years = yearText?.toIntOrNull()?.let { (LocalDate.now().year - it).coerceAtLeast(0) }
    val model = data.profile?.modelFull?.ifEmpty { null } ?: modelFallback.ifEmpty { "—" }
    val plate = data.profile?.plate?.ifEmpty { null } ?: "—"
    fun field(value: String, synced: Boolean): String = value.ifEmpty {
        when {
            cloud.loading -> "同步中…"
            synced -> "官方未登记"
            cloud.error != null -> "未同步（${cloud.error}）"
            else -> "未上报"
        }
    }
    val rows = ArrayList<Pair<String, String>>(9)
    rows += "车牌号" to plate
    rows += "车型" to model
    rows += "VIN 码" to (vin ?: "—")
    rows += "累计里程" to mileageText
    rows += "出厂年份" to (yearText?.let { "$it 年" } ?: "未上报")
    if (years != null) rows += "车龄" to "约 $years 年"
    if (cloud.owner.isNotEmpty()) rows += "行驶证车主" to cloud.owner
    if (cloud.licenseEffective.isNotEmpty()) rows += "行驶证生效" to cloud.licenseEffective
    rows += "行驶证有效期" to field(cloud.licenseExpire, cloud.licenseSynced)
    rows += "年检有效期" to field(cloud.inspectionExpire, cloud.inspectionSynced)
    return rows
}

internal fun vinModelYear(vin: String?): String? {
    if (vin == null || vin.length != 17) return null
    val c = vin[9].uppercaseChar()
    return when (c) {
        in 'A'..'H' -> (2010 + (c - 'A')).toString()
        'J' -> "2018"; 'K' -> "2019"; 'L' -> "2020"; 'M' -> "2021"; 'N' -> "2022"
        'P' -> "2023"; 'R' -> "2024"; 'S' -> "2025"; 'T' -> "2026"
        in '1'..'9' -> (2000 + (c - '0')).toString()
        else -> null
    }
}

private fun yearFromModel(text: String?): String? {
    if (text.isNullOrEmpty()) return null
    return Regex("(19|20)\\d{2}").find(text)?.value
}

private fun VehicleReadView.mileageLabel(guest: Boolean): String {
    val mileage = data.telemetry?.mileage
    return DrivingOverviewPolicy.project(DrivingOverviewInput(guest, mileage, null, null, null, null, null)).mileageLabel
}