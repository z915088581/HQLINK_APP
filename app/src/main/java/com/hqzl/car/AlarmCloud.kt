package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

internal data class AlarmCloudState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val faults: List<String> = emptyList(),
    val error: String? = null,
    val updatedAt: Long = 0L,
)

/** 官方车况故障：POST /vehicle-alarm/fault/queryLatestFaults */
internal object HqAlarms {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var inFlightFor: String = ""

    var state by mutableStateOf(AlarmCloudState())
        private set

    fun refresh(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            inFlightFor = ""
            if (state != AlarmCloudState()) state = AlarmCloudState()
            return
        }
        val vin = Api.vin(app)
        if (vin.isEmpty()) return
        if (!force && state.loaded && System.currentTimeMillis() - state.updatedAt in 0..5 * 60 * 1000L) return
        if (inFlightFor == vin) return
        inFlightFor = vin
        state = state.copy(loading = true, error = null)
        Api.faultLatest(app) { r ->
            inFlightFor = ""
            val parsed = if (r.ok && r.body.orEmpty().isNotEmpty()) parse(r.body) else null
            main.post {
                if (Api.token(app).isEmpty()) return@post
                if (parsed != null) {
                    state = AlarmCloudState(
                        loading = false, loaded = true, faults = parsed, error = null,
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    val msg = if (r.sessionExpired) "登录已过期，请重新登录"
                    else HqAccount.errMsg(r).ifEmpty { "车况故障未同步" }
                    state = state.copy(loading = false, error = msg)
                }
            }
        }
    }

    private fun text(o: JSONObject, vararg keys: String): String {
        for (k in keys) {
            if (o.has(k) && !o.isNull(k)) {
                val v = o.optString(k, "").trim()
                if (v.isNotEmpty() && v != "null") return v
            }
        }
        return ""
    }

    private fun findArray(root: JSONObject): JSONArray? {
        val direct = root.optJSONArray("result") ?: root.optJSONArray("data") ?: root.optJSONArray("faultList")
        if (direct != null) return direct
        val d = root.optJSONObject("data") ?: root.optJSONObject("result") ?: return null
        return d.optJSONArray("result") ?: d.optJSONArray("list") ?: d.optJSONArray("faultList")
            ?: d.optJSONArray("records") ?: d.optJSONArray("data")
    }

    private fun parse(body: String): List<String>? {
        return try {
            val root = JSONObject(body)
            val status = root.optString("status", "")
            if (status == "FAILED") return null
            val arr = findArray(root) ?: return emptyList()
            val out = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = text(o, "faultName", "faultDesc", "faultDescription", "description", "name", "faultContent")
                if (name.isNotEmpty()) out += name.take(30)
                if (out.size >= 6) break
            }
            out.toList()
        } catch (_: Exception) {
            null
        }
    }
}