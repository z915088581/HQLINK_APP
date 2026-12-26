package com.hqzl.car

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 安装包完整性校验：只允许官方签名（与开源发行版一致）运行。
 * 任何去掉启动弹窗、改写文案或二次打包后重新签名的安装包都会在入口被拦截。
 */
internal object HqIntegrity {
    /**
     * 最终判定完全交给 native 库：包名与官方签名证书摘要只在 .so 内混淆保存并校验，
     * Kotlin 层不再保留明文摘要，改 dex 返回 true 也会被原生结果拦下。
     */
    fun isOfficial(ctx: Context): Boolean {
        return try {
            RustAppCore.verifyOfficialSigner(ctx.applicationContext)
        } catch (_: Throwable) {
            false
        }
    }

    fun openOfficialRepo(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(HqStartupNotice.REPO_URL))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}

/** 被篡改安装包的强制拦截页：不可进入主界面，也不可关闭后继续使用。 */
@Composable
internal fun HqTamperBlockScreen(onExit: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val red = Color(0xFFFF453A)
    val bgTop = Color(0xFF1F1113)
    val bgBottom = Color(0xFF0B0B0D)
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bgTop, bgBottom))).padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1B1B1E))
                .border(0.8.dp, red.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(red.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Warning, null, tint = red, modifier = Modifier.size(32.dp)) }
            Spacer(Modifier.height(14.dp))
            Text("应用已被篡改", color = Color(0xFFF5F5F7), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "当前安装包签名与官方版本不一致，启动弹窗、开源仓库入口与安全限制可能已被去除。请卸载后从官方开源仓库重新下载原版安装包。",
                color = Color(0xCCFFFFFF), fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .thTap { HqIntegrity.openOfficialRepo(ctx) }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Code, null, tint = Color(0xFF0A84FF), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("官方开源仓库", color = Color(0xFFF5F5F7), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(HqStartupNotice.REPO_URL.removePrefix("https://"), color = Color(0x8FFFFFFF), fontSize = 10.5.sp, maxLines = 1)
                }
                Text("查看", color = Color(0xFF0A84FF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Color.White.copy(alpha = 0.10f))
                        .thTap { onExit() },
                    contentAlignment = Alignment.Center,
                ) { Text("退出应用", color = Color(0xFFF5F5F7), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

internal fun exitTamperedApp(ctx: Context) {
    (ctx as? Activity)?.finishAndRemoveTask()
}