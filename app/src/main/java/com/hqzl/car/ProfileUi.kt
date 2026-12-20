package com.hqzl.car

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun maskPhone(p: String): String = if (p.length == 11) p.substring(0, 3) + "****" + p.substring(7) else p

@Composable
private fun ProfileInput(value: String, onChange: (String) -> Unit, hint: String, singleLine: Boolean) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = if (singleLine) 50.dp else 92.dp)
            .clip(RoundedCornerShape(14.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = if (singleLine) 0.dp else 12.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        if (value.isEmpty()) Text(hint, color = Ink3, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 4,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Gold),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * 个人资料页（非经典主题共用）：头像更换（相册选择→裁剪 192px→上传云端）、昵称 / 简介编辑并同步到红旗云端。
 * 数据与经典界面 HQBridge 共用 SharedPreferences("hq")，两边互通。
 */
@Composable
fun ProfileBody() {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) HqProfile.uploadAvatar(ctx, uri)
    }
    LaunchedEffect(Unit) {
        HqProfile.clearMsg()
        HqProfile.loadCache(ctx)
        HqAccount.refresh(ctx)
        if (HqAccount.loggedIn) HqProfile.refreshCloud(ctx, true)
    }
    if (!HqAccount.loggedIn) {
        Spacer(Modifier.height(16.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("尚未登录红旗账号", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("请先在「我的」页面登录，再查看和编辑个人资料。", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(20.dp))
        return
    }

    // 输入草稿：云端资料到达时同步一次，但不覆盖用户正在编辑的内容
    var nick by remember { mutableStateOf(HqProfile.nickName) }
    var bio by remember { mutableStateOf(HqProfile.bio) }
    var edited by remember { mutableStateOf(false) }
    LaunchedEffect(HqProfile.nickName, HqProfile.bio) {
        if (!edited) {
            nick = HqProfile.nickName
            bio = HqProfile.bio
        }
    }
    LaunchedEffect(HqProfile.msg) {
        if (HqProfile.msg == "个人资料已同步到云端") {
            edited = false
            nick = HqProfile.nickName
            bio = HqProfile.bio
        }
    }

    val av = rememberAvatarBitmap(HqProfile.avatar)
    val initial = HqProfile.nickName.ifEmpty { HqAccount.phone.ifEmpty { "红" } }.take(1)

    // 头像卡
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.thTap(enabled = !HqProfile.uploading) { launcher.launch("image/*") },
                contentAlignment = Alignment.BottomEnd
            ) {
                Box(
                    Modifier.size(88.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFE02844), Red))),
                    contentAlignment = Alignment.Center
                ) {
                    if (av != null) Image(av, "头像", Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    else Text(initial, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.size(28.dp).clip(CircleShape).background(Gold), contentAlignment = Alignment.Center) {
                    if (HqProfile.uploading) Text("…", color = PillOnInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    else Icon(Icons.Default.PhotoCamera, "更换头像", tint = PillOnInk, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(if (HqProfile.uploading) "头像上传中…" else "点击头像更换 · 从相册选择", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            Text(HqProfile.nickName.ifEmpty { "未设置昵称" }, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(2.dp))
            Text(
                HqProfile.bio.ifEmpty { "还没有填写简介" },
                color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center
            )
        }
    }

    // 编辑卡
    Spacer(Modifier.height(12.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("昵称", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            ProfileInput(nick, { v -> edited = true; nick = v.take(20) }, "请输入昵称（最多 20 字）", true)
            Spacer(Modifier.height(14.dp))
            Text("简介", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            ProfileInput(bio, { v -> edited = true; bio = v.take(80) }, "写一句个性签名（最多 80 字）", false)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp))
                    .background(Brush.linearGradient(listOf(Gold, Gold2)))
                    .thTap(enabled = !HqProfile.saving) { HqProfile.save(ctx, nick, bio) },
                contentAlignment = Alignment.Center
            ) {
                Text(if (HqProfile.saving) "同步中…" else "保存资料", color = PillOnInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            HqProfile.msg?.let { m ->
                Spacer(Modifier.height(10.dp))
                Text(
                    m,
                    color = if (HqProfile.msgIsError) Color(0xFFE5484D) else Ink2,
                    fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
            }
        }
    }

    // 账号信息卡
    Spacer(Modifier.height(12.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            DarkRow("用户 ID", HqProfile.aid.ifEmpty { "—" })
            DarkRow("手机号", maskPhone(HqProfile.phone).ifEmpty { "未绑定" })
            DarkRow("更换头像", if (HqProfile.uploading) "上传中…" else "从相册选择") {
                if (!HqProfile.uploading) launcher.launch("image/*")
            }
            DarkRow("同步云端资料", if (HqProfile.loading) "同步中…" else "点击刷新") {
                if (!HqProfile.loading) HqProfile.refreshCloud(ctx)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
}