package com.hqzl.car

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 全站统一按压反馈（46 套主题首页 / 我的 / 服务 / 所有二级页 / Dock 共用）。
 *
 * 手感：
 *  - 按下：立刻用弹簧压到 94%（跟手，不等抬手）
 *  - 松手：带一点过冲的弹簧回弹（dampingRatio 0.5）
 *  - 同时叠加主题感知的水波纹：深色主题偏白、浅色主题偏黑，替代原来完全没有的 indication
 *
 * 用法与 clickable 完全一致：`Modifier.thTap { ... }` 或 `Modifier.thTap(enabled = canSend) { ... }`
 */
fun Modifier.thTap(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "thTapScale"
    )
    val rippleColor = if (HqThemeState.current.dark) Color(0x38FFFFFF) else Color(0x22000000)
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = ripple(color = rippleColor),
            enabled = enabled,
            onClick = onClick
        )
}