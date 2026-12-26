package com.hqzl.car

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/* ============================================================
   天空系主题首页（按 ui_concepts 宣传图重做）
   通透天空 m2 / 海岸 sky2 / 晴空 sky3 / 暮色 sky4 / 晨雾 mist / 雪原 snow
   共用：毛玻璃卡 SkGlass、毛玻璃圆钮 SkCircle、细进度条 SkBar
   ============================================================ */

@Composable
internal fun SkGlass(mod: Modifier = Modifier, radius: Dp = 26.dp, alpha: Float = 0.46f, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Box(
        mod.clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = (alpha + 0.16f).coerceAtMost(0.92f)), Color.White.copy(alpha = alpha))
                )
            )
            .border(1.4.dp, Color.White.copy(alpha = 0.72f), shape),
        content = content
    )
}

@Composable
internal fun SkCircle(
    icon: ImageVector,
    label: String,
    size: Dp = 62.dp,
    iconSize: Dp = 26.dp,
    labelSize: Int = 15,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = HqThemeState.current.accent
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.thTap { onClick() }) {
        Box(
            Modifier.size(size).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x2EFFFFFF))))
                .border(if (active) 2.5.dp else 1.4.dp, if (active) accent else Color(0xC0FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = Color(0xFF232B3A), modifier = Modifier.size(iconSize)) }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color(0xFF28313F), fontSize = labelSize.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun SkPill(mod: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        mod.clip(RoundedCornerShape(50)).background(Color(0x3DFFFFFF)).border(1.2.dp, Color(0x99FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
internal fun SkBar(mod: Modifier, frac: Float, color: Color, track: Color = Color(0x44FFFFFF), h: Dp = 5.dp) {
    val shape = RoundedCornerShape(h / 2)
    val f = if (frac > 0f) frac.coerceIn(0.03f, 1f) else 0f
    Box(mod.height(h).clip(shape).background(track)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(f).clip(shape)
                .background(color)
        )
    }
}

@Composable
internal fun SkBarGradient(mod: Modifier, frac: Float, colors: List<Color>, track: Color = Color(0x44FFFFFF), h: Dp = 6.dp) {
    val shape = RoundedCornerShape(h / 2)
    val f = if (frac > 0f) frac.coerceIn(0.03f, 1f) else 0f
    Box(mod.height(h).clip(shape).background(track)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(f).clip(shape)
                .background(Brush.horizontalGradient(colors))
        )
    }
}

@Composable
internal fun SkIconBadge(icon: ImageVector, size: Dp = 50.dp, tint: Color = Color(0xFF232B3A), bg: Color = Color(0x66FFFFFF)) {
    Box(Modifier.size(size).clip(CircleShape).background(bg).border(1.dp, Color(0xB3FFFFFF), CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

private val SK_INK = Color(0xFF141A24)
private val SK_SUB = Color(0xFF3F4C60)
private val SK_BLUE = Color(0xFF2F78E8)

private fun skMonth(now: java.time.LocalDateTime): String = "%02d".format(now.monthValue)
private fun skDay(now: java.time.LocalDateTime): String = "%02d".format(now.dayOfMonth)

/* ============================================================
   m2 通透天空 —— 剩余里程大字 + 蓝色进度 + 5 圆钮 + 电池/续航双卡 + 空调三格 + 电源钮
   ============================================================ */
@Composable
fun SkyHomeM2(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val oilKnown = HqCar.oilPctText != "—"
    val oilUsed = if (oilKnown) (100 - HqCar.oilPctInt).coerceIn(0, 100) else 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp).thTap { onOpen("drive") }, verticalAlignment = Alignment.Top) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(HqCar.rangeText, color = SK_INK, fontSize = 86.sp, fontWeight = FontWeight.Light, letterSpacing = (-4).sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.padding(bottom = 12.dp)) {
                    Text("km", color = SK_INK, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    Text("剩余里程", color = SK_SUB, fontSize = 17.sp)
                }
            }
            Icon(
                Icons.Default.Settings, "设置", tint = SK_INK,
                modifier = Modifier.padding(top = 6.dp).size(32.dp).thTap { onOpen("allctrl") }
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 26.dp).height(16.dp), contentAlignment = Alignment.CenterStart) {
            SkBar(Modifier.fillMaxWidth(), if (oilKnown) (oilUsed / 100f).coerceAtLeast(0.02f) else 0f, SK_BLUE, track = Color(0x66FFFFFF), h = 8.dp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
            Text(if (oilKnown) "$oilUsed%" else "—", color = SK_SUB, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text("已使用", color = SK_SUB, fontSize = 17.sp)
        }
        Spacer(Modifier.height(196.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            SkCircle(Icons.Default.LockOpen, "解锁") { HqControl.send(ctx, "UNLOCK", "LOCK", "解锁") }
            SkCircle(Icons.Default.Lock, "锁车") { HqControl.send(ctx, "LOCK", "LOCK", "锁车") }
            SkCircle(Icons.Default.Lightbulb, "车灯") { HqControl.send(ctx, "OPEN", "LIGHT_FLASH", "闪灯") }
            SkCircle(Icons.Default.Luggage, "后备箱") { HqControl.toggle(ctx, "TRUNK", "后备箱", HqCar.trunkOpen == true) }
            SkCircle(Icons.Default.VolumeUp, "喇叭") { HqControl.send(ctx, "OPEN", "FIND_VEHICLE", "寻车鸣笛") }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkGlass(Modifier.weight(1f).height(148.dp).thTap { onOpen("drive") }, 28.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BatteryFull, null, tint = SK_BLUE, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("电池", color = SK_SUB, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.batteryPct, color = SK_INK, fontSize = 40.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    SkBar(Modifier.fillMaxWidth(), HqCar.batteryFrac, SK_BLUE, track = Color(0x2A000000), h = 6.dp)
                }
            }
            SkGlass(Modifier.weight(1f).height(148.dp).thTap { onOpen("drive") }, 28.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalGasStation, null, tint = SK_SUB, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("续航", color = SK_SUB, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = SK_INK, fontSize = 40.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp)
                        Text(" km", color = SK_SUB, fontSize = 17.sp, modifier = Modifier.padding(bottom = 5.dp, start = 4.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    SkBar(Modifier.fillMaxWidth(), HqCar.rangeFrac, Color(0x706F7F95), track = Color(0x2A000000), h = 6.dp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            SkGlass(Modifier.weight(1f).height(146.dp), 28.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    M2Tile(Icons.Default.Thermostat, if (HqCar.cabinTempText == "—") "—" else HqCar.cabinTempText + "°C", "车内", Modifier.weight(1f)) {
                        onOpen("drive")
                    }
                    Box(Modifier.width(1.dp).height(58.dp).background(Color(0x222A3648)))
                    M2Tile(Icons.Default.Air, HqCar.acStateText, "空调", Modifier.weight(1f)) {
                        HqControl.toggle(ctx, "AC_CONTROL", "空调", HqCar.acOn == true)
                    }
                    Box(Modifier.width(1.dp).height(58.dp).background(Color(0x222A3648)))
                    M2Tile(Icons.Default.Chair, if (HqCar.hostHeat == true) "加热中" else "加热", "座椅", Modifier.weight(1f)) {
                        HqControl.toggle(ctx, "HOSTSEAT_HEAT", "主驾加热", HqCar.hostHeat == true)
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            Box(
                Modifier.size(78.dp).clip(CircleShape).background(Color(0x4DFFFFFF)).border(1.4.dp, Color(0xB3FFFFFF), CircleShape)
                    .thTap { onOpen("allctrl") },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.PowerSettingsNew, "电源", tint = SK_INK, modifier = Modifier.size(32.dp)) }
        }
        Spacer(Modifier.height(150.dp))
    }
}

@Composable
private fun M2Tile(icon: ImageVector, big: String, label: String, mod: Modifier, onClick: (() -> Unit)? = null) {
    Column(if (onClick != null) mod.thTap { onClick() } else mod, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = SK_INK, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(6.dp))
        Text(big, color = SK_INK, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        if (label.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(label, color = SK_SUB, fontSize = 13.sp)
        }
    }
}

/* ============================================================
   sky2 天空·海岸 —— 月/日大字 + 你好旅途愉快 + 海岸车 + 5 圆钮 + 续航/车内环境双卡 + 天气宽卡
   ============================================================ */
@Composable
fun SkyHomeCoast(onOpen: (String) -> Unit) {
    val now = rememberNow()
    val accent = HqThemeState.current.accent
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(skMonth(now), color = SK_INK, fontSize = 80.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
                    Text("月", color = SK_INK, fontSize = 19.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 12.dp, start = 2.dp))
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.padding(bottom = 12.dp).width(1.5.dp).height(60.dp).background(Color(0x552A3648)))
                    Spacer(Modifier.width(12.dp))
                    Text(skDay(now), color = SK_INK, fontSize = 80.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
                    Text("日", color = SK_INK, fontSize = 19.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 12.dp, start = 2.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.padding(bottom = 10.dp)) {
                        Text("你好，", color = SK_INK, fontSize = 20.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium)
                        Text("旅途愉快", color = SK_INK, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("GOOD DRIVE\nA BETTER TOMORROW", color = SK_SUB, fontSize = 9.sp, lineHeight = 13.sp, letterSpacing = 1.6.sp)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.outsideTempText, color = SK_INK, fontSize = 30.sp, fontWeight = FontWeight.Medium)
                    Text("°C", color = SK_INK, fontSize = 16.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(HqWeather.conditionText, color = SK_SUB, fontSize = 15.sp)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (HqWeather.conditionText.contains("晴")) Icons.Default.WbSunny else Icons.Default.Cloud,
                        null, tint = Color(0xFF7F8FA6), modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SkBar(Modifier.padding(horizontal = 26.dp).fillMaxWidth(), HqCar.batteryFrac, accent, track = Color(0x66FFFFFF), h = 4.dp)
        Spacer(Modifier.height(10.dp))
        Text("美好的出行，从每一个清晨开始", color = SK_SUB, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 26.dp))
        Spacer(Modifier.height(196.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 34.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Box(Modifier.width(26.dp).height(1.2.dp).background(Color(0xAA2A3648)))
                Spacer(Modifier.height(6.dp))
                Text("从容前行", color = Color(0xFF26364C), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("  更光明的明天", color = Color(0xFF26364C), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(26.dp).height(1.2.dp).background(Color(0xAA2A3648)))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("驾驭", color = Color(0xFF26364C), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("更美好的明天", color = Color(0xFF26364C), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(26.dp).height(1.2.dp).background(Color(0xAA2A3648)))
            }
        }
        Spacer(Modifier.height(44.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            SkCircle(Icons.Default.Lock, "上锁") { HqControl.lock() }
            SkCircle(Icons.Default.LockOpen, "解锁") { HqControl.unlock() }
            SkCircle(Icons.Default.Luggage, "后备箱") { HqControl.toggleTrunk() }
            SkCircle(Icons.Default.Window, "车窗") { HqControl.toggleWindow() }
            SkCircle(Icons.Default.VolumeUp, "寻车") { HqControl.findCar() }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkGlass(Modifier.weight(1.45f).height(190.dp).thTap { onOpen("drive") }, 28.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Terrain, null, tint = SK_SUB, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("续航里程", color = SK_INK, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("预计剩余 ${HqCar.batteryPct}", color = SK_SUB, fontSize = 14.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = SK_INK, fontSize = 46.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1.2).sp)
                        Text(" km", color = SK_SUB, fontSize = 17.sp, modifier = Modifier.padding(bottom = 8.dp, start = 4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    SkBarGradient(
                        Modifier.fillMaxWidth(), HqCar.rangeFrac,
                        listOf(Color(0xFF3D7DF2), Color(0xFF45C98A)), track = Color(0x33000000), h = 8.dp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FlashOn, null, tint = Color(0xFF3D7DF2), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("当前电量 ${HqCar.batteryPct}", color = SK_INK, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            SkGlass(Modifier.weight(1f).height(190.dp).thTap { onOpen("drive") }, 28.dp) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Eco, null, tint = Color(0xFF3F8F5E), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("车内环境", color = SK_INK, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(HqCar.cabinTempText, color = SK_INK, fontSize = 34.sp, fontWeight = FontWeight.Medium)
                                Text("°C", color = SK_INK, fontSize = 18.sp, modifier = Modifier.padding(bottom = 4.dp))
                            }
                            Text("车内温度", color = SK_SUB, fontSize = 14.sp)
                        }
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0x2E56C271)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Eco, null, tint = Color(0xFF3F9E5E), modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF4CAF6E)))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0x5590A0B5)))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0x5590A0B5)))
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        SkGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp).thTap { onOpen("archive") }, 28.dp) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, null, tint = SK_SUB, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(HqCar.locPillText, color = SK_INK, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("车外 ", color = SK_INK, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                            Text(HqCar.outsideTempText + "°C", color = SK_INK, fontSize = 28.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, null, tint = Color(0xFFF2A93B), modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(HqWeather.conditionText, color = SK_SUB, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0x553D7DF2), Color(0x6645C98A), Color(0x9945C98A))))
                )
            }
        }
        Spacer(Modifier.height(150.dp))
    }
}

/* ============================================================
   sky3 天空·晴空 —— 月/日 大字 + SUNDAY + 智享出行 + 驾享美好胶囊 + 5 圆钮 + 温度/续航/音乐三卡
   ============================================================ */
@Composable
fun SkyHomeClear(onOpen: (String) -> Unit) {
    val now = rememberNow()
    val accent = HqThemeState.current.accent
    val weekday = now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.US).uppercase(Locale.US)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(skMonth(now), color = SK_INK, fontSize = 84.sp, fontWeight = FontWeight.Light, letterSpacing = (-4).sp)
                    Text(" / ${skDay(now)}", color = SK_INK, fontSize = 42.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(bottom = 12.dp))
                }
                Spacer(Modifier.height(2.dp))
                Text(weekday.chunked(1).joinToString(" "), color = SK_INK, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp, modifier = Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(14.dp))
                SkBar(Modifier.padding(start = 4.dp).width(196.dp), HqCar.batteryFrac, accent, track = Color(0x66FFFFFF), h = 5.dp)
            }
            SkPill(Modifier.padding(top = 4.dp)) {
                Icon(Icons.Default.Flag, null, tint = Color(0xFF36465F), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("驾享美好", color = SK_INK, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("智享出行", color = SK_INK, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(8.dp))
                Text("让每一段旅程 · 都更从容", color = Color(0xFF283547), fontSize = 18.sp, fontWeight = FontWeight.Medium)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("MORE\nTHAN\nA DRIVE\nA BETTER LIFE", color = Color(0xFF4B5D76), fontSize = 11.sp, lineHeight = 17.sp, letterSpacing = 2.sp, textAlign = TextAlign.End)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.width(44.dp).height(1.5.dp).background(Color(0x883A4A63)))
            }
        }
        Spacer(Modifier.height(286.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            SkCircle(Icons.Default.LockOpen, "解锁") { HqControl.unlock() }
            SkCircle(Icons.Default.Lock, "锁车") { HqControl.lock() }
            SkCircle(Icons.Default.Luggage, "后备箱") { HqControl.toggleTrunk() }
            SkCircle(Icons.Default.Lightbulb, "车灯") { HqControl.flash() }
            SkCircle(Icons.Default.MoreHoriz, "更多") { onOpen("allctrl") }
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkGlass(Modifier.weight(1f).height(196.dp).thTap { onOpen("drive") }, 26.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Icon(Icons.Default.Thermostat, null, tint = SK_INK, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.cabinTempText, color = SK_INK, fontSize = 38.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp)
                        Text("°C", color = SK_INK, fontSize = 20.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("车内温度", color = SK_SUB, fontSize = 15.sp)
                }
            }
            SkGlass(Modifier.weight(1f).height(196.dp).thTap { onOpen("drive") }, 26.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Icon(Icons.Default.BatteryFull, null, tint = SK_INK, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = SK_INK, fontSize = 38.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp)
                        Text(" km", color = SK_SUB, fontSize = 17.sp, modifier = Modifier.padding(bottom = 5.dp, start = 4.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("续航里程", color = SK_SUB, fontSize = 15.sp)
                    Spacer(Modifier.height(10.dp))
                    SkBar(Modifier.fillMaxWidth(), HqCar.rangeFrac, Color(0xFF4C86E8), track = Color(0x2E000000), h = 5.dp)
                }
            }
            SkGlass(Modifier.weight(1f).height(196.dp).thTap { onOpen("drive") }, 26.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Settings, null, tint = SK_INK, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("胎压", color = SK_SUB, fontSize = 14.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.tireText, color = SK_INK, fontSize = 38.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp)
                        Text(" ${HqCar.tireUnit}", color = SK_SUB, fontSize = 17.sp, modifier = Modifier.padding(bottom = 5.dp, start = 2.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("轮胎气压", color = SK_SUB, fontSize = 15.sp)
                    Spacer(Modifier.height(10.dp))
                    SkBar(Modifier.fillMaxWidth(), HqCar.tireFrac, Color(0xFF4C86E8), track = Color(0x2E000000), h = 5.dp)
                }
            }
        }
        Spacer(Modifier.height(150.dp))
    }
}

/* ============================================================
   sky4 天空·暮色 —— 86% 旅途续航 + 进度光点 + 山河自在徽章 + 5 圆钮 + 风景模式 / 电量管理双卡
   ============================================================ */
@Composable
fun SkyHomeDusk(onOpen: (String) -> Unit) {
    val accent = HqThemeState.current.accent
    val bg = rememberThemeImage("bg", "sky4")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(HqCar.batteryPct, color = SK_INK, fontSize = 78.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
                    Spacer(Modifier.width(10.dp))
                    Text("旅途续航", color = SK_INK, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 12.dp))
                }
                Text("剩余电量 ·", color = SK_SUB, fontSize = 17.sp, letterSpacing = 2.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("旗·智行之", color = SK_INK, fontSize = 25.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Text("DRIVE A\nBRIGHTER LIFE ✦", color = Color(0xFF4E5869), fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.5.sp, textAlign = TextAlign.End)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 26.dp).height(14.dp), contentAlignment = Alignment.CenterStart) {
            SkBar(Modifier.fillMaxWidth(), HqCar.batteryFrac, accent, track = Color(0x66FFFFFF), h = 3.dp)
            Box(Modifier.size(13.dp).clip(CircleShape).background(Color.White).border(2.2.dp, accent, CircleShape))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
            Spacer(Modifier.weight(1f))
            Text("向更好的风景出发 ✦", color = SK_INK, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("暮色里\n仍是\n远方", color = Color(0xFF2C3445), fontSize = 21.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.width(30.dp).height(1.2.dp).background(Color(0xAA2C3445)))
                Spacer(Modifier.height(8.dp))
                Text("A MORE\nBEAUTIFUL TOMORROW", color = Color(0xFF454F61), fontSize = 11.sp, lineHeight = 17.sp, letterSpacing = 1.8.sp)
            }
            SkGlass(Modifier.size(104.dp), 52.dp) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.Terrain, null, tint = accent, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("山河", color = SK_INK, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("自在", color = SK_INK, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(198.dp))
        Column(Modifier.fillMaxWidth().padding(end = 44.dp), horizontalAlignment = Alignment.End) {
            Text("与世界\n温柔相遇", color = Color(0xFF2C3445), fontSize = 17.sp, lineHeight = 24.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, textAlign = TextAlign.End)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.width(60.dp).height(1.2.dp).background(Color(0x882C3445)))
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            SkCircle(Icons.Default.Lock, "上锁") { HqControl.lock() }
            SkCircle(Icons.Default.LockOpen, "解锁") { HqControl.unlock() }
            SkCircle(Icons.Default.Lightbulb, "车灯") { HqControl.flash() }
            SkCircle(Icons.Default.AcUnit, "空调") { HqControl.toggleAc() }
            SkCircle(Icons.Default.VolumeUp, "媒体") { onOpen("allctrl") }
        }
        Spacer(Modifier.height(10.dp))
        Text("每一程，都有更好的风景", color = SK_SUB, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkGlass(Modifier.weight(1f).height(322.dp).thTap { onOpen("drive") }, 28.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkIconBadge(Icons.Default.Terrain)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("风景模式", color = SK_INK, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                            Text("把旅途，开进风景里", color = SK_SUB, fontSize = 14.sp)
                        }
                        Icon(Icons.Default.KeyboardArrowRight, null, tint = SK_INK, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)).thTap { onOpen("drive") }) {
                        if (bg != null) Image(bg, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0x77141A24)))))
                        Row(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("出发，去看下一站山河", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
            SkGlass(Modifier.weight(1f).height(322.dp).thTap { onOpen("drive") }, 28.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkIconBadge(Icons.Default.DirectionsCar)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("电量管理", color = SK_INK, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                            Text("让每一次出发都更安心", color = SK_SUB, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val battLabel = when { HqCar.batteryPct == "—" -> "电量"; HqCar.batteryInt >= 60 -> "电量充足"; HqCar.batteryInt >= 20 -> "电量正常"; else -> "电量偏低" }
                        THRing(Modifier, HqCar.batteryFrac, HqCar.batteryPct, battLabel, color = Color(0xFFE86C9A), ringSize = 96.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            DuskRow(Icons.Default.BatteryFull, HqCar.rangeText + " km", "续航里程")
                            DuskRow(Icons.Default.Thermostat, HqCar.acStateText, "空调状态")
                            DuskRow(Icons.Default.Thermostat, HqCar.cabinTempText + "°C", "车内温度")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(18.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFF4C3CE), Color(0xFFE79AB2)))).thTap { onOpen("allctrl") }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("舒适，\n是一路的温柔", color = Color(0xFF5A2733), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.KeyboardArrowRight, null, tint = Color(0xFF5A2733), modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(150.dp))
    }
}

@Composable
private fun DuskRow(icon: ImageVector, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = SK_INK, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(6.dp))
        Text(value, color = SK_INK, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(5.dp))
        Text(label, color = SK_SUB, fontSize = 13.sp)
    }
}

/* ============================================================
   mist 天空·晨雾 —— 早安大字 + 天气胶囊 + 巨钟 + 三数据 + 5 圆钮（锁车高亮）+ 温度/油量双卡 + 出发条
   ============================================================ */
@Composable
fun SkyHomeMist(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val accent = HqThemeState.current.accent
    val bg = rememberThemeImage("bg", "mist")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("早上好", color = Color(0xFF1E2B40), fontSize = 34.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, letterSpacing = 3.sp)
                Text("一路光明", color = Color(0xFF1E2B40), fontSize = 42.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, letterSpacing = 3.sp)
                Spacer(Modifier.height(8.dp))
                Text("Good Morning\nA Brighter Journey", color = Color(0xFF4C5D77), fontSize = 16.sp, fontFamily = FontFamily.Serif, lineHeight = 24.sp, letterSpacing = 1.2.sp)
            }
            SkGlass(Modifier.padding(top = 10.dp), 34.dp, alpha = 0.42f) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Cloud, null, tint = Color(0xFF3F8FE8), modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(HqCar.outsideTempText, color = SK_INK, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                            Text("°C", color = SK_INK, fontSize = 14.sp, modifier = Modifier.padding(bottom = 3.dp))
                        }
                        Text(HqWeather.conditionText, color = SK_SUB, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF2B3B55)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(hqHM(now), color = Color(0xFF1B2A42), fontSize = 94.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
            Spacer(Modifier.width(16.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.WbSunny, null, tint = Color(0xFFF29B38), modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(4.dp))
                Text("清晨的光", color = Color(0xFF2A3850), fontSize = 17.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 26.dp).height(16.dp), contentAlignment = Alignment.CenterStart) {
            SkBar(Modifier.fillMaxWidth(), HqCar.batteryFrac, accent, track = Color(0x66FFFFFF), h = 4.dp)
            Box(Modifier.padding(start = 128.dp).size(15.dp).clip(CircleShape).background(accent).border(2.dp, Color.White, CircleShape))
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).thTap { onOpen("drive") }, horizontalArrangement = Arrangement.SpaceEvenly) {
            MistStat(if (HqCar.cabinTempText == "—") "—" else HqCar.cabinTempText + "°C", "车内温度")
            MistStat(HqCar.oilPctPct, "剩余油量")
            MistStat(HqCar.rangeText + " km", "续航里程")
        }
        Spacer(Modifier.height(238.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            SkCircle(Icons.Default.Lock, "锁车", active = HqCar.locked == true) { HqControl.send(ctx, "LOCK", "LOCK", "锁车") }
            SkCircle(Icons.Default.LockOpen, "解锁") { HqControl.send(ctx, "UNLOCK", "LOCK", "解锁") }
            SkCircle(Icons.Default.Lightbulb, "车灯") { HqControl.flash() }
            SkCircle(Icons.Default.AcUnit, "空调") { HqControl.toggleAc() }
            SkCircle(Icons.Default.Luggage, "后备箱") { HqControl.toggleTrunk() }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkGlass(Modifier.weight(1f).height(156.dp).thTap { onOpen("drive") }, 26.dp) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkIconBadge(Icons.Default.Thermostat, 54.dp, tint = accent, bg = Color(0x553F8FE8))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("车内温度", color = SK_SUB, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(HqCar.cabinTempText, color = Color(0xFF1B2A42), fontSize = 38.sp, fontWeight = FontWeight.SemiBold)
                                Text("°C", color = Color(0xFF1B2A42), fontSize = 19.sp, modifier = Modifier.padding(bottom = 4.dp))
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row {
                        Text("自动", color = SK_SUB, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text("车外 ${HqWeather.conditionText} ${HqWeather.tempText}°C", color = SK_SUB, fontSize = 13.sp)
                    }
                }
            }
            SkGlass(Modifier.weight(1f).height(156.dp).thTap { onOpen("drive") }, 26.dp) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkIconBadge(Icons.Default.LocalGasStation, 54.dp, tint = accent, bg = Color(0x553F8FE8))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("剩余油量", color = SK_SUB, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            Text(HqCar.oilPctPct, color = Color(0xFF1B2A42), fontSize = 38.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    SkBar(Modifier.fillMaxWidth(), HqCar.oilPctFrac, Color(0xFF3F6FD8), track = Color(0x2A000000), h = 6.dp)
                    Spacer(Modifier.height(8.dp))
                    Text("约 ${HqCar.rangeText} km 续航", color = SK_SUB, fontSize = 15.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        SkGlass(Modifier.fillMaxWidth().padding(horizontal = 20.dp).thTap { onOpen("drive") }, 28.dp) {
            Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(66.dp).clip(RoundedCornerShape(14.dp))) {
                    if (bg != null) Image(bg, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("出发，去看更大的世界", color = Color(0xFF1B2A42), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("每一段路，都是新的风景", color = SK_SUB, fontSize = 14.sp)
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color(0x4DFFFFFF)).border(1.2.dp, Color(0xB3FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.KeyboardArrowRight, null, tint = SK_INK, modifier = Modifier.size(24.dp)) }
            }
        }
        Spacer(Modifier.height(150.dp))
    }
}

@Composable
private fun MistStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color(0xFF1B2A42), fontSize = 29.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(label, color = SK_SUB, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/* ============================================================
   snow 雪原 —— 月/日 + 位置天气 + 红旗标语 + 7 圆钮（中央已上锁放大）+ 续航/空调双卡 + 雪湖横幅
   ============================================================ */
@Composable
fun SkyHomeSnow(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val accent = HqThemeState.current.accent
    val bg = rememberThemeImage("bg", "snow")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(skMonth(now), color = SK_INK, fontSize = 60.sp, fontWeight = FontWeight.Normal, letterSpacing = (-1).sp)
                Text(" / ${skDay(now)}", color = SK_SUB, fontSize = 24.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            Row(Modifier.thTap { onOpen("drive") }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, null, tint = SK_INK, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("${HqCar.locPillText}  ${HqWeather.conditionText} ${HqWeather.tempText}°C", color = SK_INK, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Icon(Icons.Default.KeyboardArrowRight, null, tint = SK_SUB, modifier = Modifier.size(20.dp))
            }
        }
        SkBar(Modifier.padding(horizontal = 26.dp).fillMaxWidth(), HqCar.batteryFrac, accent, track = Color(0x55FFFFFF), h = 3.dp)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.padding(horizontal = 26.dp)) {
            Text("开启温暖的出行", color = Color(0xFF43536A), fontSize = 18.sp)
            Text("A WARM DRIVE AHEAD", color = Color(0xFF5E6E84), fontSize = 12.sp, letterSpacing = 2.sp)
        }
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.width(22.dp).height(40.dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 11.dp, bottomEnd = 11.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFE0322F), Color(0xFFB1121B))))
                )
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text("红旗", color = Color(0xFF161C26), fontSize = 26.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                    Text("H O N G Q I", color = Color(0xFF4D4D4D), fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("驭见更辽阔的远方", color = SK_INK, fontSize = 40.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, letterSpacing = 3.sp)
            Spacer(Modifier.height(6.dp))
            Text("与世界，保持热爱", color = SK_SUB, fontSize = 18.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.width(48.dp).height(1.2.dp).background(Color(0x883B4A5E)))
        }
        Spacer(Modifier.height(164.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceEvenly) {
            SkCircle(Icons.Default.LockOpen, "解锁", size = 46.dp, iconSize = 20.dp, labelSize = 13) { HqControl.unlock() }
            SkCircle(Icons.Default.Lock, "上锁", size = 46.dp, iconSize = 20.dp, labelSize = 13) { onOpen("allctrl") }
            SkCircle(Icons.Default.Luggage, "后备箱", size = 46.dp, iconSize = 20.dp, labelSize = 13) { HqControl.toggleTrunk() }
            val lockedState = HqCar.locked
            SkCircle(
                if (lockedState == false) Icons.Default.LockOpen else Icons.Default.Lock,
                if (lockedState == true) "已上锁" else if (lockedState == false) "已解锁" else "车锁",
                size = 82.dp, iconSize = 34.dp, labelSize = 15
            ) { onOpen("allctrl") }
            SkCircle(Icons.Default.Lightbulb, "车灯", size = 46.dp, iconSize = 20.dp, labelSize = 13) { HqControl.flash() }
            SkCircle(Icons.Default.VolumeUp, "鸣笛", size = 46.dp, iconSize = 20.dp, labelSize = 13) { HqControl.findCar() }
            SkCircle(Icons.Default.AcUnit, "空调", size = 46.dp, iconSize = 20.dp, labelSize = 13) { HqControl.toggleAc() }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkGlass(Modifier.weight(1f).height(174.dp).thTap { onOpen("drive") }, 26.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("续航", color = SK_SUB, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.FlashOn, null, tint = SK_SUB, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = SK_INK, fontSize = 40.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp)
                        Text(" km", color = SK_SUB, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp, start = 4.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkBar(Modifier.weight(1f), HqCar.batteryFrac, accent, track = Color(0x2A000000), h = 5.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(HqCar.batteryPct, color = SK_INK, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Text("剩余电量", color = SK_SUB, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("车外 ${HqWeather.conditionText} ${HqWeather.tempText}°C", color = SK_SUB, fontSize = 13.sp)
                    }
                }
            }
            SkGlass(Modifier.weight(1f).height(174.dp).thTap { onOpen("allctrl") }, 26.dp) {
                Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("空调", color = SK_SUB, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(10.dp))
                        Text(if (HqCar.cabinTempText == "—") "—" else HqCar.cabinTempText + "°C", color = SK_INK, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.Air, null, tint = SK_SUB, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        SnowBtn(Icons.Default.AcUnit) { HqControl.toggleAc() }
                        SnowBtn(Icons.Default.Air) { onOpen("allctrl") }
                        SnowBtn(Icons.Default.Chair) { HqControl.toggle(ctx, "HOSTSEAT_HEAT", "主驾加热", HqCar.hostHeat == true) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Text("自动", color = SK_SUB, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("车内 ${if (HqCar.cabinTempText == "—") "—" else HqCar.cabinTempText + "°C"}", color = SK_SUB, fontSize = 14.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(118.dp).clip(RoundedCornerShape(26.dp)).thTap { onOpen("drive") }) {
            if (bg != null) Image(bg, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Color(0x2EFFFFFF)))
            Column(Modifier.align(Alignment.CenterStart).padding(start = 26.dp)) {
                Text("向更美的出发", color = Color(0xFF16202E), fontSize = 30.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("BEYOND THE HORIZON", color = Color(0xFF44546A), fontSize = 10.sp, letterSpacing = 3.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        Spacer(Modifier.height(150.dp))
    }
}

@Composable
private fun SnowBtn(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color(0x59FFFFFF)).border(1.dp, Color(0xB3FFFFFF), CircleShape).thTap { onClick() },
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Color(0xFF1D2735), modifier = Modifier.size(22.dp)) }
}