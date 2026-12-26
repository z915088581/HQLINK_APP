package com.hqzl.car

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ================= 二级页面 ================= */
@Composable
internal fun AppSubpage(route: SubpageRoute, onBack: () -> Unit, onOpen: (SubpageRoute) -> Unit = {}) {
    if (route == SubpageRoute.THEMES) {
        ThemeStoreBody(onBack)
        return
    }
    if (route == SubpageRoute.PHOTO) {
        ParkPhotoPageBody(onBack)
        return
    }
    if (route == SubpageRoute.AID) {
        SosPageBody(onBack)
        return
    }
    if (route == SubpageRoute.FEEDBACK) {
        FeedbackPageBody(onBack)
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.Default.ArrowBack, Ink, onBack)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(route.title, color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                Spacer(Modifier.height(3.dp))
                GoldRule()
            }
        }
        if (route == SubpageRoute.DRIVE || route == SubpageRoute.ARCHIVE || route == SubpageRoute.STORE) {
            VehicleReadStatusNotice()
        }
        Spacer(Modifier.height(14.dp))
        when (route) {
            SubpageRoute.DRIVE -> DriveBody()
            SubpageRoute.PHOTO, SubpageRoute.AID -> Unit // 使用旧版 162 移植的独立整页，见上方。
            SubpageRoute.ALL_CONTROLS -> AllCtrlBody()
            SubpageRoute.ARCHIVE -> ArchiveBody()
            SubpageRoute.PLAN -> PlanBody()
            SubpageRoute.RECORDS -> RecordsBody()
            SubpageRoute.RIGHTS -> RightsBody()
            SubpageRoute.STORE -> StoreBody()
            SubpageRoute.FEEDBACK -> Unit // 使用旧版 162 移植的独立整页，见上方。
            SubpageRoute.PRIVACY -> PrivacyBody(onOpen)
            SubpageRoute.HISTORY -> HistoryVersionBody()
            SubpageRoute.LOGIN -> LoginBody(onBack)
            SubpageRoute.PROFILE -> ProfileBody()
            SubpageRoute.SYNC -> SyncBody()
            SubpageRoute.THEMES -> Unit // The full-window theme shop is handled above.
        }
        Spacer(Modifier.height(50.dp))
    }
}

@Composable
fun GoldBtn(text: String, onClick: () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap { onClick() }, contentAlignment = Alignment.Center) {
        Text(text, color = PillOnInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
fun GhostBtn(text: String, onClick: () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Color(0x14D4B26A)).border(1.dp, Color(0x4DD4B26A), RoundedCornerShape(26.dp)).thTap { onClick() }, contentAlignment = Alignment.Center) {
        Text(text, color = Gold, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Field(placeholder: String, modifier: Modifier = Modifier) {
    Box(modifier.height(50.dp).clip(RoundedCornerShape(14.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
        Text(placeholder, color = Ink3, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DriveBody() {
    val snapshot = HqCar.driveSnapshot()
    val summary = snapshot.summary
    val week = summary.bars
    val days = summary.days
    if (summary.guest) {
        Text("未登录 · 登录后同步官方行程数据", color = Ink2, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    }
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("近 7 天里程", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(summary.totalKm?.let { "合计 $it km" } ?: "合计 —", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(16.dp))
            val goldC = Gold
            val dimC = Gold.copy(alpha = 0.2f)
            Canvas(Modifier.fillMaxWidth().height(126.dp)) {
                val n = week.size
                val gap = size.width * 0.05f
                val bw = (size.width - gap * (n - 1)) / n
                for (i in 0 until n) {
                    val h = size.height * week[i]
                    drawRoundRect(
                        color = if (i == week.lastIndex) goldC else dimC,
                        topLeft = Offset(i * (bw + gap), size.height - h),
                        size = Size(bw, h), cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                days.forEach { d -> Text(d, color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            DarkRow("今日里程", drivingKmLabel(summary.todayKm))
            DarkRow("本周均值", drivingKmLabel(summary.averageKm))
            DarkRow("历史最高", drivingKmLabel(summary.longestKm))
        }
    }
    Spacer(Modifier.height(20.dp))
    SectionHead("最近行程")
    Spacer(Modifier.height(10.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            val tripRows = HqCar.tripRows(snapshot)
            if (tripRows.isEmpty()) DarkRow("暂无行程记录", "—")
            else tripRows.forEach { r -> DarkRow(r.first, r.second) }
        }
    }
}

@Composable
fun AllCtrlBody() {
    val ctx = LocalContext.current
    data class CtrlGroup(val name: String, val items: List<Triple<String, ImageVector, () -> Unit>>)
    val groups = listOf(
        CtrlGroup("车锁", listOf(
            Triple("解锁", Icons.Default.LockOpen) { HqControl.send(ctx, "UNLOCK", "LOCK", "解锁") },
            Triple("锁车", Icons.Default.Lock) { HqControl.send(ctx, "LOCK", "LOCK", "锁车") },
            Triple("寻车闪灯", Icons.Default.NotificationsActive) { HqControl.send(ctx, "OPEN", "FIND_VEHICLE", "寻车闪灯") },
            Triple("闪灯", Icons.Default.FlashOn) { HqControl.send(ctx, "OPEN", "LIGHT_FLASH", "闪灯") },
        )),
        CtrlGroup("车身", listOf(
            Triple("后备箱", Icons.Default.Luggage) { HqControl.toggle(ctx, "TRUNK", "后备箱", HqCar.trunkOpen == true) },
            Triple("车窗", Icons.Default.Tune) { HqControl.toggle(ctx, "WINDOW", "车窗", HqCar.windowsOpen == true) },
            Triple("天窗", Icons.Default.Star) { HqControl.toggle(ctx, "SUNROOF", "天窗", HqCar.sunroofOpen == true) },
            Triple("遮阳帘", Icons.Default.WbSunny) { HqControl.toggle(ctx, "SUNSHADE_SWITCH", "遮阳帘", false) },
        )),
        CtrlGroup("空调与空气", listOf(
            Triple("空调", Icons.Default.AcUnit) { HqControl.toggle(ctx, "AC_CONTROL", "空调", HqCar.acOn == true) },
            Triple("急速升温", Icons.Default.Whatshot) { HqControl.send(ctx, "OPEN", "RAPID_HEATING", "急速升温") },
            Triple("急速降温", Icons.Default.AcUnit) { HqControl.send(ctx, "OPEN", "RAPID_COOLING", "急速降温") },
            Triple("空气净化", Icons.Default.Air) { HqControl.send(ctx, "OPEN", "AIR_PURIFICATION", "空气净化") },
            Triple("前挡除雾", Icons.Default.Dehaze) { HqControl.send(ctx, "OPEN", "AC_DEFROST", "前挡除雾") },
            Triple("车内灯", Icons.Default.Lightbulb) { HqControl.send(ctx, "OPEN", "INTERIORLIGHTS", "车内灯") },
        )),
        CtrlGroup("座椅与舒适", listOf(
            Triple("主驾加热", Icons.Default.Person) { HqControl.toggle(ctx, "HOSTSEAT_HEAT", "主驾加热", HqCar.hostHeat == true) },
            Triple("副驾加热", Icons.Default.PersonOutline) { HqControl.toggle(ctx, "VICESEAT_HEAT", "副驾加热", HqCar.viceHeat == true) },
            Triple("主驾通风", Icons.Default.Air) { HqControl.toggle(ctx, "DRIVER_SEAT_VENTILATION", "主驾通风", HqCar.driverVent == true) },
            Triple("副驾通风", Icons.Default.Air) { HqControl.toggle(ctx, "PASSENGER_SEAT_VENTILATION", "副驾通风", HqCar.passengerVent == true) },
            Triple("后视镜加热", Icons.Default.Build) { HqControl.send(ctx, "OPEN", "EXTERNAL_REARVIEW_MIRROR_HEATING", "后视镜加热") },
            Triple("远程启动", Icons.Default.Settings) { HqControl.toggle(ctx, "ENGINE", "远程启动", HqCar.engineOn == true) },
        )),
    )
    val statusLine = if (HqAccount.loggedIn) HqCar.carStateLine else "游客演示 · 未连接实车"
    Text(statusLine, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    if (HqControl.busy) {
        Text("正在执行：${HqControl.lastLabel}…", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
    }
    groups.forEachIndexed { gi, g ->
        Spacer(Modifier.height(if (gi == 0) 2.dp else 10.dp))
        SectionHead(g.name)
        Spacer(Modifier.height(10.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                g.items.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { it ->
                            Column(Modifier.weight(1f).thTap { it.third() }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(56.dp).clip(CircleShape).background(Chip).border(1.dp, CardLine, CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(it.second, it.first, tint = Ink, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(it.first, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveBody(
    rows: List<Pair<String, String>> = HqCar.archiveRows,
    guestPreview: Boolean = !HqAccount.loggedIn,
) {
    if (guestPreview) {
        Text("游客演示 · 非实车档案", color = Ink2, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    }
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            rows.forEach { r -> DarkRow(r.first, r.second) }
        }
    }
    Spacer(Modifier.height(14.dp))
    Text("车辆档案与行驶证/年检信息来自红旗官方云端", color = Ink3, fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
}

@Composable
private fun ServiceSourceNote(note: String) {
    Text(note, color = Ink2, fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
}

@Composable
fun PlanBody() {
    val ctx = LocalContext.current
    val service = HqCar.serviceDisplay()
    ServiceSourceNote(service.planNote)
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("下次保养 · 机油机滤", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            if (service.remainingKm != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("还剩 ", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(service.remainingText, color = Gold, fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                    Spacer(Modifier.width(5.dp))
                    Text("km", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                Text("—", color = Ink3, fontSize = 32.sp, fontWeight = FontWeight.Black)
            }
            service.planFraction?.let { progress ->
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Track)) {
                    Box(Modifier.fillMaxWidth(progress).height(5.dp).background(Gold, RoundedCornerShape(3.dp)))
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            service.planRows.forEach { r -> DarkRow(r.first, r.second) }
        }
    }
    Spacer(Modifier.height(14.dp))
    GoldBtn("联系门店预约维保") { callDealerService(ctx) }
}

@Composable
fun RecordsBody() {
    val ctx = LocalContext.current
    val service = HqCar.serviceDisplay()
    ServiceSourceNote(service.recordsNote)
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            service.recordRows.forEach { r -> DarkRow(r.first, r.second) }
        }
    }
    Spacer(Modifier.height(14.dp))
    GhostBtn("联系门店索取电子服务单") { callDealerService(ctx) }
}

@Composable
fun RightsBody() {
    val ctx = LocalContext.current
    val state = HqRights.state
    if (state.message1.isNotEmpty()) {
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("官方服务权益", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                    StatusChip(if (state.updatedAt > 0) "云端" else "官方", Gold)
                }
                Spacer(Modifier.height(10.dp))
                Text(state.message1, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
                if (state.message2.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(state.message2, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    } else {
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("官方服务权益", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                val msg = when {
                    state.loading -> "正在从红旗云端同步服务权益…"
                    state.error != null -> state.error ?: "服务权益同步失败"
                    else -> "官方暂未返回权益数据"
                }
                Text(msg, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    GoldBtn("联系体验中心咨询权益") { callDealerService(ctx) }
}

@Composable
fun StoreBody() {
    val ctx = LocalContext.current
    val service = HqCar.serviceDisplay()
    ServiceSourceNote(service.storeNote)
    val store = rememberAsset("www/img/svc_store.jpg")
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column {
            if (store != null) {
                Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(Chip)) {
                    Image(store, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
            }
            Column(Modifier.padding(vertical = 2.dp)) {
                HqCar.storeRows.forEach { r -> DarkRow(r.first, r.second) }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val dealer = HqDealer.state.primary
        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Color(0x14D4B26A)).border(1.dp, Color(0x4DD4B26A), RoundedCornerShape(26.dp)).thTap { dialPhone(ctx, dealer?.phone.orEmpty()) }, contentAlignment = Alignment.Center) {
            Text("拨打电话", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap { openDealerMap(ctx, dealer) }, contentAlignment = Alignment.Center) {
            Text("导航前往", color = PillOnInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun FeedbackBody() {
    FeedbackPageBody(onBack = {})
}

@Composable
internal fun PrivacyBody(onOpen: (SubpageRoute) -> Unit = {}) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HqBio.refresh(ctx) }

    PrivacySectionTitle("账号安全", "锁车安全码按当前官方账号保存，验证码与同步码统一管理")
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            DarkRow("重置安全码", "修改锁车安全码") { onOpen(SubpageRoute.LOGIN) }
            DarkRow("多设备同步登录", if (HqAccount.loggedIn) "扫码 / 同步码" else "登录后可用") { onOpen(SubpageRoute.SYNC) }
        }
    }
    Spacer(Modifier.height(16.dp))

    PrivacySectionTitle("生物识别", "验证通过后才允许快速查看与敏感操作")
    // 真实指纹验证卡片（非经典主题）：检测硬件/录入状态，支持开启、验证一次、关闭、跳系统录入设置
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Chip).border(1.dp, CardLine, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Fingerprint, null, tint = if (HqBio.bound) Gold else Ink2, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("指纹验证", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(HqBio.statusDetail, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                if (HqBio.available) StatusChip(if (HqBio.bound) "已开启" else "未开启", if (HqBio.bound) Green else Ink3)
            }
            Spacer(Modifier.height(14.dp))
            when {
                !HqBio.hardware -> Text("你的手机硬件不支持指纹识别。", color = Ink3, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                !HqBio.enrolled -> Box(
                    Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap { HqBio.openEnrollSettings(ctx) },
                    contentAlignment = Alignment.Center
                ) { Text("去系统设置录入指纹", color = PillOnInk, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                !HqBio.bound -> Box(
                    Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap(enabled = !HqBio.authenticating) { hqFingerprintQuickAction(ctx, showToast = false) },
                    contentAlignment = Alignment.Center
                ) { Text(if (HqBio.authenticating) "等待指纹…" else "开启指纹验证", color = PillOnInk, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap(enabled = !HqBio.authenticating) { hqFingerprintQuickAction(ctx, showToast = false) },
                        contentAlignment = Alignment.Center
                    ) { Text(if (HqBio.authenticating) "等待指纹…" else "验证一次", color = PillOnInk, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Color(0x1AC8102E)).border(1.dp, Color(0x4DC8102E), RoundedCornerShape(23.dp)).thTap { HqBio.unbind(ctx) },
                        contentAlignment = Alignment.Center
                    ) { Text("关闭指纹验证", color = Color(0xFFE02844), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            HqBio.message?.let { m ->
                Spacer(Modifier.height(10.dp))
                Text(m, color = if (HqBio.bound) Green else Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PrivacySectionTitle(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 8.dp)) {
        Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = Ink2, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}
@Composable
fun ThemeStoreBody(onBack: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HqThemeStore.load(ctx) }
    val cur = HqThemeState.current
    val list = HqThemeStore.themes
    // 分类由云端清单下发，再整理合并为「天空 / 暗色 / 杂志 / 概念」4 个大类；点击大类才展开主题。
    val cats = HqThemeStore.categories
    val groups = remember(list, cats) { mergedThemeGroups(list, cats) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var sub by remember { mutableStateOf<String?>(null) }
    // 商店用干净的调色板底色，不再叠加带界面残影的模糊壁纸，保证卡片/文字可读。
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Bg0, Bg1)))) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 50.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "theme-store-header", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundIcon(Icons.Default.ArrowBack, Ink, onBack)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("主题商店", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                            Spacer(Modifier.height(3.dp))
                            GoldRule()
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("共 ${list.size} 套主题", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text("当前：${cur.name}", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when {
                            HqThemeStore.loading && !HqThemeStore.loaded -> "正在从云端获取主题列表…"
                            HqThemeStore.error != null -> "云端加载失败：${HqThemeStore.error} · 点击重试"
                            else -> "点击分类展开 · 再选小区分 · 点击主题立即应用"
                        },
                        color = if (HqThemeStore.error != null) Color(0xFFE5484D) else Ink3,
                        fontSize = 11.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.thTap { HqThemeStore.load(ctx, true) }
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
            if (groups.isEmpty()) {
                items(list, key = { "theme:" + it.id }) { t ->
                    ThemeCard(t, t.id == cur.id) { HqThemeState.apply(ctx, t) }
                }
            } else {
                groups.forEach { g ->
                    item(key = "group:" + g.key, span = { GridItemSpan(maxLineSpan) }) {
                        val isOpen = expanded == g.key
                        val arrow by animateFloatAsState(if (isOpen) 180f else 0f, tween(220), label = "catArrow")
                        val border by animateColorAsState(if (isOpen) Gold else CardLine, tween(240), label = "catCardBd")
                        val subs = g.subs
                        val activeSub = sub?.takeIf { s -> subs.any { it.label == s } }
                        val shown = if (activeSub == null) g.themes else g.themes.filter { it.sub == activeSub }
                        Column(Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Card)
                                    .border(1.dp, border, RoundedCornerShape(20.dp))
                                    .thTap {
                                        if (isOpen) {
                                            expanded = null; sub = null
                                        } else {
                                            expanded = g.key; sub = null
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(g.name, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.3).sp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("${g.themes.size} 套", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 2.dp))
                                            Spacer(Modifier.width(10.dp))
                                            Row(Modifier.padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                g.themes.take(6).forEach { t ->
                                                    Box(Modifier.size(8.dp).clip(CircleShape).background(t.accent))
                                                }
                                                if (g.themes.size > 6) {
                                                    Text("+${g.themes.size - 6}", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            subs.joinToString(" · ") { it.label }.ifEmpty { "点击展开" },
                                            color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        Modifier.size(32.dp).clip(CircleShape).background(if (isOpen) Gold.copy(alpha = 0.18f) else Chip),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.KeyboardArrowDown, if (isOpen) "收起" else "展开",
                                            tint = if (isOpen) Gold else Ink2,
                                            modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = arrow }
                                        )
                                    }
                                }
                            }
                            AnimatedVisibility(
                                visible = isOpen,
                                enter = fadeIn(tween(180)) + expandVertically(tween(260)),
                                exit = fadeOut(tween(120)) + shrinkVertically(tween(200)),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                    if (subs.size > 1) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(bottom = 10.dp).horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SubChip("全部", g.themes.size, activeSub == null) { sub = null }
                                            subs.forEach { sg ->
                                                SubChip(sg.label, sg.count, activeSub == sg.label) { sub = sg.label }
                                            }
                                        }
                                    }
                                    shown.chunked(2).forEachIndexed { rowIndex, row ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            row.forEach { t ->
                                                Box(Modifier.weight(1f)) {
                                                    ThemeCard(t, t.id == cur.id) { HqThemeState.apply(ctx, t) }
                                                }
                                            }
                                            if (row.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                        if (rowIndex < (shown.size - 1) / 2) Spacer(Modifier.height(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Gold else Card, tween(240), label = "catBg")
    val bd by animateColorAsState(if (selected) Gold else CardLine, tween(240), label = "catBd")
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, bd, RoundedCornerShape(50))
            .thTap { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = if (selected) Color(0xFF17181E) else Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(5.dp))
        Text("$count", color = if (selected) Color(0x9917181E) else Ink3, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SubChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Gold.copy(alpha = 0.18f) else Card, tween(220), label = "subBg")
    val bd by animateColorAsState(if (selected) Gold else CardLine, tween(220), label = "subBd")
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, bd, RoundedCornerShape(50))
            .thTap { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = if (selected) Gold else Ink2, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        Spacer(Modifier.width(4.dp))
        Text("$count", color = if (selected) Gold.copy(alpha = 0.75f) else Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ThemeCard(t: HqTheme, on: Boolean, onApply: () -> Unit) {
    val borderColor by animateColorAsState(if (on) Gold else CardLine, tween(280), label = "themeBorder")
    val borderWidth by animateDpAsState(if (on) 2.dp else 1.dp, tween(280), label = "themeBorderW")
    // 选中动画：生效瞬间新卡片 88% → 回弹 100%，预览图闪白，金色光环扩散，徽章弹性浮现。
    val pop = remember { Animatable(1f) }
    val ring = remember { Animatable(1f) }
    val flash = remember { Animatable(0f) }
    var wasOn by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !wasOn) {
            pop.snapTo(0.88f)
            ring.snapTo(0f)
            flash.snapTo(1f)
            launch { pop.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMediumLow)) }
            launch { ring.animateTo(1f, tween(560)) }
            launch { flash.animateTo(0f, tween(520)) }
        }
        wasOn = on
    }
    val badge by animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
        label = "themeBadge"
    )
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth()
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clip(RoundedCornerShape(18.dp))
                .background(Card)
                .border(borderWidth, borderColor, RoundedCornerShape(18.dp))
                .thTap { onApply() }
        ) {
            val preview = rememberThemeImageState("thumb", t.id)
            Box(Modifier.fillMaxWidth().height(216.dp).background(Chip)) {
                if (preview.image != null) Image(preview.image, t.name, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (preview.loading) "图片加载中…" else "暂无预览", color = Ink3, fontSize = 11.sp)
                }
                if (flash.value > 0.01f) {
                    Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.42f * flash.value)))
                }
                if (badge > 0.01f) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp)
                            .graphicsLayer { scaleX = badge; scaleY = badge; alpha = badge }
                            .clip(RoundedCornerShape(50)).background(Gold)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) { Text("使用中", color = Color(0xFF17181E), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(t.accent, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(t.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    t.sub.ifBlank { themeStyleName(t) } + " · " + if (t.dark) "深色" else "浅色",
                    color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                )
            }
        }
        if (ring.value < 0.999f) {
            val fade = (1f - ring.value).coerceIn(0f, 1f)
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { scaleX = 1f + 0.04f * ring.value; scaleY = 1f + 0.04f * ring.value; alpha = fade }
                    .border(2.dp, Gold, RoundedCornerShape(18.dp))
            )
        }
    }
}

@Composable
fun EditBox(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    Box(modifier.height(50.dp).clip(RoundedCornerShape(14.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(hint, color = Ink3, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        BasicTextField(
            value = value,
            onValueChange = { v -> onChange(v.filter { it.isDigit() }) },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Gold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun LoginBody(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val main = remember { Handler(Looper.getMainLooper()) }
    var phone by remember { mutableStateOf(HqAccount.phone) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var wait by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    LaunchedEffect(wait) {
        if (wait > 0) {
            kotlinx.coroutines.delay(1000)
            wait -= 1
        }
    }
    if (HqAccount.loggedIn && !HqAccount.sessionExpired) {
        Spacer(Modifier.height(8.dp))
        Text("已登录", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(3.dp))
        Text("当前账号：" + HqAccount.nickName.ifEmpty { HqAccount.phone }, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(16.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("与经典界面共用同一登录态，切换主题不会掉账号。", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(Color(0x1AC8102E)).border(1.dp, Color(0x4DC8102E), RoundedCornerShape(25.dp)).thTap { confirmLogout = true }, contentAlignment = Alignment.Center) {
                    Text("退出登录", color = Color(0xFFE02844), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("‹ 返回", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.thTap { onBack() })
        }
        if (confirmLogout) LogoutConfirmDialog(
            onDismiss = { confirmLogout = false },
            onConfirm = {
                confirmLogout = false
                HqAccount.logout(ctx)
                HqProfile.loadCache(ctx)
                HqBio.refresh(ctx)
                hqToast(ctx, "已退出登录")
            }
        )
        return
    }
    Spacer(Modifier.height(8.dp))
    Text("欢迎回来", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp, modifier = Modifier.padding(horizontal = 24.dp))
    Spacer(Modifier.height(3.dp))
    Text("登录后同步车辆 · 账号 · 服务数据", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp))
    if (HqAccount.sessionExpired) {
        Spacer(Modifier.height(8.dp))
        Text("当前登录已过期，请重新获取验证码登录", color = Color(0xFFE5484D), fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp))
    }
    Spacer(Modifier.height(16.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("手机号", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            EditBox(phone, { phone = it.take(11) }, "+86 请输入手机号", Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Text("验证码", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                EditBox(code, { code = it.take(6) }, "6 位验证码", Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                val canSend = !busy && wait == 0
                Box(Modifier.height(50.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x14D4B26A)).border(1.dp, Color(0x4DD4B26A), RoundedCornerShape(14.dp)).thTap(enabled = canSend) {
                    if (busy || wait > 0) return@thTap
                    val p = phone.filter { it.isDigit() }
                    if (!p.matches(Regex("^1[3-9]\\d{9}$"))) { msg = "请输入正确的 11 位手机号"; return@thTap }
                    busy = true
                    msg = "正在发送验证码…"
                    Api.sendCode(ctx, p) { r ->
                        main.post {
                            busy = false
                            if (r.ok) {
                                wait = 60
                                msg = "验证码已发送，请查收短信"
                            } else {
                                msg = "发送失败：" + HqAccount.errMsg(r)
                            }
                        }
                    }
                }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Text(if (wait > 0) "${wait}s 后重发" else if (busy) "发送中…" else "获取验证码", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            msg?.let { m ->
                Spacer(Modifier.height(10.dp))
                Text(m, color = if (m.contains("失败") || m.contains("请输入")) Color(0xFFE5484D) else Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))).thTap(enabled = !busy) {
                if (busy) return@thTap
                val p = phone.filter { it.isDigit() }
                val c = code.trim()
                if (!p.matches(Regex("^1[3-9]\\d{9}$"))) { msg = "请输入正确的 11 位手机号"; return@thTap }
                if (c.length < 4) { msg = "请输入验证码"; return@thTap }
                busy = true
                msg = "正在登录…"
                Api.login(ctx, p, c) { r ->
                    main.post {
                        if (!r.ok) {
                            busy = false
                            msg = "登录失败：" + HqAccount.errMsg(r)
                            return@post
                        }
                        if (HqAccount.saveLogin(ctx, p, r.body ?: "")) {
                            busy = false
                            msg = null
                            try { Toast.makeText(ctx, "登录成功", Toast.LENGTH_SHORT).show() } catch (ignored: Exception) {}
                            onBack()
                        } else {
                            busy = false
                            msg = "登录失败，请稍后重试"
                        }
                    }
                }
            }, contentAlignment = Alignment.Center) {
                Text(if (busy) "请稍候…" else "登 录", color = PillOnInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text("以游客身份继续体验 ›", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.thTap { onBack() })
    }
}
