package com.hqzl.car

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/* ============================================================
   红旗LINK 11.0 · 曜石展厅 · 交互版
   四个真实可玩交互（不是静态排版）：
   ① 顶部指标轮播 —— 点数字切换 里程/油量/胎压/温度，带过渡
   ② 舞台像旋钮 —— 左右拖拽跟手滑卡，底部金色游标连续跟随
   ③ 锁滑块真拖拽 —— 跟手拖动，过阈值解锁，否则回弹
   ④ 快捷控件长按 → 径向菜单从控件中心向外扩散，点选即执行
   ============================================================ */

/* ---------- 主题色（跟随主题商店当前主题） ---------- */
internal val Bg0: Color @Composable get() = HqThemeState.current.palette.bg0
internal val Bg1: Color @Composable get() = HqThemeState.current.palette.bg1
internal val Card: Color @Composable get() = HqThemeState.current.palette.card
internal val CardLine: Color @Composable get() = HqThemeState.current.palette.cardLine
internal val Chip: Color @Composable get() = HqThemeState.current.palette.chip
internal val Track: Color @Composable get() = HqThemeState.current.palette.track
internal val PillOn: Color @Composable get() = HqThemeState.current.palette.pillOn
internal val PillOnInk: Color @Composable get() = HqThemeState.current.palette.pillOnInk
internal val Ink: Color @Composable get() = HqThemeState.current.palette.ink
internal val Ink2: Color @Composable get() = HqThemeState.current.palette.ink2
internal val Ink3: Color @Composable get() = HqThemeState.current.palette.ink3
internal val Gold: Color @Composable get() = HqThemeState.current.palette.gold
internal val Gold2: Color @Composable get() = HqThemeState.current.palette.gold2
internal val Hair: Color @Composable get() = HqThemeState.current.palette.hair
internal val Red = Color(0xFFC8102E)
internal val Green = Color(0xFF34C759)

class ComposeMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!HqIntegrity.isOfficial(applicationContext) || !RustAppCore.verifyOfficialSigner(applicationContext)) {
            window.statusBarColor = android.graphics.Color.parseColor("#1F1113")
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
            setContent { HqTamperBlockScreen { finishAndRemoveTask() } }
            return
        }
        setContent { HqRootGate() }
    }

    override fun onResume() {
        super.onResume()
        try {
            HqUpdate.onResume(applicationContext)
            HqHistoryUpdate.onResume(applicationContext)
        } catch (ignored: Exception) {
        }
    }

    override fun onPause() {
        HqUpdate.onPause()
        super.onPause()
    }


}

@Composable
fun rememberAsset(path: String): ImageBitmap? {
    val ctx = LocalContext.current
    return remember(path) {
        try {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap() }
        } catch (e: Exception) {
            null
        }
    }
}

@Composable
fun ObsidianBg(theme: HqTheme = HqThemeState.current) {
    val palette = theme.palette
    val wall = rememberThemeImage("bg", theme.id)
    Box(Modifier.fillMaxSize()) {
        if (wall != null) {
            Image(wall, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(palette.bg1, palette.bg0))))
        }
        Box(Modifier.fillMaxSize().background(palette.wallpaperScrim))
        Box(
            Modifier.fillMaxWidth().height(260.dp).background(
                Brush.verticalGradient(
                    listOf(palette.topScrim, Color.Transparent)
                )
            )
        )
    }
}

@Composable
fun CardPanel(modifier: Modifier = Modifier, radius: Dp = 22.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier

            .clip(shape).background(Card).border(1.dp, CardLine, shape),
        content = content
    )
}

@Composable
fun StudioPanel(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.shadow(24.dp, shape, clip = false, ambientColor = Color(0x80000000), spotColor = Color(0x80000000))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFAFBFC), Color(0xFFE8EBF0)))),
        content = content
    )
}

@Composable
fun GoldRule(modifier: Modifier = Modifier) {
    Box(modifier.height(2.dp).width(26.dp).background(Gold, RoundedCornerShape(1.dp)))
}

@Composable
fun StatusChip(text: String, color: Color) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Chip).border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
    }
}

@Composable
fun RoundIcon(icon: ImageVector, tint: Color, onClick: () -> Unit = {}) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Card).border(1.dp, CardLine, CircleShape).thTap { onClick() },
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp)) }
}

@Composable
fun HairDiv() {
    Box(Modifier.width(1.dp).height(30.dp).background(Hair))
}

/* ================= 径向菜单数据 ================= */
data class RadialState(val index: Int, val center: Offset)

private val radialSets: List<List<Pair<String, ImageVector>>> = listOf(
    listOf("闪灯" to Icons.Default.FlashOn, "鸣笛" to Icons.Default.NotificationsActive, "双闪" to Icons.Default.Warning, "定位" to Icons.Default.LocationOn),
    listOf("近光" to Icons.Default.Lightbulb, "远光" to Icons.Default.Highlight, "示廓" to Icons.Default.WbTwilight, "关闭" to Icons.Default.PowerSettingsNew),
    listOf("开启" to Icons.Default.LockOpen, "关闭" to Icons.Default.Lock, "暂停" to Icons.Default.Pause, "照明" to Icons.Default.Lightbulb),
    listOf("制冷" to Icons.Default.AcUnit, "制热" to Icons.Default.Whatshot, "除雾" to Icons.Default.Air, "通风" to Icons.Default.Air),
    listOf("主驾" to Icons.Default.Person, "副驾" to Icons.Default.PersonOutline, "后排" to Icons.Default.Groups, "天窗" to Icons.Default.Star)
)

private val quickLabels = listOf("寻车", "闪灯", "后备箱", "空调", "车窗")

/* ================= ① 指标轮播 ================= */
private data class Metric(val label: String, val value: String, val unit: String, val hint: String)

private fun buildMetrics(): List<Metric> = listOf(
    Metric("总里程", HqCar.mileageText, "km", if (HqAccount.loggedIn) "实时车况数据" else "上次保养 2026-06-12"),
    Metric("剩余油量", HqCar.oilDisplayValue, HqCar.oilComboUnit, "续航约 ${HqCar.rangeKm}"),
    Metric("胎压", HqCar.tireText, HqCar.tireUnit, if (HqAccount.loggedIn) "四轮平均胎压" else "四轮正常"),
    Metric("车外温度", HqCar.tempText, "℃", if (HqCar.tempText == "—") "官方未上报" else "实时车外温度")
)

@Composable
fun MetricCarousel(onThemes: () -> Unit = {}) {
    val metrics = buildMetrics()
    var idx by remember { mutableStateOf(0) }
    val safeIdx = idx.coerceIn(0, metrics.lastIndex)
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(HqCar.seriesShort, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
            Spacer(Modifier.width(10.dp))
            GoldRule()
            Spacer(Modifier.weight(1f))
            RoundIcon(Icons.Default.Palette, Gold, onThemes)
        }
        Spacer(Modifier.height(16.dp))
        Crossfade(targetState = safeIdx, label = "metric") { i ->
            val mm = metrics[i.coerceIn(0, metrics.lastIndex)]
            Column(Modifier.fillMaxWidth().thTap { idx = (idx + 1) % metrics.size }) {
                Text(mm.label, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(mm.value, color = Ink, fontSize = 54.sp, fontWeight = FontWeight.Black, letterSpacing = (-2.5).sp)
                    Spacer(Modifier.width(8.dp))
                    Text(mm.unit, color = Ink2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(mm.hint, color = Ink3, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            metrics.indices.forEach { i ->
                Box(
                    Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (i == idx) Gold else Track)
                        .thTap { idx = i }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("点击数字切换指标", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

/** One writer for the pointer stream, one cancellable writer for a settle animation. */
private class CarouselMotion {
    var offset by mutableFloatStateOf(0f)
        private set
    var distance = 0f
        private set
    private var animation: Job? = null

    fun begin() {
        stop()
        distance = 0f
    }

    fun drag(delta: Float) {
        val nextOffset = offset + delta
        val nextDistance = distance + delta
        if (nextOffset.isFinite() && nextDistance.isFinite()) {
            offset = nextOffset
            distance = nextDistance
        }
    }

    fun stop() {
        animation?.cancel()
        animation = null
    }

    fun settle(scope: CoroutineScope, start: Float, millis: Int) {
        stop()
        offset = start
        if (start == 0f) return
        animation = scope.launch {
            animate(start, 0f, animationSpec = tween(millis)) { value, _ -> offset = value }
        }
    }
}

/* ================= ② 旋钮舞台（三卡跟手横滑） ================= */
@Composable
fun DialStage(onOpen: (String) -> Unit) {
    var card by remember { mutableIntStateOf(0) }
    val labels = remember { listOf("整车", "车门", "俯视") }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val peek = 30.dp
            val pageW = if (maxWidth.value.isFinite()) (maxWidth.value - peek.value).coerceAtLeast(0f).dp else 0.dp
            val pageWpx = with(density) { pageW.toPx() }
            val motion = remember(pageWpx) { CarouselMotion() }
            DisposableEffect(motion) { onDispose { motion.stop() } }
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().height(352.dp).clip(RoundedCornerShape(26.dp)).pointerInput(motion) {
                        if (pageWpx <= 0f || !pageWpx.isFinite()) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = { motion.begin() },
                            onDragEnd = {
                                val settle = CarouselPolicy.settle(card, labels.size, pageWpx, motion.distance, motion.offset)
                                // Both state changes are synchronous; no frame uses the new card with the old offset.
                                card = settle.page
                                motion.settle(scope, settle.offset, 300)
                            },
                            onDragCancel = { motion.settle(scope, motion.offset, 220) },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                motion.drag(dragAmount)
                            }
                        )
                    }
                ) {
                    Row(
                        Modifier.offset { IntOffset((-(card * pageWpx) + motion.offset).roundToInt(), 0) }
                            // The window clips the strip; every page still receives its full width.
                            .wrapContentWidth(Alignment.Start, unbounded = true)
                    ) {
                        Box(Modifier.width(pageW)) { StageA(onOpen) }
                        Box(Modifier.width(pageW)) { StageB() }
                        Box(Modifier.width(pageW)) { StageC() }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // 游标轨道
                val pos = if (pageWpx > 0f) (card - motion.offset / pageWpx).coerceIn(0f, labels.lastIndex.toFloat()) else card.toFloat()
                val trackC = Track
                val goldC = Gold
                Canvas(Modifier.fillMaxWidth().height(18.dp)) {
                    val w = size.width
                    val y = size.height / 2f
                    drawLine(trackC, Offset(0f, y), Offset(w, y), strokeWidth = 2.dp.toPx())
                    for (i in labels.indices) {
                        val x = w * i / labels.lastIndex
                        drawCircle(Color(0xFF3A3D48), radius = 3.dp.toPx(), center = Offset(x, y))
                    }
                    drawCircle(goldC, radius = 5.dp.toPx(), center = Offset(w * pos / labels.lastIndex, y))
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(labels[card], color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                    Spacer(Modifier.weight(1f))
                    Text("左右拖拽切换", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun StageA(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(HqCar.carName, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(2.dp))
                Text(HqCar.modelLine, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            StatusChip(HqCar.onlineShort, if (HqCar.onlineColorGreen) Green else Ink3)
        }
        Spacer(Modifier.height(10.dp))
        StudioPanel(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(206.dp), contentAlignment = Alignment.Center) {
                if (car != null) Image(bitmap = car, contentDescription = null, modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp), contentScale = ContentScale.Fit)
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(46.dp).background(Brush.verticalGradient(listOf(Color(0x00E8EBF0), Color(0x99E8EBF0)))))
        }
        Spacer(Modifier.height(10.dp))
        CardPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().thTap { onOpen("drive") }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                StatUnit(Modifier.weight(1f), "胎压", HqCar.tireText, HqCar.tireUnit)
                HairDiv()
                StatUnit(Modifier.weight(1f), "油量", HqCar.oilDisplayValue, HqCar.oilComboUnit)
                HairDiv()
                StatUnit(Modifier.weight(1f), "车况", HqCar.carHealth, "")
            }
        }
    }
}

@Composable
fun StatUnit(mod: Modifier, label: String, value: String, unit: String) {
    Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = if (value == "正常") Green else Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(3.dp))
                Text(unit, color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun StageB() {
    val door = rememberAsset("native/door.jpg")
    val names = listOf("左前门", "右前门", "左后门", "右后门", "后备箱")
    var on by remember { mutableStateOf(setOf<String>()) }
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(HqCar.carName, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(2.dp))
                Text("2.5D 车门状态", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            StatusChip(if (on.isEmpty()) "全部关闭" else "${on.size} 处开启", if (on.isEmpty()) Green else Gold)
        }
        Spacer(Modifier.height(10.dp))
        StudioPanel(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(176.dp), contentAlignment = Alignment.Center) {
                if (door != null) Image(bitmap = door, contentDescription = null, modifier = Modifier.fillMaxWidth().padding(6.dp), contentScale = ContentScale.Fit)
            }
        }
        Spacer(Modifier.height(10.dp))
        CardPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                names.forEach { n ->
                    val lit = on.contains(n)
                    Column(Modifier.thTap { on = if (lit) on - n else on + n }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape)
                                .then(if (lit) Modifier.background(PillOn) else Modifier.background(Chip))
                                .border(1.dp, if (lit) Color.Transparent else CardLine, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Icon(if (n == "后备箱") Icons.Default.Luggage else Icons.Default.MeetingRoom, n, tint = if (lit) PillOnInk else Ink2, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.height(7.dp))
                        Text(n, color = if (lit) Gold else Ink3, fontSize = 11.sp, fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
fun StageC() {
    val top = rememberAsset("www/img/car_top.png")
    val nodes = listOf("已锁车", "左前", "右前", "左后", "右后", "尾箱")
    var sel by remember { mutableStateOf(-1) }
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(HqCar.carName, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(2.dp))
                Text("俯视车况", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            StatusChip("全景监控", Gold)
        }
        Spacer(Modifier.height(10.dp))
        StudioPanel(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(176.dp), contentAlignment = Alignment.Center) {
                if (top != null) Image(bitmap = top, contentDescription = null, modifier = Modifier.fillMaxHeight(0.88f).fillMaxWidth(0.32f), contentScale = ContentScale.Fit)
            }
        }
        Spacer(Modifier.height(10.dp))
        CardPanel(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                nodes.forEachIndexed { i, n ->
                    val lit = sel == i
                    Column(Modifier.thTap { sel = if (lit) -1 else i }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape)
                                .then(if (lit) Modifier.background(PillOn) else Modifier.background(Chip))
                                .border(1.dp, if (lit) Color.Transparent else CardLine, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Lock, n, tint = if (lit) PillOnInk else Ink2, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.height(7.dp))
                        Text(n, color = if (lit) Gold else Ink3, fontSize = 11.sp, fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/* ================= ③ 真拖拽锁滑块 ================= */
@Composable
fun LockSlider(locked: Boolean?, onToggle: () -> Unit) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    val known = locked != null
    val knobBrush = if (known) Brush.linearGradient(listOf(Color(0xFFE02844), Red)) else Brush.linearGradient(listOf(Color(0xFF9AA1AD), Color(0xFF7C8492)))
    val arrowColor = Gold
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val knob = 46.dp
        val maxPx = with(density) { (maxWidth - knob - 16.dp).toPx() }
        Box(
            Modifier.fillMaxWidth().height(62.dp)

                .clip(RoundedCornerShape(31.dp))
                .background(Card)
                .border(1.dp, CardLine, RoundedCornerShape(31.dp))
        ) {
            // 轨道高光：随拖动点亮
            Box(
                Modifier.fillMaxHeight().width(with(density) { (x.value + knob.toPx()).toDp() })
                    .background(Brush.horizontalGradient(listOf(Color(0x00C8102E), Color(0x33C8102E))))
            )
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when (locked) { true -> "车辆已闭锁"; false -> "车辆已解锁"; null -> "车锁状态未上报" }, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Text(when (locked) { true -> "向右拖动解锁"; false -> "向右拖动闭锁"; null -> "登录后同步车况" }, color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            if (known) Text("›››", color = arrowColor, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 14.dp))
            Box(
                Modifier
                    .offset { IntOffset(x.value.roundToInt(), 0) }
                    .padding(8.dp)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(knobBrush)
                    .pointerInput(locked) {
                        if (locked == null) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (x.value > maxPx * 0.62f) onToggle()
                                    x.animateTo(0f, tween(320))
                                }
                            },
                            onDragCancel = { scope.launch { x.animateTo(0f, tween(240)) } },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch { x.snapTo((x.value + dragAmount).coerceIn(0f, maxPx)) }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(when (locked) { true -> Icons.Default.Lock; false -> Icons.Default.LockOpen; null -> Icons.Default.Lock }, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/* ================= ④ 快捷控件（长按出径向菜单） ================= */
@Composable
fun QuickRow(onRadial: (Int, Offset) -> Unit, onMore: () -> Unit) {
    val icons = listOf(Icons.Default.NotificationsActive, Icons.Default.FlashOn, Icons.Default.Luggage, Icons.Default.AcUnit, Icons.Default.Tune)
    var active by remember { mutableStateOf(-1) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        quickLabels.forEachIndexed { i, label ->
            var center by remember { mutableStateOf(Offset.Zero) }
            Column(
                Modifier.weight(1f)
                    .onGloballyPositioned { center = it.boundsInRoot().center }
                    .pointerInput(i) {
                        detectTapGestures(
                            onTap = { active = if (active == i) -1 else i },
                            onLongPress = { onRadial(i, center) }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(56.dp)

                        .clip(CircleShape)
                        .then(if (active == i) Modifier.background(PillOn) else Modifier.background(Chip))
                        .border(1.dp, if (active == i) Color.Transparent else CardLine, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(icons[i], label, tint = if (active == i) PillOnInk else Ink, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.height(8.dp))
                Text(label, color = if (active == i) Gold else Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
            }
        }
        Column(
            Modifier.weight(1f).thTap { onMore() },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(56.dp)

                    .clip(CircleShape).background(Chip).border(1.dp, CardLine, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MoreHoriz, "全部", tint = Gold, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text("全部", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
        }
    }
}

@Composable
fun RadialMenu(state: RadialState, onDismiss: () -> Unit, onPick: () -> Unit) {
    val items = radialSets[state.index]
    val density = LocalDensity.current
    val p by animateFloatAsState(targetValue = 1f, animationSpec = tween(260), label = "radial")
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0xB3000000)).pointerInput(Unit) {
            detectTapGestures { onDismiss() }
        }
    ) {
        val wPx = with(density) { maxWidth.toPx() }
        val margin = with(density) { 130.dp.toPx() }
        val cx = state.center.x.coerceIn(margin, (wPx - margin).coerceAtLeast(margin))
        val cy = state.center.y
        // 中心标签
        Column(
            Modifier.offset {
                val r = 74.dp.toPx()
                IntOffset((cx - 40.dp.toPx()).roundToInt(), (cy - 40.dp.toPx()).roundToInt())
            }.size(80.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Gold, Gold2))),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(quickLabels[state.index], color = PillOnInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("选择操作", color = Color(0xFF3A2E12), fontSize = 9.sp, fontWeight = FontWeight.Medium)
        }
        items.forEachIndexed { i, it ->
            val ang = (-90f + i * (360f / items.size)) * PI / 180f
            val radPx = with(density) { 96.dp.toPx() } * p
            val dxPx = (cos(ang) * radPx).toFloat()
            val dyPx = (sin(ang) * radPx).toFloat()
            val half = with(density) { 32.dp.toPx() }
            Column(
                Modifier.offset {
                    IntOffset(
                        (cx - half + dxPx).roundToInt(),
                        (cy - half + dyPx).roundToInt()
                    )
                }
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Card)
                    .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .thTap { onPick() },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(it.second, it.first, tint = Gold, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(4.dp))
                Text(it.first, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/* ================= Dock ================= */
@Composable
fun ObsidianDock(sel: Int, onSel: (Int) -> Unit) {
    val items: List<Pair<String, ImageVector>> = listOf(
        "爱车" to Icons.Default.DirectionsCar,
        "服务" to Icons.Default.Build,
        "我的" to Icons.Default.Person
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).height(60.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(Card)
            .border(1.dp, CardLine, RoundedCornerShape(30.dp))
            .padding(4.dp)
    ) {
        items.forEachIndexed { i, it ->
            val on = sel == i
            // 选中选框做无色处理：不再绘制胶囊底色，只用图标/文字颜色与字重区分
            val itemTc by animateColorAsState(if (on) Ink else Ink2, tween(240), label = "obsTc")
            Row(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(26.dp)).thTap { onSel(i) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(it.second, it.first, tint = itemTc, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(7.dp))
                Text(it.first, color = itemTc, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
fun SectionHead(title: String, action: String = "", onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        Spacer(Modifier.width(8.dp))
        GoldRule()
        Spacer(Modifier.weight(1f))
        if (action.isNotEmpty()) Text(action, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.thTap { onAction() })
    }
}

@Composable
fun HomeObsidian(onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit) {
    var locked by remember { mutableStateOf(HqCar.locked) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(14.dp))
        MetricCarousel(onThemes = { onOpen("themes") })
        Spacer(Modifier.height(18.dp))
        DialStage(onOpen)
        Spacer(Modifier.height(12.dp))
        LockSlider(locked) { val next = !(locked ?: false); locked = next; HqControl.setLock(next) }
        Spacer(Modifier.height(20.dp))
        QuickRow(onRadial) { onOpen("allctrl") }
        Spacer(Modifier.height(8.dp))
        Text("长按控件展开更多操作", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        SectionHead("驾驶数据", "历史记录 ›") { onOpen("drive") }
        Spacer(Modifier.height(10.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().thTap { onOpen("drive") }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                StatUnit(Modifier.weight(1f), "累计里程", HqCar.mileageText, "km")
                HairDiv()
                StatUnit(Modifier.weight(1f), "陪伴天数", HqCar.daysText, "天")
                HairDiv()
                StatUnit(Modifier.weight(1f), "综合评分", HqCar.scoreText, "分")
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

/* ============================================================
   主题风格系统：不同主题 = 不同整套界面（布局 / 字体 / 组件 / Dock）
   sky      通透天空 · 浅色玻璃大卡
   obsidian 曜石玻璃 · 深色玻璃 + 指标轮播舞台（原版）
   magazine 杂志奢享 · 衬线大标题 + 目录式数据
   swiss    瑞士极简 · 黑框网格极简
   neon     城市霓虹 · 等宽字体 HUD 切角
   hall     黑金展厅 · 双线金框展柜
   ============================================================ */
@Composable
fun ThemeDock(
    sel: Int,
    onSel: (Int) -> Unit,
) {
    ThemeDockDeck(sel = sel, onSel = onSel)
}

@Composable
fun MagazineDock(sel: Int, onSel: (Int) -> Unit) {
    val names = listOf("爱车", "服务", "我的")
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.2f)))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            names.forEachIndexed { i, n ->
                val on = sel == i
                // 杂志式 Dock：选中文字颜色渐变 + 金色下划线柔和浮现
                val tc by animateColorAsState(if (on) Ink else Ink3, tween(240), label = "magTc")
                val ul by animateColorAsState(if (on) Gold else Color.Transparent, tween(240), label = "magUl")
                Column(
                    Modifier.clip(RoundedCornerShape(6.dp)).thTap { onSel(i) }.padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(n, color = tc, fontSize = 16.sp, fontFamily = FontFamily.Serif, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.width(22.dp).height(2.dp).background(ul))
                }
            }
        }
    }
}

@Composable
fun SwissDock(sel: Int, onSel: (Int) -> Unit) {
    val items = listOf("01 爱车", "02 服务", "03 我的")
    Column(Modifier.fillMaxWidth().background(Color(0xFFFAFAF8))) {
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(Color(0xFF111111)))
        Row(Modifier.fillMaxWidth()) {
            items.forEachIndexed { i, n ->
                val on = sel == i
                // 瑞士网格 Dock：选中下划线从 0 生长到 3dp，文字黑白渐进
                val tc by animateColorAsState(if (on) Color(0xFF111111) else Color(0xFF8A8A86), tween(240), label = "swTc")
                val barH by animateDpAsState(if (on) 3.dp else 0.dp, tween(220), label = "swBar")
                Column(Modifier.weight(1f).thTap { onSel(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(11.dp))
                    Text(n, color = tc, fontSize = 12.sp, fontWeight = if (on) FontWeight.Black else FontWeight.Medium, letterSpacing = 0.6.sp)
                    Spacer(Modifier.height(9.dp))
                    Box(Modifier.fillMaxWidth().height(barH).background(Color(0xFF111111)))
                }
            }
        }
    }
}

@Composable
fun NeonDock(sel: Int, onSel: (Int) -> Unit) {
    val names = listOf("爱车", "服务", "我的")
    val icons = listOf(Icons.Default.DirectionsCar, Icons.Default.Build, Icons.Default.Person)
    val glow = Color(0xFF4DD8FF)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(56.dp)
            .clip(CutCornerShape(12.dp)).background(Color(0xE60B0D14))
            .border(1.dp, glow.copy(alpha = 0.7f), CutCornerShape(12.dp)).padding(5.dp)
    ) {
        names.forEachIndexed { i, n ->
            val on = sel == i
            // 选中选框做无色处理：不画底色与描边，只保留文字/图标的霓虹点亮色
            val tc by animateColorAsState(if (on) glow else Color(0xFF7D8798), tween(220), label = "neonTc")
            Row(
                Modifier.weight(1f).fillMaxHeight().clip(CutCornerShape(8.dp)).thTap { onSel(i) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icons[i], n, tint = tc, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(n, color = tc, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
    }
}

/* ---------- ① 通透天空 sky ---------- */
@Composable
private fun SkyTile(mod: Modifier, label: String, value: String, unit: String) {
    CardPanel(mod, radius = 24.dp) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(label, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(3.dp))
                    Text(unit, color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
        }
    }
}

@Composable
fun HomeSky(onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val now = rememberNow()
    var locked by remember { mutableStateOf(HqCar.locked) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(hqDateCn(now), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Text("你好，" + HqAccount.nickName.ifEmpty { "车主" }, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp)
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Card).border(1.dp, CardLine, CircleShape).thTap { onOpen("themes") },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Palette, "主题", tint = Gold, modifier = Modifier.size(19.dp)) }
        }
        Spacer(Modifier.height(14.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 20.dp), radius = 30.dp) {
            Box(Modifier.fillMaxWidth().height(212.dp)) {
                if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Row(
                    Modifier.align(Alignment.TopStart).padding(14.dp).clip(RoundedCornerShape(50)).background(Color(0xE6FFFFFF))
                        .border(1.dp, Color(0x3334C759), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(6.dp).background(if (HqCar.onlineColorGreen) Color(0xFF34C759) else Color(0xFF9AA1AD), CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(HqCar.onlineText, color = if (HqCar.onlineColorGreen) Color(0xFF248A3D) else Color(0xFF6E7681), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(HqCar.rangeText, color = Gold, fontSize = 46.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
                        Spacer(Modifier.width(5.dp))
                        Text("km 续航", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 9.dp))
                    }
                    Text("${HqCar.carName}  2.5D 车门状态", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkyTile(Modifier.weight(1f), "剩余电量", HqCar.batteryText, HqCar.batteryUnit)
            SkyTile(Modifier.weight(1f), "油量", HqCar.oilPctText, HqCar.oilPctUnit)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkyTile(Modifier.weight(1f), "胎压", HqCar.tireText, HqCar.tireUnit)
            SkyTile(Modifier.weight(1f), "车况", HqCar.carHealth, "")
        }
        Spacer(Modifier.height(14.dp))
        LockSlider(locked) { val next = !(locked ?: false); locked = next; HqControl.setLock(next) }
        Spacer(Modifier.height(14.dp))
        QuickRow(onRadial) { onOpen("allctrl") }
        Spacer(Modifier.height(8.dp))
        Text("长按控件 · 展开更多操作", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ② 杂志奢享 magazine ---------- */
@Composable
private fun MagRow(no: String, k: String, v: String) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(no, color = Gold, fontSize = 11.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(14.dp))
            Text(k, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(v, color = Ink, fontSize = 14.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.14f)))
    }
}

@Composable
fun HomeMagazine(onOpen: (String) -> Unit) {
    val photo = rememberAsset("native/door.jpg")
    var locked by remember { mutableStateOf(HqCar.locked) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("HONGQI  ·  ${HqCar.seriesShort}", color = Ink2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.Palette, "主题", tint = Gold, modifier = Modifier.size(20.dp).thTap { onOpen("themes") })
        }
        Spacer(Modifier.height(16.dp))
        Text("秋日远行", color = Ink, fontSize = 46.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, lineHeight = 50.sp, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(8.dp))
        Text("THE AUTUMN ISSUE — NO.12", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.6.sp, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(300.dp).clip(RoundedCornerShape(2.dp))) {
            if (photo != null) Image(photo, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))))
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text("封面故事 · ${HqCar.carName}", color = Color(0xFFF4EFE6), fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(3.dp))
                Text(if (locked == null) "车锁状态未上报" else if (locked == true) "车门轻合，远行未止" else "已解锁 · 随时启程", color = Color.White, fontSize = 19.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            MagRow("01", "累计里程", HqCar.mileageKm)
            MagRow("02", "剩余续航", HqCar.rangeKm)
            MagRow("03", "综合油耗", HqCar.fuelAvgLine)
            MagRow("04", "保养提示", HqCar.maintLine)
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(2.dp)).border(1.dp, Ink, RoundedCornerShape(2.dp)).thTap { val next = !(locked ?: false); locked = next; HqControl.setLock(next) }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text(if (locked == null) "登录后控制" else if (locked == true) "解锁车辆" else "闭锁车辆", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.clip(RoundedCornerShape(2.dp)).thTap { onOpen("drive") }.padding(horizontal = 8.dp, vertical = 10.dp)) {
                Text("阅读驾驶数据 →", color = Gold, fontSize = 13.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

/* ---------- ③ 瑞士极简 swiss ---------- */
@Composable
private fun SwissCell(mod: Modifier, k: String, v: String, unit: String = "") {
    Column(mod.border(1.dp, Color(0xFF111111)).padding(12.dp)) {
        Text(k, color = Color(0xFF6B6B68), fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(v, color = Color(0xFF111111), fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.6).sp)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, color = Color(0xFF6B6B68), fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
private fun SwissRow(label: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().border(1.dp, Color(0xFF111111)).thTap { onClick() }.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFF111111), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(value, color = Color(0xFF111111), fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HomeSwiss(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    var locked by remember { mutableStateOf(HqCar.locked) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
            Text(HqCar.seriesShort, color = Color(0xFF111111), fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
            Spacer(Modifier.width(10.dp))
            Text(HqCar.yearLine, color = Color(0xFF6B6B68), fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 9.dp).weight(1f))
            Icon(Icons.Default.Palette, "主题", tint = Color(0xFF111111), modifier = Modifier.size(20.dp).thTap { onOpen("themes") })
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(3.dp).background(Color(0xFF111111)))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            SwissCell(Modifier.weight(1f), "里程", HqCar.mileageText, "km")
            SwissCell(Modifier.weight(1f), "续航", HqCar.rangeText, HqCar.rangeUnit)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            SwissCell(Modifier.weight(1f), "胎压", HqCar.tireText, HqCar.tireUnit)
            SwissCell(Modifier.weight(1f), "车况", HqCar.carHealth)
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(220.dp).border(1.dp, Color(0xFF111111)).background(Color.White)) {
            if (car != null) Image(car, null, Modifier.matchParentSize().padding(6.dp), contentScale = ContentScale.Fit)
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.padding(horizontal = 20.dp)) {
            SwissRow(
                when (locked) { null -> "登录后控制车辆"; true -> "解锁车辆"; false -> "闭锁车辆" },
                when (locked) { null -> "车锁未上报"; true -> "已锁定 →"; false -> "已解锁 →" }
            ) { val next = !(locked ?: false); locked = next; HqControl.setLock(next) }
            SwissRow("全部控制", "→") { onOpen("allctrl") }
            SwissRow("驾驶数据", "→") { onOpen("drive") }
            SwissRow("主题商店", "→") { onOpen("themes") }
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ④ 城市霓虹 neon ---------- */
@Composable
private fun NeonStat(mod: Modifier, k: String, v: String, glow: Color) {
    Column(mod.clip(CutCornerShape(10.dp)).background(Color(0xCC0B0D14)).border(1.dp, glow.copy(alpha = 0.45f), CutCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 10.dp)) {
        Text(k, color = Color(0xFF7D8798), fontSize = 9.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.4.sp)
        Spacer(Modifier.height(4.dp))
        Text(v, color = glow, fontSize = 20.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HomeNeon(onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit) {
    val glow = Color(0xFF4DD8FF)
    val mono = FontFamily.Monospace
    var locked by remember { mutableStateOf(HqCar.locked) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("// HQ-NET · ${HqCar.seriesShort} ${if (HqCar.onlineColorGreen) "ONLINE" else "OFFLINE"}", color = glow, fontSize = 11.sp, fontFamily = mono, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.Palette, "主题", tint = glow, modifier = Modifier.size(20.dp).thTap { onOpen("themes") })
        }
        Spacer(Modifier.height(8.dp))
        Text(if (HqAccount.loggedIn) "SYSTEM READY" else "LOGIN REQUIRED", color = Color.White, fontSize = 30.sp, fontFamily = mono, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(3.dp))
        Text("VIN ${HqCar.vinText} · 2.5D", color = Color(0xFF7D8798), fontSize = 10.sp, fontFamily = mono, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NeonStat(Modifier.weight(1f), "BATT", HqCar.batteryPct, glow)
            NeonStat(Modifier.weight(1f), "RANGE", HqCar.rangeText, glow)
            NeonStat(Modifier.weight(1f), "TIRE", HqCar.tireText, glow)
        }
        Spacer(Modifier.height(16.dp))
        LockSlider(locked) { val next = !(locked ?: false); locked = next; HqControl.setLock(next) }
        Spacer(Modifier.height(16.dp))
        QuickRow(onRadial) { onOpen("allctrl") }
        Spacer(Modifier.height(10.dp))
        Text("长按控件 · 调出指令环", color = Color(0xFF7D8798), fontSize = 10.sp, fontFamily = mono, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(CutCornerShape(10.dp)).background(Color(0xCC0B0D14))
                .border(1.dp, glow.copy(alpha = 0.45f), CutCornerShape(10.dp)).thTap { onOpen("drive") }.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("> DRIVE LOG", color = glow, fontSize = 12.sp, fontFamily = mono, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${HqCar.mileageText} KM  ››", color = Color(0xFFB6C2D6), fontSize = 12.sp, fontFamily = mono)
        }
        Spacer(Modifier.height(130.dp))
    }
}

/* ---------- ⑤ 黑金展厅 hall ---------- */
@Composable
private fun HallBtn(mod: Modifier, text: String, onClick: () -> Unit) {
    Box(mod.clip(RoundedCornerShape(2.dp)).border(1.dp, Gold.copy(alpha = 0.75f), RoundedCornerShape(2.dp)).thTap { onClick() }.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
    }
}

@Composable
fun HomeHall(onOpen: (String) -> Unit) {
    val car = rememberAsset("www/img/car_h5.png")
    val hInk = Color(0xFFF3EFE6)
    val hInk2 = Color(0xFFB9B4A6)
    var locked by remember { mutableStateOf(HqCar.locked) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Palette, "主题", tint = Gold, modifier = Modifier.size(19.dp).thTap { onOpen("themes") })
            Spacer(Modifier.weight(1f))
            Text("H O N G Q I   ·   H A L L", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(2.dp)).padding(6.dp)) {
            Column(Modifier.fillMaxWidth().border(1.dp, Gold.copy(alpha = 0.28f), RoundedCornerShape(2.dp)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(HqCar.seriesShort, color = Gold, fontSize = 46.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                Spacer(Modifier.height(2.dp))
                Text("${HqCar.yearLine} · ${HqCar.carName}", color = hInk2, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.6.sp)
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(190.dp).background(Color(0xFFF2EEE6))) {
                    if (car != null) Image(car, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(if (locked == true) Gold else Color(0xFF34C759), CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(when (locked) { true -> "展厅模式 · 车辆已闭锁"; false -> "展厅模式 · 车辆已解锁"; null -> "展厅模式 · 车锁未上报" }, color = hInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HallBtn(Modifier.weight(1f), when (locked) { null -> "登 录 后 控 制"; true -> "解 锁 车 辆"; false -> "闭 锁 车 辆" }) { val next = !(locked ?: false); locked = next; HqControl.setLock(next) }
            HallBtn(Modifier.weight(1f), "全 部 控 制") { onOpen("allctrl") }
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            listOf("累计里程" to HqCar.mileageKm, "剩余续航" to HqCar.rangeKm, "综合油耗" to HqCar.fuelAvgLine).forEachIndexed { i, p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.first, color = hInk2, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(p.second, color = hInk, fontSize = 14.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                }
                if (i < 2) Box(Modifier.fillMaxWidth().height(1.dp).background(Gold.copy(alpha = 0.22f)))
            }
        }
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
fun HallDock(sel: Int, onSel: (Int) -> Unit) {
    val names = listOf("爱车", "服务", "我的")
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Gold.copy(alpha = 0.35f)))
        Row(Modifier.fillMaxWidth().padding(top = 11.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            names.forEachIndexed { i, n ->
                val on = sel == i
                // 大厅式 Dock：选中金字 / 下划线柔和过渡
                val tc by animateColorAsState(if (on) Gold else Color(0xFF8E8677), tween(240), label = "hallTc")
                val ul by animateColorAsState(if (on) Gold else Color.Transparent, tween(240), label = "hallUl")
                Column(
                    Modifier.clip(RoundedCornerShape(4.dp)).thTap { onSel(i) }.padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(n, color = tc, fontSize = 15.sp, fontFamily = FontFamily.Serif, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, letterSpacing = 2.sp)
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.width(18.dp).height(2.dp).background(ul))
                }
            }
        }
    }
}
