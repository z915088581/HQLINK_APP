package com.hqzl.car

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class HqTheme(
    val id: String,
    val name: String,
    val dark: Boolean,
    val accent: Color,
    val assetVersion: String? = null,
)

/** 不依赖云端的默认原生主题。 */
internal const val DEFAULT_THEME_ID = "m2"
private val defaultTheme = HqTheme(DEFAULT_THEME_ID, "通透天空", false, Color(0xFF85ADDD))

const val THEME_MANIFEST_URL = "https://hqlink-upd.surge.sh/themes/themes.json"
const val THEME_BASE_URL = "https://hqlink-upd.surge.sh/themes"

private val ASSET_VERSION_PATTERN = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
private val THEME_ID_PATTERN = Regex("[A-Za-z0-9_-]{1,80}")
private fun isRetiredTheme(id: String): Boolean = id.startsWith("v162", ignoreCase = true)
internal fun isNativeThemeId(id: String): Boolean = !isRetiredTheme(id) && THEME_ID_PATTERN.matches(id)

/** 主题商店数据源：默认主题本地常驻，其他主题来自云端清单（带本地缓存，离线可用上次缓存） */
object HqThemeStore {
    var themes by mutableStateOf(listOf(defaultTheme))
        private set
    var loaded by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var lastSuccessfulRefresh: Long? = null
    var imageRefresh by mutableStateOf(0)
        private set
    private val ui = Handler(Looper.getMainLooper())

    fun load(ctx: Context, force: Boolean = false) {
        if (loading) {
            if (force) imageRefresh++
            return
        }
        val last = lastSuccessfulRefresh
        if (!force && last != null && android.os.SystemClock.elapsedRealtime() - last < 15 * 60_000L) return
        if (force) imageRefresh++
        loading = true
        error = null
        val app = ctx.applicationContext
        val snapshot = themes.takeIf { loaded }
        Thread {
            try {
                val cacheDir = File(app.filesDir, "theme_cache").apply { mkdirs() }
                val manifestFile = android.util.AtomicFile(File(cacheDir, "themes.json"))
                fun parse(txt: String): ArrayList<HqTheme> {
                    val arr = JSONObject(txt).optJSONArray("themes") ?: throw Exception("主题清单格式错误")
                    val list = arrayListOf(defaultTheme)
                    val seen = hashSetOf(DEFAULT_THEME_ID)
                    var validEntry = false
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id", "")
                        if (!isNativeThemeId(id)) continue
                        if (!seen.add(id)) continue
                        validEntry = true
                        val hex = o.optString("accent", "888888").removePrefix("#").padStart(6, '0')
                        val color = try {
                            Color(("FF$hex").toLong(16))
                        } catch (e: Exception) {
                            Color(0xFF888888)
                        }
                        val version = o.optString("assetVersion", "").takeIf { ASSET_VERSION_PATTERN.matches(it) }
                        list.add(HqTheme(id, o.optString("name", id), o.optBoolean("dark", false), color, version))
                    }
                    if (!validEntry) throw Exception("主题清单缺少有效条目")
                    return list
                }
                // Display a validated disk snapshot before starting a network wait.
                val cached = try {
                    parse(manifestFile.openRead().use(::readThemeJson))
                } catch (_: Exception) {
                    null
                }
                if (cached != null && snapshot == null) ui.post {
                    themes = cached
                    loaded = true
                }
                val freshText = try {
                    val c = URL(THEME_MANIFEST_URL).openConnection() as HttpURLConnection
                    try {
                        c.connectTimeout = 8000
                        c.readTimeout = 10000
                        c.setRequestProperty("Accept", "application/json")
                        if (c.responseCode in 200..299) {
                            c.inputStream.use(::readThemeJson)
                        } else null
                    } finally {
                        c.disconnect()
                    }
                } catch (_: java.io.IOException) {
                    null
                }
                val fresh = freshText?.let { runCatching { parse(it) }.getOrNull() }
                if (freshText != null && fresh != null) {
                    try {
                        val out = manifestFile.startWrite()
                        try {
                            out.write(freshText.toByteArray(Charsets.UTF_8))
                            manifestFile.finishWrite(out)
                        } catch (e: Exception) {
                            manifestFile.failWrite(out)
                            throw e
                        }
                    } catch (_: Exception) {
                        // A usable network response can still be displayed if caching fails.
                    }
                }
                val list = fresh ?: snapshot ?: cached ?: throw java.io.IOException("无法加载主题清单，请检查网络后重试")
                ui.post {
                    themes = list
                    loaded = true
                    if (fresh != null) lastSuccessfulRefresh = android.os.SystemClock.elapsedRealtime()
                    error = if (fresh == null) "正在使用上次的主题列表" else null
                    loading = false
                }
            } catch (e: Exception) {
                ui.post {
                    error = e.message ?: "加载失败"
                    loading = false
                }
            }
        }.start()
    }
}

private fun readThemeJson(input: java.io.InputStream): String {
    val data = java.io.ByteArrayOutputStream()
    val bytes = ByteArray(4096)
    while (true) {
        val count = input.read(bytes)
        if (count < 0) break
        if (data.size() + count > 1024 * 1024) throw java.io.IOException("主题清单过大")
        data.write(bytes, 0, count)
    }
    return data.toString("UTF-8")
}

object HqThemeState {
    private const val PREF = "hq_ui"
    var current by mutableStateOf(defaultTheme)
        private set

    /** 启动时恢复上次应用的主题（持久化，重开不丢） */
    fun init(ctx: Context) {
        try {
            val sp = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            val id = sp.getString("theme_id", "") ?: ""
            if (id.isEmpty()) return
            if (!isNativeThemeId(id)) {
                apply(ctx, defaultTheme)
                return
            }
            var t = if (id == DEFAULT_THEME_ID) defaultTheme else null
            if (t == null) {
                val name = sp.getString("theme_name", id) ?: id
                val dark = sp.getBoolean("theme_dark", false)
                val accent = sp.getInt("theme_accent", 0xFF888888.toInt())
                t = HqTheme(id, name, dark, Color(accent))
            }
            current = t
        } catch (ignored: Exception) {
        }
    }

    /** 应用主题并持久化 */
    fun apply(ctx: Context, t: HqTheme) {
        if (!isNativeThemeId(t.id)) return
        current = t
        try {
            ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putString("theme_id", t.id)
                .putString("theme_name", t.name)
                .putBoolean("theme_dark", t.dark)
                .putInt("theme_accent", t.accent.toArgb())
                .apply()
        } catch (ignored: Exception) {
        }
    }
}

/** 应用内在线更新（Compose 主题共用）：检测 → 下载（带进度）→ 唤起系统安装器；底层复用 hqapi 的 Updater 与同一份 update.json */
object HqUpdate {
    const val ST_IDLE = 0
    const val ST_CHECKING = 1
    const val ST_LATEST = 2
    const val ST_AVAILABLE = 3
    const val ST_DOWNLOADING = 4
    const val ST_READY = 5
    const val ST_INSTALLING = 6
    const val ST_NEED_PERM = 7
    const val ST_ERROR = 8
    const val ST_VALIDATING = 9
    const val ST_RESTORING = 10
    const val ST_RESTORE_ERROR = 11

    var stage by mutableStateOf(ST_IDLE)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var newVersion by mutableStateOf<String?>(null)
        private set
    private data class Offer(val url: String, val versionCode: Long)
    private data class Staged(val versionCode: Long, val label: String, val file: File, val issued: Boolean = false)
    private const val PENDING_PREFS = "hq_pending_update"
    private var initialized = false
    private var offered: Offer? = null
    private var staged: Staged? = null
    private var resumed = false
    var notes by mutableStateOf("")
        private set
    var totalBytes by mutableStateOf(0L)
        private set
    var gotBytes by mutableStateOf(0L)
        private set
    var progress by mutableStateOf(0f)
        private set
    var currentVersionName by mutableStateOf("")
        private set

    private val main = Handler(Looper.getMainLooper())

    private fun record(ctx: Context, pending: Staged?): Boolean {
        val edit = ctx.getSharedPreferences(PENDING_PREFS, Context.MODE_PRIVATE).edit().clear()
        if (pending != null) {
            edit.putString("name", pending.file.name)
                .putLong("code", pending.versionCode)
                .putString("label", pending.label)
                .putBoolean("issued", pending.issued)
        }
        return edit.commit()
    }

    private fun restoreOnce(app: Context) {
        if (initialized) return
        initialized = true
        stage = ST_RESTORING
        message = "正在恢复待安装更新…"
        Thread {
            var invalidCleared = false
            var failure: String? = null
            val recovered = try {
                val prefs = app.getSharedPreferences(PENDING_PREFS, Context.MODE_PRIVATE)
                val name = prefs.getString("name", null)
                if (name == null) null else {
                    val code = prefs.getLong("code", 0L)
                    val label = prefs.getString("label", null) ?: code.toString()
                    val issued = prefs.getBoolean("issued", false)
                    val file = Updater.restoreStaged(app, name, code)
                    Staged(code, label, file, issued)
                }
            } catch (e: Exception) {
                if (e is Updater.InvalidStagedUpdateException || e is ClassCastException) {
                    invalidCleared = runCatching { record(app, null) }.getOrDefault(false)
                    if (!invalidCleared) failure = "无法清除无效的待安装记录，请重试"
                } else {
                    // I/O and platform failures do not prove the file is invalid.
                    failure = "暂时无法恢复待安装包：${e.message ?: "请稍后重试"}"
                }
                null
            }
            main.post {
                if (stage != ST_RESTORING) return@post
                staged = recovered
                when {
                    recovered != null -> {
                        newVersion = recovered.label
                        progress = 1f
                        stage = ST_READY
                        message = "已恢复待安装更新，确认后可继续"
                    }
                    failure != null -> {
                        stage = ST_RESTORE_ERROR
                        message = failure
                    }
                    else -> {
                        stage = ST_IDLE
                        message = if (invalidCleared) "待安装包已失效，可重新检查更新" else null
                    }
                }
            }
        }.start()
    }

    fun retryRestore(ctx: Context) {
        if (stage != ST_RESTORE_ERROR) return
        initialized = false
        restoreOnce(ctx.applicationContext)
    }

    fun forgetFailedRestore(ctx: Context) {
        if (stage != ST_RESTORE_ERROR) return
        val app = ctx.applicationContext
        stage = ST_RESTORING
        message = "正在清除待安装记录…"
        Thread {
            val cleared = runCatching { record(app, null) }.getOrDefault(false)
            main.post {
                if (stage != ST_RESTORING) return@post
                stage = if (cleared) ST_IDLE else ST_RESTORE_ERROR
                message = if (cleared) "已放弃恢复，可重新检查" else "未能清除待安装记录，请重试"
            }
        }.start()
    }

    /** 当前已安装版本名（不再写死 0.0.0.177） */
    fun currentVersion(ctx: Context): String {
        currentVersionName = try {
            val app = ctx.applicationContext
            app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            currentVersionName
        }
        return currentVersionName
    }

    fun check(ctx: Context) {
        val app = ctx.applicationContext
        restoreOnce(app)
        if (stage in listOf(ST_CHECKING, ST_DOWNLOADING, ST_VALIDATING, ST_RESTORING, ST_RESTORE_ERROR) || staged != null) return
        currentVersion(app)
        stage = ST_CHECKING
        message = "正在检查更新…"
        newVersion = null
        offered = null
        notes = ""
        Thread {
            var r: JSONObject? = null
            var errText = ""
            try {
                r = Updater.checkSync(app)
            } catch (e: Exception) {
                errText = e.message ?: "检查更新失败"
            }
            val res = r
            if (res == null) {
                main.post { stage = ST_ERROR; message = "检查更新失败：$errText" }
                return@Thread
            }
            if (!res.optBoolean("ok", false)) {
                val err = res.optString("msg", "检查更新失败")
                main.post { stage = ST_ERROR; message = err }
                return@Thread
            }
            val cur = res.optString("currentName", currentVersionName)
            if (res.optBoolean("hasUpdate", false)) {
                val code = res.optLong("versionCode", 0L)
                val name = res.optString("versionName", code.toString())
                val url = res.optString("url", "")
                if (code <= 0 || url.isBlank()) {
                    main.post { stage = ST_ERROR; message = "更新清单缺少下载信息，请重新检查" }
                    return@Thread
                }
                val offer = Offer(url, code)
                val note = res.optString("notes", "")
                val size = res.optLong("size", 0L)
                main.post {
                    currentVersionName = cur
                    newVersion = name
                    offered = offer
                    notes = note
                    totalBytes = size
                    gotBytes = 0L
                    progress = 0f
                    stage = ST_AVAILABLE
                    message = "发现新版本 v$name"
                }
            } else {
                main.post {
                    currentVersionName = cur
                    stage = ST_LATEST
                    message = "当前已是最新版本 v$cur"
                }
            }
        }.start()
    }

    /** 从发现新版本 → 下载 APK（实时进度）→ 完成后自动唤起安装 */
    fun download(ctx: Context) {
        if (stage != ST_AVAILABLE || staged != null) return
        val offer = offered ?: return
        val label = newVersion ?: offer.versionCode.toString()
        val app = ctx.applicationContext
        stage = ST_DOWNLOADING
        progress = 0f
        gotBytes = 0L
        message = "正在下载新版本…"
        Thread {
            try {
                val file = Updater.download(app, offer.url, offer.versionCode) { got, total ->
                    main.post {
                        gotBytes = got
                        if (total > 0) {
                            totalBytes = total
                            progress = (got.toFloat() / total).coerceIn(0f, 1f)
                        }
                        message = "正在下载新版本 ${(progress * 100).toInt()}%"
                    }
                }
                val ready = Staged(offer.versionCode, label, file)
                if (!record(app, ready)) {
                    Updater.discardUnissued(app, file)
                    throw java.io.IOException("无法保存待安装记录")
                }
                main.post {
                    staged = ready
                    offered = null
                    progress = 1f
                    if (totalBytes > 0) gotBytes = totalBytes
                    stage = ST_READY
                    message = "下载完成，等待安装"
                    if (resumed) install(app)
                }
            } catch (e: Exception) {
                main.post {
                    offered = null
                    stage = ST_ERROR
                    message = "下载失败：${e.message ?: "更新包不可用"}；请重新检查"
                }
            }
        }.start()
    }

    fun install(ctx: Context) {
        if (stage != ST_READY && stage != ST_NEED_PERM) return
        val selected = staged ?: return
        val app = ctx.applicationContext
        if (!resumed) return
        if (!Updater.canInstall(app)) {
            stage = ST_NEED_PERM
            message = "允许「安装未知应用」后返回；也可取消安装"
            Updater.openInstallPermission(app)
            return
        }
        stage = ST_VALIDATING
        message = "正在校验安装包…"
        Thread {
            try {
                val intent = Updater.prepareInstall(app, selected.file, selected.versionCode)
                // Persist a conservative lease before starting the external installer.
                val protected = selected.copy(issued = true)
                if (!selected.issued && !runCatching { record(app, protected) }.getOrDefault(false)) {
                    main.post {
                        if (staged !== selected || stage != ST_VALIDATING) return@post
                        staged = protected
                        stage = ST_READY
                        message = "无法保存安装授权记录，未启动安装器"
                    }
                    return@Thread
                }
                main.post {
                    if (staged !== selected || stage != ST_VALIDATING) return@post
                    staged = protected
                    when {
                        !resumed || !Updater.canInstall(app) ->
                            rollbackUnissued(app, selected, protected, "请在应用前台点「立即安装」继续")
                        else -> when (Updater.launchInstall(app, intent)) {
                            Updater.LaunchResult.LAUNCHED -> {
                                stage = ST_INSTALLING
                                message = "已唤起系统安装器，按提示完成安装"
                            }
                            Updater.LaunchResult.NOT_LAUNCHED ->
                                rollbackUnissued(app, selected, protected, "系统安装器未启动，可重试或取消")
                            Updater.LaunchResult.UNCERTAIN -> {
                                stage = ST_READY
                                message = "无法确认安装器是否已接收，暂保留安装包"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                main.post {
                    if (staged !== selected) return@post
                    stage = ST_READY
                    message = "无法继续安装：${e.message ?: "请重新检查更新"}；可取消后重新检查"
                }
            }
        }.start()
    }

    private fun rollbackUnissued(app: Context, previous: Staged, protected: Staged, hint: String) {
        if (previous.issued) {
            stage = ST_READY
            message = hint
            return
        }
        // Keep ST_VALIDATING until the rollback is durable, so cancel cannot race it.
        Thread {
            val cleared = runCatching { record(app, previous) }.getOrDefault(false)
            main.post {
                if (staged !== protected || stage != ST_VALIDATING) return@post
                if (cleared) staged = previous
                stage = ST_READY
                message = if (cleared) hint else "$hint；暂保留安装包"
            }
        }.start()
    }

    fun cancelInstall(ctx: Context) {
        if (stage != ST_READY && stage != ST_NEED_PERM && stage != ST_INSTALLING) return
        val selected = staged ?: return
        val app = ctx.applicationContext
        stage = ST_VALIDATING
        message = "正在取消本次安装…"
        Thread {
            val cleared = try { record(app, null) } catch (_: Exception) { false }
            if (cleared && !selected.issued) Updater.discardUnissued(app, selected.file)
            main.post {
                if (staged !== selected) return@post
                if (cleared) {
                    staged = null
                    offered = null
                    newVersion = null
                    stage = ST_IDLE
                    message = "已取消本次安装"
                } else {
                    stage = ST_READY
                    message = "无法清除待安装记录，请重试"
                }
            }
        }.start()
    }

    fun onPause() {
        resumed = false
    }

    fun onResume(ctx: Context) {
        resumed = true
        restoreOnce(ctx.applicationContext)
        if (stage == ST_NEED_PERM && staged != null && Updater.canInstall(ctx.applicationContext)) {
            install(ctx.applicationContext)
        } else if (stage == ST_INSTALLING) {
            stage = ST_READY
            message = "已返回应用，若未安装可重试或取消"
        }
    }
}

fun hqFmtSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1048576 -> String.format("%.1f MB", bytes / 1048576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
/** 主题 → 整套界面风格：不同风格有各自的布局/组件/字体/Dock，不只是换壁纸 */
fun themeStyleOf(th: HqTheme): String {
    val id = th.id
    return when (id) {
        "m1" -> "obsidian"
        "m2" -> "sky"
        "m3" -> "magazine"
        "neon", "f" -> "neon"
        "hall", "a", "h", "m" -> "hall"
        "swiss", "c", "j", "n" -> "swiss"
        "mag1", "mag2", "mag3", "night", "b", "d", "g", "i", "k", "l", "o", "p" -> "magazine"
        "dawn1", "dawn_r", "dawn0", "aurora", "_dbg_right", "_dbg_strip" -> "obsidian"
        else -> if (th.dark) "obsidian" else "sky"
    }
}
fun themeStyleName(th: HqTheme): String = themeCustomStyle(th.id) ?: when (themeStyleOf(th)) {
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

    fun refresh(ctx: Context) {
        try {
            val sp = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE)
            loggedIn = (sp.getString("token", "") ?: "").isNotEmpty()
            phone = sp.getString("phone", "") ?: ""
            nickName = sp.getString("nickName", "") ?: ""
            aid = sp.getString("aid", "") ?: ""
        } catch (ignored: Exception) {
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