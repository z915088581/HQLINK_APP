package com.hqzl.car

import android.content.Context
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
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
    val ctx = LocalContext.current
    val banner = rememberAsset("www/img/svc_maint_banner.jpg")
    val service = HqCar.serviceDisplay()
    val store = rememberAsset("www/img/svc_store.jpg")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        PageTitle("红旗LINK", "服务")
        Spacer(Modifier.height(16.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("维保与权益", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    Spacer(Modifier.weight(1f))
                    Text(when { !HqAccount.loggedIn -> "未登录"; service.cloud -> "云端数据"; else -> "云端同步中" }, color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(4.dp))
                GoldRule()
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)).thTap { onOpen(SubpageRoute.PLAN) }) {
                    if (banner != null) Image(banner, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(18.dp))
                val acts = listOf(
                    Triple("保养计划", Icons.Default.Build, SubpageRoute.PLAN),
                    Triple("服务记录", Icons.Default.List, SubpageRoute.RECORDS),
                    Triple("服务权益", Icons.Default.Star, SubpageRoute.RIGHTS),
                    Triple("附近门店", Icons.Default.LocationOn, SubpageRoute.STORE),
                    Triple("急救呼叫", Icons.Default.Warning, SubpageRoute.AID),
                    Triple("停车拍照", Icons.Default.PhotoCamera, SubpageRoute.PHOTO)
                )
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    acts.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            row.forEach { a ->
                                Column(Modifier.weight(1f).thTap {
                                    onOpen(a.third)
                                }, horizontalAlignment = Alignment.CenterHorizontally) {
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
                }
                if (!service.guest) {
                    val ds = HqDealer.state
                    val dealer = ds.primary
                    Spacer(Modifier.height(10.dp))
                    if (dealer != null) {
                        Text(dealer.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text(dealer.address + (dealer.distanceLabel?.let { " · 距车辆约 $it" } ?: ""), color = Ink2, fontSize = 12.sp)
                        Spacer(Modifier.height(2.dp))
                        val phoneLine = listOf(
                            if (dealer.servicePhone.isNotEmpty()) "服务 ${dealer.servicePhone}" else "",
                            if (dealer.salesPhone.isNotEmpty()) "销售 ${dealer.salesPhone}" else "",
                        ).filter { it.isNotEmpty() }.joinToString(" · ")
                        Text(phoneLine.ifEmpty { "定位后显示距离" }, color = Ink3, fontSize = 11.sp)
                    } else {
                        val msg = when {
                            ds.loading -> "正在匹配附近红旗体验中心…"
                            ds.error != null -> ds.error
                            ds.loaded -> "所在城市暂无红旗体验中心"
                            else -> "同步定位后匹配附近门店"
                        }
                        Text(msg, color = Ink2, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

private data class MineRow(
    val title: String,
    val subtitle: String,
    val showArrow: Boolean = true,
    val onClick: (() -> Unit)? = null,
)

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
    val verTag = remember(ver) { updateVersionTag(ver) }
    val stage = HqUpdate.stage
    val offerRaw = HqUpdate.versionForDisplay
    val offerTag = remember(offerRaw) { updateVersionTag(offerRaw) }
    val transfer = HqUpdate.transfer
    var confirmLogout by remember { mutableStateOf(false) }
    var autoDownload by remember { mutableStateOf(false) }
    LaunchedEffect(stage) {
        if (autoDownload) {
            when (stage) {
                HqUpdate.ST_AVAILABLE -> {
                    autoDownload = false
                    HqUpdate.download(ctx)
                }
                HqUpdate.ST_LATEST, HqUpdate.ST_ERROR, HqUpdate.ST_RESTORE_ERROR -> autoDownload = false
            }
        }
    }
    val updateSummary = when (stage) {
        HqUpdate.ST_CHECKING -> "正在检查更新…"
        HqUpdate.ST_LATEST -> "已是最新 $verTag"
        HqUpdate.ST_AVAILABLE -> "已获取 $offerTag 下载链接"
        HqUpdate.ST_DOWNLOADING -> "后台下载中 ${transfer.percent?.let { "· $it%" }.orEmpty()}".trim()
        HqUpdate.ST_VALIDATING, HqUpdate.ST_RESTORING -> "正在处理更新"
        HqUpdate.ST_READY -> "待安装 $offerTag"
        HqUpdate.ST_NEED_PERM -> "待授权安装"
        HqUpdate.ST_INSTALLING -> "等待安装完成"
        HqUpdate.ST_RESTORE_ERROR -> "待安装包异常"
        HqUpdate.ST_ERROR -> "更新失败 · 点击重试"
        else -> "当前 $verTag · 点击检查"
    }
    val onUpdateTap = {
        when (stage) {
            HqUpdate.ST_CHECKING, HqUpdate.ST_DOWNLOADING, HqUpdate.ST_VALIDATING,
            HqUpdate.ST_RESTORING, HqUpdate.ST_INSTALLING -> Unit
            HqUpdate.ST_READY, HqUpdate.ST_NEED_PERM -> HqUpdate.install(ctx)
            HqUpdate.ST_AVAILABLE -> HqUpdate.download(ctx)
            HqUpdate.ST_RESTORE_ERROR -> HqUpdate.retryRestore(ctx)
            else -> {
                autoDownload = true
                HqUpdate.check(ctx)
            }
        }
    }
    fun row(title: String, subtitle: String, route: SubpageRoute) =
        MineRow(title, subtitle, onClick = { onOpen(route) })
    val rows = listOf(
        row("个人资料", if (HqAccount.loggedIn) "头像 · 昵称 · 简介" else "未登录", SubpageRoute.PROFILE),
        row("主题商店", "${HqThemeStore.themes.size} 套主题", SubpageRoute.THEMES),
        row("车辆档案", HqCar.carName, SubpageRoute.ARCHIVE),
        row("隐私安全", "指纹 · 安全码 · 同步登录", SubpageRoute.PRIVACY),
        row("在线反馈", "反馈广场", SubpageRoute.FEEDBACK),
        MineRow("检查更新", updateSummary, onClick = { onUpdateTap() }),
        row("历史版本", "0.0.0.162 · 可降级安装", SubpageRoute.HISTORY),
        MineRow("红旗LINK", "By_南祁", showArrow = false)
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
                rows.forEach { row -> DarkRow(row.title, row.subtitle, showArrow = row.showArrow, onClick = row.onClick) }
            }
        }
        if (stage != HqUpdate.ST_IDLE) {
            Spacer(Modifier.height(12.dp))
            MineUpdateInline(ctx = ctx, stage = stage, offerTag = offerTag)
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
private fun MineUpdateInline(ctx: Context, stage: Int, offerTag: String) {
    val transfer = HqUpdate.transfer
    when (stage) {
        HqUpdate.ST_CHECKING -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Text(HqUpdate.message ?: "正在获取最新版本信息…", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(18.dp))
            }
        }
        HqUpdate.ST_LATEST -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Text(HqUpdate.message ?: "当前已是最新版本", color = Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(18.dp))
            }
        }
        HqUpdate.ST_AVAILABLE -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("已获取下载链接", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Gold).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(offerTag, color = PillOnInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (HqUpdate.notes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(HqUpdate.notes, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("即将开始下载，可在后台继续", color = Ink3, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldBtn("立即下载并安装") { HqUpdate.download(ctx) }
        }
        HqUpdate.ST_DOWNLOADING -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("正在后台下载 $offerTag", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(transfer.percent?.let { "$it%" } ?: "大小未知", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Track)) {
                        if (transfer.percent != null) {
                            Box(
                                Modifier.fillMaxHeight().fillMaxWidth(transfer.fraction).clip(RoundedCornerShape(4.dp))
                                    .background(Brush.horizontalGradient(listOf(Gold2, Gold)))
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val szLine = buildString {
                        append("已下载 ")
                        append(hqFmtSize(transfer.bytes).ifEmpty { "0 B" })
                        if (transfer.knownTotal > 0) append(" / " + hqFmtSize(transfer.knownTotal))
                    }
                    Text("$szLine · 可切到后台等待，完成后会提醒安装", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        HqUpdate.ST_VALIDATING, HqUpdate.ST_RESTORING -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Text(HqUpdate.message ?: "正在处理更新…", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(18.dp))
            }
        }
        HqUpdate.ST_READY, HqUpdate.ST_INSTALLING, HqUpdate.ST_NEED_PERM -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        when (stage) {
                            HqUpdate.ST_NEED_PERM -> "需要授权「安装未知应用」"
                            HqUpdate.ST_INSTALLING -> "安装器已唤起"
                            else -> "新版本 $offerTag 已下载"
                        },
                        color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(HqUpdate.message ?: "点击下方按钮安装", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (stage != HqUpdate.ST_INSTALLING) {
                GoldBtn(if (stage == HqUpdate.ST_NEED_PERM) "去授权并继续安装" else "立即安装") { HqUpdate.install(ctx) }
            }
            GhostBtn("取消本次安装") { HqUpdate.cancelInstall(ctx) }
        }
        HqUpdate.ST_RESTORE_ERROR -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Text(HqUpdate.message ?: "暂时无法恢复安装包", color = Color(0xFFE5484D), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            GhostBtn("重试恢复") { HqUpdate.retryRestore(ctx) }
            GhostBtn("放弃本次更新") { HqUpdate.forgetFailedRestore(ctx) }
        }
        HqUpdate.ST_ERROR -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Text(HqUpdate.message ?: "检查更新失败", color = Color(0xFFE5484D), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            GhostBtn("重试") {
                HqUpdate.check(ctx)
            }
        }
    }
}

@Composable
fun DarkRow(label: String, value: String = "", showArrow: Boolean = true, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.thTap { onClick() } else Modifier).padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) Text(value, color = Ink2, fontSize = 13.sp)
        if (showArrow) Text("  ›", color = Ink3, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Hair))
}
