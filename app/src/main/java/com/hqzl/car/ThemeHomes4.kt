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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ============================================================
   第四批逐套独立主题：杂志系 (mag1 / mag2 / mag3 / night / b / d / g / i / k / l / o / p)
   ============================================================ */

@Composable
private fun TH4Rule(mod: Modifier = Modifier, color: Color = CardLine) {
    Box(mod.fillMaxWidth().height(1.dp).background(color))
}

/* ---------- ① mag1 杂志·留白 —— 封面式：刊头 + 栏目线 + 细框大图 + 页码 ---------- */
@Composable
fun THMag1(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.Bottom) {
            Text("红旗 LINK", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif, letterSpacing = 2.sp)
            Spacer(Modifier.weight(1f))
            Text("No.012 · ${now.year} 冬", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
        }
        Spacer(Modifier.height(8.dp))
        TH4Rule(Modifier.padding(horizontal = 24.dp), Ink)
        Spacer(Modifier.height(4.dp))
        TH4Rule(Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(18.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("本期专题  /  WINTER ISSUE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            Text("一路向好，风景出发", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, lineHeight = 38.sp)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(250.dp).border(1.dp, Ink.copy(alpha = 0.55f)).padding(8.dp).thTap { onOpen("archive") }) {
            Box(Modifier.fillMaxSize().background(Card)) {
                if (car != null) Image(car, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("图：${HqCar.brandSeries} · ${HqCar.yearLine}", color = Ink3, fontSize = 10.sp)
            Spacer(Modifier.weight(1f))
            Text("P.01", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).thTap { onOpen("drive") }, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("续航", color = Ink3, fontSize = 10.sp, letterSpacing = 1.sp)
                Text(HqCar.rangeKm, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            }
            Column(Modifier.weight(1f)) {
                Text("电量", color = Ink3, fontSize = 10.sp, letterSpacing = 1.sp)
                Text(HqCar.batteryPctSpaced, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            }
            Column(Modifier.weight(1f)) {
                Text("本周里程", color = Ink3, fontSize = 10.sp, letterSpacing = 1.sp)
                Text("${HqCar.weekKmText} km", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            }
        }
        Spacer(Modifier.height(16.dp))
        TH4Rule(Modifier.padding(horizontal = 24.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            DarkRow("全部控制", "翻阅操作") { onOpen("allctrl") }
            DarkRow("驾驶数据", "本期数据") { onOpen("drive") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ② mag2 杂志·拼贴 —— 旋转卡片 + 贴纸标签 + 双列小卡 ---------- */
@Composable
fun THMag2(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("COLLAGE · 拼贴", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("今日拼贴", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
            }
            Box(Modifier.rotate(6f).clip(RoundedCornerShape(8.dp)).background(Gold).padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text(String.format(java.util.Locale.US, "%02d/%02d", now.monthValue, now.dayOfMonth), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(232.dp).padding(horizontal = 20.dp)) {
            Box(Modifier.align(Alignment.CenterStart).rotate(-4f).width(200.dp).clip(RoundedCornerShape(14.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(14.dp)).thTap { onOpen("archive") }.padding(6.dp)) {
                Column {
                    if (car != null) Image(car, null, Modifier.fillMaxWidth().height(118.dp), contentScale = ContentScale.Fit)
                    Text("${HqCar.brandSeries} · 冬日出游", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
                }
            }
            Box(Modifier.align(Alignment.TopEnd).rotate(5f).clip(RoundedCornerShape(14.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(14.dp)).thTap { onOpen("drive") }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("剩余续航", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = Gold, fontSize = 34.sp, fontWeight = FontWeight.Black)
                        Text(" km", color = Ink2, fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomEnd).rotate(-2f).clip(RoundedCornerShape(50)).background(Ink).thTap { onOpen("allctrl") }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, Modifier.size(14.dp), tint = Color.White)
                    Spacer(Modifier.width(5.dp))
                    Text("电量 ${HqCar.batteryPct} · ${HqCar.lockShort}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).rotate(1.5f).clip(RoundedCornerShape(16.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(16.dp)).padding(14.dp).thTap { onOpen("drive") }) {
                Column {
                    Text("本周里程", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(3.dp))
                    Text("${HqCar.weekKmText} km", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                }
            }
            Box(Modifier.weight(1f).rotate(-1.5f).clip(RoundedCornerShape(16.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(16.dp)).padding(14.dp).thTap { onOpen("plan") }) {
                Column {
                    Text("机油寿命", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(HqCar.oilLifePct, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("解锁" to Icons.Default.LockOpen, "空调" to Icons.Default.AcUnit, "寻车" to Icons.Default.LocationOn, "控制" to Icons.Default.Settings).forEach { (label, ic) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(14.dp)).thTap {
                    when (label) { "解锁" -> HqControl.unlock(); "空调" -> HqControl.toggleAc(); "寻车" -> HqControl.findCar(); else -> onOpen("allctrl") }
                }.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(ic, null, Modifier.size(20.dp), tint = Gold)
                    Spacer(Modifier.height(4.dp))
                    Text(label, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ③ mag3 杂志·立轴 —— 左侧竖排标题 + 右侧内容卷 ---------- */
@Composable
fun THMag3(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Row(Modifier.fillMaxSize().padding(top = 18.dp)) {
        // 左侧立轴
        Column(Modifier.width(62.dp).fillMaxHeight().padding(start = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(1.dp).height(24.dp).background(Ink))
            Spacer(Modifier.height(10.dp))
            "红旗智联".forEach { ch ->
                Text(ch.toString(), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                Spacer(Modifier.height(8.dp))
            }
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(3.dp)).background(Gold), contentAlignment = Alignment.Center) {
                Text("旗", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(1.dp).weight(1f).background(CardLine))
        }
        Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 4.dp).background(CardLine))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 20.dp)) {
            Text("卷 · 冬", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.height(4.dp))
            Text("冬日行车卷", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(10.dp)).thTap { onOpen("archive") }) {
                if (car != null) Image(car, null, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
            }
            Spacer(Modifier.height(12.dp))
            TH4Rule()
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).thTap { onOpen("drive") }) {
                Column(Modifier.weight(1f)) { Text("剩余续航", color = Ink3, fontSize = 10.sp); Text(HqCar.rangeKm, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black) }
                Column(Modifier.weight(1f)) { Text("电量", color = Ink3, fontSize = 10.sp); Text(HqCar.batteryPctSpaced, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black) }
                Column(Modifier.weight(1f)) { Text("胎压", color = Ink3, fontSize = 10.sp); Text(HqCar.tireBar, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black) }
            }
            TH4Rule()
            Spacer(Modifier.height(8.dp))
            DarkRow("全部控制", "") { onOpen("allctrl") }
            DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
            DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
            DarkRow("车辆档案", HqCar.shortModel) { onOpen("archive") }
            Spacer(Modifier.height(130.dp))
        }
    }
}

/* ---------- ④ night 杂志·夜宴 —— 深色衬线夜刊 + 琥珀金 ---------- */
@Composable
fun THNight(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Star, null, Modifier.size(11.dp), tint = Gold)
                Spacer(Modifier.width(8.dp))
                Text("N I G H T   B A N Q U E T", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.Star, null, Modifier.size(11.dp), tint = Gold)
            }
            Spacer(Modifier.height(6.dp))
            Text("夜宴", color = Ink, fontSize = 36.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, letterSpacing = 10.sp)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(42.dp).height(1.dp).background(Gold))
            Spacer(Modifier.height(6.dp))
            Text(hqDatePill(now) + " · 城市灯火", color = Ink3, fontSize = 11.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp).height(200.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF15120E)).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x33A36F32), Color(0xCC0B0906)))))
            Row(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalAlignment = Alignment.Bottom) {
                Text(HqCar.rangeText, color = Color(0xFFF3DFC0), fontSize = 38.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
                Text(" km 续航", color = Color(0xCCF3DFC0), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                Spacer(Modifier.weight(1f))
                Text(HqCar.onlineText, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            listOf("电量" to HqCar.batteryPct, "油量" to HqCar.oilPctPct, "胎压" to HqCar.tireText).forEach { (k, v) ->
                Column(Modifier.weight(1f).border(1.dp, Gold.copy(alpha = 0.35f)).thTap { onOpen("drive") }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(k, color = Ink3, fontSize = 10.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(v, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            DarkRow("全部控制", "夜色操控") { onOpen("allctrl") }
            DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
            DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
            DarkRow("反馈广场", "夜宴留言") { onOpen("feedback") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ⑤ b 概念 B —— 柔粉圆卡：问候 + 粉调车卡 + 圆钮 + 双宽卡 ---------- */
@Composable
fun THB(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(20.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(hqGreeting(now) + "，" + HqAccount.nickName.ifEmpty { if (HqAccount.loggedIn) "车主" else "游客" }, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(4.dp))
            Text(if (HqAccount.loggedIn) "${HqCar.locPillText} · ${HqCar.onlineText}" else "未登录 · 登录后同步车辆位置", color = Ink3, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(212.dp).clip(RoundedCornerShape(34.dp)).background(Brush.linearGradient(listOf(Gold.copy(alpha = 0.30f), Gold.copy(alpha = 0.10f)))).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.align(Alignment.Center).fillMaxWidth(0.86f).height(126.dp), contentScale = ContentScale.Fit)
            Row(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalAlignment = Alignment.Bottom) {
                Column {
                    Text("剩余续航", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Black)
                        Text(" km", color = Ink2, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(50)).background(Card).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("电量 ${HqCar.batteryPct}", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("解锁", Icons.Default.LockOpen) { HqControl.unlock() }
            THCircle("空调", Icons.Default.AcUnit) { HqControl.toggleAc() }
            THCircle("寻车", Icons.Default.LocationOn) { HqControl.findCar() }
            THCircle("服务", Icons.Default.Build) { onOpen("plan") }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(24.dp)).thTap { onOpen("drive") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Gold.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.List, null, Modifier.size(20.dp), tint = Ink) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text("驾驶数据", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold); Text("${HqCar.weekKmLine} · 安全分 ${HqCar.scoreText}", color = Ink3, fontSize = 11.sp) }
                Icon(Icons.Default.KeyboardArrowUp, null, Modifier.size(18.dp).rotate(90f), tint = Ink3)
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(24.dp)).thTap { onOpen("plan") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Gold.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Build, null, Modifier.size(20.dp), tint = Ink) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text("保养计划", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold); Text("机油 ${HqCar.oilLifePct} · ${HqCar.maintLine}", color = Ink3, fontSize = 11.sp) }
                Icon(Icons.Default.KeyboardArrowUp, null, Modifier.size(18.dp).rotate(90f), tint = Ink3)
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ⑥ d 概念 D —— 红黑海报：黑底刊头块 + 白字大字 + 红色斜杠 + 红字数据 ---------- */
@Composable
fun THD(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(26.dp)).background(Ink).thTap { onOpen("archive") }.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("RED", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
                Text("/", color = Gold, fontSize = 46.sp, fontWeight = FontWeight.Black)
                Text("POSTER", color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.weight(1f))
                Text("NO.04", color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(Modifier.height(2.dp))
            Text(listOfNotNull(HqCar.brandSeries.ifEmpty { "—" }, HqCar.yearTrim.takeIf { it.isNotEmpty() }).joinToString(" · "), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF231F20))) {
                if (car != null) Image(car, null, Modifier.matchParentSize().padding(6.dp), contentScale = ContentScale.Fit)
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Gold))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).thTap { onOpen("drive") }) {
            Column(Modifier.weight(1f)) {
                Text("续航里程", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(HqCar.rangeText, color = Gold, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Text("KM", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text("电量", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(HqCar.batteryText, color = Gold, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Text("PERCENT", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text("本周里程", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(HqCar.weekKmText, color = Gold, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Text("KM · WEEK", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                THPosterTile(Modifier.weight(1f), "全部控制", "UNLOCK · AC", Icons.Default.Settings) { onOpen("allctrl") }
                THPosterTile(Modifier.weight(1f), "驾驶数据", "DRIVE DATA", Icons.Default.List) { onOpen("drive") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                THPosterTile(Modifier.weight(1f), "车辆档案", "ARCHIVE", Icons.Default.Person) { onOpen("archive") }
                THPosterTile(Modifier.weight(1f), "服务", "SERVICE", Icons.Default.Build) { onOpen("plan") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THPosterTile(mod: Modifier, title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Column(mod.clip(RoundedCornerShape(18.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(18.dp)).thTap { onClick() }.padding(14.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = Gold)
        Spacer(Modifier.height(16.dp))
        Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Text(sub, color = Ink3, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

/* ---------- ⑦ g 概念 G —— 暖橙卡片流：渐变主卡 + 横向胶囊 + 双列卡 ---------- */
@Composable
fun THG(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hqGreeting(now), color = Ink3, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("橙色出行", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(206.dp).clip(RoundedCornerShape(32.dp)).background(Brush.linearGradient(listOf(Gold, Gold.copy(alpha = 0.72f)))).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.68f), contentScale = ContentScale.Fit)
            Column(Modifier.align(Alignment.CenterStart).padding(start = 18.dp)) {
                Text("剩余续航", color = Color(0xCCFFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.rangeText, color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                    Text(" km", color = Color(0xD9FFFFFF), fontSize = 12.sp, modifier = Modifier.padding(bottom = 7.dp))
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("${HqCar.onlineText} · ${HqCar.lockShort}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("电量 ${HqCar.batteryPct}", "油量 ${HqCar.oilPctPct}", "胎压 ${HqCar.tireBar}", "续航 ${HqCar.rangeKm}", "本周 ${HqCar.weekKmText} km").forEachIndexed { i, s ->
                Box(Modifier.clip(RoundedCornerShape(50)).background(if (i == 0) Gold else Card).border(1.dp, if (i == 0) Color.Transparent else CardLine, RoundedCornerShape(50)).thTap { onOpen("drive") }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(s, color = if (i == 0) Color.White else Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            THGlass(Modifier.weight(1f).thTap { onOpen("drive") }, 24.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("驾驶数据", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("${HqCar.weekKmText} km", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    THBar(Modifier.fillMaxWidth(), if (HqCar.weekKmText == "—") 0f else (HqCar.weekKmInt / 300f).coerceIn(0.03f, 1f))
                    Spacer(Modifier.height(4.dp))
                    Text("本周累计", color = Ink3, fontSize = 10.sp)
                }
            }
            THGlass(Modifier.weight(1f).thTap { onOpen("plan") }, 24.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("保养计划", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(HqCar.oilLifePct, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    THBar(Modifier.fillMaxWidth(), HqCar.serviceDisplay().oilFraction)
                    Spacer(Modifier.height(4.dp))
                    Text("机油寿命", color = Ink3, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(24.dp))) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                DarkRow("全部控制", "解锁 · 空调 · 车窗") { onOpen("allctrl") }
                DarkRow("车辆档案", HqCar.shortModel) { onOpen("archive") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ⑧ i 概念 I —— 红标极简：居中红印 + 居中数据 + 红色主按钮 ---------- */
@Composable
fun THI(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(26.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(74.dp).clip(RoundedCornerShape(18.dp)).background(Gold), contentAlignment = Alignment.Center) {
                Text("旗", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            }
            Spacer(Modifier.height(12.dp))
            Text(HqCar.brandSeries, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Spacer(Modifier.height(2.dp))
            Text("${HqCar.yearLine} · ${HqCar.lockShort}", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 30.dp).thTap { onOpen("drive") }) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(HqCar.rangeText, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                Text("续航 km", color = Ink3, fontSize = 10.sp)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(HqCar.batteryPct, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                Text("电量", color = Ink3, fontSize = 10.sp)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(HqCar.oilPctPct, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                Text("油量", color = Ink3, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(16.dp)).background(Gold).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("解锁车辆", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
            Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, Ink, RoundedCornerShape(16.dp)).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("全部控制", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        TH4Rule(Modifier.padding(horizontal = 24.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
            DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
            DarkRow("车辆档案", "查看证件") { onOpen("archive") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ⑨ k 概念 K —— 铜色账本：严格表格行 ---------- */
@Composable
fun THK(onOpen: (String) -> Unit) {
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("车辆账本", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
                Text(hqDateCn(now) + " · 结算日", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            }
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Gold).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text("实时账本", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(22.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(22.dp)).thTap { onOpen("drive") }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp)) {
                Text("项目", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("数值", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Spacer(Modifier.width(54.dp))
            }
            TH4Rule()
            THLedgerRow("蓄电池电量", HqCar.batteryPctSpaced, if (HqAccount.loggedIn) HqCar.carHealth else "—")
            TH4Rule(Modifier.padding(horizontal = 16.dp))
            THLedgerRow("油箱余量", HqCar.oilPctDash, if (HqAccount.loggedIn) HqCar.carHealth else "—")
            TH4Rule(Modifier.padding(horizontal = 16.dp))
            THLedgerRow("轮胎气压", HqCar.tireBar, if (HqAccount.loggedIn) HqCar.onlineShort else "—")
            TH4Rule(Modifier.padding(horizontal = 16.dp))
            THLedgerRow("剩余续航", HqCar.rangeKm, "实时")
            TH4Rule(Modifier.padding(horizontal = 16.dp))
            THLedgerRow("本周里程", "${HqCar.weekKmText} km", "本周")
            TH4Rule(Modifier.padding(horizontal = 16.dp))
            THLedgerRow("机油寿命", HqCar.serviceDisplay().oilSpaced, if (HqAccount.loggedIn && HqCar.oilLifePct != "—") "实时" else "—")
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(Gold).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("全部控制", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(14.dp)).thTap { onOpen("drive") }, contentAlignment = Alignment.Center) {
                Text("驾驶数据", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(22.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(22.dp))) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                DarkRow("保养计划", HqCar.maintDistLine) { onOpen("plan") }
                DarkRow("车辆档案", "${HqCar.shortModel} · ${HqCar.seriesName.ifEmpty { HqCar.seriesShort }}") { onOpen("archive") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THLedgerRow(name: String, value: String, status: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(value, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Box(Modifier.width(54.dp), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(status, color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/* ---------- ⑩ l 概念 L —— 红幕剧照：剧照大图 + 衬线大标题 + 字幕式数据 + 红幕按钮 ---------- */
@Composable
fun THL(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(240.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF1B1414)).thTap { onOpen("archive") }) {
            if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x22000000), Color(0xCC140B0B)))))
            Row(Modifier.align(Alignment.TopStart).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(Gold, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("红幕 · SCENE 01", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text("冬日出行的仪式感", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, letterSpacing = 1.sp)
                Spacer(Modifier.height(3.dp))
                Text("${HqCar.brandSeries} · ${HqCar.yearLine} 主演", color = Color(0xB3FFFFFF), fontSize = 11.sp, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("—— 今日字幕 ——", color = Ink3, fontSize = 10.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().thTap { onOpen("drive") }, horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(HqCar.rangeKm, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
                    Text("续航", color = Ink3, fontSize = 10.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(HqCar.batteryPctSpaced, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
                    Text("电量", color = Ink3, fontSize = 10.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${HqCar.weekKmText} km", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
                    Text("本周里程", color = Ink3, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Gold).thTap { onOpen("allctrl") }, contentAlignment = Alignment.Center) {
                Text("入场 · 全部控制", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, CardLine, RoundedCornerShape(14.dp)).background(Card).thTap { onOpen("drive") }, contentAlignment = Alignment.Center) {
                    Text("驾驶数据", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, CardLine, RoundedCornerShape(14.dp)).background(Card).thTap { onOpen("archive") }, contentAlignment = Alignment.Center) {
                    Text("车辆档案", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ⑪ o 概念 O —— 橙意清单：今日检查 checklist + 快捷圆钮 + 底栏 ---------- */
@Composable
fun THO(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("今日车辆检查", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                Text(if (HqAccount.loggedIn) (if (HqCar.loading) "正在同步车况…" else "${HqCar.onlineText} · ${HqCar.carHealth}") else "未登录 · 登录后同步车况", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(46.dp).clip(CircleShape).background(Gold.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.CheckCircle, null, Modifier.size(24.dp), tint = Gold)
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(26.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(26.dp)).thTap { onOpen("drive") }) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                THCheckRow("蓄电池电量", HqCar.batteryPctSpaced)
                TH4Rule()
                THCheckRow("轮胎气压", HqCar.tireBar)
                TH4Rule()
                THCheckRow("车窗与天窗", when {
                    HqCar.windowsOpen == true || HqCar.sunroofOpen == true -> "未关"
                    HqCar.windowsOpen == false || HqCar.sunroofOpen == false -> "已关闭"
                    else -> "—"
                })
                TH4Rule()
                THCheckRow("车门车锁", HqCar.lockShort)
                TH4Rule()
                THCheckRow("机油寿命", HqCar.oilLifePct)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            THCircle("解锁", Icons.Default.LockOpen) { HqControl.unlock() }
            THCircle("空调", Icons.Default.AcUnit) { HqControl.toggleAc() }
            THCircle("寻车", Icons.Default.LocationOn) { HqControl.findCar() }
            THCircle("服务", Icons.Default.Build) { onOpen("plan") }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(22.dp)).background(Gold.copy(alpha = 0.14f)).border(1.dp, Gold.copy(alpha = 0.35f), RoundedCornerShape(22.dp)).thTap { onOpen("drive") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("剩余续航", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.rangeText, color = Gold, fontSize = 32.sp, fontWeight = FontWeight.Black)
                    Text(" km", color = Ink2, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(HqCar.weekKmLine, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("查看数据 ›", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun THCheckRow(name: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.CheckCircle, null, Modifier.size(18.dp), tint = Gold)
        Spacer(Modifier.width(10.dp))
        Text(name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(value, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/* ---------- ⑫ p 概念 P —— 玫瑰仪表：居中大环 + 三读条 + 胶囊按钮 ---------- */
@Composable
fun THP(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("玫瑰仪表", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("ROSE CLUSTER · 车辆状态", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            RoundIcon(Icons.Default.Palette, Gold) { onOpen("themes") }
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(30.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(30.dp)).thTap { onOpen("drive") }.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            THRing(Modifier, HqCar.batteryFrac, HqCar.batteryPct, "剩余电量 · 续航 ${HqCar.rangeKm}", Gold, 156.dp)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("油量 ${HqCar.oilPctPct}", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    THBar(Modifier.fillMaxWidth(), HqCar.oilPctFrac)
                }
                Column(Modifier.weight(1f)) {
                    Text("胎压 ${HqCar.tireText}", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    THBar(Modifier.fillMaxWidth(), HqCar.tireFrac)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("解锁" to Icons.Default.LockOpen, "空调" to Icons.Default.AcUnit, "寻车" to Icons.Default.LocationOn).forEach { (label, ic) ->
                Row(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.16f)).border(1.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(50)).thTap {
                when (label) { "解锁" -> HqControl.unlock(); "空调" -> HqControl.toggleAc(); "寻车" -> HqControl.findCar(); else -> onOpen("allctrl") }
            }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(ic, null, Modifier.size(16.dp), tint = Gold)
                    Spacer(Modifier.width(5.dp))
                    Text(label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(24.dp))) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                DarkRow("驾驶数据", HqCar.weekKmLine) { onOpen("drive") }
                DarkRow("保养计划", HqCar.maintLine) { onOpen("plan") }
                DarkRow("车辆档案", HqCar.shortModel) { onOpen("archive") }
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}