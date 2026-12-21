package com.hqzl.car

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val navigationSaver = listSaver<AppNavigation, Any>(
    save = { listOf(it.tab, it.savedSubpageKey()) },
    restore = { AppNavigation.restore(it.getOrNull(0) as? Int, it.getOrNull(1) as? String) },
)

@Composable
internal fun HqApp() {
    var navigation by rememberSaveable(stateSaver = navigationSaver) { mutableStateOf(AppNavigation()) }
    val (tab, sub, radial) = navigation
    fun open(route: SubpageRoute) {
        navigation = navigation.change(NavigationAction.OpenSubpage, route = route)
    }
    fun closeRadial() {
        navigation = navigation.change(NavigationAction.CloseRadial)
    }
    val appCtx = LocalContext.current
    LaunchedEffect(Unit) { HqThemeStore.load(appCtx) }
    // 真实账号态：启动/切页/切主题/主题库回调后都从 hq 预读取最新登录态，并按账号拉取真实车况/位置/驾驶数据
    LaunchedEffect(tab, sub, HqThemeState.current.id, HqAccount.vehicleScope) {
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
                    0 -> CarPage(::open) { i, c ->
                        navigation = navigation.change(NavigationAction.OpenRadial, anchor = RadialState(i, c))
                    }
                    1 -> ServicePage(::open)
                    else -> MinePage(::open)
                }
            }
            if (sub == null) {
                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) {
                    ThemeDock(tab) { navigation = navigation.change(NavigationAction.SelectTab, selected = it) }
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
                    AppSubpage(s) {
                        if (navigation.subpage == s) navigation = navigation.change(NavigationAction.CloseSubpage)
                    }
                }
            }
        }
        radial?.let { r -> RadialMenu(r, ::closeRadial, ::closeRadial) }
    }
    BackHandler(enabled = sub != null || radial != null) {
        navigation = navigation.change(NavigationAction.Back)
    }
}

/* ================= 一级：爱车 ================= */
@Composable
private fun CarPage(onOpen: (SubpageRoute) -> Unit, onRadial: (Int, Offset) -> Unit) {
    // 换主题时：旧主题首页淡出，新主题略微放大淡入（46 套独立主题 + 模板风格全部走这层过渡）
    val themeId = HqThemeState.current.id
    Column(Modifier.fillMaxSize()) {
        VehicleReadStatusNotice()
        AnimatedContent(
            targetState = themeId,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(320))) togetherWith fadeOut(tween(160))
            },
            label = "themeHome"
        ) { id ->
            Box(Modifier.fillMaxSize()) {
                // Older custom theme callbacks use stable string keys; resolve and validate here.
                ThemeHomeRenderer(id, { key -> SubpageRoute.fromKey(key)?.let(onOpen) }, onRadial)
            }
        }
    }
}

@Composable
internal fun VehicleReadStatusNotice() {
    val context = LocalContext.current
    val retry: (() -> Unit)? = if (HqCar.canRetrySync) ({ HqCar.sync(context, force = true) }) else null
    VehicleSyncNotice(HqCar.syncNotice, retry)
}

@Composable
internal fun VehicleSyncNotice(text: String?, onRetry: (() -> Unit)? = null) {
    if (text.isNullOrBlank()) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(
            text = text,
            color = Ink2,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (onRetry != null) TextButton(onClick = onRetry) { Text("重试同步") }
    }
}

@Composable
private fun ThemeHomeRenderer(id: String, onOpen: (String) -> Unit, onRadial: (Int, Offset) -> Unit) {
    // 逐套独立主题首页（每套主题自己的布局，不走 6 套模板）
    val current = HqThemeState.current
    val th = HqThemeStore.themes.firstOrNull { it.id == id } ?: current
    // An animated outgoing page may no longer be in the catalog: resolve its own ID.
    val profile = if (th.id == id) th.profile else remember(id) { ThemeProfiles.resolve(id) }
    if (profile != null && ThemeCustomHome(profile.layoutKey, onOpen)) return
    when (themeStyleOf(th)) {
        "sky" -> HomeSky(onOpen, onRadial)
        "magazine" -> HomeMagazine(onOpen)
        "swiss" -> HomeSwiss(onOpen)
        "neon" -> HomeNeon(onOpen, onRadial)
        "hall" -> HomeHall(onOpen)
        else -> HomeObsidian(onOpen, onRadial)
    }
}
