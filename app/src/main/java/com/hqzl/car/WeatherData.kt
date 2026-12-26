package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * 真实天气：用逆地理返回的区县 adcode 调高德天气服务，按车辆所在区县取实况。
 * 未登录不显示示例天气；登录但无实况时回退到车辆 V544 外温（有效时），否则显示「—」。
 */
object HqWeather {
    data class Live(
        val adcode: String,
        val condition: String,
        val temperature: Double?,
        val minTemp: Double?,
        val maxTemp: Double?,
        val reportTime: String,
        val fetchedAt: Long,
    )

    private val main = Handler(Looper.getMainLooper())
    private var lastAdcode = ""
    private var lastAttempt = 0L
    private const val FRESH_MS = 30 * 60 * 1000L

    var live by mutableStateOf<Live?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun reset() {
        live = null
        loading = false
        error = null
        lastAdcode = ""
        lastAttempt = 0L
    }

    fun refresh(ctx: Context, adcode: String, force: Boolean = false) {
        val code = adcode.trim()
        if (!HqAccount.loggedIn || code.isEmpty()) {
            if (!HqAccount.loggedIn) reset()
            return
        }
        val now = System.currentTimeMillis()
        val same = code == lastAdcode
        if (!force && same && (loading || (live != null && now - (live?.fetchedAt ?: 0L) < FRESH_MS))) return
        if (!force && same && live == null && error != null && now - lastAttempt < 10_000L) return
        lastAdcode = code
        lastAttempt = now
        if (live?.adcode != code) live = null
        loading = true
        error = null
        val app = ctx.applicationContext
        Thread {
            try {
                val body = httpGet("https://www.amap.com/service/weather?adcode=$code")
                val parsed = parse(body, code)
                main.post {
                    loading = false
                    if (parsed != null) {
                        live = parsed.copy(fetchedAt = System.currentTimeMillis())
                        error = null
                    } else {
                        error = "天气数据为空"
                    }
                }
            } catch (e: Exception) {
                if (lastAdcode == code) {
                    main.post {
                        loading = false
                        error = e.message ?: "天气获取失败"
                    }
                }
            }
        }.start()
    }

    val conditionText: String
        get() = if (!HqAccount.loggedIn) "—" else live?.condition?.takeIf { it.isNotBlank() } ?: "—"

    val tempText: String
        get() = if (!HqAccount.loggedIn) "—" else live?.temperature?.let { fmtTemp(it) } ?: HqCar.sensorOutsideTempText

    val rangeText: String
        get() {
            val lo = live?.minTemp
            val hi = live?.maxTemp
            return if (lo != null && hi != null) "${fmtTemp(lo)}~${fmtTemp(hi)}°C" else ""
        }

    val summaryText: String
        get() {
            val condition = conditionText
            val temp = tempText
            return when {
                condition == "—" && temp == "—" -> "天气未获取"
                condition == "—" -> "${temp}°C"
                temp == "—" -> condition
                else -> "$condition ${temp}°C"
            }
        }

    private fun fmtTemp(v: Double): String =
        if (v == v.toLong().toDouble()) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

    private fun num(v: Any?): Double? = when (v) {
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull()
        else -> null
    }

    private fun parse(body: String, code: String): Live? {
        val root = JSONObject(body)
        if (root.optString("status", "1") != "1") return null
        val data = root.optJSONObject("data") ?: return null
        val day = data.optJSONArray("data")?.optJSONObject(0) ?: return null
        val liveObj = day.optJSONObject("live") ?: return null
        val condition = liveObj.optString("weather_name", "").trim()
        val temp = num(liveObj.opt("temperature"))
        if (condition.isEmpty() && temp == null) return null
        val forecast = day.optJSONArray("forecast_data")?.optJSONObject(0)
        return Live(
            adcode = code,
            condition = condition,
            temperature = temp,
            minTemp = num(forecast?.opt("min_temp")),
            maxTemp = num(forecast?.opt("max_temp")),
            reportTime = day.optString("report_time", ""),
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36",
            )
            setRequestProperty("Referer", "https://www.amap.com/")
            setRequestProperty("Accept", "application/json,text/plain,*/*")
            useCaches = false
        }
        try {
            val code = conn.responseCode
            if (code != 200) throw RuntimeException("天气服务 HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}