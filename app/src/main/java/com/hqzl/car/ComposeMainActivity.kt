package com.hqzl.car

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import kotlin.coroutines.resume
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
internal val Bg0: Color @Composable get() = if (HqThemeState.current.dark) Color(0xFF0F1014) else Color(0xFFF2F4F8)
internal val Bg1: Color @Composable get() = if (HqThemeState.current.dark) Color(0xFF17181E) else Color(0xFFE8ECF2)
internal val Card: Color @Composable get() = when {
    HqThemeState.current.dark -> Color(0xD91D1F27)
    else -> Color(0xE6FFFFFF)
}
internal val CardLine: Color @Composable get() = when {
    HqThemeState.current.dark -> Color(0x33FFFFFF)
    else -> Color(0x14000000)
}
internal val Chip: Color @Composable get() = when {
    HqThemeState.current.dark -> Color(0xFF22242C)
    else -> Color(0xFFF2F4F7)
}
internal val Track: Color @Composable get() = if (HqThemeState.current.dark) Color(0xFF26282F) else Color(0xFFDDE2EA)
internal val PillOn: Color @Composable get() = when {
    HqThemeState.current.dark -> Color(0xFFF2F3F5)
    else -> Color(0xFF17191C)
}
internal val PillOnInk: Color @Composable get() = when {
    HqThemeState.current.dark -> Color(0xFF17181E)
    else -> Color(0xFFFFFFFF)
}
internal val Ink: Color @Composable get() = if (HqThemeState.current.dark) Color(0xFFF2F3F5) else Color(0xFF17191C)
internal val Ink2: Color @Composable get() = if (HqThemeState.current.dark) Color(0xFF9BA0AB) else Color(0xFF5E6572)
internal val Ink3: Color @Composable get() = if (HqThemeState.current.dark) Color(0xFF5C6270) else Color(0xFF9AA1AD)
internal val Gold: Color @Composable get() = HqThemeState.current.accent
internal val Gold2: Color @Composable get() = HqThemeState.current.accent.copy(alpha = 0.72f)
internal val Red = Color(0xFFC8102E)
internal val Green = Color(0xFF34C759)
internal val Hair: Color @Composable get() = if (HqThemeState.current.dark) Color(0x14FFFFFF) else Color(0x14000000)

class ComposeMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { HqThemeState.init(applicationContext) } catch (ignored: Exception) {}
        setContent { HqApp() }
    }

    override fun onResume() {
        super.onResume()
        try {
            HqUpdate.onResume(applicationContext)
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

private val themeImageHttp by lazy {
    okhttp3.OkHttpClient.Builder()
        .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(22, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

/** 默认主题使用包内图片，在线主题使用可恢复缓存。 */
private data class ThemeImageState(val image: ImageBitmap?, val loading: Boolean)

@Composable
fun rememberThemeImage(kind: String, id: String): ImageBitmap? = rememberThemeImageState(kind, id).image

@Composable
private fun rememberThemeImageState(kind: String, id: String): ThemeImageState {
    val ctx = LocalContext.current.applicationContext
    if (!isNativeThemeId(id) || (kind != "bg" && kind != "thumb")) return ThemeImageState(null, false)
    val edge = if (kind == "thumb") {
        with(LocalDensity.current) { 216.dp.roundToPx() }.coerceIn(216, 640)
    } else 1280
    val sourceKey = "$kind/$id"
    val assetVersion = HqThemeStore.themes.firstOrNull { it.id == id }?.assetVersion
    val generation = if (id == DEFAULT_THEME_ID) 0 else HqThemeStore.imageRefresh
    val revision = "$sourceKey/${assetVersion ?: "-"}"
    val key = "$revision/$edge/$generation"
    // Keep the old pixels visible until a valid replacement is ready.
    var bmp by remember(sourceKey, edge) { mutableStateOf(themeBitmapCache.get(key)) }
    var loading by remember(sourceKey, edge) { mutableStateOf(bmp == null) }
    LaunchedEffect(key) {
        loading = bmp == null
        val replacement = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            themeBitmapLocks[themeStripe(sourceKey)].withLock {
                themeBitmapCache.get(key) ?: themeBitmapBudget.withPermit {
                    val refresh = generation > 0 && themeRefreshed.get(revision) != generation
                    val loaded = loadThemeBitmap(ctx, kind, id, edge, assetVersion, refresh)
                    if (loaded?.current == true) {
                        themeBitmapCache.put(key, loaded.bitmap)
                        if (refresh) themeRefreshed.put(revision, generation)
                    }
                    loaded?.bitmap
                }
            }
        }
        if (replacement != null) bmp = replacement
        loading = false
    }
    return ThemeImageState(remember(bmp) { bmp?.asImageBitmap() }, loading)
}

private const val MAX_THEME_IMAGE_BYTES = 12L * 1024 * 1024
private val themeBitmapBudget = kotlinx.coroutines.sync.Semaphore(2)
private val themeDecodeBudget = java.util.concurrent.Semaphore(2)
private val themeBitmapLocks = Array(32) { kotlinx.coroutines.sync.Mutex() }
// Cancelled OkHttp callbacks can outlive their Compose coroutine briefly.
private val themePublishLocks = Array(32) { Any() }
private fun themeStripe(sourceKey: String): Int = (sourceKey.hashCode() and Int.MAX_VALUE) % themeBitmapLocks.size
private val themeRefreshed = android.util.LruCache<String, Int>(256)
private val themeBitmapCache = object : android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
}
private data class LoadedThemeImage(val bitmap: Bitmap, val current: Boolean)

private fun decodeThemeBitmap(
    targetEdge: Int,
    active: () -> Boolean = { true },
    open: () -> java.io.InputStream,
): Bitmap? {
    themeDecodeBudget.acquire()
    try {
        if (!active()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || !active()) return null
        val edge = maxOf(bounds.outWidth, bounds.outHeight)
        var factor = 1
        while (edge.toLong() / (factor * 2L) >= targetEdge) factor *= 2
        val maxDecodedEdge = if (targetEdge <= 640) 640 else 1280
        while (edge.toLong() / factor > maxDecodedEdge) factor *= 2
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = factor
        }
        return open().use { BitmapFactory.decodeStream(it, null, options) }
    } finally {
        themeDecodeBudget.release()
    }
}

private suspend fun loadThemeBitmap(
    ctx: android.content.Context,
    kind: String,
    id: String,
    edge: Int,
    version: String?,
    refresh: Boolean,
): LoadedThemeImage? {
    return try {
        if (id == DEFAULT_THEME_ID) {
            return decodeThemeBitmap(edge) { ctx.assets.open("themes/$kind/$id.jpg") }
                ?.let { LoadedThemeImage(it, true) }
        }
        val dir = java.io.File(ctx.filesDir, "theme_cache").apply { mkdirs() }
        val stem = "${kind}_$id"
        val legacyName = "$stem.jpg"
        val file = java.io.File(dir, if (version == null) legacyName else "$stem@$version.jpg")
        fun decodeFile(candidate: java.io.File): Bitmap? =
            if (candidate.isFile && candidate.length() in 1..MAX_THEME_IMAGE_BYTES) {
                runCatching { decodeThemeBitmap(edge) { candidate.inputStream() } }.getOrNull()
            } else null
        val existing = decodeFile(file)
        if (!refresh && existing != null) return LoadedThemeImage(existing, true)
        val query = if (version == null) "" else "?assetVersion=$version"
        val req = okhttp3.Request.Builder()
            .url("$THEME_BASE_URL/$kind/$id.jpg$query")
            .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
            .build()
        val downloaded: Bitmap? = kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            val call = themeImageHttp.newCall(req)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val decoded = try {
                        response.use {
                            if (!continuation.isActive || !it.isSuccessful) null
                            else readThemeBitmapResponse(it, file, stem, edge, "$kind/$id") { continuation.isActive }
                        }
                    } catch (_: Exception) {
                        null
                    }
                    if (continuation.isActive) continuation.resume(decoded)
                }
            })
        }
        if (downloaded != null) LoadedThemeImage(downloaded, true) else {
            val fallback = existing ?: dir.listFiles().orEmpty()
                .filter { it.name == legacyName || (it.name.startsWith("$stem@") && it.name.endsWith(".jpg")) }
                .sortedByDescending { it.lastModified() }
                .firstNotNullOfOrNull(::decodeFile)
            // Never cache old pixels as if the requested version had loaded.
            fallback?.let { LoadedThemeImage(it, false) }
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

private fun readThemeBitmapResponse(
    response: okhttp3.Response,
    file: java.io.File,
    stem: String,
    edge: Int,
    sourceKey: String,
    active: () -> Boolean,
): Bitmap? {
    val body = response.body ?: return null
    val expected = body.contentLength()
    if (expected > MAX_THEME_IMAGE_BYTES) return null
    val tmp = java.io.File.createTempFile("theme-", ".jpg", file.parentFile)
    try {
        var written = 0L
        body.byteStream().use { ins ->
            tmp.outputStream().use { outs ->
                val buffer = ByteArray(8192)
                while (true) {
                    if (!active()) return null
                    val size = ins.read(buffer)
                    if (size < 0) break
                    written += size
                    if (written > MAX_THEME_IMAGE_BYTES) return null
                    outs.write(buffer, 0, size)
                }
            }
        }
        if (!active() || (expected >= 0 && expected != written)) return null
        val decoded = decodeThemeBitmap(edge, active) { tmp.inputStream() } ?: return null
        synchronized(themePublishLocks[themeStripe(sourceKey)]) {
            if (!active()) return null
            try {
                android.system.Os.rename(tmp.absolutePath, file.absolutePath)
            } catch (_: android.system.ErrnoException) {
                return decoded // Keep the old disk image when caching is unavailable.
            }
            file.parentFile?.listFiles().orEmpty().filter {
                it != file && (it.name == "$stem.jpg" || (it.name.startsWith("$stem@") && it.name.endsWith(".jpg")))
            }.forEach { it.delete() }
        }
        return decoded
    } finally {
        tmp.delete()
    }
}

@Composable
fun ObsidianBg() {
    val th = HqThemeState.current
    val wall = rememberThemeImage("bg", th.id)
    Box(Modifier.fillMaxSize()) {
        if (wall != null) {
            Image(wall, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Bg1, Bg0))))
        }
        val st = themeStyleOf(th)
        Box(
            Modifier.fillMaxSize().background(
                when {
                    st == "magazine" -> if (th.dark) Color(0xE00C0C0E) else Color(0xE6F5F1E8)
                    st == "swiss" -> Color(0xF2FAFAF8)
                    st == "neon" -> Color(0xCC05060A)
                    st == "hall" -> Color(0xE6050506)
                    th.dark -> Color(0x99000000)
                    else -> Color(0x4DFFFFFF)
                }
            )
        )
        Box(
            Modifier.fillMaxWidth().height(260.dp).background(
                Brush.verticalGradient(
                    listOf(if (th.dark) Color(0xB3000000) else Color(0xA6FFFFFF), Color.Transparent)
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

/* ================= 路由 ================= */
@Composable
fun HqApp() {
    var tab by remember { mutableStateOf(0) }
    var sub by remember { mutableStateOf<String?>(null) }
    var radial by remember { mutableStateOf<RadialState?>(null) }
    val appCtx = LocalContext.current
    LaunchedEffect(Unit) { HqThemeStore.load(appCtx) }
    // 真实账号态：启动/切页/切主题/主题库回调后都从 hq 预读取最新登录态，并按账号拉取真实车况/位置/驾驶数据
    LaunchedEffect(tab, sub, HqThemeState.current.id, HqAccount.loggedIn) {
        HqAccount.refresh(appCtx)
        HqCar.sync(appCtx)
    }
    Box(Modifier.fillMaxSize().background(Bg0)) {
        ObsidianBg()
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            // 一级页切换：旧页淡出微滑，新页从对应方向滑入并淡入，所有主题共用
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState >= initialState) 1 else -1
                    (fadeIn(tween(220)) + slideInHorizontally(tween(300)) { dir * it / 10 }) togetherWith
                        (fadeOut(tween(140)) + slideOutHorizontally(tween(240)) { -dir * it / 14 })
                },
                label = "tab"
            ) { t ->
                when (t) {
                    0 -> CarPage({ sub = it }, { i, c -> radial = RadialState(i, c) })
                    1 -> ServicePage { sub = it }
                    else -> MinePage { sub = it }
                }
            }
            if (sub == null) {
                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) {
                    ThemeDock(tab) { tab = it }
                }
            }
        }
        // 二级页：右侧滑入 + 淡入，返回时淡出（目标为 null 时 AnimatedContent 仍保留旧页完成退场）
        AnimatedContent(
            targetState = sub,
            transitionSpec = {
                (fadeIn(tween(200)) + slideInHorizontally(tween(300)) { it / 7 }) togetherWith fadeOut(tween(140))
            },
            label = "sub"
        ) { s ->
            if (s != null) {
                Box(Modifier.fillMaxSize().background(Bg0).statusBarsPadding().navigationBarsPadding()) {
                    ObsidianBg()
                    SubScreen(s) { sub = null }
                }
            }
        }
        radial?.let { r -> RadialMenu(r, { radial = null }, { radial = null }) }
    }
    BackHandler(enabled = radial != null) { radial = null }
    BackHandler(enabled = sub != null) { sub = null }
}

/* ================= ① 指标轮播 ================= */
private data class Metric(val label: String, val value: String, val unit: String, val hint: String)

private fun buildMetrics(): List<Metric> = listOf(
    Metric("总里程", HqCar.mileageText, "km", if (HqAccount.loggedIn) "实时车况数据" else "上次保养 2026-06-12"),
    Metric("剩余油量", HqCar.oilLitersText, if (HqCar.oilComboUnit.isEmpty()) "" else HqCar.oilComboUnit, "续航约 ${HqCar.rangeKm}"),
    Metric("胎压", HqCar.tireText, "bar", if (HqAccount.loggedIn) "四轮平均胎压" else "四轮正常"),
    Metric("车外温度", HqCar.tempText, "℃", if (HqAccount.loggedIn) "暂未获取车外温度" else "路面有薄霜")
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
            RoundIcon(Icons.Default.Phone, Red)
            Spacer(Modifier.width(10.dp))
            RoundIcon(Icons.Default.Palette, Gold, onThemes)
            Spacer(Modifier.width(10.dp))
            RoundIcon(Icons.Default.PhotoCamera, Ink)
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

/* ================= ② 旋钮舞台（三卡跟手横滑） ================= */
@Composable
fun DialStage(onOpen: (String) -> Unit) {
    var card by remember { mutableStateOf(0) }
    val offsetAnim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val peek = 30.dp
            val pageW: Dp = maxWidth - peek
            val pageWpx = with(density) { pageW.toPx() }
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().height(352.dp).clip(RoundedCornerShape(26.dp)).pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    val v = offsetAnim.value
                                    val target = when {
                                        v < -pageWpx * 0.2f && card < 2 -> card + 1
                                        v > pageWpx * 0.2f && card > 0 -> card - 1
                                        else -> card
                                    }
                                    val base = -(card * pageWpx) + v
                                    val newBase = -(target * pageWpx)
                                    offsetAnim.snapTo(base - newBase)
                                    card = target
                                    offsetAnim.animateTo(0f, tween(300))
                                }
                            },
                            onDragCancel = { scope.launch { offsetAnim.animateTo(0f, tween(220)) } },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch { offsetAnim.snapTo(offsetAnim.value + dragAmount) }
                            }
                        )
                    }
                ) {
                    Row(Modifier.offset { IntOffset((-(card * pageWpx) + offsetAnim.value).roundToInt(), 0) }) {
                        Box(Modifier.width(pageW)) { StageA(onOpen) }
                        Box(Modifier.width(pageW)) { StageB() }
                        Box(Modifier.width(pageW)) { StageC() }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // 游标轨道
                val pos = (card - offsetAnim.value / pageWpx).coerceIn(0f, 2f)
                val trackC = Track
                val goldC = Gold
                Canvas(Modifier.fillMaxWidth().height(18.dp)) {
                    val w = size.width
                    val y = size.height / 2f
                    drawLine(trackC, Offset(0f, y), Offset(w, y), strokeWidth = 2.dp.toPx())
                    for (i in 0..2) {
                        val x = w * i / 2f
                        drawCircle(Color(0xFF3A3D48), radius = 3.dp.toPx(), center = Offset(x, y))
                    }
                    drawCircle(goldC, radius = 5.dp.toPx(), center = Offset(w * pos / 2f, y))
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(listOf("整车", "车门", "俯视")[card], color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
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
                StatUnit(Modifier.weight(1f), "胎压", HqCar.tireText, "bar")
                HairDiv()
                StatUnit(Modifier.weight(1f), "油量", HqCar.oilLitersText, HqCar.oilComboUnit)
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
fun LockSlider(locked: Boolean, onToggle: () -> Unit) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    val knobBrush = Brush.linearGradient(listOf(Color(0xFFE02844), Red))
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
                Text(if (locked) "车辆已闭锁" else "车辆已解锁", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Text(if (locked) "向右拖动解锁" else "向右拖动闭锁", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Text("›››", color = arrowColor, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 14.dp))
            Box(
                Modifier
                    .offset { IntOffset(x.value.roundToInt(), 0) }
                    .padding(8.dp)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(knobBrush)
                    .pointerInput(locked) {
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
                Icon(if (locked) Icons.Default.Lock else Icons.Default.LockOpen, null, tint = Color.White, modifier = Modifier.size(20.dp))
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

/* ================= 一级：爱车 ================= */
@Composable
fun CarPage(onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit) {
    // 换主题时：旧主题首页淡出，新主题略微放大淡入（46 套独立主题 + 模板风格全部走这层过渡）
    val themeId = HqThemeState.current.id
    AnimatedContent(
        targetState = themeId,
        transitionSpec = {
            (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(320))) togetherWith fadeOut(tween(160))
        },
        label = "themeHome"
    ) { id ->
        Box(Modifier.fillMaxSize()) {
            ThemeHomeRenderer(id, onOpen, onRadial)
        }
    }
}

@Composable
private fun ThemeHomeRenderer(id: String, onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit) {
    // 逐套独立主题首页（每套主题自己的布局，不走 6 套模板）
    if (ThemeCustomHome(id, onOpen, onRadial)) return
    val th = HqThemeStore.themes.firstOrNull { it.id == id } ?: HqThemeState.current
    when (themeStyleOf(th)) {
        "sky" -> HomeSky(onOpen, onRadial)
        "magazine" -> HomeMagazine(onOpen)
        "swiss" -> HomeSwiss(onOpen)
        "neon" -> HomeNeon(onOpen, onRadial)
        "hall" -> HomeHall(onOpen)
        else -> HomeObsidian(onOpen, onRadial)
    }
}

@Composable
fun HomeObsidian(onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit) {
    var locked by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(14.dp))
        MetricCarousel { onOpen("themes") }
        Spacer(Modifier.height(18.dp))
        DialStage(onOpen)
        Spacer(Modifier.height(12.dp))
        LockSlider(locked) { locked = !locked }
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
fun ServicePage(onOpen: (String) -> Unit) {
    val banner = rememberAsset("www/img/svc_maint_banner.jpg")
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
                    Text("同步中…", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(4.dp))
                GoldRule()
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)).thTap { onOpen("plan") }) {
                    if (banner != null) Image(banner, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val acts = listOf(
                        Triple("保养计划", Icons.Default.Build, "plan"),
                        Triple("服务记录", Icons.Default.List, "records"),
                        Triple("服务权益", Icons.Default.Star, "rights"),
                        Triple("道路救援", Icons.Default.Phone, "store")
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
                    Text("查看全部 ›", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.thTap { onOpen("store") })
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(16.dp)).thTap { onOpen("store") }) {
                    if (store != null) Image(store, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

/* ================= 一级：我的 ================= */
@Composable
fun MinePage(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        HqAccount.refresh(ctx)
        HqProfile.loadCache(ctx)
        HqBio.refresh(ctx)
        if (HqAccount.loggedIn) HqProfile.refreshCloud(ctx, true)
    }
    val ver = remember { HqUpdate.currentVersion(ctx) }
    var confirmLogout by remember { mutableStateOf(false) }
    val rows = listOf(
        Triple("个人资料", if (HqAccount.loggedIn) "头像 · 昵称 · 简介" else "未登录", "profile"),
        Triple("主题商店", "${HqThemeStore.themes.size} 套主题", "themes"),
        Triple("车辆档案", HqCar.carName, "archive"),
        Triple("多设备同步登录", if (HqAccount.loggedIn) "扫码 / 同步码" else "登录后可用", "sync"),
        Triple("指纹验证", HqBio.statusText, "bio"),
        Triple("重置安全码", "未设置", "login"),
        Triple("在线反馈", "反馈广场", "feedback"),
        Triple("隐私设置", "未绑定", "privacy"),
        Triple("检查更新", "v$ver", "about"),
        Triple("关于红旗LINK", "", "about")
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(18.dp))
        PageTitle("红旗LINK", "我的")
        Spacer(Modifier.height(16.dp))
        CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Row(Modifier.padding(18.dp).thTap { onOpen(if (HqAccount.loggedIn) "profile" else "login") }, verticalAlignment = Alignment.CenterVertically) {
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
                rows.forEach { p ->
                    DarkRow(p.first, p.second) {
                        when (p.third) {
                            "bio" -> hqFingerprintQuickAction(ctx)
                            else -> onOpen(p.third)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(50.dp).clip(RoundedCornerShape(25.dp))
                .background(Color(0x1AC8102E)).border(1.dp, Color(0x4DC8102E), RoundedCornerShape(25.dp))
                .thTap {
                    if (HqAccount.loggedIn) confirmLogout = true else onOpen("login")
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

/* ================= 二级页面 ================= */
@Composable
fun SubScreen(key: String, onBack: () -> Unit) {
    if (key == "themes") {
        ThemeStoreBody(onBack)
        return
    }
    val titles = mapOf(
        "drive" to "驾驶数据", "allctrl" to "全部控制", "archive" to "车辆档案", "plan" to "保养计划",
        "records" to "服务记录", "rights" to "服务权益", "store" to "附近门店", "feedback" to "在线反馈",
        "privacy" to "隐私设置", "about" to "关于红旗LINK", "login" to "登录", "themes" to "主题商店",
        "profile" to "个人资料", "sync" to "多设备同步登录"
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.Default.ArrowBack, Ink, onBack)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(titles[key] ?: "", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                Spacer(Modifier.height(3.dp))
                GoldRule()
            }
        }
        Spacer(Modifier.height(14.dp))
        when (key) {
            "drive" -> DriveBody()
            "allctrl" -> AllCtrlBody()
            "archive" -> ArchiveBody()
            "plan" -> PlanBody()
            "records" -> RecordsBody()
            "rights" -> RightsBody()
            "store" -> StoreBody()
            "feedback" -> FeedbackBody()
            "privacy" -> PrivacyBody()
            "about" -> AboutBody()
            "login" -> LoginBody(onBack)
            "profile" -> ProfileBody()
            "sync" -> SyncBody()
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
    val week = HqCar.weekBars
    val days = HqCar.weekDaysLabel
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("近 7 天里程", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("合计 ${HqCar.weekKmText} km", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
            DarkRow("今日里程", String.format(java.util.Locale.US, "%.1f km", HqCar.todayKm))
            DarkRow("本周均值", String.format(java.util.Locale.US, "%.1f km", HqCar.weekAvgKm))
            DarkRow("历史最高", String.format(java.util.Locale.US, "%.1f km", HqCar.maxTripKm))
        }
    }
    Spacer(Modifier.height(20.dp))
    SectionHead("最近行程")
    Spacer(Modifier.height(10.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            HqCar.tripRows.forEach { r -> DarkRow(r.first, r.second) }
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
fun ArchiveBody() {
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            HqCar.archiveRows.forEach { r -> DarkRow(r.first, r.second) }
        }
    }
    Spacer(Modifier.height(14.dp))
    GhostBtn("编辑车辆信息")
}

@Composable
fun PlanBody() {
    val planRows = if (HqAccount.loggedIn) listOf(
        "机油机滤" to "暂无数据", "空气滤芯" to "暂无数据", "空调滤芯" to "暂无数据", "刹车油" to "暂无数据", "轮胎换位" to "暂无数据"
    ) else listOf("机油机滤" to "待保养", "空气滤芯" to "已更换", "空调滤芯" to "待保养", "刹车油" to "正常", "轮胎换位" to "正常")
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("下次保养 · 机油机滤", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("还剩 ", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(HqCar.maintLeftText, color = Gold, fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Spacer(Modifier.width(5.dp))
                Text("km", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Track)) {
                Box(Modifier.fillMaxWidth(if (HqAccount.loggedIn) 0.02f else 0.32f).height(5.dp).background(Gold, RoundedCornerShape(3.dp)))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            planRows.forEach { r -> DarkRow(r.first, r.second) }
        }
    }
    Spacer(Modifier.height(14.dp))
    GoldBtn("立即预约维保")
}

@Composable
fun RecordsBody() {
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            HqCar.recordRows.forEach { r -> DarkRow(r.first, r.second) }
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
    val store = rememberAsset("www/img/svc_store.jpg")
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column {
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(Chip)) {
                if (store != null) Image(store, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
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
        Text("v$ver · 红旗智联车控伴侣", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
    Spacer(Modifier.height(20.dp))
    CardPanel(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(vertical = 2.dp)) {
            DarkRow("当前版本", "v$ver")
            DarkRow(
                "检查更新",
                when (stage) {
                    HqUpdate.ST_CHECKING -> "检查中…"
                    HqUpdate.ST_LATEST -> "已是最新"
                    HqUpdate.ST_AVAILABLE -> "发现 v${HqUpdate.newVersion ?: ""}"
                    HqUpdate.ST_DOWNLOADING -> "下载中 ${(HqUpdate.progress * 100).toInt()}%"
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
                            Text("v${HqUpdate.newVersion ?: ""}", color = PillOnInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (HqUpdate.notes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(HqUpdate.notes, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    val sz = hqFmtSize(HqUpdate.totalBytes)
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
                        Text("正在下载 v${HqUpdate.newVersion ?: ""}", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${(HqUpdate.progress * 100).toInt()}%", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Track)) {
                        Box(
                            Modifier.fillMaxHeight().fillMaxWidth(HqUpdate.progress.coerceIn(0.02f, 1f)).clip(RoundedCornerShape(4.dp))
                                .background(Brush.horizontalGradient(listOf(Gold2, Gold)))
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val szLine = buildString {
                        append("已下载 ")
                        append(hqFmtSize(HqUpdate.gotBytes).ifEmpty { "0 B" })
                        if (HqUpdate.totalBytes > 0) append(" / " + hqFmtSize(HqUpdate.totalBytes))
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
                            else -> "新版本 v${HqUpdate.newVersion ?: ""} 已下载"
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
    var cat by remember { mutableStateOf("all") }
    val defs = listOf(
        "all" to "全部", "sky" to "天空", "obsidian" to "曜石",
        "magazine" to "杂志", "swiss" to "瑞士", "neon" to "霓虹", "hall" to "展厅"
    )
    val counts = defs.associate { (k, _) -> k to (if (k == "all") list.size else list.count { themeStyleOf(it) == k }) }
    val activeCat = cat.takeIf { it == "all" || (counts[it] ?: 0) > 0 } ?: "all"
    LaunchedEffect(activeCat, cat) { if (cat != activeCat) cat = activeCat }
    val shown = if (activeCat == "all") list else list.filter { themeStyleOf(it) == activeCat }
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
                    defs.forEach { (k, label) ->
                        val n = counts[k] ?: 0
                        if (k == "all" || n > 0) {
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
fun ThemeDock(sel: Int, onSel: (Int) -> Unit) {
    when (themeCustomDock(HqThemeState.current.id)) {
        "round" -> { THDockRound(sel, onSel); return }
        "text" -> { THDockText(sel, onSel); return }
    }
    when (themeStyleOf(HqThemeState.current)) {
        "magazine" -> MagazineDock(sel, onSel)
        "swiss" -> SwissDock(sel, onSel)
        "neon" -> NeonDock(sel, onSel)
        "hall" -> HallDock(sel, onSel)
        else -> ObsidianDock(sel, onSel)
    }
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
    var locked by remember { mutableStateOf(true) }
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
            SkyTile(Modifier.weight(1f), "剩余电量", HqCar.batteryText, "%")
            SkyTile(Modifier.weight(1f), "油量", HqCar.oilPctText, "%")
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkyTile(Modifier.weight(1f), "胎压", HqCar.tireText, "bar")
            SkyTile(Modifier.weight(1f), "车况", HqCar.carHealth, "")
        }
        Spacer(Modifier.height(14.dp))
        LockSlider(locked) { locked = !locked }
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
    var locked by remember { mutableStateOf(true) }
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
                Text(if (locked) "车门轻合，远行未止" else "已解锁 · 随时启程", color = Color.White, fontSize = 19.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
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
            Box(Modifier.clip(RoundedCornerShape(2.dp)).border(1.dp, Ink, RoundedCornerShape(2.dp)).thTap { locked = !locked }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text(if (locked) "解锁车辆" else "闭锁车辆", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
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
    var locked by remember { mutableStateOf(true) }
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
            SwissCell(Modifier.weight(1f), "续航", HqCar.rangeText, "km")
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            SwissCell(Modifier.weight(1f), "胎压", HqCar.tireText, "bar")
            SwissCell(Modifier.weight(1f), "车况", HqCar.carHealth)
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(220.dp).border(1.dp, Color(0xFF111111)).background(Color.White)) {
            if (car != null) Image(car, null, Modifier.matchParentSize().padding(6.dp), contentScale = ContentScale.Fit)
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.padding(horizontal = 20.dp)) {
            SwissRow(if (locked) "解锁车辆" else "闭锁车辆", if (locked) "已锁定 →" else "已解锁 →") { locked = !locked }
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
    var locked by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("// HQ-NET · ${HqCar.seriesShort} ${if (HqCar.onlineColorGreen) "ONLINE" else "OFFLINE"}", color = glow, fontSize = 11.sp, fontFamily = mono, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.Palette, "主题", tint = glow, modifier = Modifier.size(20.dp).thTap { onOpen("themes") })
        }
        Spacer(Modifier.height(8.dp))
        Text("SYSTEM READY", color = Color.White, fontSize = 30.sp, fontFamily = mono, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(3.dp))
        Text("VIN ${HqCar.vinText} · 2.5D", color = Color(0xFF7D8798), fontSize = 10.sp, fontFamily = mono, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NeonStat(Modifier.weight(1f), "BATT", HqCar.batteryPct, glow)
            NeonStat(Modifier.weight(1f), "RANGE", HqCar.rangeText, glow)
            NeonStat(Modifier.weight(1f), "TIRE", HqCar.tireText, glow)
        }
        Spacer(Modifier.height(16.dp))
        LockSlider(locked) { locked = !locked }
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
    var locked by remember { mutableStateOf(true) }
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
                    Box(Modifier.size(6.dp).background(if (locked) Gold else Color(0xFF34C759), CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(if (locked) "展厅模式 · 车辆已闭锁" else "展厅模式 · 车辆已解锁", color = hInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HallBtn(Modifier.weight(1f), if (locked) "解 锁 车 辆" else "闭 锁 车 辆") { locked = !locked }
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