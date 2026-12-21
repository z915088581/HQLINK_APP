package com.hqzl.car

data class HqTrip(
    val startTime: Long,
    val endTime: Long,
    val km: Double,
    val score: Int?,
    val durationSec: Long,
    val startKey: String?,
    val endKey: String?
)
