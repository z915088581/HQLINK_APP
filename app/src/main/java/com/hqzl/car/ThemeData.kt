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
) {
    internal val palette by lazy(LazyThreadSafetyMode.PUBLICATION) {
        PaletteColors(PaletteArgb.resolve(styleCode, dark), accent)
    }
    internal val profile by lazy(LazyThreadSafetyMode.PUBLICATION) { ThemeProfiles.resolve(id) }
}

/** 不依赖云端的默认原生主题。 */
internal const val DEFAULT_THEME_ID = "m2"
internal val defaultTheme = HqTheme(DEFAULT_THEME_ID, "通透天空", false, Color(0xFF85ADDD), styleCode = 0)

private fun themeStyleCode(id: String, dark: Boolean): Int = try {
    RustAppCore.style(id, dark)
} catch (_: LinkageError) {
    // Keep the existing persisted selection accessible even in a damaged installation.
    if (dark) 1 else 0
}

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

    // Keep credentials out of read models, logs and saved screen state.
    private var lastVehicleSession: List<String>? = null
    internal var vehicleScope by mutableStateOf<Any?>(null)
        private set

    fun refresh(ctx: Context) {
        try {
            val prefs = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE).all
            fun value(key: String) = prefs[key] as? String ?: ""
            val token = value("token")
            val session = if (token.isEmpty()) null else listOf(token, value("phone"), value("aid"), value("kcId"))
            if (session != lastVehicleSession) {
                lastVehicleSession = session
                vehicleScope = if (session == null) null else Any()
                HqCar.accountChanged(vehicleScope)
            }
            loggedIn = token.isNotEmpty()
            phone = value("phone")
            nickName = value("nickName")
            aid = value("aid")
        } catch (_: Exception) {
            lastVehicleSession = null
            vehicleScope = null
            HqCar.accountChanged(null)
            loggedIn = false
            phone = ""; nickName = ""; aid = ""
        }
    }

    fun logout(ctx: Context) {
        try {
            val sp = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE)
            sp.edit().remove("token").remove("nickName").remove("aid").remove("grayRefreshToken")
                .remove("kcId").remove("localNick").remove("localBio")
                .remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl")
                .remove("avatar").remove("avatarPhone").remove("vin").apply()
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
            val sameProf = phoneIn == (sp.getString("avatarPhone", "") ?: "")
            var nick = d.optString("nickName", "")
            if (sameProf && !sp.getString("localNick", "").isNullOrEmpty()) nick = sp.getString("localNick", "") ?: ""
            val led = sp.edit()
                .putString("token", token).putString("phone", phoneIn).putString("nickName", nick)
                .putString("aid", d.optString("aid", "")).putString("kcId", d.optString("cid", ""))
                .putString("grayRefreshToken", d.optString("grayRefreshToken", ""))
            if (!sameProf) led.remove("avatar").remove("avatarPhone").remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl").remove("vin")
            led.apply()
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