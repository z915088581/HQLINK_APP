package com.hqzl.car

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ================= 一级：服务 ================= */
@Composable
fun PageTitle(eyebrow: String, title: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Text(eyebrow, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
        Spacer(Modifier.height(4.dp))
        Text(title, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp)
    }
}

@Composable
internal fun ServicePage(onOpen: (SubpageRoute) -> Unit) {
    val banner = rememberAsset("www/img/svc_maint_banner.jpg")
    val service = HqCar.serviceDisplay()
    val store = if (service.guest) rememberAsset("www/img/svc_store.jpg") else null
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        PageTitle("红旗LINK", "服务")
        Spacer(Modifier.height(16.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("维保与权益", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    Spacer(Modifier.weight(1f))
                    Text(if (service.guest) "游客演示" else "维保数据暂未接入", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(4.dp))
                GoldRule()
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)).thTap { onOpen(SubpageRoute.PLAN) }) {
                    if (banner != null) Image(banner, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val acts = listOf(
                        Triple("保养计划", Icons.Default.Build, SubpageRoute.PLAN),
                        Triple("服务记录", Icons.Default.List, SubpageRoute.RECORDS),
                        Triple("服务权益", Icons.Default.Star, SubpageRoute.RIGHTS),
                        Triple("道路救援", Icons.Default.Phone, SubpageRoute.STORE)
                    )
                    acts.forEach { a ->
                        Column(Modifier.thTap { onOpen(a.third) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(Chip).border(1.dp, CardLine, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(a.second, a.first, tint = Gold, modifier = Modifier.size(21.dp))
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(a.first, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("附近门店", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    Spacer(Modifier.weight(1f))
                    Text("查看全部 ›", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.thTap { onOpen(SubpageRoute.STORE) })
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(16.dp)).thTap { onOpen(SubpageRoute.STORE) }) {
                    if (store != null) Image(store, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    else if (!service.guest) Text("附近门店暂未接入", color = Ink2, fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.Center))
                }
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

private data class MineRow(val title: String, val subtitle: String, val onClick: () -> Unit)

// The fingerprint shortcut remains a direct action, not a navigation destination.
@Composable
internal fun MinePage(onOpen: (SubpageRoute) -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        HqAccount.refresh(ctx)
        HqProfile.loadCache(ctx)
        HqBio.refresh(ctx)
        if (HqAccount.loggedIn) HqProfile.refreshCloud(ctx, true)
    }
    val ver = remember { HqUpdate.currentVersion(ctx) }
    var confirmLogout by remember { mutableStateOf(false) }
    fun row(title: String, subtitle: String, route: SubpageRoute) =
        MineRow(title, subtitle) { onOpen(route) }
    val rows = listOf(
        row("个人资料", if (HqAccount.loggedIn) "头像 · 昵称 · 简介" else "未登录", SubpageRoute.PROFILE),
        row("主题商店", "${HqThemeStore.themes.size} 套主题", SubpageRoute.THEMES),
        row("车辆档案", HqCar.carName, SubpageRoute.ARCHIVE),
        row("多设备同步登录", if (HqAccount.loggedIn) "扫码 / 同步码" else "登录后可用", SubpageRoute.SYNC),
        MineRow("指纹验证", HqBio.statusText) { hqFingerprintQuickAction(ctx) },
        row("重置安全码", "未设置", SubpageRoute.LOGIN),
        row("在线反馈", "反馈广场", SubpageRoute.FEEDBACK),
        row("隐私设置", "未绑定", SubpageRoute.PRIVACY),
        row("检查更新", remember(ver) { updateVersionTag(ver) }, SubpageRoute.ABOUT),
        row("关于红旗LINK", "", SubpageRoute.ABOUT)
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        PageTitle("红旗LINK", "我的")
        Spacer(Modifier.height(16.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Row(Modifier.padding(18.dp).thTap { onOpen(if (HqAccount.loggedIn) SubpageRoute.PROFILE else SubpageRoute.LOGIN) }, verticalAlignment = Alignment.CenterVertically) {
                val nm = if (HqAccount.loggedIn) HqAccount.nickName.ifEmpty { HqAccount.phone.ifEmpty { "红旗车主" } } else "游客体验"
                val av = rememberAvatarBitmap(if (HqAccount.loggedIn) HqProfile.avatar else "")
                if (av != null) {
                    Image(av, "头像", Modifier.size(52.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                } else {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFE02844), Red))), contentAlignment = Alignment.Center) {
                        Text(nm.take(1), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(nm, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    val ph = HqAccount.phone
                    val masked = if (ph.length == 11) ph.substring(0, 3) + "****" + ph.substring(7) else ph
                    Text(
                        if (HqAccount.loggedIn) (if (masked.isNotEmpty()) "$masked · 点击编辑个人资料" else "点击编辑个人资料") else "未绑定手机号 · 点击登录",
                        color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium
                    )
                }
                Text("›", color = Ink3, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(12.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(vertical = 2.dp)) {
                rows.forEach { row -> DarkRow(row.title, row.subtitle, row.onClick) }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(50.dp).clip(RoundedCornerShape(25.dp))
                .background(Color(0x1AC8102E)).border(1.dp, Color(0x4DC8102E), RoundedCornerShape(25.dp))
                .thTap {
                    if (HqAccount.loggedIn) confirmLogout = true else onOpen(SubpageRoute.LOGIN)
                },
            contentAlignment = Alignment.Center
        ) { Text(if (HqAccount.loggedIn) "退出登录" else "登录红旗账号", color = Color(0xFFE02844), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(140.dp))
    }
    if (confirmLogout) LogoutConfirmDialog(
        onDismiss = { confirmLogout = false },
        onConfirm = {
            confirmLogout = false
            HqAccount.logout(ctx)
            HqProfile.loadCache(ctx)
            HqBio.refresh(ctx)
            try { Toast.makeText(ctx, "已退出登录", Toast.LENGTH_SHORT).show() } catch (ignored: Exception) {}
        }
    )
}

@Composable
fun DarkRow(label: String, value: String = "", onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.thTap { onClick() } else Modifier).padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) Text(value, color = Ink2, fontSize = 13.sp)
        Text("  ›", color = Ink3, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Hair))
}
