package com.hqzl.car

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ============================================================
   第三批逐套独立主题：曜石系 (dawn1 / dawn_r / dawn0 / aurora / _dbg_right / _dbg_strip)
   ============================================================ */

/** 深色主题用的玻璃卡（白 8% 底 + 白 12% 边） */
@Composable
internal fun TH3DarkGlass(mod: Modifier = Modifier, radius: androidx.compose.ui.unit.Dp = 22.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Column(mod.clip(shape).background(Color(0xCC16181F)).border(1.dp, Color(0x24FFFFFF), shape), content = content)
}

/* ---------- ㉓ dawn1 晨曦云海 —— 晨曦里程：巨号里程 + 暖光车卡 + 三瓷砖 ---------- */
@Composable
fun THDawn1(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hqHM(now) + " · " + hqDatePill(now), color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text("晨曦云海", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF)).border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(HqCar.locPillText, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).thTap { onOpen("drive") }, verticalAlignment = Alignment.Bottom) {
            Text(HqCar.weekKmText, color = Ink, fontSize = 68.sp, fontWeight = FontWeight.Black, letterSpacing = (-2.5).sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.padding(bottom = 12.dp)) {
                Text("km", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("本周累计里程", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.weight(1f))
            Text(HqCar.updateTag, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 14.dp))
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(190.dp).clip(RoundedCornerShape(26.dp)).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00F0A868), Color(0x88241718)))))
            Row(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalAlignment = Alignment.Bottom) {
                Text(HqCar.rangeText, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                Text(" km 续航", color = Color(0xE6FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 7.dp))
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(if (HqCar.onlineColorGreen) Gold else Color(0xFF9AA1AD), CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(HqCar.onlineText, color = Color(0xFFF6E7D8), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 3.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("电量", HqCar.batteryText, HqCar.batteryUnit), Triple("油量", HqCar.oilPctText, HqCar.oilPctUnit), Triple("车外", HqCar.outsideTempText, "°C")).forEach { (k, v, u) ->
                TH3DarkGlass(Modifier.weight(1f).thTap { onOpen("drive") }, 18.dp) {
                    Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(k, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(v, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text(" $u", color = Ink3, fontSize = 10.sp, modifier = Modifier.padding(bottom = 3.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TH2DCircle("解锁", Icons.Default.LockOpen) { HqControl.unlock() }
            TH2DCircle("空调", Icons.Default.AcUnit) { HqControl.toggleAc() }
            TH2DCircle("寻车", Icons.Default.LocationOn) { HqControl.findCar() }
            TH2DCircle("数据", Icons.Default.List) { onOpen("drive") }
            TH2DCircle("服务", Icons.Default.Build) { onOpen("plan") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ㉔ dawn_r 晨曦·重排 —— 车先：状态条 + 大车卡 + 三指标 + 菜单 ---------- */
@Composable
fun THDawnR(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(Gold, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(HqCar.carStateLine, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(238.dp).clip(RoundedCornerShape(30.dp)).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00F2B27E), Color(0xAA1D1416)))))
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(HqCar.shortModel, color = Color(0xD9FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text(HqCar.lockShort, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.rangeText, color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.4).sp)
                    Text(" km 续航", color = Color(0xE6FFFFFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 9.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("电量", HqCar.batteryText, HqCar.batteryUnit), Triple("油量", HqCar.oilPctText, HqCar.oilPctUnit), Triple("胎压", HqCar.tireText, HqCar.tireUnit)).forEach { (k, v, u) ->
                TH3DarkGlass(Modifier.weight(1f).thTap { onOpen("drive") }, 18.dp) {
                    Column(Modifier.padding(14.dp)) {
                        Text(k, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(v, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text(" $u", color = Ink3, fontSize = 10.sp, modifier = Modifier.padding(bottom = 3.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TH3DarkGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp) {
            Column(Modifier.padding(vertical = 2.dp)) {
                DarkRow("全部控制", "解锁 · 空调 · 车窗") { onOpen("allctrl") }
                DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
                DarkRow("车辆档案", HqCar.shortModel) { onOpen("archive") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ㉕ dawn0 晨曦·初版 —— 晨光对称：居中时钟 + 中置车 + 三列小数据 + 滑块 ---------- */
@Composable
fun THDawn0(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var locked by remember { mutableStateOf(HqCar.locked) }
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(26.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(hqHM(now), color = Ink, fontSize = 56.sp, fontWeight = FontWeight.Thin, letterSpacing = (-1).sp)
            Spacer(Modifier.height(2.dp))
            Text(hqDateSlash(now) + " · 晨曦", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().thTap { onOpen("archive") }) {
            THCar(Modifier.fillMaxWidth(), 220.dp)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00F2B27E), Color(0x441A1316)))))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 30.dp).thTap { onOpen("drive") }, verticalAlignment = Alignment.CenterVertically) {
            THStatMini(Modifier.weight(1f).background(androidx.compose.ui.graphics.Color.Transparent), "电量", HqCar.batteryText, HqCar.batteryUnit)
            Box(Modifier.width(1.dp).height(30.dp).background(Color(0x22FFFFFF)))
            THStatMini(Modifier.weight(1f), "油量", HqCar.oilPctText, HqCar.oilPctUnit)
            Box(Modifier.width(1.dp).height(30.dp).background(Color(0x22FFFFFF)))
            THStatMini(Modifier.weight(1f), "续航", HqCar.rangeText, HqCar.rangeUnit)
        }
        Spacer(Modifier.height(16.dp))
        LockSlider(locked) {
            val next = !(locked ?: false)
            locked = next
            HqControl.send(ctx, if (next) "LOCK" else "UNLOCK", "LOCK", if (next) "锁车" else "解锁")
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TH2DCircle("闪灯", Icons.Default.FlashOn) { HqControl.flash() }
            TH2DCircle("鸣笛", Icons.Default.Notifications) { HqControl.findCar() }
            TH2DCircle("寻车", Icons.Default.LocationOn) { HqControl.findCar() }
            TH2DCircle("车况", Icons.Default.List) { onOpen("allctrl") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ㉖ aurora 曜石极光 —— 极光模式：极光车卡 + 竖条三读 + 双列表 ---------- */
@Composable
fun THAurora(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("A U R O R A", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.height(3.dp))
                Text("极光模式", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(214.dp).clip(RoundedCornerShape(30.dp)).background(Color(0xFF0C1614)).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x5525C9A8), Color(0xAA07100F)))))
            Row(Modifier.align(Alignment.TopStart).padding(14.dp).clip(RoundedCornerShape(50)).background(Color(0x99071210)).border(1.dp, Gold.copy(alpha = 0.6f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(if (HqCar.onlineColorGreen) Gold else Color(0xFF9AA1AD), CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(HqCar.onlineText, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalAlignment = Alignment.Bottom) {
                Text(HqCar.rangeText, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black)
                Text(" km 续航", color = Color(0xE6FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("电量", HqCar.batteryText, HqCar.batteryFrac), Triple("油量", HqCar.oilPctText, HqCar.oilPctFrac), Triple("胎压", HqCar.tireText, HqCar.tireFrac)).forEach { (k, v, f) ->
                TH3DarkGlass(Modifier.weight(1f).thTap { onOpen("drive") }, 18.dp) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(4.dp).height(40.dp).clip(RoundedCornerShape(2.dp)).background(Brush.verticalGradient(listOf(Gold, Gold.copy(alpha = 0.25f)))))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(k, color = Ink2, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            Text(v, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TH2DCircle("解锁", Icons.Default.LockOpen) { HqControl.unlock() }
            TH2DCircle("空调", Icons.Default.AcUnit) { HqControl.toggleAc() }
            TH2DCircle("寻车", Icons.Default.LocationOn) { HqControl.findCar() }
            TH2DCircle("控制", Icons.Default.Settings) { onOpen("allctrl") }
        }
        Spacer(Modifier.height(14.dp))
        TH3DarkGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp) {
            Column(Modifier.padding(vertical = 2.dp)) {
                DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
                DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ㉗ _dbg_right 右置主视觉 —— 左文右车分栏 + 双玻璃卡 + 列表 ---------- */
@Composable
fun THRight(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("右置主视觉", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(226.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xCCFFFFFF)).border(1.dp, Color(0x88FFFFFF), RoundedCornerShape(28.dp)).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.62f), contentScale = ContentScale.Fit)
            Column(Modifier.align(Alignment.CenterStart).padding(start = 18.dp).width(128.dp)) {
                Text("剩余续航", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.rangeText, color = Ink, fontSize = 36.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                    Text(" km", color = Ink2, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.clip(RoundedCornerShape(50)).background(Chip).padding(horizontal = 9.dp, vertical = 4.dp)) { Text("电量 ${HqCar.batteryPct}", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.clip(RoundedCornerShape(50)).background(Chip).padding(horizontal = 9.dp, vertical = 4.dp)) { Text("胎压 ${HqCar.tireBar}", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            THGlass(Modifier.weight(1f).thTap { onOpen("drive") }, 22.dp) {
                Column(Modifier.padding(15.dp)) {
                    Text("本周里程", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.weekKmText, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                        Text(" km", color = Ink2, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    THBar(Modifier.fillMaxWidth(), if (HqCar.weekKmText == "—") 0f else (HqCar.weekKmInt / 300f).coerceIn(0.05f, 1f))
                }
            }
            THGlass(Modifier.weight(1f).thTap { onOpen("drive") }, 22.dp) {
                Column(Modifier.padding(15.dp)) {
                    Text("平均电耗", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.elecAvgText, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                        Text(" kWh", color = Ink2, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x14000000)))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp) {
            Column(Modifier.padding(vertical = 2.dp)) {
                DarkRow("全部控制", "车锁 · 空调 · 车窗") { onOpen("allctrl") }
                DarkRow("驾驶数据", "本周报告") { onOpen("drive") }
                DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ㉘ _dbg_strip 横条卡片 —— 横向滑动卡片条 + 小车主卡 + 列表 ---------- */
@Composable
fun THStrip(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("横条卡片", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            THStripCard("续航里程", HqCar.rangeText, HqCar.rangeUnit, HqCar.rangeFrac, "电量 ${HqCar.batteryPct} · 油量 ${HqCar.oilPctPct}") { onOpen("drive") }
            THStripCard("本周里程", HqCar.weekKmText, if (HqCar.weekKmText == "—") "" else "km", if (HqCar.weekKmText == "—") 0f else (HqCar.weekKmInt / 300f).coerceIn(0.03f, 1f), "日均 ${HqCar.weekAvgText} km") { onOpen("drive") }
            THStripCard("机油寿命", HqCar.oilLifeText, HqCar.serviceDisplay().oilUnit, HqCar.serviceDisplay().oilFraction, HqCar.maintDistLine) { onOpen("plan") }
        }
        Spacer(Modifier.height(14.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp).thTap { onOpen("archive") }, 26.dp) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (car != null) Image(car, null, Modifier.width(150.dp).height(84.dp), contentScale = ContentScale.Fit)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(HqCar.shortModel, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(if (HqCar.onlineColorGreen) Green else Color(0xFF9AA1AD), CircleShape))
                        Spacer(Modifier.width(5.dp))
                        Text(HqCar.lockShort + " · " + HqCar.onlineText, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Gold).thTap { onOpen("allctrl") }.padding(horizontal = 12.dp, vertical = 6.dp)) { Text("全部控制", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(50)).thTap { onOpen("archive") }.padding(horizontal = 12.dp, vertical = 6.dp)) { Text("车辆档案", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        THGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 22.dp) {
            Column(Modifier.padding(vertical = 2.dp)) {
                DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
                DarkRow("服务记录", "查看历史") { onOpen("records") }
                DarkRow("在线反馈", "反馈广场") { onOpen("feedback") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THStripCard(title: String, value: String, unit: String, frac: Float, sub: String, onClick: () -> Unit) {
    THGlass(Modifier.width(232.dp).thTap { onClick() }, 24.dp) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = Ink, fontSize = 36.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Text(" $unit", color = Ink2, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            Spacer(Modifier.height(10.dp))
            THBar(Modifier.fillMaxWidth(), frac)
            Spacer(Modifier.height(8.dp))
            Text(sub, color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}