package com.hqzl.car

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** 退出登录二次确认弹窗（所有非经典主题共用） */
@Composable
fun LogoutConfirmDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).border(1.dp, CardLine, RoundedCornerShape(24.dp)).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0x1AC8102E)), contentAlignment = Alignment.Center) {
                Text("!", color = Color(0xFFE02844), fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(14.dp))
            Text("退出登录", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("退出后将不再同步车辆与云端资料，下次使用需要重新登录，确定要退出吗？", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(23.dp)).thTap { onDismiss() },
                    contentAlignment = Alignment.Center
                ) { Text("取消", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Color(0xFFE02844)).thTap { onConfirm() },
                    contentAlignment = Alignment.Center
                ) { Text("退出登录", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/**
 * 控车安全码输入弹窗：官方 6 位服务密码，保存后继续执行刚触发的控车指令。
 *
 * 使用全屏 Dialog + imePadding，软键盘弹出时卡片和「确认执行」始终在键盘上方可点；
 * 输入过程统一转成 ASCII 数字，校验失败/安全码被官方接口拒绝时在弹窗内直接提示。
 */
@Composable
fun ControlPinDialog() {
    val pending = HqControl.pendingPin ?: return
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(HqControl.pinError) }
    val canSubmit = pin.length == 6

    fun submit() {
        val clean = normalizeControlPin(pin)
        if (clean.length != 6) {
            error = "请输入 6 位数字安全码"
            return
        }
        pin = clean
        val ok = HqControl.submitPin(ctx, clean) { msg -> error = msg }
        if (ok) error = ""
    }

    Dialog(
        onDismissRequest = { HqControl.cancelPin() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f))
                .navigationBarsPadding().imePadding()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card)
                    .border(1.dp, CardLine, RoundedCornerShape(24.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("输入控车安全码", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("执行「${pending.label}」需要官方 6 位服务安全密码，由红旗智联云端按当前账号校验", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Chip)
                        .border(1.dp, if (error.isNotEmpty()) Color(0x99E02844) else CardLine, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = pin,
                        onValueChange = { v ->
                            pin = normalizeControlPin(v)
                            if (error.isNotEmpty()) error = ""
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp),
                        cursorBrush = SolidColor(Gold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                if (pin.isEmpty()) Text("6 位数字安全码", color = Ink3, fontSize = 14.sp, letterSpacing = 0.sp)
                                inner()
                            }
                        },
                    )
                }
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = Color(0xFFE02844), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Chip)
                            .border(1.dp, CardLine, RoundedCornerShape(23.dp)).thTap { HqControl.cancelPin() },
                        contentAlignment = Alignment.Center
                    ) { Text("取消", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp))
                            .background(if (canSubmit) Gold else Gold.copy(alpha = 0.55f))
                            .thTap { submit() },
                        contentAlignment = Alignment.Center
                    ) { Text("确认执行", color = PillOnInk.copy(alpha = if (canSubmit) 1f else 0.78f), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(10.dp))
                Text("安全码按当前登录账号隔离缓存，最终由官方云端校验", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            }
        }
    }
}

/** 应用内控车执行状态提示：弹窗关闭后立刻显示「正在执行 / 执行成功 / 失败原因」，不依赖系统 Toast。 */
@Composable
fun BoxScope.ControlStatusHost(bottomPadding: Dp = 24.dp) {
    val seq = HqControl.statusSeq
    val text = HqControl.statusText
    val loading = HqControl.statusLoading
    val ok = HqControl.statusOk
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(seq) {
        if (seq == 0 || text.isBlank()) {
            visible = false
            return@LaunchedEffect
        }
        visible = true
        if (!loading) {
            delay(if (ok) 2400L else 4200L)
            if (HqControl.statusSeq == seq) visible = false
        }
    }

    AnimatedVisibility(
        visible = visible && text.isNotBlank(),
        enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 3 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 3 },
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            .padding(bottom = bottomPadding, start = 20.dp, end = 20.dp)
    ) {
        Row(
            Modifier.widthIn(max = 360.dp)
                .shadow(14.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(Card.copy(alpha = 0.96f))
                .border(1.dp, if (ok) Gold.copy(alpha = 0.6f) else CardLine, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(15.dp), color = Gold, strokeWidth = 2.dp)
            } else {
                Box(Modifier.size(17.dp).clip(CircleShape).background(if (ok) Color(0xFF1F9D55) else Color(0xFFE02844)), contentAlignment = Alignment.Center) {
                    Text(if (ok) "✓" else "!", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
            Text(text, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}