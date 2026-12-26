package com.hqzl.car

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/**
 * 固定历史版本安装流程：只有清单中的旧版本可降级安装。
 * 与「检查更新」的最新版状态机完全隔离，避免进度/安装包互相覆盖。
 */
internal object HqHistoryUpdate {
    const val VERSION_CODE = 162L
    const val VERSION_NAME = "0.0.0.162"
    // Hardened 162 compatibility build; URL/size/hash are filled from the signed release.
    const val APK_URL = "https://aka.doubaocdn.com/s/1ZRT5YRmUt"
    const val APK_SIZE = 6_102_488L
    const val APK_SHA256 = "c9673a7163cffdcc03d588678ac6412ab778f7943b591396534b87bd46a8d972"
    val APK_SIZE_LABEL: String get() = String.format(java.util.Locale.US, "%.1f MB", APK_SIZE / 1048576.0)

    const val ST_IDLE = 0
    const val ST_DOWNLOADING = 1
    const val ST_READY = 2
    const val ST_VALIDATING = 3
    const val ST_INSTALLING = 4
    const val ST_NEED_PERM = 5
    const val ST_ERROR = 6

    private val main = Handler(Looper.getMainLooper())
    private var staged: File? = null

    var stage by mutableStateOf(ST_IDLE)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var transfer by mutableStateOf(UpdateTransfer())
        private set

    fun download(ctx: Context) {
        if (stage == ST_DOWNLOADING || stage == ST_VALIDATING || stage == ST_INSTALLING) return
        val app = ctx.applicationContext
        if (stage == ST_READY || stage == ST_NEED_PERM) {
            message = "历史版本 ${VERSION_NAME} 已下载，可直接安装"
            return
        }
        stage = ST_DOWNLOADING
        transfer = UpdateTransfer()
        message = "正在下载历史版本 ${VERSION_NAME}…"
        Thread {
            try {
                val file = Updater.downloadHistory(app, APK_URL, VERSION_CODE, APK_SHA256) { got, total ->
                    main.post {
                        if (stage != ST_DOWNLOADING) return@post
                        val shown = transfer.displayed(got, total)
                        transfer = shown
                        message = shown.percent?.let { "正在下载历史版本 $it%" } ?: "正在下载历史版本…"
                    }
                }
                main.post {
                    if (stage != ST_DOWNLOADING) return@post
                    staged = file
                    transfer = UpdateTransfer(file.length(), file.length(), 100, 1f)
                    stage = ST_READY
                    message = "历史版本 ${VERSION_NAME} 下载完成，授权后即可降级安装"
                }
            } catch (e: Exception) {
                main.post {
                    if (stage != ST_DOWNLOADING) return@post
                    transfer = UpdateTransfer()
                    stage = ST_ERROR
                    message = "历史版本下载失败：${e.message ?: "请检查网络后重试"}"
                }
            }
        }.start()
    }

    fun install(ctx: Context) {
        val file = staged ?: return
        if (stage == ST_VALIDATING || stage == ST_INSTALLING) return
        val app = ctx.applicationContext
        stage = ST_VALIDATING
        message = "正在校验历史安装包签名与版本…"
        Thread {
            try {
                val root = Updater.hasRoot()
                if (!root && !Updater.canInstall(app)) {
                    main.post {
                        if (stage == ST_VALIDATING) {
                            stage = ST_NEED_PERM
                            message = "允许「安装未知应用」后返回，将自动继续安装"
                            Updater.openInstallPermission(app)
                        }
                    }
                    return@Thread
                }
                if (root) {
                    main.post {
                        if (stage == ST_VALIDATING) {
                            stage = ST_INSTALLING
                            message = "正在通过 root 降级安装 ${VERSION_NAME}…"
                        }
                    }
                    Updater.rootInstallHistory(app, file, VERSION_CODE)
                    main.post {
                        if (stage == ST_INSTALLING) {
                            stage = ST_IDLE
                            transfer = UpdateTransfer()
                            message = "历史版本 ${VERSION_NAME} 安装完成"
                        }
                    }
                } else {
                    Updater.startHistorySession(app, file, VERSION_CODE)
                    main.post {
                        if (stage == ST_VALIDATING) {
                            stage = ST_INSTALLING
                            message = "已提交系统安装器，请在弹窗中确认降级安装"
                        }
                    }
                }
            } catch (e: Exception) {
                main.post {
                    if (stage == ST_VALIDATING || stage == ST_INSTALLING) {
                        stage = ST_READY
                        message = "无法安装历史版本：${e.message ?: "请重试"}"
                    }
                }
            }
        }.start()
    }

    fun onSessionResult(status: Int, rawMessage: String?) {
        main.post {
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    stage = ST_INSTALLING
                    message = "请在系统安装器中确认降级安装"
                }
                PackageInstaller.STATUS_SUCCESS -> {
                    stage = ST_IDLE
                    transfer = UpdateTransfer()
                    message = "历史版本 ${VERSION_NAME} 安装完成"
                }
                else -> {
                    if (stage == ST_INSTALLING || stage == ST_VALIDATING) {
                        stage = ST_READY
                        message = "安装未完成：${friendlyInstallError(rawMessage)}"
                    }
                }
            }
        }
    }

    private fun friendlyInstallError(raw: String?): String {
        val text = raw.orEmpty()
        return when {
            text.contains("VERSION_DOWNGRADE", true) -> "当前系统禁止应用内降级，请先获取 root 权限或使用调试版车机系统"
            text.contains("INVALID", true) -> "安装包校验未通过"
            text.contains("CONFLICT", true) || text.contains("UPDATE_INCOMPATIBLE", true) -> "签名或包名与当前应用不一致"
            text.contains("STORAGE", true) -> "存储空间不足"
            text.isNotBlank() -> text
            else -> "系统安装器已取消"
        }
    }

    fun cancel(ctx: Context) {
        if (stage == ST_DOWNLOADING || stage == ST_VALIDATING || stage == ST_INSTALLING) return
        val app = ctx.applicationContext
        val file = staged
        staged = null
        transfer = UpdateTransfer()
        stage = ST_IDLE
        message = null
        if (file != null) {
            try { Updater.discardUnissued(app, file) } catch (_: Exception) {}
        }
    }

    fun onResume(ctx: Context) {
        val app = ctx.applicationContext
        if (stage == ST_NEED_PERM && staged != null && Updater.canInstall(app)) {
            install(app)
        } else if (stage == ST_INSTALLING) {
            stage = ST_READY
            message = "已返回应用，若未完成安装可重试"
        }
    }
}

/** 接收 PackageInstaller 会话结果；需要用户确认时拉起系统安装确认页。 */
class HistoryInstallReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_RESULT = "com.hqzl.car.HISTORY_INSTALL_RESULT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent
            }
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(confirm)
                } catch (e: Exception) {
                    HqHistoryUpdate.onSessionResult(PackageInstaller.STATUS_FAILURE, e.message)
                    return
                }
            }
        }
        HqHistoryUpdate.onSessionResult(status, msg)
    }
}

@Composable
fun HistoryVersionBody() {
    val ctx = LocalContext.current
    val stage = HqHistoryUpdate.stage
    val transfer = HqHistoryUpdate.transfer
    Spacer(Modifier.height(12.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("加固历史版", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.background(Gold, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 2.dp)
                ) { Text("仅此 1 个版本", color = PillOnInk, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("0.0.0.162", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(8.dp))
                Text("历史版本", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text("0.0.0.162 加固兼容版：已接入云端认证、官方签名与原生完整性保护，支持覆盖降级安装；本地数据与新版互通。", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Text("安装包 ${HqHistoryUpdate.APK_SIZE_LABEL} · 校验 SHA-256、官方签名与包名后安装", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
    Spacer(Modifier.height(12.dp))
    when (stage) {
        HqHistoryUpdate.ST_DOWNLOADING -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("正在下载 0.0.0.162", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(transfer.percent?.let { "$it%" } ?: "大小未知", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).background(Track, RoundedCornerShape(4.dp))) {
                        if (transfer.percent != null) {
                            Box(Modifier.height(8.dp).fillMaxWidth(transfer.fraction.coerceIn(0f, 1f))
                                .background(Brush.horizontalGradient(listOf(Gold2, Gold)), RoundedCornerShape(4.dp)))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val sizeLine = buildString {
                        append("已下载 ")
                        append(hqFmtSize(transfer.bytes).ifEmpty { "0 B" })
                        if (transfer.knownTotal > 0) append(" / " + hqFmtSize(transfer.knownTotal)) else append(" / " + HqHistoryUpdate.APK_SIZE_LABEL)
                    }
                    Text("$sizeLine · 下载完成后可授权安装", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        HqHistoryUpdate.ST_READY, HqHistoryUpdate.ST_NEED_PERM -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        if (stage == HqHistoryUpdate.ST_NEED_PERM) "需要授权「安装未知应用」" else "历史版本 0.0.0.162 已下载",
                        color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(HqHistoryUpdate.message ?: "点击下方按钮授权并安装", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldBtn(if (stage == HqHistoryUpdate.ST_NEED_PERM) "去授权并继续安装" else "授权并安装 0.0.0.162") { HqHistoryUpdate.install(ctx) }
            GhostBtn("取消本次历史版本安装") { HqHistoryUpdate.cancel(ctx) }
        }
        HqHistoryUpdate.ST_VALIDATING, HqHistoryUpdate.ST_INSTALLING -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        if (stage == HqHistoryUpdate.ST_INSTALLING) "安装器已唤起" else "正在校验安装包",
                        color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(HqHistoryUpdate.message ?: "正在处理…", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        HqHistoryUpdate.ST_ERROR -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text(HqHistoryUpdate.message ?: "历史版本下载失败", color = Color(0xFFE5484D), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldBtn("重新下载 0.0.0.162") { HqHistoryUpdate.download(ctx) }
        }
        else -> {
            GoldBtn("下载 0.0.0.162") { HqHistoryUpdate.download(ctx) }
            Spacer(Modifier.height(10.dp))
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Text("仅提供已加固的 0.0.0.162，与官方最新版检查更新互不影响", color = Ink2, fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp))
            }
        }
    }
}