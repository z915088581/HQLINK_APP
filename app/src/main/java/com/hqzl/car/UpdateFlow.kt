package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.File

// Stable JNI event codes. Match native/theme-core/src/update.rs.
internal enum class UpdateEvent(val code: Int) {
    Restore(0), RestoreEmpty(1), RestoreReady(2), RestoreFailed(3),
    Check(4), CheckAvailable(5), CheckLatest(6), CheckFailed(7),
    Download(8), DownloadReady(9), DownloadFailed(10),
    NeedPermission(11), Validate(12), InstallerStarted(13), ReturnReady(14),
    Cancel(15), Cancelled(16), CancelFailed(17), ReturnedFromInstaller(18),
}

/** 应用内在线更新（Compose 主题共用）：检测 → 下载（带进度）→ 唤起系统安装器；Android 适配器只负责执行副作用和显示状态 */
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
    private const val ST_CANCELLING = 12

    private var machineStage by mutableStateOf(ST_IDLE)
    // Cancel and install validation have different accepted callbacks, but share the busy UI.
    val stage: Int get() = if (machineStage == ST_CANCELLING) ST_VALIDATING else machineStage
    var message by mutableStateOf<String?>(null)
        private set
    var newVersion by mutableStateOf<String?>(null)
        private set
    private data class Offer(val url: String, val versionCode: Long, val sha256: String = "")
    private data class Staged(val versionCode: Long, val label: String, val file: File, val issued: Boolean = false)
    private const val PENDING_PREFS = "hq_pending_update"
    private var initialized = false
    private var offered: Offer? = null
    private var staged: Staged? = null
    private var resumed = false
    var notes by mutableStateOf("")
        private set
    var offeredSize by mutableStateOf(0L)
        private set
    internal var transfer by mutableStateOf(UpdateTransfer())
        private set
    internal val versionForDisplay: String?
        get() = newVersion?.takeUnless { it.isBlank() }
            ?: (offered?.versionCode ?: staged?.versionCode)?.toString()
    var currentVersionName by mutableStateOf("")
        private set

    private val main = Handler(Looper.getMainLooper())

    // Only accepted Rust transitions can publish a new stage.
    private fun move(event: UpdateEvent): Boolean {
        val next = try {
            RustAppCore.updateNext(machineStage, event.code)
        } catch (_: LinkageError) {
            message = "更新模块无法加载，请重新安装应用"
            return false
        }
        if (next < 0) return false
        machineStage = next
        return true
    }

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
        if (initialized || !move(UpdateEvent.Restore)) return
        initialized = true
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
                val event = when {
                    recovered != null -> UpdateEvent.RestoreReady
                    failure != null -> UpdateEvent.RestoreFailed
                    else -> UpdateEvent.RestoreEmpty
                }
                if (!move(event)) return@post
                staged = recovered
                when {
                    recovered != null -> {
                        newVersion = recovered.label
                        message = "已恢复待安装更新，确认后可继续"
                    }
                    failure != null -> {
                        message = failure
                    }
                    else -> {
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
        if (!move(UpdateEvent.Restore)) return
        message = "正在清除待安装记录…"
        Thread {
            val cleared = runCatching { record(app, null) }.getOrDefault(false)
            main.post {
                if (!move(if (cleared) UpdateEvent.RestoreEmpty else UpdateEvent.RestoreFailed)) return@post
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
        if (staged != null || !move(UpdateEvent.Check)) return
        currentVersion(app)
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
                main.post { if (move(UpdateEvent.CheckFailed)) message = "检查更新失败：$errText" }
                return@Thread
            }
            if (!res.optBoolean("ok", false)) {
                val err = res.optString("msg", "检查更新失败")
                main.post { if (move(UpdateEvent.CheckFailed)) message = err }
                return@Thread
            }
            val cur = res.optString("currentName", currentVersionName)
            if (res.optBoolean("hasUpdate", false)) {
                val code = res.optLong("versionCode", 0L)
                val name = res.optString("versionName", code.toString())
                val url = res.optString("url", "")
                val sha256 = res.optString("sha256", "").trim()
                if (code <= 0 || url.isBlank()) {
                    main.post { if (move(UpdateEvent.CheckFailed)) message = "更新清单缺少下载信息，请重新检查" }
                    return@Thread
                }
                val offer = Offer(url, code, sha256)
                val note = res.optString("notes", "")
                val size = res.optLong("size", 0L)
                main.post {
                    if (!move(UpdateEvent.CheckAvailable)) return@post
                    currentVersionName = cur
                    newVersion = name
                    offered = offer
                    notes = note
                    offeredSize = size.coerceAtLeast(0)
                    transfer = UpdateTransfer()
                    message = "发现新版本 ${updateVersionTag(versionForDisplay)}"
                }
            } else {
                main.post {
                    if (!move(UpdateEvent.CheckLatest)) return@post
                    currentVersionName = cur
                    message = "当前已是最新版本 ${updateVersionTag(cur)}"
                }
            }
        }.start()
    }

    /** 从发现新版本 → 下载 APK（实时进度）→ 完成后自动唤起安装 */
    fun download(ctx: Context) {
        if (staged != null) return
        val offer = offered ?: return
        if (!move(UpdateEvent.Download)) return
        val label = newVersion ?: offer.versionCode.toString()
        val app = ctx.applicationContext
        transfer = UpdateTransfer()
        message = "正在下载新版本…"
        UpdateDownloadService.start(app, label)
        Thread {
            try {
                val file = Updater.download(app, offer.url, offer.versionCode, offer.sha256) { got, total ->
                    main.post {
                        if (stage != ST_DOWNLOADING) return@post
                        val display = transfer.displayed(got, total)
                        transfer = display
                        message = display.percent?.let { "正在下载新版本 $it%" } ?: "正在下载新版本 · 总大小未知"
                        UpdateDownloadService.update(app, display.percent, display.bytes, display.knownTotal)
                    }
                }
                val ready = Staged(offer.versionCode, label, file)
                if (!record(app, ready)) {
                    Updater.discardUnissued(app, file)
                    throw java.io.IOException("无法保存待安装记录")
                }
                main.post {
                    if (!move(UpdateEvent.DownloadReady)) {
                        UpdateDownloadService.stop(app)
                        return@post
                    }
                    UpdateDownloadService.complete(app, label)
                    staged = ready
                    offered = null
                    message = "下载完成，等待安装"
                    if (resumed) install(app)
                }
            } catch (e: Exception) {
                main.post {
                    UpdateDownloadService.stop(app)
                    if (!move(UpdateEvent.DownloadFailed)) return@post
                    offered = null
                    message = "下载失败：${e.message ?: "更新包不可用"}；请重新检查"
                }
            }
        }.start()
    }

    fun install(ctx: Context) {
        val selected = staged ?: return
        val app = ctx.applicationContext
        if (!resumed) return
        if (!Updater.canInstall(app)) {
            if (!move(UpdateEvent.NeedPermission)) return
            message = "允许「安装未知应用」后返回；也可取消安装"
            Updater.openInstallPermission(app)
            return
        }
        if (!move(UpdateEvent.Validate)) return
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
                        if (!move(UpdateEvent.ReturnReady)) return@post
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
                                if (!move(UpdateEvent.InstallerStarted)) return@post
                                message = "已唤起系统安装器，按提示完成安装"
                            }
                            Updater.LaunchResult.NOT_LAUNCHED ->
                                rollbackUnissued(app, selected, protected, "系统安装器未启动，可重试或取消")
                            Updater.LaunchResult.UNCERTAIN -> {
                                if (!move(UpdateEvent.ReturnReady)) return@post
                                message = "无法确认安装器是否已接收，暂保留安装包"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                main.post {
                    if (staged !== selected || !move(UpdateEvent.ReturnReady)) return@post
                    message = "无法继续安装：${e.message ?: "请重新检查更新"}；可取消后重新检查"
                }
            }
        }.start()
    }

    private fun rollbackUnissued(app: Context, previous: Staged, protected: Staged, hint: String) {
        if (previous.issued) {
            if (move(UpdateEvent.ReturnReady)) message = hint
            return
        }
        // Keep ST_VALIDATING until the rollback is durable, so cancel cannot race it.
        Thread {
            val cleared = runCatching { record(app, previous) }.getOrDefault(false)
            main.post {
                if (staged !== protected || !move(UpdateEvent.ReturnReady)) return@post
                if (cleared) staged = previous
                message = if (cleared) hint else "$hint；暂保留安装包"
            }
        }.start()
    }

    fun cancelInstall(ctx: Context) {
        val selected = staged ?: return
        val app = ctx.applicationContext
        if (!move(UpdateEvent.Cancel)) return
        message = "正在取消本次安装…"
        Thread {
            val cleared = try { record(app, null) } catch (_: Exception) { false }
            if (cleared && !selected.issued) Updater.discardUnissued(app, selected.file)
            main.post {
                if (staged !== selected || !move(if (cleared) UpdateEvent.Cancelled else UpdateEvent.CancelFailed)) return@post
                if (cleared) {
                    staged = null
                    offered = null
                    newVersion = null
                    message = "已取消本次安装"
                } else {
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
        } else if (stage == ST_READY && staged != null) {
            // 后台下载在应用不在前台时完成：回到应用后直接进入安装/授权流程
            install(ctx.applicationContext)
        } else if (move(UpdateEvent.ReturnedFromInstaller)) {
            message = "已返回应用，若未安装可重试或取消"
        }
    }
}
