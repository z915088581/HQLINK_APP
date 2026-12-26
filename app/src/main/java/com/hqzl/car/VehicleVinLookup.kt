package com.hqzl.car

import org.json.JSONException
import org.json.JSONObject

/** The vehicle list's authority is separate from its first valid fallback. */
internal object VehicleVinLookup {
    data class Match(val vin: String, val preferred: Boolean)

    @JvmStatic
    fun parse(body: String): Match? {
        val records = try {
            JSONObject(body).optJSONObject("data")?.optJSONArray("records")
        } catch (_: JSONException) {
            null
        } ?: return null

        var defaultVin: String? = null
        var fallback: String? = null
        for (i in 0 until records.length()) {
            val record = records.optJSONObject(i) ?: continue
            val vin = record.optString("vin", "").trim()
            if (vin.length != 17) continue
            if (record.optInt("current", 0) == 1 || record.optBoolean("isCurrent", false) ||
                record.optString("defaultVhl", "") == "1"
            ) {
                return Match(vin, preferred = true)
            }
            if (defaultVin == null && record.optBoolean("defaultFlag", false)) defaultVin = vin
            if (fallback == null) fallback = vin
        }
        return defaultVin?.let { Match(it, preferred = true) }
            ?: fallback?.let { Match(it, preferred = false) }
    }
}
