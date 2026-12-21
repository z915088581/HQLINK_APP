package com.hqzl.car

import org.json.JSONException
import org.json.JSONObject

/** Normalizes HTTP results for the read-only endpoints the old UI parsed by payload. */
internal object VehicleReadHttp {
    fun response(
        endpoint: VehicleReadEndpoint,
        code: Int,
        body: String,
        legacyOk: Boolean,
        sessionExpired: Boolean,
        resolvedVin: String,
        resolvedVinPreferred: Boolean = false,
    ): VehicleReadResponse {
        // These endpoints used a different classifier or required a success marker even
        // before the refactor. Preserve their existing result contract.
        val ok = when (endpoint) {
            VehicleReadEndpoint.PROFILE, VehicleReadEndpoint.SNAPSHOT, VehicleReadEndpoint.STATS ->
                code == 200 && !sessionExpired && acceptsEnvelope(body)
            else -> legacyOk
        }
        return VehicleReadResponse(ok, body, resolvedVin, resolvedVinPreferred)
    }

    private fun acceptsEnvelope(body: String): Boolean {
        val json = try {
            JSONObject(body)
        } catch (_: JSONException) {
            return false
        }
        // A valid-looking data object in a failure response cannot replace old data.
        if (json.optString("success").trim().equals("false", ignoreCase = true) ||
            json.optString("status").trim().uppercase(java.util.Locale.ROOT) in FAILURE_STATES ||
            !allowsCode(json, "statusCode") || !allowsCode(json, "code")
        ) return false

        // Older successful read payloads did not always include a success field.
        // The endpoint-specific parser still has to produce meaningful data.
        return true
    }

    private fun allowsCode(json: JSONObject, key: String): Boolean {
        if (!json.has(key)) return true
        return when (val value = json.opt(key)) {
            is String -> value.trim().let { it == "0" || (key == "code" && it == "000000") }
            is Number -> value.toString().toBigDecimalOrNull()?.signum() == 0
            else -> false
        }
    }

    private val FAILURE_STATES = setOf("FAILED", "FAIL", "ERROR")
}
