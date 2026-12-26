package com.hqzl.car

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ============================================================
   第二批逐套独立主题：瑞士系概念(c/j/n) + 霓虹(f) + 展厅系(a/h/m)
   ============================================================ */

/* ---------- 公共小组件（第二批） ---------- */
@Composable
internal fun TH2Dark(mod: Modifier = Modifier, radius: Dp = 20.dp, alpha: Float = 0.90f, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Column(mod.clip(shape).background(Card.copy(alpha = alpha)).border(1.dp, CardLine, shape), content = content)
}

@Composable
internal fun TH2DCircle(label: String, icon: ImageVector, active: Boolean = false, onClick: () -> Unit = {}) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(50.dp).clip(CircleShape).background(if (active) Gold else Chip)
                .border(1.dp, if (active) Color.Transparent else CardLine, CircleShape).thTap { onClick() },
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = if (active) Color(0xFF17181E) else Ink, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.height(5.dp))
        Text(label, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun TH2Ring(mod: Modifier, frac: Float, label: String, sub: String, color: Color = Gold, ringSize: Dp = 96.dp) {
    Box(mod.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val tl = Offset(stroke / 2, stroke / 2)
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(Color(0x33FFFFFF), 0f, 360f, false, tl, sz, style = Stroke(stroke))
            if (frac > 0f) drawArc(color, -90f, 360f * frac.coerceIn(0.01f, 1f), false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
            Text(sub, color = Ink2, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun TH2Line(mod: Modifier = Modifier) {
    Box(mod.fillMaxWidth().height(1.dp).background(Hair))
}

/* ============================================================
   ⑯ c 概念 C —— 蓝图网格：直角线框 + 三格编号 + 图纸式排版
   ============================================================ */
@Composable
fun THC(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val frame = Color(0xCC17191C)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("REDFLAG / BLUEPRINT 01", color = Ink2, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(4.dp))
                Text("车况总览", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            Box(Modifier.border(1.5.dp, frame, RoundedCornerShape(3.dp)).padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text("SHEET 01", color = Ink, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(186.dp).clip(RoundedCornerShape(4.dp)).background(Card).border(1.5.dp, frame, RoundedCornerShape(4.dp))) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Text("＋", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
            Text("＋", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
            Row(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(HqCar.shortModel, color = Ink, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(Modifier.border(1.dp, frame, RoundedCornerShape(2.dp)).background(Card).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(HqCar.lockShort, color = Ink, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("01", "续航", HqCar.rangeKm), Triple("02", "电量", HqCar.batteryPct), Triple("03", "胎压", HqCar.tireBar)).forEach { (no, k, v) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(Card).border(1.5.dp, frame, RoundedCornerShape(4.dp)).thTap { onOpen("drive") }.padding(12.dp)) {
                    Text(no, color = Gold, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(v, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text(k, color = Ink2, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("全部控制" to "allctrl", "驾驶数据" to "drive", "车辆档案" to "archive").forEachIndexed { i, (n, k) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Card).border(1.5.dp, frame, RoundedCornerShape(4.dp)).thTap { onOpen(k) }.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("0${i + 1}", color = Gold, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(14.dp))
                    Text(n, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("→", color = Ink, fontSize = 15.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("HONGQI LINK · DRAWING NO. 05 · REV 175", color = Ink3, fontSize = 9.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ⑰ j 概念 J —— 通勤卡：今日通勤 + 路线时间轴 + 双状态卡
   ============================================================ */
@Composable
fun THJ(onOpen: (String) -> Unit) {
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hqGreeting(now) + "，" + HqAccount.nickName.ifEmpty { if (HqAccount.loggedIn) "车主" else "游客" }, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text("今日出行", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).background(Gold).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(HqCar.onlineShort, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 20.dp).thTap { onOpen("drive") }, radius = 28.dp) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.todayKmText, color = Ink, fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.4).sp)
                    Text(" km", color = Ink2, fontSize = 13.sp, modifier = Modifier.padding(bottom = 9.dp))
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(HqCar.updateTag, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(hqHM(now) + " 当前", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                THBar(Modifier.fillMaxWidth(), HqCar.scoreFrac)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("今日已行驶", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Text(HqCar.weekKmLine, color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 20.dp).thTap { onOpen("store") }, radius = 24.dp) {
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(Modifier.weight(1f)) {
                    THRouteStop("车辆位置", HqCar.locName, true, false)
                    Box(Modifier.width(2.dp).height(22.dp).background(Gold.copy(alpha = 0.35f)).padding(start = 5.dp))
                    THRouteStop("实时状态", "${HqCar.onlineText} · ${hqDatePill(now)}", false, true)
                }
                Box(Modifier.width(1.dp).fillMaxHeight().height(92.dp).background(Hair))
                Column(Modifier.width(78.dp).thTap { onOpen("store") }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.LocationOn, null, tint = Gold, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("查看位置", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CardPanel(Modifier.weight(1f).thTap { onOpen("allctrl") }, radius = 22.dp) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = Gold, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("车锁", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text(HqCar.lockShort, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            CardPanel(Modifier.weight(1f).thTap { onOpen("allctrl") }, radius = 22.dp) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AcUnit, null, tint = Gold, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("空调", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text(HqCar.acStateText, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("解锁", Icons.Default.LockOpen) { HqControl.unlock() }
            THCircle("闪灯", Icons.Default.FlashOn) { HqControl.flash() }
            THCircle("寻车", Icons.Default.LocationOn) { HqControl.findCar() }
            THCircle("服务", Icons.Default.Build) { onOpen("plan") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THRouteStop(name: String, sub: String, isFirst: Boolean, isLast: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (isFirst) Gold else Color.Transparent).border(2.dp, Gold, CircleShape))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/* ============================================================
   ⑱ n 概念 N —— 能量流：巨型电量环 + 右侧三条里程 + 三个状态胶囊 + 双按钮
   ============================================================ */
@Composable
fun THN(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ENERGY FLOW", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("能量中心", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Refresh, Gold) { onOpen("plan") }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).thTap { onOpen("drive") }, verticalAlignment = Alignment.CenterVertically) {
            THRing(Modifier, HqCar.batteryFrac, HqCar.batteryPct, "剩余电量", ringSize = 168.dp)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                THEnergyLine("剩余油量", HqCar.oilPctPct, "")
                Spacer(Modifier.height(12.dp))
                THEnergyLine("剩余电量", HqCar.batteryPct, "")
                Spacer(Modifier.height(12.dp))
                THEnergyLine("综合续航", HqCar.rangeText, HqCar.rangeUnit)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val pills = listOf("状态 ${HqCar.onlineShort}", "油量 ${HqCar.oilPctPct}", "胎压 ${HqCar.tireBar}")
            pills.forEach { s ->
                Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Card).border(1.dp, CardLine, RoundedCornerShape(50)).thTap { onOpen("drive") }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                    Text(s, color = Ink2, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 20.dp), radius = 24.dp) {
            Row(Modifier.fillMaxWidth().thTap { onOpen("allctrl") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Gold.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Refresh, null, tint = Gold, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("能量回收", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("官方未上报该状态", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp)).background(Gold).thTap { onOpen("plan") }, contentAlignment = Alignment.Center) {
                Text("维保计划", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(25.dp)).thTap { onOpen("drive") }, contentAlignment = Alignment.Center) {
                Text("能耗报告", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THEnergyLine(k: String, v: String, u: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(k, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(v, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text(" $u", color = Ink3, fontSize = 10.sp, modifier = Modifier.padding(bottom = 3.dp))
    }
}

/* ============================================================
   ⑲ f 概念 F —— 夜航 HUD：切角面板 + 巨型读数 + 2×2 仪表块 + 状态条带
   ============================================================ */
@Composable
fun THF(onOpen: (String) -> Unit) {
    val cut = CutCornerShape(14.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NIGHT FLIGHT // HUD", color = Gold, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Text("夜航模式", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            Box(Modifier.clip(cut).background(Chip).border(1.dp, Gold.copy(alpha = 0.6f), cut).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text("LIVE", color = Gold, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).thTap { onOpen("drive") }, verticalAlignment = Alignment.Bottom) {
            Text(HqCar.rangeText, color = Ink, fontSize = 66.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.padding(bottom = 10.dp)) {
                Text("KM", color = Gold, fontSize = 15.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Text("EST. RANGE", color = Ink3, fontSize = 9.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                THHudBlock(Modifier.weight(1f), "SPEED", "—", "km/h") { onOpen("drive") }
                THHudBlock(Modifier.weight(1f), "BATTERY", HqCar.batteryText, HqCar.batteryUnit) { onOpen("drive") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                THHudBlock(Modifier.weight(1f), "TIRE", HqCar.tireText, HqCar.tireUnit) { onOpen("drive") }
                THHudBlock(Modifier.weight(1f), "CABIN", HqCar.cabinTempText, "°C") { onOpen("allctrl") }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(cut).background(Chip).border(1.dp, CardLine, cut).thTap { onOpen("archive") }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(if (HqCar.onlineColorGreen) Gold else Color(0xFFE5484D), CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(if (HqAccount.loggedIn) "${HqCar.onlineText} · ${HqCar.carStateLine}" else "未登录 · 登录后同步车况", color = Ink2, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("解锁", Icons.Default.LockOpen, "allctrl"), Triple("空调", Icons.Default.AcUnit, "allctrl"), Triple("寻车", Icons.Default.LocationOn, "allctrl"), Triple("控制", Icons.Default.Settings, "allctrl")).forEach { (n, ic, k) ->
                Column(Modifier.weight(1f).height(74.dp).clip(cut).background(Card).border(1.dp, CardLine, cut).thTap {
                    when (n) { "解锁" -> HqControl.unlock(); "空调" -> HqControl.toggleAc(); "寻车" -> HqControl.findCar(); else -> onOpen(k) }
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(ic, n, tint = Gold, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.height(5.dp))
                    Text(n, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("SYSTEM ONLINE · HONGQI LINK", color = Ink3, fontSize = 9.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THHudBlock(mod: Modifier, code: String, value: String, unit: String, onClick: () -> Unit) {
    val cut = CutCornerShape(14.dp)
    Column(mod.height(96.dp).clip(cut).background(Card).border(1.dp, CardLine, cut).thTap { onClick() }.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Text(code, color = Gold, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
            Text(" $unit", color = Ink2, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 5.dp))
        }
    }
}

/* ============================================================
   ⑳ a 概念 A —— 暗夜红标：红框车卡 + 暗色三列 + 方形控件 + 菜单列表
   ============================================================ */
@Composable
fun THA(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("红旗 LINK", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("夜间座舱", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(190.dp).clip(RoundedCornerShape(20.dp)).background(Card).border(1.5.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(20.dp)).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(6.dp)).background(Gold).padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text("夜间模式", color = Color(0xFF17181E), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalAlignment = Alignment.Bottom) {
                Text(HqCar.rangeText, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
                Text(" km 续航", color = Color(0xE6FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 7.dp))
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(42.dp).clip(CircleShape).background(Gold).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Lock, null, tint = Color(0xFF17181E), modifier = Modifier.size(19.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(Triple("电量", HqCar.batteryText, HqCar.batteryUnit), Triple("油量", HqCar.oilPctText, HqCar.oilPctUnit), Triple("胎压", HqCar.tireText, HqCar.tireUnit)).forEachIndexed { i, (k, v, u) ->
                Column(Modifier.weight(1f).thTap { onOpen("drive") }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(k, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(v, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Text(" $u", color = Ink3, fontSize = 10.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
                if (i < 2) Box(Modifier.width(1.dp).height(38.dp).background(Hair))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("闪灯", Icons.Default.FlashOn, "allctrl"), Triple("鸣笛", Icons.Default.Notifications, "allctrl"), Triple("寻车", Icons.Default.LocationOn, "allctrl"), Triple("后备箱", Icons.Default.KeyboardArrowUp, "allctrl")).forEach { (n, ic, k) ->
                Column(Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(14.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(14.dp)).thTap {
                    when (n) { "闪灯" -> HqControl.flash(); "鸣笛" -> HqControl.findCar(); "寻车" -> HqControl.findCar(); "后备箱" -> HqControl.toggleTrunk(); else -> onOpen(k) }
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(ic, n, tint = Gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(5.dp))
                    Text(n, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        TH2Dark(Modifier.fillMaxWidth().padding(horizontal = 20.dp), 20.dp, 0.85f) {
            Column(Modifier.padding(vertical = 2.dp)) {
                DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
                DarkRow("车辆档案", HqCar.shortModel) { onOpen("archive") }
                DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ============================================================
   ㉑ h 概念 H —— 墨绿金：居中衬线品牌 + 金框车图 + 双列细目 + 金线按钮
   ============================================================ */
@Composable
fun THH(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(26.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("紅 旗", color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, letterSpacing = 4.sp)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(40.dp).height(1.dp).background(Gold.copy(alpha = 0.7f)))
            Spacer(Modifier.height(6.dp))
            Text("HONGQI LINK · 墨绿金", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(6.dp)).thTap { onOpen("archive") }.padding(10.dp)) {
            Box(Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(4.dp))) {
                if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(HqCar.shortModel, color = Ink, fontSize = 12.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(Modifier.size(7.dp).background(Gold, CircleShape))
                Spacer(Modifier.width(5.dp))
                Text(HqCar.lockShort, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
            Row(Modifier.fillMaxWidth()) {
                THHCell(Modifier.weight(1f).thTap { onOpen("drive") }, "续航", HqCar.rangeKm)
                THHCell(Modifier.weight(1f).thTap { onOpen("drive") }, "电量", HqCar.batteryPct)
            }
            TH2Line()
            Row(Modifier.fillMaxWidth()) {
                THHCell(Modifier.weight(1f).thTap { onOpen("drive") }, "胎压", HqCar.tireBar)
                THHCell(Modifier.weight(1f).thTap { onOpen("drive") }, "车况", HqCar.carHealthGood)
            }
            TH2Line()
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(4.dp)).background(Gold).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("解锁车辆", color = Color(0xFF17181E), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, Gold.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("全部控制", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("驾驶数据" to "drive", "车辆档案" to "archive", "保养计划" to "plan").forEach { (n, k) ->
                Text(n + " ›", color = Ink2, fontSize = 12.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, modifier = Modifier.thTap { onOpen(k) })
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THHCell(mod: Modifier, k: String, v: String) {
    Column(mod.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(k, color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
        Spacer(Modifier.height(4.dp))
        Text(v, color = Ink, fontSize = 19.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
    }
}

/* ============================================================
   ㉒ m 概念 M —— 鎏金仪表：双环仪表盘 + 金线读数 + 金框双钮
   ============================================================ */
@Composable
fun THM(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("INSTRUMENT CLUSTER", color = Gold, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(3.dp))
                Text("鎏金仪表", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(16.dp))
        TH2Dark(Modifier.fillMaxWidth().padding(horizontal = 20.dp).thTap { onOpen("drive") }, 24.dp, 0.88f) {
            Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TH2Ring(Modifier, HqCar.batteryFrac, HqCar.batteryPct, "电量")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(HqCar.rangeText, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Text("km 综合续航", color = Ink2, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(30.dp).height(1.dp).background(Gold.copy(alpha = 0.6f)))
                    Spacer(Modifier.height(6.dp))
                    Text(HqCar.onlineText, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                TH2Ring(Modifier, HqCar.oilPctFrac, HqCar.oilPctPct, "油量")
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
            THGoldRow("总里程", HqCar.mileageKm) { onOpen("drive") }
            THGoldRow("平均油耗", HqCar.fuelAvgLine) { onOpen("drive") }
            THGoldRow("胎压", HqCar.tireBar) { onOpen("drive") }
            THGoldRow("下次保养", HqCar.maintLine, last = true) { onOpen("plan") }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp)).background(Gold).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("全部控制", color = Color(0xFF17181E), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp)).border(1.dp, Gold.copy(alpha = 0.65f), RoundedCornerShape(25.dp)).thTap { onOpen("drive") }, contentAlignment = Alignment.Center) {
                Text("驾驶数据", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THGoldRow(k: String, v: String, last: Boolean = false, onClick: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().thTap { onClick() }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(k, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text(v, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(Gold.copy(alpha = 0.22f)))
    }
}