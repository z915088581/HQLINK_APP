package com.hqzl.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.Date
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt

/* ============================================================
   在线反馈 / 反馈广场 —— 1:1 复刻旧版 0.0.0.162 的浅色液态玻璃样式。
   所有主题入口统一走这里，不受当前主题配色 / 壁纸影响。
   云端接口与字段沿用 162 的 moibox 反馈接口（见 FeedbackCloud）。
   ============================================================ */

private val FbRed = Color(0xFFD8232F)
private val FbRedHi = Color(0xFFF2554C)
private val FbInk = Color(0xFF0D1A2F)
private val FbInk2 = Color(0xFF5C6B82)
private val FbInk3 = Color(0xFF93A1B8)
private val FbGlass = Color(0x8FFFFFFF)
private val FbGlassBorder = Color(0xB8FFFFFF)
private val FbHair = Color(0x0F0F1E3C)
private val FbHair07 = Color(0x120F1E3C)
private val FbHair08 = Color(0x140F1E3C)
private val FbField = Color(0x9EFFFFFF)
private val FbInputBg = Color(0xC7FFFFFF)
private val FbSheetScrim = Color(0x4D0F192D)
private val FbSheetBg = Color(0xF2F8FBFF)
private val FbToastBg = Color(0xD6121A28)
private const val FB_API = FeedbackCloud.API_BASE
private const val FB_MAX_IMGS = 3
private const val FB_MAX_CONTENT = 500
private const val FB_MAX_REPLY = 300
private val FB_FORM_TYPES = listOf("建议", "故障", "体验", "其他")
private val FB_FILTER_TYPES = listOf("全部") + FB_FORM_TYPES

@Composable
internal fun FeedbackPageBody(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<FbItem>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf("") }
    val loadingRef = remember { AtomicBoolean(false) }

    var formType by remember { mutableStateOf("建议") }
    var input by remember { mutableStateOf("") }
    var images by remember { mutableStateOf<List<String>>(emptyList()) }
    var submitting by remember { mutableStateOf(false) }
    var processingImages by remember { mutableStateOf(false) }

    var filterType by remember { mutableStateOf("全部") }
    var query by remember { mutableStateOf("") }

    var replyTarget by remember { mutableStateOf<FbItem?>(null) }
    var replyText by remember { mutableStateOf("") }
    var replying by remember { mutableStateOf(false) }
    var lightboxUrl by remember { mutableStateOf<String?>(null) }

    var toastMsg by remember { mutableStateOf("") }
    var toastSeq by remember { mutableIntStateOf(0) }

    fun showToast(msg: String) {
        toastMsg = msg
        toastSeq++
    }
    LaunchedEffect(toastSeq) {
        val seq = toastSeq
        if (toastMsg.isNotEmpty()) {
            delay(2200)
            if (toastSeq == seq) toastMsg = ""
        }
    }

    fun networkError(e: Throwable, fallback: String): String =
        (e as? FbServerException)?.message?.takeIf { it.isNotBlank() } ?: fallback

    suspend fun loadFeedback(showTip: Boolean) {
        if (!loadingRef.compareAndSet(false, true)) return
        loading = true
        try {
            val res = withContext(Dispatchers.IO) { FeedbackCloud.list() }
            res.onSuccess { list ->
                items = list
                loaded = true
                loadError = ""
                if (showTip) showToast("反馈广场已刷新")
            }.onFailure { e ->
                val serverMsg = (e as? FbServerException)?.message.orEmpty()
                if (!loaded) {
                    loadError = serverMsg.ifBlank { "反馈广场暂时无法连接，请稍后重试" }
                }
                if (showTip) {
                    showToast(if (e is FbServerException) serverMsg.ifBlank { "刷新失败" } else "刷新失败，请检查网络")
                }
            }
        } finally {
            loadingRef.set(false)
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadFeedback(false) }

    BackHandler(enabled = lightboxUrl != null || replyTarget != null) {
        if (lightboxUrl != null) lightboxUrl = null else replyTarget = null
    }

    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        val remain = FB_MAX_IMGS - images.size
        if (remain <= 0) {
            showToast("最多上传 3 张图片")
            return@rememberLauncherForActivityResult
        }
        var picked = uris
        if (picked.size > remain) {
            showToast("最多 3 张，本次只添加前 $remain 张")
            picked = picked.take(remain)
        }
        if (picked.isEmpty()) return@rememberLauncherForActivityResult
        processingImages = true
        scope.launch {
            try {
                for (uri in picked) {
                    val res = withContext(Dispatchers.IO) { prepareFeedbackImage(ctx, uri) }
                    res.onSuccess { dataUrl ->
                        if (images.size >= FB_MAX_IMGS) {
                            showToast("最多上传 3 张图片")
                        } else {
                            images = images + dataUrl
                        }
                    }.onFailure { e ->
                        showToast(e.message ?: "图片处理失败")
                    }
                }
            } finally {
                processingImages = false
            }
        }
    }

    fun submitFeedback() {
        if (submitting) return
        if (processingImages) {
            showToast("图片正在处理，请稍候")
            return
        }
        val text = input.trim()
        if (text.length < 2) {
            showToast("请先填写反馈内容")
            return
        }
        submitting = true
        val author = FeedbackCloud.author()
        val cid = FeedbackCloud.clientId(ctx)
        val version = HqUpdate.currentVersion(ctx)
        val submittingImages = images
        val submittingType = formType.ifBlank { "建议" }
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                FeedbackCloud.create(submittingType, text, author, cid, submittingImages, version)
            }
            submitting = false
            res.onSuccess {
                input = ""
                images = emptyList()
                showToast("反馈已发布到广场")
                loaded = false
                loadFeedback(false)
            }.onFailure { e ->
                showToast(networkError(e, "发布失败，请检查网络"))
            }
        }
    }

    fun submitReply() {
        val target = replyTarget ?: return
        if (replying) return
        val text = replyText.trim()
        if (text.isEmpty()) {
            showToast("请先填写回复内容")
            return
        }
        replying = true
        val author = FeedbackCloud.author()
        val cid = FeedbackCloud.clientId(ctx)
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                FeedbackCloud.reply(target.id, text, author, cid)
            }
            replying = false
            res.onSuccess {
                replyTarget = null
                replyText = ""
                showToast("回复已发布")
                loaded = false
                loadFeedback(false)
            }.onFailure { e ->
                showToast(networkError(e, "回复失败，请检查网络"))
            }
        }
    }

    val filtered = remember(items, filterType, query) {
        val q = query.trim().lowercase()
        items.filter { it ->
            if (filterType != "全部" && it.type != filterType) return@filter false
            if (q.isEmpty()) return@filter true
            val hay = buildString {
                append(it.content).append(' ')
                append(it.author).append(' ')
                append(it.type).append(' ')
                it.replies.forEach { r -> append(r.content).append(' ').append(r.author).append(' ') }
            }.lowercase()
            hay.contains(q)
        }
    }

    val spin by rememberInfiniteTransition(label = "fbSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "fbSpinDeg",
    )

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFEEF2FA))) {
        val pageMaxH = maxHeight
        val pageMaxW = maxWidth
        FbBackdrop()
        Column(Modifier.fillMaxSize()) {
            // 顶部：返回 / 标题 / 刷新
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FbCircleIcon(Icons.Default.ArrowBack, "返回", onBack)
                Text(
                    "在线反馈",
                    color = FbInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                FbCircleIcon(Icons.Default.Refresh, "刷新", onClick = {
                    if (!loading) scope.launch { loadFeedback(true) }
                }, modifier = if (loading) Modifier.graphicsLayer { rotationZ = spin } else Modifier)
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "compose") {
                    FbComposeCard(
                        formType = formType,
                        onType = { formType = it },
                        input = input,
                        onInput = { input = it.take(FB_MAX_CONTENT) },
                        images = images,
                        onAddImage = {
                            if (processingImages) {
                                showToast("图片正在处理，请稍候")
                            } else if (images.size >= FB_MAX_IMGS) {
                                showToast("最多上传 3 张图片")
                            } else {
                                pickImages.launch("image/*")
                            }
                        },
                        onRemoveImage = { idx -> images = images.filterIndexed { i, _ -> i != idx } },
                        processing = processingImages,
                        submitting = submitting,
                        onSubmit = { submitFeedback() },
                    )
                }
                item(key = "tools") {
                    FbTools(
                        filterType = filterType,
                        onFilter = { filterType = it },
                        query = query,
                        onQuery = { query = it },
                    )
                }
                if (!loaded) {
                    item(key = "state") {
                        val text = if (loading || loadError.isBlank()) "正在同步反馈广场…" else loadError
                        FbEmpty(text)
                    }
                } else if (filtered.isEmpty()) {
                    item(key = "empty") {
                        FbEmpty(if (items.isNotEmpty()) "没有匹配的反馈" else "还没有反馈，来发布第一条吧")
                    }
                } else {
                    items(filtered, key = { it.id.ifBlank { it.hashCode().toString() } }) { item ->
                        FbCard(
                            item = item,
                            onImage = { raw -> FeedbackCloud.imageUrl(raw).takeIf { it.isNotBlank() }?.let { lightboxUrl = it } },
                            onReply = {
                                replyText = ""
                                replying = false
                                replyTarget = item
                            },
                        )
                    }
                }
            }
        }

        // 回复弹层
        replyTarget?.let { target ->
            val consume = remember { MutableInteractionSource() }
            Box(
                Modifier.matchParentSize().zIndex(60f).background(FbSheetScrim)
                    .clickable(interactionSource = consume, indication = null) { if (!replying) replyTarget = null }
            )
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().zIndex(61f)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(FbSheetBg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 26.dp)
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x260F1E3C)))
                Spacer(Modifier.height(14.dp))
                Text("回复反馈", color = FbInk, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                val quote = buildString {
                    append(target.author.ifBlank { "匿名车友" }).append("：")
                    append(target.content.take(80))
                    if (target.content.length > 80) append('…')
                }
                Text(quote, color = FbInk2, fontSize = 13.sp, lineHeight = 23.4.sp)
                Spacer(Modifier.height(12.dp))
                FbReplyField(
                    value = replyText,
                    onValueChange = { replyText = it.take(FB_MAX_REPLY) },
                )
                Spacer(Modifier.height(16.dp))
                FbPrimaryButton(
                    text = if (replying) "发送中…" else "发布回复",
                    enabled = !replying,
                    height = 54.dp,
                    radius = 18.dp,
                    fontSize = 16.sp,
                    onClick = { submitReply() },
                )
            }
        }

        // 图片查看底部弹层（沿用 162 的 sheet + fb-img-view 样式）
        lightboxUrl?.let { url ->
            val consume = remember { MutableInteractionSource() }
            Box(
                Modifier.matchParentSize().zIndex(70f).background(FbSheetScrim)
                    .clickable(interactionSource = consume, indication = null) { lightboxUrl = null }
            )
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().zIndex(71f)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(FbSheetBg)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 26.dp)
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x260F1E3C)))
                Spacer(Modifier.height(14.dp))
                val state = rememberFbBitmap(url, 1600)
                val shape = RoundedCornerShape(16.dp)
                when {
                    state.bitmap != null -> Image(
                        bitmap = state.bitmap,
                        contentDescription = "反馈图片",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = pageMaxH * 0.68f).clip(shape).background(Color.White),
                    )
                    state.failed -> Box(
                        Modifier.fillMaxWidth().height(180.dp).clip(shape).background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) { Text("图片加载失败", color = FbInk3, fontSize = 12.sp) }
                    else -> Box(
                        Modifier.fillMaxWidth().height(220.dp).clip(shape).background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = FbRed, strokeWidth = 2.dp, modifier = Modifier.size(22.dp)) }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(18.dp))
                        .background(Color(0xC7FFFFFF)).border(1.dp, FbHair08, RoundedCornerShape(18.dp))
                        .thTap { lightboxUrl = null },
                    contentAlignment = Alignment.Center,
                ) { Text("关闭", color = FbInk, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }

        // 162 同款深色 Toast（在弹层之上）
        if (toastMsg.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.BottomCenter).zIndex(80f).padding(bottom = 96.dp)
                    .widthIn(max = pageMaxW * 0.84f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    toastMsg,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(FbToastBg)
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                )
            }
        }
    }
}

@Composable
private fun FbBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // linear-gradient(160deg,#f7f9fd 0%, #e7edf8 100%)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFF7F9FD), Color(0xFFE7EDF8)),
                start = Offset(w * 0.15f, 0f),
                end = Offset(w * 0.85f, h),
            ),
            size = size,
        )
        // radial-gradient(110% 80% at 100% 0%, #ffe9e4, transparent 55%)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE9E4), Color(0x00FFE9E4)),
                center = Offset(w, 0f),
                radius = w * 1.18f,
            ),
            size = size,
        )
        // radial-gradient(120% 90% at 0% 100%, #dbe8ff, transparent 55%)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFDBE8FF), Color(0x00DBE8FF)),
                center = Offset(0f, h),
                radius = w * 1.28f,
            ),
            size = size,
        )
        // 三枚柔和光斑（近似 162 的 blur(70px)）
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x61FF6259), Color(0x00FF6259)),
                center = Offset(w * 1.02f, -h * 0.02f),
                radius = w * 0.66f,
            ),
            radius = w * 0.66f,
            center = Offset(w * 1.02f, -h * 0.02f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x576EA8FF), Color(0x006EA8FF)),
                center = Offset(-w * 0.04f, h * 0.98f),
                radius = w * 0.76f,
            ),
            radius = w * 0.76f,
            center = Offset(-w * 0.04f, h * 0.98f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4D7DE3D0), Color(0x007DE3D0)),
                center = Offset(w * 1.04f, h * 0.46f),
                radius = w * 0.48f,
            ),
            radius = w * 0.48f,
            center = Offset(w * 1.04f, h * 0.46f),
        )
    }
}

@Composable
private fun FbCircleIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(40.dp)
            .shadow(8.dp, CircleShape, clip = false, ambientColor = Color(0x33203A6E), spotColor = Color(0x33142850))
            .clip(CircleShape)
            .background(Color(0x94FFFFFF))
            .border(1.dp, Color(0xD9FFFFFF), CircleShape)
            .thTap { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = FbInk, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun FbGlassCard(modifier: Modifier = Modifier, radius: Dp = 24.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .shadow(10.dp, shape, clip = false, ambientColor = Color(0x33182A4E), spotColor = Color(0x2E182A4E))
            .clip(shape)
            .background(FbGlass)
            .border(1.dp, FbGlassBorder, shape),
        content = content,
    )
}

@Composable
private fun FbComposeCard(
    formType: String,
    onType: (String) -> Unit,
    input: String,
    onInput: (String) -> Unit,
    images: List<String>,
    onAddImage: () -> Unit,
    onRemoveImage: (Int) -> Unit,
    processing: Boolean,
    submitting: Boolean,
    onSubmit: () -> Unit,
) {
    FbGlassCard(Modifier.fillMaxWidth(), radius = 24.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FB_FORM_TYPES.forEach { type ->
                    val on = formType == type
                    val shape = RoundedCornerShape(16.dp)
                    val base = Modifier.weight(1f).height(32.dp)
                    val decorated = if (on) {
                        base.shadow(8.dp, shape, clip = false, ambientColor = FbRed.copy(alpha = 0.35f), spotColor = FbRed.copy(alpha = 0.55f))
                            .clip(shape)
                            .background(Brush.verticalGradient(listOf(FbRedHi, FbRed)))
                    } else {
                        base.clip(shape).background(Color(0x9EFFFFFF)).border(1.dp, FbHair, shape)
                    }
                    Box(
                        decorated.thTap { onType(type) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(type, color = if (on) Color.White else FbInk2, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            var inputFocused by remember { mutableStateOf(false) }
            val inputShape = RoundedCornerShape(18.dp)
            BasicTextField(
                value = input,
                onValueChange = onInput,
                modifier = Modifier.fillMaxWidth().onFocusChanged { inputFocused = it.isFocused },
                textStyle = TextStyle(color = FbInk, fontSize = 14.sp, lineHeight = 21.7.sp),
                cursorBrush = SolidColor(FbRed),
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 84.dp)
                            .clip(inputShape)
                            .background(Color(0x9EFFFFFF))
                            .border(1.dp, if (inputFocused) FbRed.copy(alpha = 0.4f) else FbHair, inputShape)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        if (input.isEmpty()) {
                            Text("写下你的反馈，所有用户可见…", color = FbInk3, fontSize = 14.sp, lineHeight = 21.7.sp)
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(10.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val btnShape = RoundedCornerShape(17.dp)
                Row(
                    Modifier.height(34.dp).clip(btnShape).background(Color(0xA6FFFFFF))
                        .border(1.dp, FbHair07, btnShape).thTap(enabled = !processing) { onAddImage() }
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = FbInk2, modifier = Modifier.size(15.dp))
                    Text("添加图片", color = FbInk2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (processing) "正在处理图片…" else "最多 3 张", color = FbInk3, fontSize = 11.sp)
            }

            if (images.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    images.forEachIndexed { idx, dataUrl ->
                        val prevShape = RoundedCornerShape(14.dp)
                        Box(Modifier.size(72.dp).clip(prevShape).background(Color.White).border(1.dp, FbHair07, prevShape)) {
                            FbRemoteImage(dataUrl, 260, Modifier.fillMaxSize(), prevShape, ContentScale.Crop)
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(CircleShape)
                                    .background(Color(0xB8141822)).thTap { onRemoveImage(idx) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "移除图片", tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            FbPrimaryButton(
                text = if (submitting) "发布中…" else "发布到广场",
                enabled = !submitting,
                height = 46.dp,
                radius = 16.dp,
                fontSize = 14.sp,
                onClick = onSubmit,
            )
        }
    }
}

@Composable
private fun FbPrimaryButton(
    text: String,
    enabled: Boolean,
    height: Dp,
    radius: Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier.fillMaxWidth().height(height)
            .shadow(12.dp, shape, clip = false, ambientColor = FbRed.copy(alpha = if (enabled) 0.45f else 0f), spotColor = FbRed.copy(alpha = if (enabled) 0.55f else 0f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(FbRedHi, FbRed)))
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .thTap(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FbTools(
    filterType: String,
    onFilter: (String) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 2.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FB_FILTER_TYPES.forEach { type ->
                val on = filterType == type
                val shape = RoundedCornerShape(15.dp)
                val mod = if (on) {
                    Modifier.height(30.dp).clip(shape).background(Color(0x1ACE202C)).border(1.dp, Color(0x38CE202C), shape)
                } else {
                    Modifier.height(30.dp).clip(shape).background(Color(0x8FFFFFFF)).border(1.dp, Color(0xD1FFFFFF), shape)
                }
                Box(
                    mod.thTap { onFilter(type) }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(type, color = if (on) FbRed else FbInk2, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        val searchShape = RoundedCornerShape(18.dp)
        var searchFocused by remember { mutableStateOf(false) }
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().onFocusChanged { searchFocused = it.isFocused },
            textStyle = TextStyle(color = FbInk, fontSize = 13.sp),
            cursorBrush = SolidColor(FbRed),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().height(44.dp)
                        .clip(searchShape)
                        .background(Color(0x9EFFFFFF))
                        .border(1.dp, if (searchFocused) FbRed.copy(alpha = 0.28f) else Color(0xD9FFFFFF), searchShape)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = FbInk3, modifier = Modifier.size(16.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text("搜索反馈或用户…", color = FbInk3, fontSize = 13.sp)
                        }
                        inner()
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).background(Color(0x240F1E3C)).thTap { onQuery("") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "清空", tint = Color.White, modifier = Modifier.size(11.dp))
                        }
                    }
                }
            },
        )
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun FbEmpty(text: String) {
    Text(
        text,
        color = FbInk3,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 30.dp),
    )
}

@Composable
private fun FbCard(
    item: FbItem,
    onImage: (String) -> Unit,
    onReply: () -> Unit,
) {
    val author = item.author.ifBlank { "匿名车友" }
    val replies = item.replies
    val urls = item.images.map { FeedbackCloud.imageUrl(it) }.filter { it.isNotBlank() }.take(FB_MAX_IMGS)
    FbGlassCard(Modifier.fillMaxWidth(), radius = 22.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(FbRedHi, FbRed))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        author.take(1).ifEmpty { "匿" },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        author,
                        color = FbInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    val postVersion = item.version.trim().trimStart('v', 'V').let { if (it.isBlank()) "" else if (it.first().isDigit()) "v$it" else it }
                    val postMeta = listOf(
                        fbTimeText(item.ts),
                        item.ip.trim().takeIf { it.isNotEmpty() }?.let { "IP $it" } ?: "",
                        postVersion,
                    ).filter { it.isNotEmpty() }.joinToString(" · ")
                    Text(postMeta, color = FbInk3, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(9.dp)).background(Color(0x14CE202C)).padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(item.type.ifBlank { "其他" }, color = FbRed, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            Spacer(Modifier.height(10.dp))
            SelectionContainer {
                Text(item.content, color = FbInk, fontSize = 14.sp, lineHeight = 22.4.sp)
            }

            if (urls.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    urls.forEach { url ->
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier.size(88.dp).clip(shape).background(Color.White).border(1.dp, FbHair07, shape)
                                .thTap { onImage(url) },
                        ) {
                            FbRemoteImage(url, 320, Modifier.fillMaxSize(), shape, ContentScale.Crop)
                        }
                    }
                }
            }

            if (replies.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x7AFFFFFF))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            replies.forEach { r ->
                                val ra = r.author.ifBlank { "匿名车友" }
                                val t = fbTimeText(r.ts)
                                Text(
                                    text = buildAnnotatedString {
                                        pushStyle(SpanStyle(color = FbInk, fontWeight = FontWeight.Bold, fontSize = 12.5.sp))
                                        append(ra)
                                        append("  ")
                                        pop()
                                        pushStyle(SpanStyle(color = FbInk2, fontSize = 12.5.sp))
                                        append(r.content)
                                        pop()
                                        if (t.isNotEmpty()) {
                                            pushStyle(SpanStyle(color = FbInk3, fontSize = 10.5.sp))
                                            append("  ")
                                            append(t)
                                            pop()
                                        }
                                    },
                                    lineHeight = 19.4.sp,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${replies.size} 条回复", color = FbInk3, fontSize = 10.5.sp)
                val rShape = RoundedCornerShape(14.dp)
                Box(
                    Modifier.height(28.dp).clip(rShape).background(Color(0x99FFFFFF)).border(1.dp, FbHair, rShape)
                        .thTap { onReply() }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("回复", color = FbInk2, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FbReplyField(value: String, onValueChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        textStyle = TextStyle(color = FbInk, fontSize = 13.sp, lineHeight = 20.2.sp),
        cursorBrush = SolidColor(FbRed),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 88.dp)
                    .clip(shape)
                    .background(FbInputBg)
                    .border(1.dp, if (focused) FbRed.copy(alpha = 0.45f) else FbHair08, shape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (value.isEmpty()) {
                    Text("写下你的回复…", color = FbInk3, fontSize = 12.5.sp, lineHeight = 20.2.sp)
                }
                inner()
            }
        },
    )
}

/* ================= 时间 / 图片 ================= */

private fun fbTimeText(ts: Long): String {
    if (ts <= 0L) return ""
    return try {
        val d = Date(ts)
        val now = Date()
        val diff = (now.time - d.time) / 1000
        if (diff < 60) return "刚刚"
        if (diff < 3600) return "${diff / 60} 分钟前"
        val c1 = Calendar.getInstance().apply { time = d }
        val c2 = Calendar.getInstance().apply { time = now }
        val sameDay = c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) && c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
        val hh = c1.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
        val mm = c1.get(Calendar.MINUTE).toString().padStart(2, '0')
        if (diff < 86400 && sameDay) "$hh:$mm"
        else "${c1.get(Calendar.MONTH) + 1}月${c1.get(Calendar.DAY_OF_MONTH)}日 $hh:$mm"
    } catch (_: Exception) {
        ""
    }
}

private val fbImageCache = object : LruCache<String, ImageBitmap>(64) {}

private data class FbBitmapState(
    val bitmap: ImageBitmap? = null,
    val loading: Boolean = true,
    val failed: Boolean = false,
)

private fun fbCacheKey(url: String, maxEdge: Int): String = "$maxEdge:${url.length}:${url.hashCode()}"

private fun decodeFbImage(rawUrl: String, maxEdge: Int): ImageBitmap? {
    val url = FeedbackCloud.imageUrl(rawUrl)
    if (url.isEmpty()) return null
    val bytes: ByteArray = when {
        url.startsWith("data:image/", ignoreCase = true) -> {
            val comma = url.indexOf(',')
            if (comma < 0) return null
            try {
                Base64.decode(url.substring(comma + 1), Base64.DEFAULT)
            } catch (_: Exception) {
                return null
            }
        }
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> {
            val req = okhttp3.Request.Builder().url(url).header("Accept", "image/*").get().build()
            try {
                FeedbackCloud.http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return null
                    resp.body?.bytes() ?: return null
                }
            } catch (_: Exception) {
                return null
            }
        }
        else -> return null
    }
    if (bytes.isEmpty()) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        bmp.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun rememberFbBitmap(rawUrl: String, maxEdge: Int): FbBitmapState {
    val key = remember(rawUrl, maxEdge) { fbCacheKey(rawUrl, maxEdge) }
    val cached = remember(key) { fbImageCache.get(key) }
    val state by produceState(
        initialValue = if (cached != null) FbBitmapState(bitmap = cached, loading = false) else FbBitmapState(),
        key1 = rawUrl,
        key2 = maxEdge,
    ) {
        if (value.bitmap == null) {
            val bmp = withContext(Dispatchers.IO) { decodeFbImage(rawUrl, maxEdge) }
            if (bmp != null) {
                fbImageCache.put(key, bmp)
                value = FbBitmapState(bitmap = bmp, loading = false)
            } else {
                value = FbBitmapState(loading = false, failed = true)
            }
        }
    }
    return state
}

@Composable
private fun FbRemoteImage(
    rawUrl: String,
    maxEdge: Int,
    modifier: Modifier,
    shape: RoundedCornerShape,
    contentScale: ContentScale,
) {
    val state = rememberFbBitmap(rawUrl, maxEdge)
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            state.bitmap != null -> Image(
                bitmap = state.bitmap,
                contentDescription = "反馈图片",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize().clip(shape),
            )
            state.failed -> Text("图片\n加载失败", color = FbInk3, fontSize = 9.5.sp, lineHeight = 13.sp, textAlign = TextAlign.Center)
            else -> CircularProgressIndicator(color = FbRed, strokeWidth = 1.8.dp, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * 按 162 的 readPhotoData 规则处理图片：
 * 最长边压到 1600、白底 JPEG 0.84；若 dataUrl 仍超过 4.5MB，则每次缩至 0.76 倍、质量 0.78（最多 4 轮）。
 */
private fun prepareFeedbackImage(ctx: Context, uri: Uri): Result<String> = runCatching {
    val resolver = ctx.contentResolver
    val size = try {
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    } catch (_: Exception) {
        -1L
    }
    if (size == 0L) throw IllegalStateException("图片文件为空")
    if (size > 30L * 1024 * 1024) throw IllegalStateException("单张图片过大，请选择 30MB 以内的照片")
    val src = decodeUriScaled(ctx, uri, 1600)
        ?: throw IllegalStateException("无法读取图片，可能是 HEIC 等特殊格式，请用系统截图或转为 JPG 后重试")
    var cur: Bitmap = src
    try {
        val firstScale = kotlin.math.min(1f, 1600f / max(cur.width, cur.height).toFloat())
        if (firstScale < 1f) {
            val nw = max(1, (cur.width * firstScale).roundToInt())
            val nh = max(1, (cur.height * firstScale).roundToInt())
            val scaled = Bitmap.createScaledBitmap(cur, nw, nh, true)
            if (scaled !== cur) cur = scaled
        }
        var quality = 84
        var guard = 0
        var dataUrl: String? = null
        while (dataUrl == null) {
            val flat = Bitmap.createBitmap(cur.width, cur.height, Bitmap.Config.ARGB_8888)
            val cv = AndroidCanvas(flat)
            cv.drawColor(AndroidColor.WHITE)
            cv.drawBitmap(cur, 0f, 0f, null)
            val bos = ByteArrayOutputStream()
            flat.compress(Bitmap.CompressFormat.JPEG, quality, bos)
            flat.recycle()
            val bytes = bos.toByteArray()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val candidate = "data:image/jpeg;base64,$b64"
            if (candidate.length <= 4_718_592 || max(cur.width, cur.height) <= 720 || guard >= 4) {
                dataUrl = candidate
                break
            }
            guard++
            val nw = max(1, (cur.width * 0.76f).roundToInt())
            val nh = max(1, (cur.height * 0.76f).roundToInt())
            val next = Bitmap.createScaledBitmap(cur, nw, nh, true)
            if (cur !== src) cur.recycle()
            cur = next
            quality = 78
        }
        dataUrl!!
    } finally {
        if (cur !== src) runCatching { cur.recycle() }
        runCatching { src.recycle() }
    }
}