package com.hqzl.car

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ============================================================
   全主题统一底部 Dock：
   - 底部渐隐遮罩 + 主题化玻璃面板（所有主题都有清晰托底）
   - 急救 / 停车拍照移到爱车页右上角（HomeTopActions）
   - 每个主题保留自身 Dock 形态（圆钮 / 文字 / 杂志 / 瑞士 / 霓虹 / 展厅），
     选中项统一升级为带主题色的玻璃胶囊 + 图标/文字强调
   ============================================================ */

private val dockNavLabels = listOf("爱车", "服务", "我的")
private val dockNavIcons: List<ImageVector> = listOf(
    Icons.Default.DirectionsCar,
    Icons.Default.Build,
    Icons.Default.Person,
)
private val dockEmergencyRed = Color(0xFFD7263D)

@Composable
internal fun ThemeDockDeck(
    sel: Int,
    onSel: (Int) -> Unit,
) {
    val theme = HqThemeState.current
    val style = themeStyleOf(theme)
    val kind = theme.dockKind
    val dark = theme.dark
    val accent = dockAccent(theme, style)
    val panelShape = dockPanelShape(style)
    val bg0 = theme.palette.bg0

    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                val extra = 54.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.34f to bg0.copy(alpha = if (dark) 0.30f else 0.24f),
                            0.70f to bg0.copy(alpha = if (dark) 0.72f else 0.64f),
                            1f to bg0.copy(alpha = if (dark) 0.94f else 0.90f),
                        ),
                        startY = -extra,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, -extra),
                    size = Size(size.width, size.height + extra),
                )
            }
            .animateContentSize(tween(220))
            .padding(start = 14.dp, end = 14.dp, bottom = 6.dp)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .dockGlassPanel(panelShape, style, dark, theme, accent)
                .padding(vertical = 3.dp)
        ) {
            when (kind) {
                ThemeDockKind.ROUND -> DockNavRound(sel, onSel, style, dark, theme, accent)
                ThemeDockKind.TEXT -> DockNavText(sel, onSel, style, dark, theme, accent)
                ThemeDockKind.FAMILY, null -> DockNavFamily(sel, onSel, style, dark, theme, accent)
            }
        }
    }
}

/* ---------------- 色彩 / 形状 ---------------- */

private fun dockAccent(theme: HqTheme, style: String): Color {
    if (style == "swiss") return if (theme.dark) Color.White else Color(0xFF111111)
    val base = if (style == "neon") Color(0xFF4DD8FF) else theme.accent
    return when {
        style == "neon" -> base
        theme.dark -> lerp(base, Color.White, 0.14f)
        else -> lerp(base, Color(0xFF0A1A30), 0.42f)
    }
}

private fun dockPanelShape(style: String): Shape = when (style) {
    "neon" -> CutCornerShape(14.dp)
    "swiss" -> RoundedCornerShape(8.dp)
    "hall" -> RoundedCornerShape(8.dp)
    "magazine" -> RoundedCornerShape(28.dp)
    else -> RoundedCornerShape(30.dp)
}

private fun dockPillShape(style: String): Shape = when (style) {
    "neon" -> CutCornerShape(8.dp)
    "swiss" -> RoundedCornerShape(5.dp)
    "hall" -> RoundedCornerShape(6.dp)
    "magazine" -> RoundedCornerShape(20.dp)
    else -> RoundedCornerShape(22.dp)
}

private fun dockPanelSurface(theme: HqTheme, style: String, dark: Boolean): Color = when (style) {
    "swiss" -> if (dark) Color(0xF2161616) else Color(0xF5FAFAF8)
    "neon" -> Color(0xF20A0C13)
    "hall" -> if (dark) Color(0xF2131010) else Color(0xF5F7F1E6)
    "magazine" -> if (dark) Color(0xF21C1916) else Color(0xF5F8F3EA)
    else -> theme.palette.card.copy(alpha = 0.94f)
}

private fun dockDivider(theme: HqTheme, style: String, dark: Boolean, accent: Color): Color = when (style) {
    "neon" -> accent.copy(alpha = 0.22f)
    "swiss" -> if (dark) Color.White.copy(alpha = 0.22f) else Color(0xFF111111).copy(alpha = 0.20f)
    "hall", "magazine" -> accent.copy(alpha = if (dark) 0.30f else 0.24f)
    else -> theme.palette.ink.copy(alpha = if (dark) 0.12f else 0.08f)
}

private fun Modifier.dockGlassPanel(
    shape: Shape,
    style: String,
    dark: Boolean,
    theme: HqTheme,
    accent: Color,
): Modifier {
    val surface = dockPanelSurface(theme, style, dark)
    val top = lerp(surface, Color.White, if (dark) 0.12f else 0.28f)
    val bottom = lerp(surface, Color.Black, if (dark) 0.16f else 0.035f)
    val borderBrush = when (style) {
        "neon" -> Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.30f)))
        "hall" -> Brush.verticalGradient(listOf(accent.copy(alpha = 0.72f), accent.copy(alpha = 0.28f)))
        "swiss" -> Brush.verticalGradient(
            listOf(
                if (dark) Color.White.copy(alpha = 0.48f) else Color(0xFF111111).copy(alpha = 0.82f),
                if (dark) Color.White.copy(alpha = 0.20f) else Color(0xFF111111).copy(alpha = 0.46f),
            )
        )
        "magazine" -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.24f else 0.85f),
                accent.copy(alpha = 0.36f),
            )
        )
        else -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.30f else 0.88f),
                theme.palette.cardLine.copy(alpha = if (dark) 0.30f else 0.55f),
            )
        )
    }
    val borderWidth = if (style == "swiss") 1.5.dp else 1.dp
    return this
        .shadow(
            elevation = 18.dp,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.18f),
            spotColor = Color.Black.copy(alpha = 0.24f),
        )
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, surface, bottom)))
        .border(borderWidth, borderBrush, shape)
}

/* ---------------- 急救 / 停车拍照：爱车页右上角 ---------------- */

@Composable
internal fun HomeTopActions(onAid: () -> Unit, onPhoto: () -> Unit) {
    val theme = HqThemeState.current
    val accent = theme.accent
    val redDominant = accent.red > accent.green * 1.18f && accent.red > accent.blue * 1.18f
    val photoTint = if (redDominant) {
        if (theme.dark) lerp(Color(0xFF4E9AD6), Color.White, 0.08f) else lerp(Color(0xFF2F78B7), Color(0xFF0A1A30), 0.18f)
    } else accent
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 18.dp, top = 8.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeTopAction(Icons.Default.Phone, "急救", dockEmergencyRed, onAid)
        Spacer(Modifier.width(8.dp))
        HomeTopAction(Icons.Default.PhotoCamera, "停车拍照", photoTint, onPhoto)
    }
}

@Composable
private fun HomeTopAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.height(34.dp).clip(shape)
            .background(Card.copy(alpha = 0.90f))
            .border(1.dp, tint.copy(alpha = 0.34f), shape)
            .thTap { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(5.dp))
        Text(label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/* ---------------- Dock 形态：圆钮 ---------------- */

@Composable
private fun DockNavRound(
    sel: Int,
    onSel: (Int) -> Unit,
    style: String,
    dark: Boolean,
    theme: HqTheme,
    accent: Color,
) {
    val unselectedBg = lerp(
        dockPanelSurface(theme, style, dark),
        theme.palette.ink,
        if (dark) 0.07f else 0.045f,
    )
    val selectedBg = lerp(unselectedBg, accent, if (dark) 0.42f else 0.30f)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dockNavLabels.forEachIndexed { i, name ->
            val on = sel == i
            val bg by animateColorAsState(if (on) selectedBg else unselectedBg, tween(240), label = "dockRoundBg")
            val border by animateColorAsState(
                if (on) accent.copy(alpha = 0.72f) else theme.palette.cardLine.copy(alpha = if (dark) 0.35f else 0.55f),
                tween(240),
                label = "dockRoundBorder",
            )
            val iconTc by animateColorAsState(if (on) accent else theme.palette.ink2, tween(240), label = "dockRoundIcon")
            val labelTc by animateColorAsState(if (on) theme.palette.ink else theme.palette.ink2, tween(240), label = "dockRoundLabel")
            val scale by animateFloatAsState(
                if (on) 1.06f else 1f,
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                label = "dockRoundScale",
            )
            Column(
                Modifier.weight(1f).thTap { onSel(i) }.padding(vertical = 1.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(40.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(CircleShape)
                        .background(bg)
                        .border(1.dp, border, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(dockNavIcons[i], name, tint = iconTc, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    name,
                    color = labelTc,
                    fontSize = 10.5.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

/* ---------------- Dock 形态：文字 ---------------- */

@Composable
private fun DockNavText(
    sel: Int,
    onSel: (Int) -> Unit,
    style: String,
    dark: Boolean,
    theme: HqTheme,
    accent: Color,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dockNavLabels.forEachIndexed { i, name ->
            val on = sel == i
            val active by animateFloatAsState(
                if (on) 1f else 0f,
                spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
                label = "dockTextActive",
            )
            val tc by animateColorAsState(if (on) theme.palette.ink else theme.palette.ink2, tween(240), label = "dockTextTc")
            val barColor by animateColorAsState(if (on) accent else Color.Transparent, tween(240), label = "dockTextBar")
            val barW by animateDpAsState(
                if (on) 22.dp else 8.dp,
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                label = "dockTextBarW",
            )
            val pill = RoundedCornerShape(16.dp)
            Column(
                Modifier.weight(1f).thTap { onSel(i) }.padding(vertical = 2.dp, horizontal = 1.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.fillMaxWidth().height(32.dp).clip(pill)
                        .background(accent.copy(alpha = (if (dark) 0.16f else 0.10f) * active))
                        .border(1.dp, accent.copy(alpha = 0.26f * active), pill),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name,
                        color = tc,
                        fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Medium,
                        letterSpacing = 2.sp,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier.width(barW).height(3.dp).clip(RoundedCornerShape(2.dp)).background(barColor)
                )
            }
        }
    }
}

/* ---------------- Dock 形态：主题家族 ---------------- */

@Composable
private fun DockNavFamily(
    sel: Int,
    onSel: (Int) -> Unit,
    style: String,
    dark: Boolean,
    theme: HqTheme,
    accent: Color,
) {
    when (style) {
        "magazine" -> DockFamilyTextRow(sel, onSel, style, dark, theme, accent, serif = true)
        "hall" -> DockFamilyTextRow(sel, onSel, style, dark, theme, accent, serif = true)
        "swiss" -> DockFamilySwissRow(sel, onSel, dark, theme)
        "neon" -> DockFamilyIconRow(sel, onSel, style, dark, theme, accent, monospace = true)
        else -> DockFamilyIconRow(sel, onSel, style, dark, theme, accent, monospace = false)
    }
}

@Composable
private fun DockFamilyIconRow(
    sel: Int,
    onSel: (Int) -> Unit,
    style: String,
    dark: Boolean,
    theme: HqTheme,
    accent: Color,
    monospace: Boolean,
) {
    val pillShape = dockPillShape(style)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dockNavLabels.forEachIndexed { i, name ->
            val on = sel == i
            val active by animateFloatAsState(
                if (on) 1f else 0f,
                spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
                label = "dockFamActive",
            )
            val iconTc by animateColorAsState(
                when {
                    on && style == "neon" -> accent
                    on -> accent
                    else -> theme.palette.ink2.copy(alpha = 0.82f)
                },
                tween(240),
                label = "dockFamIcon",
            )
            val textTc by animateColorAsState(
                when {
                    on && style == "neon" -> accent
                    on -> theme.palette.ink
                    style == "neon" -> Color(0xFF7D8798)
                    else -> theme.palette.ink2
                },
                tween(240),
                label = "dockFamText",
            )
            val pillBg = Brush.verticalGradient(
                listOf(
                    accent.copy(alpha = (if (dark) 0.22f else 0.15f) * active),
                    accent.copy(alpha = (if (dark) 0.09f else 0.06f) * active),
                )
            )
            val pillBorder = accent.copy(alpha = if (style == "neon") 0.62f * active else 0.32f * active)
            val scale by animateFloatAsState(
                if (on) 1.02f else 1f,
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                label = "dockFamScale",
            )
            Box(
                Modifier.weight(1f).padding(horizontal = 1.dp).height(50.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(pillShape)
                    .background(pillBg)
                    .border(1.dp, pillBorder, pillShape)
                    .thTap { onSel(i) },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        dockNavIcons[i],
                        name,
                        tint = iconTc,
                        modifier = Modifier.size(if (monospace) 18.dp else 19.dp),
                    )
                    Spacer(Modifier.width(if (monospace) 6.dp else 7.dp))
                    Text(
                        name,
                        color = textTc,
                        fontSize = if (monospace) 12.sp else 13.sp,
                        fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = if (monospace) 1.sp else 0.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun DockFamilyTextRow(
    sel: Int,
    onSel: (Int) -> Unit,
    style: String,
    dark: Boolean,
    theme: HqTheme,
    accent: Color,
    serif: Boolean,
) {
    val pillShape = dockPillShape(style)
    val selectedText = if (style == "hall") accent else theme.palette.ink
    val unselectedText = if (style == "magazine") theme.palette.ink3 else theme.palette.ink2
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dockNavLabels.forEachIndexed { i, name ->
            val on = sel == i
            val active by animateFloatAsState(
                if (on) 1f else 0f,
                spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
                label = "dockTextFamActive",
            )
            val tc by animateColorAsState(if (on) selectedText else unselectedText, tween(240), label = "dockTextFamTc")
            val barColor by animateColorAsState(if (on) accent else Color.Transparent, tween(240), label = "dockTextFamBar")
            val barW by animateDpAsState(
                if (on) (if (style == "hall") 18.dp else 22.dp) else 0.dp,
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                label = "dockTextFamBarW",
            )
            val pillBg = Brush.verticalGradient(
                listOf(
                    accent.copy(alpha = (if (dark) 0.18f else 0.10f) * active),
                    accent.copy(alpha = (if (dark) 0.06f else 0.035f) * active),
                )
            )
            val pillBorder = accent.copy(alpha = 0.26f * active)
            val label = name
            Column(
                Modifier.weight(1f).padding(horizontal = 2.dp).height(50.dp)
                    .clip(pillShape)
                    .background(pillBg)
                    .border(1.dp, pillBorder, pillShape)
                    .thTap { onSel(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    label,
                    color = tc,
                    fontSize = if (style == "hall") 15.sp else 16.sp,
                    fontFamily = if (serif) FontFamily.Serif else FontFamily.Default,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    letterSpacing = if (style == "hall") 2.sp else 0.sp,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier.width(barW).height(2.dp).clip(RoundedCornerShape(2.dp)).background(barColor)
                )
            }
        }
    }
}

@Composable
private fun DockFamilySwissRow(
    sel: Int,
    onSel: (Int) -> Unit,
    dark: Boolean,
    theme: HqTheme,
) {
    val labels = listOf("01 爱车", "02 服务", "03 我的")
    val selectedBg = if (dark) Color.White else Color(0xFF111111)
    val selectedInk = if (dark) Color(0xFF111111) else Color.White
    val shape = RoundedCornerShape(5.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, label ->
            val on = sel == i
            val bg by animateColorAsState(if (on) selectedBg else Color.Transparent, tween(220), label = "dockSwBg")
            val tc by animateColorAsState(
                if (on) selectedInk else if (dark) Color(0xFF8A8A86) else Color(0xFF8A8A86),
                tween(220),
                label = "dockSwTc",
            )
            Box(
                Modifier.weight(1f).padding(horizontal = 2.dp).height(46.dp)
                    .clip(shape)
                    .background(bg)
                    .thTap { onSel(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = tc,
                    fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.Black else FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}