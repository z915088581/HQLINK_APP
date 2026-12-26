package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class ArchiveCloudState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val owner: String = "",
    val licenseEffective: String = "",
    val licenseExpire: String = "",
    val inspectionExpire: String = "",
    val licenseSynced: Boolean = false,
    val inspectionSynced: Boolean = false,
    val error: String? = null,
    val updatedAt: Long = 0L,
)

/**
 * 官方车辆档案云数据：
 *  - 行驶证：GET /repair-maintenance/driveLicense/find?pageIndex=1&pageSize=20（官方按登录账号分页，无 vin 参数）
 *  - 年检：  GET /repair-maintenance/annualInspection/find?vin=
 */
internal object HqArchiveCloud {
    private const val PREFS = "hq_archive"
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var inFlightFor: String = ""

    var state by mutableStateOf(ArchiveCloudState())
        private set

    fun refresh(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            inFlightFor = ""
            if (state != ArchiveCloudState()) state = ArchiveCloudState()
            return
        }
        val vin = Api.vin(app)
        if (vin.isEmpty()) return
        if (!force && state.loaded && state.vinMatches(app) && System.currentTimeMillis() - state.updatedAt in 0..10 * 60 * 1000L) return
        if (inFlightFor == vin) return
        inFlightFor = vin
        if (state.vinMatches(app)) {
            state = state.copy(loading = true, error = null)
        } else {
            val cached = loadCache(app, vin)
            state = cached?.copy(loading = true, error = null) ?: ArchiveCloudState(loading = true)
        }
        val lock = Any()
        val pending = intArrayOf(2)
        var license: LicenseParsed? = null
        var inspection: String? = null
        var licenseOk = false
        var inspectionOk = false
        var failure: String? = null
        fun done() {
            val result: ArchiveCloudState
            synchronized(lock) {
                if (--pending[0] > 0) return
                val base = state
                val anyOk = licenseOk || inspectionOk
                result = ArchiveCloudState(
                    loading = false,
                    loaded = anyOk || base.loaded,
                    owner = if (licenseOk) license?.owner.orEmpty() else base.owner,
                    licenseEffective = if (licenseOk) license?.effective.orEmpty() else base.licenseEffective,
                    licenseExpire = if (licenseOk) license?.expire.orEmpty() else base.licenseExpire,
                    inspectionExpire = if (inspectionOk) inspection.orEmpty() else base.inspectionExpire,
                    licenseSynced = licenseOk,
                    inspectionSynced = inspectionOk,
                    error = when {
                        failure != null -> failure
                        !anyOk -> "车辆档案云端同步失败"
                        else -> null
                    },
                    updatedAt = if (anyOk) System.currentTimeMillis() else base.updatedAt,
                )
            }
            inFlightFor = ""
            main.post {
                if (Api.vin(app) == vin && Api.token(app).isNotEmpty()) {
                    state = result
                    if (result.licenseSynced || result.inspectionSynced) saveCache(app, vin, result)
                }
            }
        }
        Api.driveLicenseFind(app) { r ->
            synchronized(lock) {
                if (r.ok && r.body.orEmpty().isNotEmpty()) {
                    licenseOk = true
                    license = parseLicense(r.body)
                } else if (failure == null) {
                    failure = if (r.sessionExpired) "登录已过期，请重新登录" else "行驶证数据未同步"
                }
            }
            done()
        }
        Api.annualInspectionFind(app) { r ->
            synchronized(lock) {
                if (r.ok && r.body.orEmpty().isNotEmpty()) {
                    inspectionOk = true
                    inspection = parseInspection(r.body)
                } else if (failure == null) {
                    failure = if (r.sessionExpired) "登录已过期，请重新登录" else "年检数据未同步"
                }
            }
            done()
        }
    }

    private data class LicenseParsed(val owner: String, val effective: String, val expire: String)

    private fun fmtTime(v: Any?): String {
        return when (v) {
            null -> ""
            is Number -> {
                val n = v.toLong()
                if (n <= 0) return ""
                val ms = if (n < 10_000_000_000L) n * 1000L else n
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
            }
            is String -> {
                val s = v.trim()
                if (s.isEmpty() || s == "null") return ""
                s.toLongOrNull()?.let { fmtTime(it) } ?: s.take(10)
            }
            else -> ""
        }
    }

    private fun dataObjects(body: String): List<JSONObject> {
        return try {
            val root = JSONObject(body)
            when (val d = root.opt("data")) {
                is JSONArray -> (0 until d.length()).mapNotNull { d.optJSONObject(it) }
                is JSONObject -> listOf(d)
                else -> emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseLicense(body: String): LicenseParsed? {
        val candidates = dataObjects(body).map { o ->
            val owner = o.optString("owner", "").trim().let { if (it == "null") "" else it }
            val eff = fmtTime(o.opt("effectiveTime").let { if (it is String) it else o.opt("effectiveDate") })
            val exp = fmtTime(o.opt("expireTime").let { if (it is String) it else o.opt("expireDate") })
            LicenseParsed(owner, eff, exp)
        }.filter { it.owner.isNotEmpty() || it.effective.isNotEmpty() || it.expire.isNotEmpty() }
        if (candidates.isEmpty()) return null
        return candidates.maxByOrNull { it.expire.ifEmpty { it.effective } }
    }

    private fun parseInspection(body: String): String? =
        dataObjects(body).mapNotNull { o ->
            fmtTime(o.opt("expireTime")).ifEmpty { fmtTime(o.opt("expireDate")) }.takeIf { it.isNotEmpty() }
        }.maxOrNull()

    private fun ArchiveCloudState.vinMatches(app: Context): Boolean = Api.vin(app) == lastVin

    private var lastVin: String = ""

    private fun saveCache(app: Context, vin: String, s: ArchiveCloudState) {
        try {
            lastVin = vin
            val o = JSONObject().put("owner", s.owner).put("licenseEffective", s.licenseEffective)
                .put("licenseExpire", s.licenseExpire).put("inspectionExpire", s.inspectionExpire)
                .put("licenseSynced", s.licenseSynced).put("inspectionSynced", s.inspectionSynced)
                .put("updatedAt", s.updatedAt)
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("cache_$vin", o.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadCache(app: Context, vin: String): ArchiveCloudState? {
        return try {
            val raw = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("cache_$vin", null) ?: return null
            val o = JSONObject(raw)
            lastVin = vin
            ArchiveCloudState(
                loaded = true, owner = o.optString("owner", ""),
                licenseEffective = o.optString("licenseEffective", ""),
                licenseExpire = o.optString("licenseExpire", ""),
                inspectionExpire = o.optString("inspectionExpire", ""),
                licenseSynced = o.optBoolean("licenseSynced", o.optString("licenseExpire", "").isNotEmpty()),
                inspectionSynced = o.optBoolean("inspectionSynced", o.optString("inspectionExpire", "").isNotEmpty()),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        } catch (_: Exception) {
            null
        }
    }
}