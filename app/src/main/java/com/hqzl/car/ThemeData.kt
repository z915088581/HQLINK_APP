package com.hqzl.car

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

data class HqTheme(
    val id: String,
    val name: String,
    val dark: Boolean,
    val accent: Color,
    val assetVersion: String? = null,
    val styleCode: Int = themeStyleCode(id, dark),
    /** 1-based major category code from the cloud catalog (1 sky .. 6 hall). */
    val cat: Int = themeCategoryCode(id, dark),
    /** Sub-category label (e.g. 海岸 / 晴空 / 暮色) shown after opening a major category. */
    val sub: String = "",
    /** Custom home layout key supplied by the catalog; null falls back to the built-in profile table. */
    val layout: String? = null,
    /** Dock selector supplied by the catalog: family / round / text. */
    val dock: String? = null,
    /** Complete 14-slot palette supplied by manifest v3 (ARGB ints); null uses the family fallback. */
    val colors: List<Int>? = null,
) {
    internal val palette by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val manifest = colors?.takeIf { it.size == 14 }?.toIntArray()
        PaletteColors(manifest ?: PaletteArgb.resolve(styleCode, dark), accent)
    }
    internal val profile by lazy(LazyThreadSafetyMode.PUBLICATION) { ThemeProfiles.resolve(id) }
    internal val layoutKey: String? get() = layout ?: profile?.layoutKey
    internal val dockKind: ThemeDockKind? get() = dockKindOf(dock) ?: profile?.dock
}

/** 不依赖云端的默认原生主题。 */
internal const val DEFAULT_THEME_ID = "m2"
internal val defaultTheme = HqTheme(DEFAULT_THEME_ID, "通透天空", false, Color(0xFF85ADDD), styleCode = 0, cat = 1, sub = "通透")

private fun themeStyleCode(id: String, dark: Boolean): Int = try {
    RustAppCore.style(id, dark)
} catch (_: LinkageError) {
    // Keep the existing persisted selection accessible even in a damaged installation.
    if (dark) 1 else 0
}

internal fun themeCategoryCode(id: String, dark: Boolean): Int =
    if (id.startsWith("v162", ignoreCase = true)) 0 else (themeStyleCode(id, dark) + 1).coerceIn(1, 6)

const val THEME_MANIFEST_URL = "https://hqlink-upd.surge.sh/themes/themes.json"
const val THEME_BASE_URL = "https://hqlink-upd.surge.sh/themes"

fun hqFmtSize(bytes: Long): String {
    val unit = try { RustAppCore.sizeUnit(bytes) } catch (_: LinkageError) {
        if (bytes > 0) 1 else 0
    }
    return when (unit) {
        3 -> String.format("%.1f MB", bytes / 1048576.0)
        2 -> String.format("%.0f KB", bytes / 1024.0)
        1 -> "$bytes B"
        else -> ""
    }
}

/** Rust selects the theme family; Android owns fonts, layouts and labels. */
private val themeStyleKeys = listOf("sky", "obsidian", "magazine", "swiss", "neon", "hall")
fun themeStyleOf(th: HqTheme): String = themeStyleKeys.getOrNull(th.styleCode) ?: if (th.dark) "obsidian" else "sky"
fun themeStyleName(th: HqTheme): String = th.profile?.label ?: when (themeStyleOf(th)) {
    "sky" -> "通透"
    "obsidian" -> "曜石"
    "magazine" -> "杂志"
    "swiss" -> "极简"
    "neon" -> "霓虹"
    "hall" -> "展厅"
    else -> "经典"
}
/** 真实账号态（沿用原 SharedPreferences "hq"）：Compose 主题也读真实账号，切主题不掉账号 */
object HqAccount {
    var loggedIn by mutableStateOf(false)
        private set
    var phone by mutableStateOf("")
        private set
    var nickName by mutableStateOf("")
        private set
    var aid by mutableStateOf("")
        private set
    /** 官方 token 已过期（本地 JWT exp 或服务端 user.0032）；保留账号显示，但不伪装成已同步。 */
    var sessionExpired by mutableStateOf(false)
        private set

    // Keep credentials out of read models, logs and saved screen state.
    private var lastVehicleSession: List<String>? = null
    internal var vehicleScope by mutableStateOf<Any?>(null)
        private set

    fun refresh(ctx: Context) {
        try {
            val prefs = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE).all
            fun value(key: String) = prefs[key] as? String ?: ""
            val token = value("token")
            val expiredFlag = prefs["tokenExpired"] as? Boolean ?: false
            val session = if (token.isEmpty()) null else listOf(token, value("phone"), value("aid"), value("kcId"))
            if (session != lastVehicleSession) {
                lastVehicleSession = session
                vehicleScope = if (session == null) null else Any()
                HqCar.accountChanged(vehicleScope)
            }
            loggedIn = token.isNotEmpty()
            sessionExpired = token.isNotEmpty() && (expiredFlag || jwtExpired(token))
            phone = value("phone")
            nickName = value("nickName")
            aid = value("aid")
        } catch (_: Exception) {
            lastVehicleSession = null
            vehicleScope = null
            HqCar.accountChanged(null)
            loggedIn = false
            sessionExpired = false
            phone = ""; nickName = ""; aid = ""
        }
    }

    /** 不包含签名校验，仅读取 JWT payload 的 exp 判断登录态是否已经过期。 */
    private fun jwtExpired(token: String): Boolean {
        return try {
            val parts = token.split('.')
            if (parts.size < 2) false else {
                val bytes = android.util.Base64.decode(
                    parts[1],
                    android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
                )
                val exp = JSONObject(String(bytes, Charsets.UTF_8)).optLong("exp", 0L)
                exp > 0L && exp * 1000L <= System.currentTimeMillis()
            }
        } catch (_: Exception) {
            false
        }
    }

    /** 任意官方接口返回登录过期时调用：立即标记，界面改为提示重新登录。 */
    @JvmStatic
    fun markExpired(ctx: Context) {
        val c = ctx.applicationContext
        try {
            val sp = c.getSharedPreferences("hq", Context.MODE_PRIVATE)
            if (sp.getBoolean("tokenExpired", false)) return
            sp.edit().putBoolean("tokenExpired", true).apply()
        } catch (_: Exception) {
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post { refresh(c) }
    }

    fun logout(ctx: Context) {
        try {
            val sp = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE)
            sp.edit().remove("token").remove("nickName").remove("aid").remove("grayRefreshToken")
                .remove("kcId").remove("localNick").remove("localBio")
                .remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl")
                .remove("avatar").remove("avatarPhone").remove("vin")
                .remove("tokenExpired").apply()
            Api.clearAllPins(ctx)
            HqControl.onAccountChanged()
        } catch (ignored: Exception) {
        }
        refresh(ctx)
    }

    /** 保存 Api.login 返回的登录态，返回是否成功 */
    fun saveLogin(ctx: Context, phoneIn: String, body: String): Boolean {
        return try {
            val o = JSONObject(body)
            val d = o.optJSONObject("data") ?: return false
            val token = d.optString("token", "")
            if (token.isEmpty()) return false
            val sp = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE)
            val oldPhone = (sp.getString("phone", "") ?: "").filter { it.isDigit() }
            val newPhone = phoneIn.filter { it.isDigit() }
            val sameAccount = oldPhone.isNotEmpty() && oldPhone == newPhone
            val sameProf = phoneIn == (sp.getString("avatarPhone", "") ?: "")
            var nick = d.optString("nickName", "")
            if (sameProf && !sp.getString("localNick", "").isNullOrEmpty()) nick = sp.getString("localNick", "") ?: ""
            val led = sp.edit()
                .putString("token", token).putString("phone", phoneIn).putString("nickName", nick)
                .putString("aid", d.optString("aid", "")).putString("kcId", d.optString("cid", ""))
                .putString("grayRefreshToken", d.optString("grayRefreshToken", ""))
                .putBoolean("tokenExpired", false)
            if (!sameProf) led.remove("avatar").remove("avatarPhone").remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl").remove("vin")
            led.apply()
            if (!sameAccount) {
                Api.clearAllPins(ctx)
                HqControl.onAccountChanged()
            }
            refresh(ctx)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun errMsg(r: Api.Result): String {
        val e = r.error
        if (!e.isNullOrEmpty()) return e
        try {
            val b = r.body
            if (!b.isNullOrEmpty()) {
                val o = JSONObject(b)
                for (k in arrayOf("errorMessage", "statusMessage", "errMessage", "message")) {
                    val v = o.optString(k, "")
                    if (v.isNotEmpty() && v != "null") return v
                }
                val res = o.optJSONObject("result")
                if (res != null) for (k in arrayOf("errorMessage", "message")) {
                    val v = res.optString(k, "")
                    if (v.isNotEmpty() && v != "null") return v
                }
            }
        } catch (ignored: Exception) {
        }
        return "请求失败（HTTP " + r.code + "）"
    }
}