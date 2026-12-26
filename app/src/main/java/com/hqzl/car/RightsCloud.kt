package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

internal data class RightsCloudState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val message1: String = "",
    val message2: String = "",
    val error: String? = null,
    val updatedAt: Long = 0L,
)

/** 官方服务权益：POST fawcshop/collect-public/v1/service/benefits/qryRightByVin */
internal object HqRights {
    private const val PREFS = "hq_rights"
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var inFlight = false

    var state by mutableStateOf(RightsCloudState())
        private set

    fun refresh(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            inFlight = false
            if (state != RightsCloudState()) state = RightsCloudState()
            return
        }
        val vin = Api.vin(app)
        if (vin.isEmpty()) return
        if (!force && state.loaded && System.currentTimeMillis() - state.updatedAt in 0..5 * 60 * 1000L) return
        if (inFlight) return
        inFlight = true
        if (!state.loaded) {
            loadCache(app)?.let { state = it.copy(loading = true, error = null) }
            if (!state.loaded) state = state.copy(loading = true, error = null)
        }
        val body = try { JSONObject().put("vin", vin).toString() } catch (_: Exception) { "{}" }
        Api.hqRequest(app, "POST", "/collect-public/v1/service/benefits/qryRightByVin", body) { r ->
            inFlight = false
            val parsed = if (r.ok && r.body.orEmpty().isNotEmpty()) parse(r.body) else null
            main.post {
                if (Api.token(app).isEmpty()) return@post
                if (parsed != null) {
                    state = parsed.copy(loaded = true, loading = false, error = null, updatedAt = System.currentTimeMillis())
                    saveCache(app, state)
                } else {
                    val msg = if (r.sessionExpired) "登录已过期，请重新登录"
                    else r.error?.takeIf { it.isNotBlank() } ?: HqAccount.errMsg(r).ifEmpty { "服务权益同步失败" }
                    state = state.copy(loading = false, error = msg)
                }
            }
        }
    }

    private fun str(o: JSONObject, k: String): String {
        if (!o.has(k) || o.isNull(k)) return ""
        return o.optString(k, "").trim()
    }

    private fun parse(body: String): RightsCloudState? {
        return try {
            val root = JSONObject(body)
            if (root.optString("code", "") != "000000") return null
            val d = root.optJSONObject("data") ?: return RightsCloudState(message1 = "官方暂未返回权益数据")
            RightsCloudState(
                message1 = str(d, "message1"),
                message2 = str(d, "message2"),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun saveCache(app: Context, s: RightsCloudState) {
        try {
            val o = JSONObject().put("message1", s.message1).put("message2", s.message2).put("updatedAt", s.updatedAt)
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("cache", o.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadCache(app: Context): RightsCloudState? {
        return try {
            val raw = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("cache", null) ?: return null
            val o = JSONObject(raw)
            RightsCloudState(
                loaded = true,
                message1 = o.optString("message1", ""), message2 = o.optString("message2", ""),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        } catch (_: Exception) {
            null
        }
    }
}