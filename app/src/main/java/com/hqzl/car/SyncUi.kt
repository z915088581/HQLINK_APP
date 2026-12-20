package com.hqzl.car

import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 多设备同步登录（非经典主题共用）：
 * 导出本机登录态生成同步二维码 / 同步码（HQ1. 开头，与经典界面 HQBridge.exportSession 同格式），
 * 或识别/粘贴另一台设备的同步码导入登录态（HqSync.import 与 HQBridge.importSession 同一套字段）。
 */
@Composable
fun SyncBody() {
    val ctx = LocalContext.current
    val main = remember { Handler(Looper.getMainLooper()) }
    LaunchedEffect(Unit) {
        HqAccount.refresh(ctx)
        HqProfile.loadCache(ctx)
    }
    var mode by remember { mutableStateOf(0) }

    Spacer(Modifier.height(2.dp))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).clip(RoundedCornerShape(50))
            .background(Card).border(1.dp, CardLine, RoundedCornerShape(50)).padding(4.dp)
    ) {
        listOf("本机同步码", "导入登录态").forEachIndexed { i, t ->
            val on = mode == i
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (on) Gold else Color.Transparent).thTap { mode = i },
                contentAlignment = Alignment.Center
            ) {
                Text(t, color = if (on) PillOnInk else Ink2, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
    Spacer(Modifier.height(12.dp))

    if (mode == 0) {
        // ---------- 导出本机同步码 ----------
        val exportCode = if (HqAccount.loggedIn) {
            remember(HqAccount.loggedIn, HqAccount.phone, HqAccount.aid) { HqSync.export(ctx) }
        } else ""
        var qr by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(exportCode) {
            qr = if (exportCode.isEmpty()) null else withContext(Dispatchers.Default) {
                try {
                    val b64 = HqSync.qrBase64(exportCode)
                    if (b64.isEmpty()) null else {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                } catch (e: Exception) {
                    null
                }
            }
        }
        if (!HqAccount.loggedIn || exportCode.isEmpty()) {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text("尚未登录红旗账号", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("请先在「我的」页面登录，再回来生成同步码，把这个账号的登录态同步到另一台设备。", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        } else {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("在另一台设备的「多设备同步登录 → 导入登录态」里扫描二维码，或粘贴下方同步码", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.size(216.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, CardLine, RoundedCornerShape(16.dp)).padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val q = qr
                        if (q != null) Image(q, "同步登录二维码", Modifier.matchParentSize().padding(10.dp), contentScale = ContentScale.Fit)
                        else Text("正在生成二维码…", color = Color(0xFF8A9099), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("或复制同步码", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(14.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(14.dp)).padding(12.dp)) {
                        Text(exportCode, color = Ink2, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap { HqSync.copyCode(ctx, exportCode) },
                        contentAlignment = Alignment.Center
                    ) { Text("复制同步码", color = PillOnInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                    Spacer(Modifier.height(12.dp))
                    Text("同步码等同于登录凭证（含本机保存的控车安全码），请勿发给他人；任一设备重新短信登录或修改安全码后需重新生成。", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                }
            }
        }
    } else {
        // ---------- 导入登录态 ----------
        var codeIn by remember { mutableStateOf("") }
        var last4 by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf<String?>(null) }
        var err by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                busy = true
                msg = "正在识别二维码…"
                err = false
                Thread {
                    try {
                        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        val text = if (bmp != null) QRCodeUtil.decodeBitmap(bmp) else null
                        main.post {
                            busy = false
                            if (!text.isNullOrEmpty()) {
                                codeIn = text.trim()
                                msg = "已识别并填入同步码，请输入账号手机号后四位"
                                err = false
                            } else {
                                msg = "图片中没有识别到二维码"
                                err = true
                            }
                        }
                    } catch (e: Exception) {
                        main.post {
                            busy = false
                            msg = "读取图片失败"
                            err = true
                        }
                    }
                }.start()
            }
        }
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("导入另一台设备的登录态", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("用相册里另一台已登录设备上的同步二维码，或粘贴 HQ1. 开头的同步码。导入后无需短信验证即可直接使用，且不会把原设备顶下线。", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(22.dp)).thTap(enabled = !busy) { if (!busy) pickLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) { Text(if (busy) "识别中…" else "从相册选择二维码图片", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(14.dp))
                Text("同步码", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(14.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    if (codeIn.isEmpty()) Text("在此粘贴同步码（HQ1. 开头）", color = Ink3, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    BasicTextField(
                        value = codeIn,
                        onValueChange = { v -> codeIn = v; err = false },
                        textStyle = TextStyle(color = Ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(Gold),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("该账号手机号后四位", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                EditBox(last4, { last4 = it.take(4) }, "4 位数字", Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap(enabled = !busy) {
                        if (busy) return@thTap
                        val v = codeIn.trim()
                        if (v.isEmpty()) { msg = "请先粘贴同步码或识别二维码"; err = true; return@thTap }
                        val phone = HqSync.phoneOf(v)
                        if (phone.length < 11) { msg = "同步码无效或缺少手机号信息"; err = true; return@thTap }
                        if (last4.length != 4) { msg = "请输入该账号手机号后四位"; err = true; return@thTap }
                        if (last4 != phone.takeLast(4)) { msg = "手机号后四位不一致，无法导入"; err = true; return@thTap }
                        val e = HqSync.import(ctx, v)
                        if (e == null) {
                            msg = "登录态已导入：${HqAccount.nickName.ifEmpty { HqAccount.phone }}"
                            err = false
                            codeIn = ""
                            last4 = ""
                        } else {
                            msg = e
                            err = true
                        }
                    },
                    contentAlignment = Alignment.Center
                ) { Text(if (busy) "处理中…" else "验证并导入登录态", color = PillOnInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                msg?.let { m ->
                    Spacer(Modifier.height(10.dp))
                    Text(m, color = if (err) Color(0xFFE5484D) else Green, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("同步码仅在本机之间加密传递，不做云端留存；导入成功后「我的」页账号信息会立即刷新。", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp), textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(16.dp))
}