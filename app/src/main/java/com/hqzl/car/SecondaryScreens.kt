package com.hqzl.car

import android.os.Handler
import android.os.Looper
import android.widget.Toast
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ================= 二级页面 ================= */
@Composable
internal fun AppSubpage(route: SubpageRoute, onBack: () -> Unit) {
    if (route == SubpageRoute.THEMES) {
        ThemeStoreBody(onBack)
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
            SubpageRoute.ALL_CONTROLS -> AllCtrlBody()
            SubpageRoute.ARCHIVE -> ArchiveBody()
            SubpageRoute.PLAN -> PlanBody()
            SubpageRoute.RECORDS -> RecordsBody()
            SubpageRoute.RIGHTS -> RightsBody()
            SubpageRoute.STORE -> StoreBody()
            SubpageRoute.FEEDBACK -> FeedbackBody()
            SubpageRoute.PRIVACY -> PrivacyBody()
            SubpageRoute.ABOUT -> AboutBody()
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
        Text("游客演示 · 非实车数据", color = Ink2, fontSize = 12.sp,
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
            HqCar.tripRows(snapshot).forEach { r -> DarkRow(r.first, r.second) }
        }
    }
}

@Composable
fun AllCtrlBody() {
    val groups: List<Pair<String, List<Pair<String, ImageVector>>>> = listOf(
        "车锁" to listOf("锁车" to Icons.Default.Lock, "解锁" to Icons.Default.LockOpen),
        "灯光" to listOf("闪灯" to Icons.Default.FlashOn, "寻车" to Icons.Default.NotificationsActive),
        "舒适" to listOf("空调" to Icons.Default.AcUnit, "座椅加热" to Icons.Default.Person, "天窗" to Icons.Default.Star, "车窗" to Icons.Default.Tune),
        "车身" to listOf("后备箱" to Icons.Default.Luggage, "后视镜" to Icons.Default.Build, "远程启动" to Icons.Default.Settings, "鸣笛" to Icons.Default.Phone)
    )
    groups.forEach { g ->
        SectionHead(g.first)
        Spacer(Modifier.height(10.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                g.second.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { it ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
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
        Spacer(Modifier.height(14.dp))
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
    GhostBtn("编辑车辆信息")
}

@Composable
private fun ServiceSourceNote(note: String) {
    Text(note, color = Ink2, fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
}

@Composable
fun PlanBody() {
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
    GoldBtn("立即预约维保")
}

@Composable
fun RecordsBody() {
    val service = HqCar.serviceDisplay()
    ServiceSourceNote(service.recordsNote)
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            service.recordRows.forEach { r -> DarkRow(r.first, r.second) }
        }
    }
    Spacer(Modifier.height(14.dp))
    GhostBtn("索取电子服务单")
}

@Composable
fun RightsBody() {
    val items = listOf(
        Triple("原厂质保", "3 年 / 10 万公里", Green),
        Triple("免费保养", "4 次（已用 2 次）", Green),
        Triple("道路救援", "24 小时 · 终身免费", Green)
    )
    items.forEach {
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(it.first, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                    StatusChip("生效中", it.third)
                }
                Spacer(Modifier.height(5.dp))
                Text(it.second, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    GoldBtn("使用权益 · 预约维保")
}

@Composable
fun StoreBody() {
    val service = HqCar.serviceDisplay()
    ServiceSourceNote(service.storeNote)
    val store = if (service.guest) rememberAsset("www/img/svc_store.jpg") else null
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
        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Color(0x14D4B26A)).border(1.dp, Color(0x4DD4B26A), RoundedCornerShape(26.dp)), contentAlignment = Alignment.Center) {
            Text("拨打电话", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))), contentAlignment = Alignment.Center) {
            Text("导航前往", color = PillOnInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun FeedbackBody() {
    Text("问题描述", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 24.dp))
    Spacer(Modifier.height(8.dp))
    Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(150.dp).clip(RoundedCornerShape(16.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(16.dp)).padding(14.dp)) {
        Text("请描述你遇到的问题或建议…", color = Ink3, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    Spacer(Modifier.height(14.dp))
    Text("联系方式（选填）", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 24.dp))
    Spacer(Modifier.height(8.dp))
    Field("手机号 / 邮箱", Modifier.padding(horizontal = 24.dp).fillMaxWidth())
    Spacer(Modifier.height(16.dp))
    GoldBtn("提交反馈")
}

@Composable
fun PrivacyBody() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HqBio.refresh(ctx) }
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            DarkRow("位置权限", "已开启")
            DarkRow("相机权限", "未授权")
            DarkRow("通知", "未开启")
            DarkRow("指纹 / 生物识别", HqBio.statusText) { hqFingerprintQuickAction(ctx) }
            DarkRow("隐私政策")
            DarkRow("用户协议")
        }
    }
    Spacer(Modifier.height(12.dp))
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
fun AboutBody() {
    val ctx = LocalContext.current
    val ver = remember { HqUpdate.currentVersion(ctx) }
    val stage = HqUpdate.stage
    val verTag = remember(ver) { updateVersionTag(ver) }
    val rawOffer = HqUpdate.versionForDisplay
    val offerTag = remember(rawOffer) { updateVersionTag(rawOffer) }
    val transfer = HqUpdate.transfer
    LaunchedEffect(Unit) { if (HqUpdate.stage == HqUpdate.ST_IDLE) HqUpdate.check(ctx) }
    Spacer(Modifier.height(12.dp))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Gold, Gold2))), contentAlignment = Alignment.Center) {
            Text("旗", color = PillOnInk, fontSize = 34.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(12.dp))
        Text("红旗LINK", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(3.dp))
        GoldRule()
        Spacer(Modifier.height(6.dp))
        Text("$verTag · 红旗智联车控伴侣", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
    Spacer(Modifier.height(20.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            DarkRow("当前版本", verTag)
            DarkRow(
                "检查更新",
                when (stage) {
                    HqUpdate.ST_CHECKING -> "检查中…"
                    HqUpdate.ST_LATEST -> "已是最新"
                    HqUpdate.ST_AVAILABLE -> "发现 $offerTag"
                    HqUpdate.ST_DOWNLOADING -> transfer.percent?.let { "下载中 $it%" } ?: "下载中"
                    HqUpdate.ST_VALIDATING, HqUpdate.ST_RESTORING -> "处理更新"
                    HqUpdate.ST_READY, HqUpdate.ST_INSTALLING, HqUpdate.ST_NEED_PERM -> "待安装"
                    HqUpdate.ST_RESTORE_ERROR -> "待安装包暂未恢复"
                    HqUpdate.ST_ERROR -> "失败 · 点击重试"
                    else -> "点击检查"
                }
            ) { if (stage != HqUpdate.ST_CHECKING && stage != HqUpdate.ST_DOWNLOADING) HqUpdate.check(ctx) }
            DarkRow("用户协议")
            DarkRow("隐私政策")
            DarkRow("开源许可")
        }
    }
    Spacer(Modifier.height(12.dp))
    // 在线更新面板：检测结果 → 下载进度 → 自动唤起安装（新版本可用时展示）
    when (stage) {
        HqUpdate.ST_AVAILABLE -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("发现新版本", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Gold).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(offerTag, color = PillOnInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (HqUpdate.notes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(HqUpdate.notes, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    val sz = hqFmtSize(HqUpdate.offeredSize)
                    Spacer(Modifier.height(8.dp))
                    Text(if (sz.isNotEmpty()) "安装包大小 $sz · 应用内直接下载安装" else "应用内直接下载并安装", color = Ink3, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(12.dp))
            GoldBtn("立即下载并安装") { HqUpdate.download(ctx) }
        }
        HqUpdate.ST_DOWNLOADING -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("正在下载 $offerTag", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
                    Text("$szLine · 下载完成后自动唤起安装", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        HqUpdate.ST_VALIDATING, HqUpdate.ST_RESTORING -> {
            Text(HqUpdate.message ?: "正在处理更新…", color = Ink2, fontSize = 13.sp, modifier = Modifier.padding(24.dp))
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
            Text(HqUpdate.message ?: "暂时无法恢复安装包", color = Ink2, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
            GhostBtn("重试恢复") { HqUpdate.retryRestore(ctx) }
            GhostBtn("放弃本次更新") { HqUpdate.forgetFailedRestore(ctx) }
        }
        HqUpdate.ST_ERROR -> {
            CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text(HqUpdate.message ?: "检查更新失败", color = Color(0xFFE5484D), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(12.dp))
            GhostBtn("重试") {
                HqUpdate.check(ctx)
            }
        }
        HqUpdate.ST_LATEST, HqUpdate.ST_CHECKING -> {
            HqUpdate.message?.let { m ->
                Text(m, color = if (stage == HqUpdate.ST_LATEST) Green else Ink2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), textAlign = TextAlign.Center)
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    if (!HqAccount.loggedIn) {
        Text("© 2026 红旗LINK · 本地模拟数据，仅用于体验", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
fun ThemeStoreBody(onBack: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HqThemeStore.load(ctx) }
    val cur = HqThemeState.current
    val list = HqThemeStore.themes
    var cat by remember { mutableStateOf(0) }
    val projection = remember(list, cat) { projectThemeStore(list, cat) }
    val activeCat = projection.active
    LaunchedEffect(activeCat, cat) { if (cat != activeCat) cat = activeCat }
    val shown = projection.themes
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 50.dp),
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
                        else -> "点击刷新主题和图片 · 点击主题立即应用"
                    },
                    color = if (HqThemeStore.error != null) Color(0xFFE5484D) else Ink3,
                    fontSize = 11.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.thTap { HqThemeStore.load(ctx, true) }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    themeCategoryLabels.forEachIndexed { k, label ->
                        val n = projection.counts[k]
                        if (k == 0 || n > 0) {
                            val sel = activeCat == k
                            Row(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(if (sel) Gold else Card)
                                    .border(1.dp, if (sel) Gold else CardLine, RoundedCornerShape(50))
                                    .thTap { cat = k }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, color = if (sel) Color(0xFF17181E) else Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(5.dp))
                                Text("$n", color = if (sel) Color(0x9917181E) else Ink3, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
        items(shown, key = { "theme:" + it.id }) { t ->
            Box {
            val on = t.id == cur.id
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Card)
                    .border(if (on) 2.dp else 1.dp, if (on) Gold else CardLine, RoundedCornerShape(18.dp))
                    .thTap { HqThemeState.apply(ctx, t) }
            ) {
                val preview = rememberThemeImageState("thumb", t.id)
                Box(Modifier.fillMaxWidth().height(216.dp).background(Chip)) {
                    if (preview.image != null) Image(preview.image, t.name, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(if (preview.loading) "图片加载中…" else "暂无预览", color = Ink3, fontSize = 11.sp)
                    }
                    if (on) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(8.dp)
                                .clip(RoundedCornerShape(50)).background(Gold)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) { Text("使用中", color = Color(0xFF17181E), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(t.accent, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(t.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(themeStyleName(t) + " · " + if (t.dark) "深色" else "浅色", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            }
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
    if (HqAccount.loggedIn) {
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
