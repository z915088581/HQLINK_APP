package com.hqzl.car

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 启动弹窗：首次安装或每次版本更新后只展示一次。
 * 记录 "versionCode|versionName"，版本变化即重新展示；同一版本点「我知道了」后不再打扰。
 */
internal object HqStartupNotice {
    const val REPO_URL = "https://github.com/z915088581/HQLINK_APP"
    private const val PREFS = "hq_startup_notice"
    private const val KEY_SEEN = "seen_version"

    private val releaseNotes = listOf(
        "新增 hqlink.yokois.top 备用线路：认证、反馈、历史/更新清单与业务代理自动切换",
        "备用线路采用 Cloudflare 橙云隧道与证书固定，主线路故障时仍可完成安全校验",
        "历史版本云端签名清单首次打开即刷新，安装包地址与 SHA-256 动态校验",
        "全部官方网关与云端资料请求继续走受认证代理，每个业务请求校验短时令牌",
        "客户端不持有 P12 证书；反馈广场 IP 仅脱敏展示",
    )

    private data class VersionInfo(val code: Long, val name: String) {
        val key: String get() = "$code|$name"
    }

    private fun currentVersion(ctx: Context): VersionInfo = try {
        val app = ctx.applicationContext
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        VersionInfo(code, info.versionName.orEmpty())
    } catch (_: Exception) {
        VersionInfo(0L, "")
    }

    fun shouldShow(ctx: Context): Boolean {
        val app = ctx.applicationContext
        val seen = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SEEN, null)
        return seen != currentVersion(app).key
    }

    fun markSeen(ctx: Context) {
        val app = ctx.applicationContext
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SEEN, currentVersion(app).key).apply()
    }

    fun versionLabel(ctx: Context): String = updateVersionTag(currentVersion(ctx).name)
    fun notes(): List<String> = releaseNotes
}

private fun openStartupRepo(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(HqStartupNotice.REPO_URL))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

/** iOS 风格启动弹窗：磨砂玻璃圆角卡片 + 居中标题 + 分组内容 + 底部双按钮 */
@Composable
internal fun HqStartupNoticeDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val dark = HqThemeState.current.dark
    val titleColor = if (dark) Color(0xFFF5F5F7) else Color(0xFF111114)
    val bodyColor = if (dark) Color(0xD1FFFFFF) else Color(0xD1111114)
    val subColor = if (dark) Color(0x8FFFFFFF) else Color(0x8F111114)
    val cardTop = if (dark) Color(0xFF2C2C2F) else Color(0xFFFEFEFF)
    val cardBottom = if (dark) Color(0xFF1B1B1E) else Color(0xFFF1F1F5)
    val borderColor = if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)
    val hairline = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.09f)
    val groupBg = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.035f)
    val blue = Color(0xFF0A84FF)
    val red = Color(0xFFFF453A)
    val shape = RoundedCornerShape(30.dp)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.46f)).padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.fillMaxWidth().widthIn(max = 360.dp)
                    .shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(cardTop, cardBottom)))
                    .border(0.8.dp, borderColor, shape)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(56.dp).clip(RoundedCornerShape(15.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFE02844), Color(0xFF9E1025)))),
                        contentAlignment = Alignment.Center,
                    ) { Text("旗", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black) }
                    Spacer(Modifier.height(12.dp))
                    Text("红旗LINK", color = titleColor, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("${HqStartupNotice.versionLabel(ctx)} · 版本更新", color = subColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(14.dp))

                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())
                    ) {
                        HqStartupNotice.notes().forEach { note ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                                Box(Modifier.padding(top = 7.dp).size(5.dp).clip(CircleShape).background(blue))
                                Spacer(Modifier.width(9.dp))
                                Text(note, color = bodyColor, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(groupBg)
                                .border(0.8.dp, borderColor, RoundedCornerShape(16.dp))
                                .thTap { openStartupRepo(ctx) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(blue.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Default.Code, null, tint = blue, modifier = Modifier.size(18.dp)) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("开源仓库 · 已公开入库", color = titleColor, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(HqStartupNotice.REPO_URL.removePrefix("https://"), color = subColor, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                            Text("查看", color = blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(10.dp))

                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(red.copy(alpha = 0.10f))
                                .border(0.8.dp, red.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, null, tint = red, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("倒卖警告", color = red, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                "本软件完全免费并开源，严禁任何形式的倒卖、付费代装或二次收费。如你通过付费渠道获得本软件，请立即申请退款并举报。",
                                color = bodyColor, fontSize = 11.5.sp, lineHeight = 16.sp,
                            )
                        }
                    }
                }

                Box(Modifier.fillMaxWidth().height(0.8.dp).background(hairline))
                Row(Modifier.fillMaxWidth().height(52.dp)) {
                    Box(
                        Modifier.weight(1f).fillMaxHeight().thTap { openStartupRepo(ctx) },
                        contentAlignment = Alignment.Center,
                    ) { Text("前往开源仓库", color = blue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                    Box(Modifier.width(0.8.dp).fillMaxHeight().background(hairline))
                    Box(
                        Modifier.weight(1f).fillMaxHeight().thTap { onDismiss() },
                        contentAlignment = Alignment.Center,
                    ) { Text("我知道了", color = blue, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}