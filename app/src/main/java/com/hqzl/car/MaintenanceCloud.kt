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

/** 云端保养计划（GET /maintain-service/v1/plan/maintenance-by-vin）。 */
internal data class CloudMaintPlan(
    val lastDate: String,
    val lastMileage: Int,
    val lastDealer: String,
    val nextStartDate: String,
    val nextEndDate: String,
    val mileageStart: Int,
    val mileageEnd: Int,
    val frequency: Int,
    val checkMaterial: String,
    val fixedMaterial: String,
    val floatMaterial: String,
    val lastContent: String,
    val content: String,
) {
    val lastDateShort get() = lastDate.take(10)
    val nextStartShort get() = nextStartDate.take(10)
    val nextEndShort get() = nextEndDate.take(10)
    val hasPlan: Boolean get() = lastMileage > 0 || mileageStart > 0 || nextStartShort.isNotEmpty()
}

/** 云端维保记录（GET /maintain-service/v1/plan/maintenance-list-by-vin）。 */
internal data class CloudMaintRecord(
    val date: String,
    val mileage: Int,
    val type: String,
    val dealer: String,
    val ro: String,
    val advisor: String,
    val tech: String,
    val license: String,
) {
    val dateShort get() = date.take(10)
}

internal data class MaintCloudState(
    val vin: String = "",
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val plan: CloudMaintPlan? = null,
    val records: List<CloudMaintRecord> = emptyList(),
    val error: String? = null,
    val updatedAt: Long = 0L,
)

/**
 * 红旗官方云端维保数据仓库：按 VIN 拉取云端保养计划 + 维保记录，并本地缓存上次结果。
 * 登录后由页面同步触发；与车况同步互不阻塞。
 */
internal object HqMaintenance {
    private const val PREFS = "hq_maint"
    private val main = Handler(Looper.getMainLooper())

    var state by mutableStateOf(MaintCloudState())
        private set

    @Volatile private var inFlightFor: String = ""

    fun refresh(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        val token = Api.token(app)
        val vin = Api.vin(app)
        if (token.isEmpty()) {
            inFlightFor = ""
            if (state != MaintCloudState()) state = MaintCloudState()
            return
        }
        if (vin.isEmpty()) return
        if (!force && state.vin == vin && (state.loaded || state.loading)) return
        if (inFlightFor == vin && !force) return
        inFlightFor = vin
        val cached = if (state.vin == vin) state else loadCache(app, vin)
        val base = cached?.copy(loading = true, error = null)
            ?: MaintCloudState(vin = vin, loading = true)
        state = base
        val lock = Any()
        val pending = intArrayOf(2)
        var plan: CloudMaintPlan? = base.plan
        var records: List<CloudMaintRecord> = base.records
        var failure: String? = null
        fun finish() {
            val result: MaintCloudState
            synchronized(lock) {
                if (--pending[0] > 0) return
                result = MaintCloudState(
                    vin = vin,
                    loading = false,
                    loaded = plan != null || records.isNotEmpty(),
                    plan = plan,
                    records = records,
                    error = if (plan == null && records.isEmpty()) failure ?: "云端暂无维保数据" else failure,
                    updatedAt = if (plan != null || records.isNotEmpty()) System.currentTimeMillis() else 0L,
                )
            }
            inFlightFor = ""
            main.post {
                // 只接受当前 VIN 的响应，避免账号切换后旧请求回写
                if (Api.vin(app) == vin && Api.token(app).isNotEmpty()) {
                    state = result
                    if (result.plan != null || result.records.isNotEmpty()) saveCache(app, result)
                    // 云端门店名可帮助定位城市，维保数据到达后重新匹配附近门店
                    HqDealer.refresh(app)
                }
            }
        }
        Api.maintenancePlan(app) { r ->
            synchronized(lock) {
                if (r.ok && r.body.orEmpty().isNotEmpty()) {
                    parsePlan(r.body)?.takeIf { it.hasPlan }?.let { plan = it }
                } else if (failure == null) {
                    failure = if (r.sessionExpired) "登录已过期，请重新登录" else "保养计划云端同步失败"
                }
            }
            finish()
        }
        Api.maintenanceList(app) { r ->
            synchronized(lock) {
                if (r.ok && r.body.orEmpty().isNotEmpty()) {
                    val list = parseRecords(r.body)
                    if (list.isNotEmpty()) records = list
                } else if (failure == null) {
                    failure = if (r.sessionExpired) "登录已过期，请重新登录" else "维保记录云端同步失败"
                }
            }
            finish()
        }
    }

    private fun JSONObject.str(key: String): String {
        if (!has(key) || isNull(key)) return ""
        return optString(key, "").trim()
    }

    internal fun parsePlan(body: String): CloudMaintPlan? {
        return try {
            val d = JSONObject(body).optJSONObject("data") ?: return null
            CloudMaintPlan(
                lastDate = d.str("lastMaintenanceDate"),
                lastMileage = d.str("lastMaintenanceMileage").toIntOrNull() ?: 0,
                lastDealer = d.str("lastMaintenanceDealerName"),
                nextStartDate = d.str("nextMaintenanceStartDate"),
                nextEndDate = d.str("nextMaintenanceEndDate"),
                mileageStart = d.str("mileageStart").toIntOrNull() ?: 0,
                mileageEnd = d.str("mileageEnd").toIntOrNull() ?: 0,
                frequency = d.str("frequency").toIntOrNull() ?: 0,
                checkMaterial = d.str("checkMaterial"),
                fixedMaterial = d.str("fixedMaterial"),
                floatMaterial = d.str("floatMaterial"),
                lastContent = d.str("lastMaintenanceContent"),
                content = d.str("maintenanceContent"),
            )
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseRecords(body: String): List<CloudMaintRecord> {
        return try {
            val arr = JSONObject(body).optJSONArray("data") ?: return emptyList()
            // 同一张委托书（RO）可能拆成「保养 + 店内活动」多条，按 RO 合并并优先保留有效维保类型
            val grouped = LinkedHashMap<String, MutableList<CloudMaintRecord>>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val rec = CloudMaintRecord(
                    date = o.str("serviceDate"),
                    mileage = o.str("mileage").toIntOrNull() ?: 0,
                    type = o.str("maintenanceType"),
                    dealer = o.str("dealerName"),
                    ro = o.str("entrustBookNo"),
                    advisor = o.str("serviceConsultantName"),
                    tech = o.str("maintenanceTechnicianName"),
                    license = o.str("license"),
                )
                // 同一趟进店可能拆多张委托书/多条项目（如「保养 + 店内活动」），按 到店日+里程+门店 合并
                val dateKey = rec.date.take(10)
                val key = if (dateKey.isNotEmpty() && rec.mileage > 0) {
                    "$dateKey|${rec.mileage}|${rec.dealer}"
                } else {
                    rec.ro.ifEmpty { "${rec.date}|${rec.mileage}|${rec.dealer}" }
                }
                grouped.getOrPut(key) { ArrayList() }.add(rec)
            }
            grouped.values.mapNotNull { rows ->
                val first = rows.first()
                val types = rows.map { it.type }.filter { it.isNotEmpty() && it != "店内活动" }.distinct()
                val effective = when {
                    types.isEmpty() -> "店内活动"
                    else -> types.sortedBy { typePriority(it) }.take(2).joinToString(" · ")
                }
                first.copy(type = effective, tech = rows.map { it.tech }.firstOrNull { it.isNotEmpty() }.orEmpty(),
                    advisor = rows.map { it.advisor }.firstOrNull { it.isNotEmpty() }.orEmpty())
            }.sortedByDescending { it.date }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun typePriority(type: String): Int = when {
        type == "保养" -> 0
        type.contains("深化") -> 1
        type.contains("小修") || type.contains("维修") -> 2
        else -> 3
    }

    private fun planToJson(p: CloudMaintPlan): JSONObject = JSONObject()
        .put("lastDate", p.lastDate).put("lastMileage", p.lastMileage).put("lastDealer", p.lastDealer)
        .put("nextStartDate", p.nextStartDate).put("nextEndDate", p.nextEndDate)
        .put("mileageStart", p.mileageStart).put("mileageEnd", p.mileageEnd).put("frequency", p.frequency)
        .put("checkMaterial", p.checkMaterial).put("fixedMaterial", p.fixedMaterial)
        .put("floatMaterial", p.floatMaterial).put("lastContent", p.lastContent).put("content", p.content)

    private fun jsonToPlan(o: JSONObject): CloudMaintPlan = CloudMaintPlan(
        lastDate = o.optString("lastDate", ""), lastMileage = o.optInt("lastMileage", 0),
        lastDealer = o.optString("lastDealer", ""), nextStartDate = o.optString("nextStartDate", ""),
        nextEndDate = o.optString("nextEndDate", ""), mileageStart = o.optInt("mileageStart", 0),
        mileageEnd = o.optInt("mileageEnd", 0), frequency = o.optInt("frequency", 0),
        checkMaterial = o.optString("checkMaterial", ""), fixedMaterial = o.optString("fixedMaterial", ""),
        floatMaterial = o.optString("floatMaterial", ""), lastContent = o.optString("lastContent", ""),
        content = o.optString("content", ""),
    )

    private fun saveCache(app: Context, s: MaintCloudState) {
        try {
            val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val o = JSONObject()
            s.plan?.let { o.put("plan", planToJson(it)) }
            val arr = JSONArray()
            s.records.forEach { r ->
                arr.put(JSONObject().put("date", r.date).put("mileage", r.mileage).put("type", r.type)
                    .put("dealer", r.dealer).put("ro", r.ro).put("advisor", r.advisor)
                    .put("tech", r.tech).put("license", r.license))
            }
            o.put("records", arr)
            o.put("updatedAt", s.updatedAt)
            sp.edit().putString("cache_${s.vin}", o.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadCache(app: Context, vin: String): MaintCloudState? {
        try {
            val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val raw = sp.getString("cache_$vin", null) ?: return null
            val o = JSONObject(raw)
            val plan = o.optJSONObject("plan")?.let { jsonToPlan(it) }?.takeIf { it.hasPlan }
            val records = ArrayList<CloudMaintRecord>()
            o.optJSONArray("records")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val r = arr.optJSONObject(i) ?: continue
                    records += CloudMaintRecord(
                        r.optString("date", ""), r.optInt("mileage", 0), r.optString("type", ""),
                        r.optString("dealer", ""), r.optString("ro", ""), r.optString("advisor", ""),
                        r.optString("tech", ""), r.optString("license", ""),
                    )
                }
            }
            if (plan == null && records.isEmpty()) return null
            return MaintCloudState(
                vin = vin, loading = false, loaded = true, plan = plan, records = records,
                updatedAt = o.optLong("updatedAt", 0L),
            )
        } catch (_: Exception) {
            return null
        }
    }

    internal fun updatedLabel(ms: Long): String {
        if (ms <= 0L) return ""
        return "云端更新于 " + SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(ms))
    }
}