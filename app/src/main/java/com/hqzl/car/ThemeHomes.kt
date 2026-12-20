package com.hqzl.car

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ============================================================
   主题逐套独立界面（每套主题 = 自己的一套首页布局 / Dock）
   第一批：天空系 15 套（m2 通透天空保留原 HomeSky 作为基准）
   ============================================================ */

fun themeCustomStyle(id: String): String? = when (id) {
    "sky2" -> "海岸时钟"
    "sky3" -> "晴空测距"
    "sky4" -> "暮色画廊"
    "mist" -> "晨雾时钟"
    "snow" -> "极简雪原"
    "e" -> "奶油红标"
    "door1" -> "车门状态"
    "status1" -> "车况仪表"
    "lock1" -> "出发一键"
    "allctrl1" -> "控制中心"
    "mine1" -> "个人中心"
    "drive1" -> "数据图表"
    "archive1" -> "车辆档案"
    "plan1" -> "保养计划"
    "svc" -> "服务宫格"
    "c" -> "蓝图网格"
    "j" -> "通勤卡"
    "n" -> "能量流"
    "f" -> "夜航HUD"
    "a" -> "暗夜红标"
    "h" -> "墨绿金"
    "m" -> "鎏金仪表"
    "dawn1" -> "晨曦里程"
    "dawn_r" -> "晨曦·车先"
    "dawn0" -> "晨光对称"
    "aurora" -> "极光模式"
    "_dbg_right" -> "右置主视觉"
    "_dbg_strip" -> "横条卡片"
    "mag1" -> "留白封面"
    "mag2" -> "拼贴手账"
    "mag3" -> "立轴长卷"
    "night" -> "夜宴夜刊"
    "b" -> "柔粉圆卡"
    "d" -> "红黑海报"
    "g" -> "暖橙卡片流"
    "i" -> "红标极简"
    "k" -> "铜色账本"
    "l" -> "红幕剧照"
    "o" -> "橙意清单"
    "p" -> "玫瑰仪表"
    else -> null
}

fun themeCustomDock(id: String): String? = when (id) {
    "sky2", "mist", "door1", "status1" -> "round"
    "sky3", "snow", "plan1", "archive1" -> "text"
    else -> null
}

/** 逐套自定义首页：命中则渲染并返回 true */
@Composable
fun ThemeCustomHome(id: String, onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit): Boolean {
    when (id) {
        "sky2" -> THSky2(onOpen)
        "sky3" -> THSky3(onOpen)
        "sky4" -> THSky4(onOpen)
        "mist" -> THMist(onOpen)
        "snow" -> THSnow(onOpen)
        "e" -> THE(onOpen)
        "door1" -> THDoor1(onOpen)
        "status1" -> THStatus1(onOpen)
        "lock1" -> THLock1(onOpen)
        "allctrl1" -> THAllCtrl1(onOpen)
        "mine1" -> THMine1(onOpen)
        "drive1" -> THDrive1(onOpen)
        "archive1" -> THArchive1(onOpen)
        "plan1" -> THPlan1(onOpen)
        "svc" -> THSvc(onOpen)
        "c" -> THC(onOpen)
        "j" -> THJ(onOpen)
        "n" -> THN(onOpen)
        "f" -> THF(onOpen)
        "a" -> THA(onOpen)
        "h" -> THH(onOpen)
        "m" -> THM(onOpen)
        "dawn1" -> THDawn1(onOpen)
        "dawn_r" -> THDawnR(onOpen)
        "dawn0" -> THDawn0(onOpen)
        "aurora" -> THAurora(onOpen)
        "_dbg_right" -> THRight(onOpen)
        "_dbg_strip" -> THStrip(onOpen)
        "mag1" -> THMag1(onOpen)
        "mag2" -> THMag2(onOpen)
        "mag3" -> THMag3(onOpen)
        "night" -> THNight(onOpen)
        "b" -> THB(onOpen)
        "d" -> THD(onOpen)
        "g" -> THG(onOpen)
        "i" -> THI(onOpen)
        "k" -> THK(onOpen)
        "l" -> THL(onOpen)
        "o" -> THO(onOpen)
        "p" -> THP(onOpen)
        else -> return false
    }
    return true
}

/* ---------- 公共小组件 ---------- */
@Composable
internal fun THGlass(mod: Modifier = Modifier, radius: Dp = 24.dp, alpha: Float = 0.74f, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Column(
        mod.clip(shape).background(Color(0xFFFFFFFF).copy(alpha = alpha)).border(1.dp, Color(0x99FFFFFF), shape),
        content = content
    )
}

@Composable
internal fun THCar(mod: Modifier = Modifier, height: Dp = 190.dp, scale: ContentScale = ContentScale.Fit) {
    val car = rememberAsset("www/img/car_h5.png")
    Box(mod.height(height), contentAlignment = Alignment.Center) {
        if (car != null) Image(car, null, Modifier.fillMaxSize(), contentScale = scale)
    }
}

@Composable
internal fun THCircle(label: String, icon: ImageVector, active: Boolean = false, dark: Boolean = false, onClick: () -> Unit = {}) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(50.dp).clip(CircleShape)
                .background(if (active) Gold else if (dark) Color(0xCCFFFFFF) else Color(0xCCFFFFFF))
                .border(1.dp, if (active) Color.Transparent else Color(0x66FFFFFF), CircleShape)
                .thTap { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = if (active) Color.White else Ink, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, color = if (dark) Color(0xFFE4EAF5) else Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun THBar(mod: Modifier, frac: Float, color: Color = Gold) {
    Box(mod.height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x22000000))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0.02f, 1f)).clip(RoundedCornerShape(3.dp)).background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color))))
    }
}

@Composable
internal fun THRing(mod: Modifier, frac: Float, label: String, sub: String, color: Color = Gold, ringSize: Dp = 84.dp) {
    Box(mod.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val tl = Offset(stroke / 2, stroke / 2)
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(Color(0x22000000), 0f, 360f, false, tl, sz, style = Stroke(stroke))
            drawArc(color, -90f, 360f * frac.coerceIn(0.01f, 1f), false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
            Text(sub, color = Ink2, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/* ---------- Dock：圆钮式 ---------- */
@Composable
fun THDockRound(sel: Int, onSel: (Int) -> Unit) {
    val items: List<Pair<String, ImageVector>> = listOf("爱车" to Icons.Default.DirectionsCar, "服务" to Icons.Default.Build, "我的" to Icons.Default.Person)
    Row(Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { i, it ->
            val on = sel == i
            // 选中选框做无色处理：选中项不再填充金色圆底和描边（透明），只用图标/文字颜色区分
            val btnBg by animateColorAsState(if (on) Color.Transparent else Color(0xCCFFFFFF), tween(240), label = "roundBg")
            val btnBd by animateColorAsState(if (on) Color.Transparent else Color(0x66FFFFFF), tween(240), label = "roundBd")
            val iconTc by animateColorAsState(if (on) Gold else Ink2, tween(240), label = "roundIcon")
            val labelTc by animateColorAsState(if (on) Ink else Ink2, tween(240), label = "roundLabel")
            val btnScale by animateFloatAsState(
                targetValue = if (on) 1.08f else 1f,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
                label = "roundScale"
            )
            Column(Modifier.thTap { onSel(i) }.padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(46.dp).graphicsLayer { scaleX = btnScale; scaleY = btnScale }.clip(CircleShape)
                        .background(btnBg)
                        .border(1.dp, btnBd, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(it.second, it.first, tint = iconTc, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.height(4.dp))
                Text(it.first, color = labelTc, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/* ---------- Dock：文字下划线式 ---------- */
@Composable
fun THDockText(sel: Int, onSel: (Int) -> Unit) {
    val names = listOf("爱车", "服务", "我的")
    Row(Modifier.fillMaxWidth().padding(horizontal = 34.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        names.forEachIndexed { i, n ->
            val on = sel == i
            val tc by animateColorAsState(if (on) Ink else Ink2, tween(240), label = "textTc")
            val barColor by animateColorAsState(if (on) Gold else Color.Transparent, tween(240), label = "textBar")
            val barW by animateDpAsState(if (on) 22.dp else 10.dp, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), label = "textBarW")
            Column(Modifier.thTap { onSel(i) }.padding(horizontal = 16.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(n, color = tc, fontSize = 15.sp, fontWeight = if (on) FontWeight.Black else FontWeight.Medium, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.width(barW).height(3.dp).clip(RoundedCornerShape(2.dp)).background(barColor))
            }
        }
    }
}

/* ============================================================
   ① sky2 天空·海岸 —— 海岸时钟：大时钟 + 悬浮车 + 圆形按钮 + 双玻璃卡
   ============================================================ */
@Composable
fun THSky2(onOpen: (String) -> Unit) {
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(hqHM(now), color = Ink, fontSize = 58.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
                Text(hqDateCn(now), color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xCCFFFFFF)).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text(HqCar.locPillText, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth()) {
            THCar(Modifier.fillMaxWidth(), 210.dp)
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 6.dp).clip(RoundedCornerShape(50)).background(Color(0xE6FFFFFF)).padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(HqCar.rangeText, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text(" km 续航", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 3.dp))
            }
            Row(Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 6.dp).clip(RoundedCornerShape(50)).background(Color(0xCCFFFFFF)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(if (HqCar.onlineColorGreen) Green else Color(0xFF9AA1AD), CircleShape))
                Spacer(Modifier.width(5.dp))
                Text(HqCar.onlineText, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("车锁", Icons.Default.Lock) { onOpen("allctrl") }
            THCircle("空调", Icons.Default.AcUnit) { onOpen("allctrl") }
            THCircle("寻车", Icons.Default.LocationOn) { onOpen("allctrl") }
            THCircle("后备箱", Icons.Default.KeyboardArrowUp) { onOpen("allctrl") }
            THCircle("车窗", Icons.Default.Star) { onOpen("allctrl") }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            THGlass(Modifier.weight(1f), 22.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("本周里程", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.weekKmText, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text(" km", color = Ink2, fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    THBar(Modifier.fillMaxWidth(), 0.62f)
                }
            }
            THGlass(Modifier.weight(1f), 22.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("车况", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(HqCar.carHealthGood, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(Green, CircleShape))
                        Spacer(Modifier.width(5.dp))
                        Text(if (HqAccount.loggedIn) HqCar.healthNote else "4 项检测全部正常", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ② sky3 天空·晴空 —— 晴空测距：小表头 + 定位胶囊 + 居中车 + 三条进度测距
   ============================================================ */
@Composable
fun THSky3(onOpen: (String) -> Unit) {
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hqHM(now), color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Text(hqDateSlash(now), color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
            }
            Row(Modifier.clip(RoundedCornerShape(50)).background(Color(0xCCFFFFFF)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, null, tint = Gold, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(HqCar.locPillText, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.fillMaxWidth()) {
            THCar(Modifier.fillMaxWidth(), 232.dp)
            Box(Modifier.align(Alignment.TopCenter).padding(top = 6.dp).clip(RoundedCornerShape(50)).background(Color(0xCCFFFFFF)).padding(horizontal = 12.dp, vertical = 5.dp)) {
                Text("P 档 · 已驻车", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 26.dp) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                THGaugeRow("续航里程", HqCar.rangeText, " km", HqCar.rangeFrac)
                Spacer(Modifier.height(14.dp))
                THGaugeRow("剩余电量", HqCar.batteryText, "%", HqCar.batteryFrac)
                Spacer(Modifier.height(14.dp))
                THGaugeRow("剩余油量", HqCar.oilPctText, "%", HqCar.oilPctFrac)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            THStatMini(Modifier.weight(1f), "胎压", HqCar.tireText, "bar")
            Box(Modifier.width(1.dp).height(28.dp).background(Color(0x1A000000)))
            THStatMini(Modifier.weight(1f), "车内", HqCar.cabinTempText, "°C")
            Box(Modifier.width(1.dp).height(28.dp).background(Color(0x1A000000)))
            THStatMini(Modifier.weight(1f), "总里程", HqCar.mileageText, "km")
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(Gold).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("全部控制", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xCCFFFFFF)).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(24.dp)).thTap { onOpen("drive") }, contentAlignment = Alignment.Center) {
                Text("驾驶数据", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
internal fun THGaugeRow(label: String, value: String, unit: String, frac: Float) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(label, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(value, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(unit, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 3.dp))
        }
        Spacer(Modifier.height(7.dp))
        THBar(Modifier.fillMaxWidth(), frac)
    }
}

@Composable
internal fun THStatMini(mod: Modifier, k: String, v: String, u: String) {
    Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(v, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
            Text(" $u", color = Ink2, fontSize = 10.sp, modifier = Modifier.padding(bottom = 2.dp))
        }
        Text(k, color = Ink2, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

/* ============================================================
   ③ sky4 天空·暮色 —— 暮色画廊：问候 + 暮色车卡 + 五圆钮 + 双图画廊
   ============================================================ */
@Composable
fun THSky4(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val door = rememberAsset("native/door.jpg")
    val top = rememberAsset("www/img/car_top.png")
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hqGreeting(now) + "，" + HqAccount.nickName.ifEmpty { if (HqAccount.loggedIn) "车主" else "游客" }, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(3.dp))
                Text(hqHM(now) + " · " + hqDateCn(now), color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(228.dp).clip(RoundedCornerShape(30.dp))) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00FFB27A), Color(0x66B24A5A)))))
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.rangeText, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.4).sp)
                    Text(" km 续航", color = Color(0xE6FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 9.dp))
                }
                Text("${HqCar.carName}  2.5D 车门状态", color = Color(0xCCFFFFFF), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Box(Modifier.align(Alignment.TopStart).padding(14.dp).clip(RoundedCornerShape(50)).background(Color(0xCCFFFFFF)).padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text(HqCar.onlineText, color = Color(0xFFB24A5A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("车锁", Icons.Default.Lock) { onOpen("allctrl") }
            THCircle("空调", Icons.Default.AcUnit) { onOpen("allctrl") }
            THCircle("闪灯", Icons.Default.FlashOn) { onOpen("allctrl") }
            THCircle("寻车", Icons.Default.LocationOn) { onOpen("allctrl") }
            THCircle("服务", Icons.Default.Build) { onOpen("plan") }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(118.dp).clip(RoundedCornerShape(22.dp)).thTap { onOpen("allctrl") }) {
                if (door != null) Image(door, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0x99000000)))))
                Text("车门状态", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp))
            }
            Box(Modifier.weight(1f).height(118.dp).clip(RoundedCornerShape(22.dp)).thTap { onOpen("drive") }) {
                if (top != null) Image(top, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0x99000000)))))
                Text("环视车况", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp) {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                THStatMini(Modifier.weight(1f), "电量", HqCar.batteryText, "%")
                Box(Modifier.width(1.dp).height(28.dp).background(Color(0x1A000000)))
                THStatMini(Modifier.weight(1f), "油量", HqCar.oilPctText, "%")
                Box(Modifier.width(1.dp).height(28.dp).background(Color(0x1A000000)))
                THStatMini(Modifier.weight(1f), "胎压", HqCar.tireText, "bar")
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ④ mist 天空·晨雾 —— 晨雾时钟：居中巨钟 + 雾中车 + 四圆钮 + 双卡
   ============================================================ */
@Composable
fun THMist(onOpen: (String) -> Unit) {
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(30.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(hqHM(now), color = Ink, fontSize = 72.sp, fontWeight = FontWeight.Thin, letterSpacing = (-2).sp)
            Spacer(Modifier.height(2.dp))
            Text(hqDateEn(now), color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, null, tint = Ink3, modifier = Modifier.size(12.dp))
                Text(" " + HqCar.locPillText + " · " + HqCar.onlineText, color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth()) {
            THCar(Modifier.fillMaxWidth(), 230.dp)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00FFFFFF), Color(0x33FFFFFF), Color(0x66FFFFFF)))))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 30.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("解锁", Icons.Default.LockOpen) { onOpen("allctrl") }
            THCircle("空调", Icons.Default.AcUnit) { onOpen("allctrl") }
            THCircle("寻车", Icons.Default.LocationOn) { onOpen("allctrl") }
            THCircle("服务", Icons.Default.Build) { onOpen("plan") }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            THGlass(Modifier.weight(1f), 20.dp, 0.82f) {
                Column(Modifier.padding(16.dp)) {
                    Text("剩余续航", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text(" km", color = Ink2, fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
                    }
                }
            }
            THGlass(Modifier.weight(1f), 20.dp, 0.82f) {
                Column(Modifier.padding(16.dp)) {
                    Text("车内温度", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.cabinTempText, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text(" °C", color = Ink2, fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("向上滑动 · 查看完整车况", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth().thTap { onOpen("drive") }, textAlign = TextAlign.Center)
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ⑤ snow 极简雪原 —— 徽标居中 + 留白大车 + 三列细线数据 + 极简列表
   ============================================================ */
@Composable
fun THSnow(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(26.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(Red), contentAlignment = Alignment.Center) {
                Text("红", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            }
            Spacer(Modifier.height(10.dp))
            Text("红 旗 智 联", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(4.dp))
            Text("静 谧 出 行", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 4.sp)
        }
        Spacer(Modifier.height(8.dp))
        THCar(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 240.dp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 30.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(HqCar.rangeText, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Light)
                Text("km 续航", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            }
            Box(Modifier.width(1.dp).height(34.dp).background(Color(0x22000000)))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(HqCar.batteryPct, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Light)
                Text("剩余电量", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            }
            Box(Modifier.width(1.dp).height(34.dp).background(Color(0x22000000)))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(HqCar.mileageText, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Light)
                Text("总里程 km", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        val rows = HqCar.healthRows
        Column(Modifier.fillMaxWidth().padding(horizontal = 30.dp)) {
            rows.forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().thTap { onOpen("archive") }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(k, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(v, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x14000000)))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("进入车辆 ›", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp, modifier = Modifier.fillMaxWidth().thTap { onOpen("allctrl") }, textAlign = TextAlign.Center)
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ⑥ e 概念 E —— 奶油红标：红标头 + 描边米色车卡 + 三指标条 + 红滑块 + 六圆钮
   ============================================================ */
@Composable
fun THE(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    var locked by remember { mutableStateOf(true) }
    val cream = Color(0xFFF3EEE4)
    val line = Color(0x33B7332A)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFB7332A)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text("红旗 LINK", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(HqCar.carName, color = Color(0xFFB7332A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(22.dp)).background(cream).border(1.5.dp, line, RoundedCornerShape(22.dp))) {
            Box(Modifier.fillMaxWidth().height(180.dp)) {
                if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(50)).background(Color(0xFFB7332A)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(if (locked) "已闭锁" else "已解锁", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                THEMetric(Modifier.weight(1f), "续航", HqCar.rangeText, "km")
                Box(Modifier.width(1.dp).height(26.dp).background(line))
                THEMetric(Modifier.weight(1f), "电量", HqCar.batteryText, "%")
                Box(Modifier.width(1.dp).height(26.dp).background(line))
                THEMetric(Modifier.weight(1f), "油量", HqCar.oilPctText, "%")
            }
        }
        Spacer(Modifier.height(14.dp))
        LockSlider(locked) { locked = !locked }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("闪灯", Icons.Default.FlashOn) { onOpen("allctrl") }
            THCircle("鸣笛", Icons.Default.Notifications) { onOpen("allctrl") }
            THCircle("寻车", Icons.Default.LocationOn) { onOpen("allctrl") }
            THCircle("空调", Icons.Default.AcUnit) { onOpen("allctrl") }
            THCircle("后备箱", Icons.Default.KeyboardArrowUp) { onOpen("allctrl") }
            THCircle("车窗", Icons.Default.Star) { onOpen("allctrl") }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("全部控制" to "allctrl", "驾驶数据" to "drive", "车辆档案" to "archive", "保养计划" to "plan").forEach { (n, k) ->
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xCCFFFFFF)).border(1.dp, line, RoundedCornerShape(12.dp)).thTap { onOpen(k) }, contentAlignment = Alignment.Center) {
                    Text(n, color = Color(0xFFB7332A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THEMetric(mod: Modifier, k: String, v: String, u: String) {
    Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(v, color = Color(0xFF6E1812), fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(" $u", color = Color(0xAA6E1812), fontSize = 10.sp, modifier = Modifier.padding(bottom = 3.dp))
        }
        Text(k, color = Color(0xAA6E1812), fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

/* ============================================================
   ⑦ door1 晴空·车门 —— 车门状态：四门卡片 + 后备箱开关 + 中央大圆钮
   ============================================================ */
@Composable
fun THDoor1(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    var locked by remember { mutableStateOf(true) }
    var trunk by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("车门状态", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(196.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xCCFFFFFF)).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(28.dp))) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Row(Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(50)).background(Color(0xE6FFFFFF)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(Green, CircleShape))
                Spacer(Modifier.width(5.dp))
                Text("全部已关", color = Color(0xFF248A3D), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("主驾", "副驾", "左后", "右后").forEach { n ->
                THGlass(Modifier.weight(1f), 18.dp, 0.8f) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.CheckCircle, n, tint = Green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.height(5.dp))
                        Text(n, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("已关", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 20.dp, 0.8f) {
            Row(Modifier.fillMaxWidth().thTap { trunk = !trunk }.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.KeyboardArrowUp, null, tint = Gold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("后备箱", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(if (trunk) "已开启 · 点按关闭" else "已关闭 · 点按开启", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Box(Modifier.width(44.dp).height(26.dp).clip(RoundedCornerShape(13.dp)).background(if (trunk) Gold else Color(0x33000000)).padding(3.dp)) {
                    Box(Modifier.size(20.dp).align(if (trunk) Alignment.CenterEnd else Alignment.CenterStart).clip(CircleShape).background(Color.White))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(104.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF4F8EF7), Color(0xFF2F6BE0))))
                    .thTap { locked = !locked },
                contentAlignment = Alignment.Center
            ) { Icon(if (locked) Icons.Default.Lock else Icons.Default.LockOpen, null, tint = Color.White, modifier = Modifier.size(38.dp)) }
            Spacer(Modifier.height(9.dp))
            Text(if (locked) "全车已闭锁 · 点按解锁" else "全车已解锁 · 点按闭锁", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("闪灯", Icons.Default.FlashOn) { onOpen("allctrl") }
            THCircle("鸣笛", Icons.Default.Notifications) { onOpen("allctrl") }
            THCircle("寻车", Icons.Default.LocationOn) { onOpen("allctrl") }
            THCircle("空调", Icons.Default.AcUnit) { onOpen("allctrl") }
            THCircle("车窗", Icons.Default.Star) { onOpen("allctrl") }
        }
        Spacer(Modifier.height(14.dp))
        Text("全部控制 ›", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().thTap { onOpen("allctrl") }, textAlign = TextAlign.Center)
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ⑧ status1 暮色·车况 —— 车况仪表：车图 + 三指标 + 三条健康项 + 环形健康度
   ============================================================ */
@Composable
fun THStatus1(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("我的车况", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xCCFFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(HqCar.updateTag, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(216.dp).clip(RoundedCornerShape(28.dp))) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00FFFFFF), Color(0x557A5A8C)))))
            Row(Modifier.align(Alignment.BottomStart).padding(14.dp).clip(RoundedCornerShape(50)).background(Color(0xE6FFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(if (HqCar.onlineColorGreen) Green else Color(0xFF9AA1AD), CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(if (HqAccount.loggedIn) "${HqCar.onlineText} · ${HqCar.carHealth}" else "车况良好 · 4 项正常", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("胎压", HqCar.tireText, "bar"), Triple("油量", HqCar.oilPctText, "%"), Triple("续航", HqCar.rangeText, "km")).forEach { (k, v, u) ->
                THGlass(Modifier.weight(1f), 20.dp, 0.8f) {
                    Column(Modifier.padding(vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(k, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(v, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text(" $u", color = Ink2, fontSize = 10.sp, modifier = Modifier.padding(bottom = 3.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.8f) {
            Column(Modifier.padding(vertical = 4.dp)) {
                val hr: List<Triple<String, String, Color>> = if (!HqAccount.loggedIn) listOf(
                    Triple("发动机", "正常", Green),
                    Triple("胎压监测", "正常", Green),
                    Triple("车窗", "未关", Color(0xFFE5484D))
                ) else listOf(
                    Triple("车辆状态", HqCar.carHealth, if (HqCar.carHealth == "正常") Green else Color(0xFFFF9F0A)),
                    Triple("胎压监测", if (HqCar.tireAvg != null) "${HqCar.tireText} bar" else "—", if (HqCar.tireAvg != null) Green else Ink3),
                    Triple("在线状态", HqCar.onlineShort, if (HqCar.onlineColorGreen) Green else Color(0xFFE5484D))
                )
                hr.forEach { (n, s, c) -> THHealthRow(n, s, c) }
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.8f) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                THRing(Modifier, HqCar.batteryFrac, HqCar.batteryText, if (HqAccount.loggedIn) "电量" else "健康度")
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (HqAccount.loggedIn) "车辆电量" else "车辆健康度", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(HqCar.healthNote, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Text("查看完整档案 ›", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.thTap { onOpen("archive") })
                }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
internal fun THHealthRow(name: String, status: String, dot: Color) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        Spacer(Modifier.width(12.dp))
        Text(name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(status, color = dot, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/* ============================================================
   ⑨ lock1 暮色·解锁 —— 出发一键：衬线大字口号 + 车 + 滑块 + 两张开关卡
   ============================================================ */
@Composable
fun THLock1(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    var locked by remember { mutableStateOf(true) }
    var ac by remember { mutableStateOf(true) }
    var win by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(26.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
            Text("一路向好", color = Ink, fontSize = 38.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif, letterSpacing = 2.sp)
            Text("风景出发", color = Ink, fontSize = 38.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            Text("解锁车辆 · 现在出发", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(216.dp).clip(RoundedCornerShape(30.dp))) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00FFC59B), Color(0x669C4F63)))))
            Row(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalAlignment = Alignment.Bottom) {
                Text(HqCar.rangeText, color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black)
                Text(" km 续航", color = Color(0xE6FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        LockSlider(locked) { locked = !locked }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            THGlass(Modifier.weight(1f).thTap { ac = !ac }, 20.dp, 0.82f) {
                Column(Modifier.padding(15.dp)) {
                    Icon(Icons.Default.AcUnit, null, tint = if (ac) Gold else Ink2, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("空调", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(if (ac) (if (HqAccount.loggedIn) "已开启" else "${HqCar.cabinTempText}°C · 已开启") else "已关闭", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            THGlass(Modifier.weight(1f).thTap { win = !win }, 20.dp, 0.82f) {
                Column(Modifier.padding(15.dp)) {
                    Icon(Icons.Default.Star, null, tint = if (win) Gold else Ink2, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("车窗", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(if (win) "已开启" else "全部关闭", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("全部控制 ›", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().thTap { onOpen("allctrl") }, textAlign = TextAlign.Center)
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ⑩ allctrl1 晴空·控制 —— 控制中心：四宫格开关 + 开关列表 + 常用圆钮
   ============================================================ */
@Composable
fun THAllCtrl1(onOpen: (String) -> Unit) {
    var locked by remember { mutableStateOf(true) }
    var ac by remember { mutableStateOf(false) }
    var trunk by remember { mutableStateOf(false) }
    var win by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(false) }
    var horn by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("解锁更美好的一天", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(3.dp))
                Text("全部控制", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            THCtrlTile(Modifier.weight(1f), "闭锁", Icons.Default.Lock, locked) { locked = !locked }
            THCtrlTile(Modifier.weight(1f), "空调", Icons.Default.AcUnit, ac) { ac = !ac }
            THCtrlTile(Modifier.weight(1f), "后备箱", Icons.Default.KeyboardArrowUp, trunk) { trunk = !trunk }
            THCtrlTile(Modifier.weight(1f), "车窗", Icons.Default.Star, win) { win = !win }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.8f) {
            Column(Modifier.padding(vertical = 4.dp)) {
                THSwitchRow("闪灯", "闪一下提醒周围", flash) { flash = !flash }
                THSwitchRow("鸣笛", "鸣笛寻找车辆", horn) { horn = !horn }
                THSwitchRow("寻车", "定位并点亮车灯", find) { find = !find }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("常用", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("解锁", Icons.Default.LockOpen) { locked = false }
            THCircle("空调", Icons.Default.AcUnit) { ac = true }
            THCircle("天窗", Icons.Default.KeyboardArrowUp) { onOpen("allctrl") }
            THCircle("座椅", Icons.Default.Person) { onOpen("allctrl") }
            THCircle("服务", Icons.Default.Build) { onOpen("plan") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THCtrlTile(mod: Modifier, label: String, icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    Column(
        mod.height(96.dp).clip(RoundedCornerShape(22.dp)).background(if (on) Gold else Color(0xCCFFFFFF))
            .border(1.dp, if (on) Color.Transparent else Color(0x66FFFFFF), RoundedCornerShape(22.dp)).thTap { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, label, tint = if (on) Color.White else Ink, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(7.dp))
        Text(label, color = if (on) Color.White else Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(if (on) "已开启" else "已关闭", color = if (on) Color(0xCCFFFFFF) else Ink3, fontSize = 9.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun THSwitchRow(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().thTap { onClick() }.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Box(Modifier.width(44.dp).height(26.dp).clip(RoundedCornerShape(13.dp)).background(if (on) Gold else Color(0x33000000)).padding(3.dp)) {
            Box(Modifier.size(20.dp).align(if (on) Alignment.CenterEnd else Alignment.CenterStart).clip(CircleShape).background(Color.White))
        }
    }
}

/* ============================================================
   ⑪ mine1 暮色·我的 —— 个人中心：头像卡 + 三数据 + 菜单卡 + 账号按钮
   ============================================================ */
@Composable
fun THMine1(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        HqAccount.refresh(ctx)
        HqProfile.loadCache(ctx)
        HqBio.refresh(ctx)
        if (HqAccount.loggedIn) HqProfile.refreshCloud(ctx, true)
    }
    val ver = remember { HqUpdate.currentVersion(ctx) }
    var confirmLogout by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        PageTitle("红旗 LINK", "我的")
        Spacer(Modifier.height(14.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 26.dp, 0.8f) {
            Row(Modifier.padding(16.dp).thTap { onOpen(if (HqAccount.loggedIn) "profile" else "login") }, verticalAlignment = Alignment.CenterVertically) {
                val nm = if (HqAccount.loggedIn) HqAccount.nickName.ifEmpty { HqAccount.phone.ifEmpty { "红旗车主" } } else "游客体验"
                val av = rememberAvatarBitmap(if (HqAccount.loggedIn) HqProfile.avatar else "")
                if (av != null) {
                    Image(av, "头像", Modifier.size(56.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                } else {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFE58E67), Color(0xFFD96A7A)))), contentAlignment = Alignment.Center) {
                        Text(nm.take(1), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(nm, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    val ph = HqAccount.phone
                    val masked = if (ph.length == 11) ph.substring(0, 3) + "****" + ph.substring(7) else ph
                    Text(if (HqAccount.loggedIn) (if (masked.isNotEmpty()) masked + " · 点击编辑个人资料" else "点击编辑个人资料") else "未绑定手机号 · 点击登录", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Text("›", color = Ink3, fontSize = 20.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.8f) {
            Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(Triple("陪伴", HqCar.daysText, "天"), Triple("总里程", HqCar.mileageText, "km"), Triple("碳减排", HqCar.carbonText, "kg")).forEach { (k, v, u) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(v, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Text(" $u", color = Ink2, fontSize = 10.sp, modifier = Modifier.padding(bottom = 3.dp))
                        }
                        Text(k, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.8f) {
            Column(Modifier.padding(vertical = 2.dp)) {
                DarkRow("个人资料", if (HqAccount.loggedIn) "头像 · 昵称 · 简介" else "未登录") { onOpen(if (HqAccount.loggedIn) "profile" else "login") }
                DarkRow("多设备同步登录", if (HqAccount.loggedIn) "扫码 / 同步码" else "登录后可用") { onOpen(if (HqAccount.loggedIn) "sync" else "login") }
                DarkRow("主题商店", "${HqThemeStore.themes.size} 套主题") { onOpen("themes") }
                DarkRow("车辆档案", HqCar.shortModel) { onOpen("archive") }
                DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
                DarkRow("在线反馈", "反馈广场") { onOpen("feedback") }
                DarkRow("关于红旗LINK", "v$ver") { onOpen("about") }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(50.dp).clip(RoundedCornerShape(25.dp)).background(Color(0x22D96A7A))
                .border(1.dp, Color(0x66D96A7A), RoundedCornerShape(25.dp))
                .thTap { if (HqAccount.loggedIn) confirmLogout = true else onOpen("login") },
            contentAlignment = Alignment.Center
        ) { Text(if (HqAccount.loggedIn) "退出登录" else "登录红旗账号", color = Color(0xFFD96A7A), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(130.dp))
    }
    if (confirmLogout) LogoutConfirmDialog(
        onDismiss = { confirmLogout = false },
        onConfirm = {
            confirmLogout = false
            HqAccount.logout(ctx)
            HqProfile.loadCache(ctx)
            HqCar.sync(ctx, force = true)
            hqToast(ctx, "已退出登录")
        }
    )
}

/* ============================================================
   ⑫ drive1 晴空·数据 —— 数据图表：周/月/年切换 + 柱状图 + 指标行 + 安全分环
   ============================================================ */
@Composable
fun THDrive1(onOpen: (String) -> Unit) {
    var period by remember { mutableStateOf(0) }
    val sets = listOf(
        HqCar.weekBars,
        if (HqAccount.loggedIn) HqCar.weekBars else listOf(0.55f, 0.42f, 0.78f, 0.66f, 0.9f, 0.3f, 0.58f),
        if (HqAccount.loggedIn) HqCar.weekBars else listOf(0.62f, 0.74f, 0.48f, 0.85f, 0.7f, 0.52f, 0.38f)
    )
    val labels = listOf(
        HqCar.weekDaysLabel,
        listOf("W1", "W2", "W3", "W4", "W5", "W6", "W7"),
        listOf("1月", "2月", "3月", "4月", "5月", "6月", "7月")
    )
    val totals = listOf(HqCar.weekKmText, HqCar.monthKmText, HqCar.yearKmText)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("驾驶数据", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            Row(Modifier.clip(RoundedCornerShape(50)).background(Color(0xCCFFFFFF)).padding(3.dp)) {
                listOf("周", "月", "年").forEachIndexed { i, t ->
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (period == i) Gold else Color.Transparent).thTap { period = i }.padding(horizontal = 13.dp, vertical = 6.dp)) {
                        Text(t, color = if (period == i) Color.White else Ink2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 26.dp, 0.8f) {
            Column(Modifier.padding(18.dp)) {
                Text(listOf("本周里程", "本月里程", "本年里程")[period], color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(totals[period], color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                    Text(" km", color = Ink2, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
                Spacer(Modifier.height(14.dp))
                val acc = Gold
                Canvas(Modifier.fillMaxWidth().height(132.dp)) {
                    val data = sets[period]
                    val n = data.size
                    val slot = size.width / n
                    val bw = slot * 0.4f
                    val maxH = size.height - 6.dp.toPx()
                    for (i in 0 until n) {
                        val h = (data[i] * maxH).coerceAtLeast(bw * 0.6f)
                        val x = slot * i + (slot - bw) / 2
                        val isMax = data[i] == data.maxOrNull()
                        drawRoundRect(
                            color = if (isMax) acc else acc.copy(alpha = 0.32f),
                            topLeft = Offset(x, size.height - h), size = Size(bw, h),
                            cornerRadius = CornerRadius(bw / 2, bw / 2)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    labels[period].forEach { Text(it, color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.8f) {
            Column(Modifier.padding(vertical = 4.dp)) {
                THHealthRow("总里程", HqCar.mileageKm, Gold)
                THHealthRow("平均电耗", "${HqCar.elecAvgText} kWh/100km", Gold)
                THHealthRow("平均车速", "${HqCar.avgSpeedText} km/h", Gold)
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.8f) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                THRing(Modifier, HqCar.scoreFrac, HqCar.scoreText, "安全分")
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text("综合驾驶评分", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(HqCar.scoreComment, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Text("查看完整报告 ›", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.thTap { onOpen("drive") })
                }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ⑬ archive1 暮色·档案 —— 车辆档案：证件式卡片 + 字段清单 + 主按钮
   ============================================================ */
@Composable
fun THArchive1(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(Modifier.height(3.dp))
            Text("车辆档案", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
        }
        Spacer(Modifier.height(14.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 26.dp, 0.82f) {
            Column {
                Box(Modifier.fillMaxWidth().height(150.dp)) {
                    if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(50)).background(Color(0xE6FFFFFF)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(HqCar.shortModel, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                    THDocRow("车牌号码", HqCar.plateRaw)
                    THDocRow("车架号", HqCar.vinText)
                    THDocRow("发动机号", if (HqAccount.loggedIn) "—" else "CA4GC ••••••")
                    THDocRow("购车日期", if (HqAccount.loggedIn) "暂无数据" else "2019-06-18")
                    THDocRow("当前里程", HqCar.mileageKm)
                    THDocRow("绑定车主", HqAccount.nickName.ifEmpty { if (HqAccount.loggedIn) HqAccount.phone else "未绑定" }, last = true)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Gold).thTap { onOpen("archive") },
            contentAlignment = Alignment.Center
        ) { Text("查看完整档案 ›", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
internal fun THDocRow(k: String, v: String, last: Boolean = false) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(k, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(84.dp))
            Text(v, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x14000000)))
    }
}

/* ============================================================
   ⑭ plan1 晴空·保养 —— 保养计划：里程 + 机油寿命环 + 三行状态 + 预约按钮
   ============================================================ */
@Composable
fun THPlan1(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(Modifier.height(3.dp))
            Text("保养计划", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
        }
        Spacer(Modifier.height(14.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 26.dp, 0.82f) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("距离下次保养", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.maintLeftText, color = Ink, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                        Text(" km", color = Ink2, fontSize = 12.sp, modifier = Modifier.padding(bottom = 7.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(if (HqAccount.loggedIn) (if (HqCar.maintLeftText == "—") "保养数据暂未接入云端" else "距下次保养还剩 ${HqCar.maintLeftText} km") else "预计 2027-03 前完成", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                THRing(Modifier, if (HqAccount.loggedIn) 0f else 0.72f, if (HqAccount.loggedIn) "—" else "72%", "机油寿命")
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp, 0.82f) {
            Column(Modifier.padding(vertical = 4.dp)) {
                if (HqAccount.loggedIn) {
                    THHealthRow("机油机滤", if (HqCar.maintLeftText == "—") "—" else "剩余 ${HqCar.maintLeftText} km", if (HqCar.maintLeftText == "—") Ink3 else Green)
                    THHealthRow("空调滤芯", "—", Ink3)
                    THHealthRow("刹车片", "—", Ink3)
                } else {
                    THHealthRow("机油机滤", "剩余 4,300 km", Green)
                    THHealthRow("空调滤芯", "剩余 1,200 km", Color(0xFFFF9F0A))
                    THHealthRow("刹车片", "需检查", Color(0xFFE5484D))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(52.dp).clip(RoundedCornerShape(26.dp)).background(Gold).thTap { onOpen("plan") },
            contentAlignment = Alignment.Center
        ) { Text("预约保养", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ⑮ svc 晴空·服务 —— 服务宫格：2×3 图标方格 + 横幅
   ============================================================ */
@Composable
fun THSvc(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("服务", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
                Text("车主服务，一路在您身边", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        val tiles: List<Triple<String, ImageVector, String>> = listOf(
            Triple("维保预约", Icons.Default.Build, "plan"),
            Triple("道路救援", Icons.Default.Warning, "feedback"),
            Triple("服务权益", Icons.Default.Star, "rights"),
            Triple("附近门店", Icons.Default.LocationOn, "store"),
            Triple("服务记录", Icons.Default.List, "records"),
            Triple("在线反馈", Icons.Default.Email, "feedback")
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (name, icon, key) ->
                        THGlass(Modifier.weight(1f).thTap { onOpen(key) }, 24.dp, 0.82f) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(42.dp).clip(CircleShape).background(Gold.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                    Icon(icon, name, tint = Gold, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("点击进入 ›", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(84.dp).clip(RoundedCornerShape(24.dp))
                .background(Brush.horizontalGradient(listOf(Gold, Gold.copy(alpha = 0.72f)))).thTap { onOpen("plan") }
        ) {
            Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 18.dp)) {
                Text("预约保养 · 上门取送车", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(3.dp))
                Text(if (HqAccount.loggedIn) (if (HqCar.maintLeftText == "—") "在线预约保养，点击进入 ›" else "剩余 ${HqCar.maintLeftText} km 需保养，点击预约 ›") else "剩余 4,300 km 需保养，点击预约 ›", color = Color(0xCCFFFFFF), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}