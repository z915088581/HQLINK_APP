package com.hqzl.car

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

internal data class PendingControl(
    val op: String,
    val opType: String,
    val label: String,
    val onDone: ((Boolean) -> Unit)? = null,
)

/** 把输入统一成 ASCII 6 位数字（兼容全角数字，自动去空格等非数字字符）。 */
internal fun normalizeControlPin(input: String): String {
    val sb = StringBuilder(6)
    for (ch in input) {
        val ascii = when (ch) {
            in '0'..'9' -> ch
            else -> {
                val d = Character.digit(ch, 10)
                if (d in 0..9) ('0'.code + d).toChar() else null
            }
        }
        if (ascii != null) {
            sb.append(ascii)
            if (sb.length == 6) break
        }
    }
    return sb.toString()
}

private fun looksLikePinError(msg: String): Boolean {
    val s = msg.trim()
    if (s.isEmpty()) return false
    if (s.lowercase().contains("pin")) return true
    if (s.contains("安全码")) return true
    if (s.contains("密码") && (s.contains("错") || s.contains("不正确") || s.contains("无效") || s.contains("失败"))) return true
    return false
}

/**
 * 官方远程车控：/ca-vehicle-control/public/control/control + /polling。
 * 安全码按当前官方登录账号隔离缓存（Api.pin），最终由官方云端按该账号校验；
 * 缺失时弹出输入框，官方拒绝后只清除当前账号缓存并重新提示。
 * 控车结果通过 statusText 在应用内持续提示，避免只靠系统 Toast 看不到反馈。
 */
internal object HqControl {
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null

    var busy by mutableStateOf(false)
        private set
    var pendingPin by mutableStateOf<PendingControl?>(null)
        private set
    var pinError by mutableStateOf("")
        private set
    var lastLabel by mutableStateOf("")
        private set

    var statusText by mutableStateOf("")
        private set
    var statusOk by mutableStateOf(false)
        private set
    var statusLoading by mutableStateOf(false)
        private set
    var statusSeq by mutableStateOf(0)
        private set

    fun attach(ctx: Context) {
        app = ctx.applicationContext
    }

    /** 切换/退出官方账号时清掉悬挂的安全码弹窗与执行提示，避免串到下一个账号。 */
    fun onAccountChanged() {
        main.post {
            pendingPin = null
            pinError = ""
            statusText = ""
            statusOk = false
            statusLoading = false
        }
    }

    fun toast(msg: String) {
        val c = app ?: return
        main.post { Toast.makeText(c, msg, Toast.LENGTH_SHORT).show() }
    }

    private fun publishStatus(msg: String, ok: Boolean = false, loading: Boolean = false) {
        val apply = {
            statusText = msg
            statusOk = ok
            statusLoading = loading
            statusSeq += 1
        }
        if (Looper.myLooper() == Looper.getMainLooper()) apply() else main.post(apply)
    }

    fun send(ctx: Context, op: String, opType: String, label: String, onDone: ((Boolean) -> Unit)? = null) {
        val c = ctx.applicationContext
        app = c
        if (!HqGuard.ready()) {
            val msg = "安全校验已失效，请重新打开应用完成云端验证"
            publishStatus(msg)
            onDone?.invoke(false)
            return
        }
        if (Api.token(c).isEmpty()) {
            val msg = "请先登录红旗账号"
            publishStatus(msg)
            onDone?.invoke(false)
            return
        }
        if (Api.vin(c).isEmpty()) {
            val msg = "未获取到车辆 VIN，请稍后重试"
            publishStatus(msg)
            onDone?.invoke(false)
            return
        }
        if (Api.pin(c).isEmpty()) {
            pinError = ""
            publishStatus("")
            pendingPin = PendingControl(op, opType, label, onDone)
            return
        }
        if (busy) {
            val msg = "正在执行「${lastLabel.ifBlank { "上一条指令" }}」，请稍候…"
            publishStatus(msg, loading = true)
            onDone?.invoke(false)
            return
        }
        busy = true
        lastLabel = label
        publishStatus("正在执行「$label」…", loading = true)
        Api.control(c, op, opType, "{}") { r ->
            if (!r.ok) {
                val msg = if (r.sessionExpired) "登录已过期，请重新登录"
                else HqAccount.errMsg(r).let { if (it.isBlank() || it.contains("请求失败")) "指令发送失败" else it }
                finish(c, op, opType, label, false, "✗ $label 失败：$msg", onDone, looksLikePinError(msg))
                return@control
            }
            var opId = ""
            var appId = ""
            try {
                val o = JSONObject(r.body)
                opId = o.optString("operationId", "")
                if (opId.isEmpty()) opId = o.optString("controlId", "")
                appId = o.optString("appId", "")
            } catch (_: Exception) {
            }
            if (opId.isEmpty()) {
                finish(c, op, opType, label, true, "✓ $label 指令已下发", onDone, false)
                return@control
            }
            val id = opId
            val aid = appId
            Thread {
                val deadline = System.currentTimeMillis() + 45_000L
                while (System.currentTimeMillis() < deadline) {
                    try { Thread.sleep(1200) } catch (_: InterruptedException) { break }
                    val pr = Api.pollSync(c, aid, id)
                    if (pr.code != 200 || pr.body.isEmpty()) continue
                    try {
                        val po = JSONObject(pr.body)
                        val res = po.optJSONObject("result")
                        val st = res?.optString("status", "") ?: ""
                        if (st == "SUCCEED") {
                            finish(c, op, opType, label, true, "✓ $label 执行成功", onDone, false)
                            return@Thread
                        }
                        if (st == "FAILED") {
                            var em = res?.optString("errMessage", "") ?: ""
                            if (em.isEmpty()) em = res?.optString("errorMessage", "") ?: ""
                            if (em.isEmpty()) em = "车辆执行失败"
                            finish(c, op, opType, label, false, "✗ $label 失败：$em", onDone, looksLikePinError(em))
                            return@Thread
                        }
                    } catch (_: Exception) {
                    }
                }
                finish(c, op, opType, label, false, "✗ $label 已下发，车辆长时间无响应（可能已离线）", onDone, false)
            }.start()
        }
    }

    private fun finish(
        c: Context,
        op: String,
        opType: String,
        label: String,
        ok: Boolean,
        msg: String,
        onDone: ((Boolean) -> Unit)?,
        pinRejected: Boolean,
    ) {
        main.post {
            busy = false
            lastLabel = ""
            if (pinRejected) Api.setPin(c, "")
            publishStatus(msg, ok = ok, loading = false)
            if (pinRejected) {
                pinError = "安全码不正确，请重新输入"
                pendingPin = PendingControl(op, opType, label, onDone)
                return@post
            }
            onDone?.invoke(ok)
            if (ok) main.postDelayed({ HqCar.sync(c, force = true) }, 1200)
        }
    }

    /**
     * 提交安全码并继续执行挂起指令。
     * 返回 false 表示校验失败/暂不可执行，错误文案已写入 pinError 并通过 onInvalid 回调给弹窗。
     */
    fun submitPin(ctx: Context, pinIn: String, onInvalid: ((String) -> Unit)? = null): Boolean {
        val c = ctx.applicationContext
        val pin = normalizeControlPin(pinIn)
        if (pin.length != 6) {
            val msg = "请输入 6 位数字服务安全码"
            pinError = msg
            onInvalid?.invoke(msg)
            return false
        }
        if (!HqCloudAttest.requireValid(c)) {
            val msg = "安全校验已失效，请重新打开应用完成云端验证"
            pinError = msg
            onInvalid?.invoke(msg)
            return false
        }
        val p = pendingPin
        if (p == null) {
            Api.setPin(c, pin)
            pinError = ""
            toast("安全码已保存")
            return true
        }
        if (busy) {
            val msg = "正在执行「${lastLabel.ifBlank { "上一条指令" }}」，请稍候…"
            pinError = msg
            onInvalid?.invoke(msg)
            return false
        }
        Api.setPin(c, pin)
        if (Api.pin(c).isEmpty()) {
            val msg = "安全码保存失败，请重试"
            pinError = msg
            onInvalid?.invoke(msg)
            return false
        }
        pinError = ""
        pendingPin = null
        send(c, p.op, p.opType, p.label, p.onDone)
        return true
    }

    fun cancelPin() {
        pendingPin = null
        pinError = ""
    }

    /* ---------- 无 Context 便捷入口（主题首页直接用，attach 时已保存 Application Context） ---------- */
    fun setLock(lockedNow: Boolean) {
        val c = app ?: return
        if (lockedNow) send(c, "LOCK", "LOCK", "锁车") else send(c, "UNLOCK", "LOCK", "解锁")
    }
    fun unlock() = setLock(false)
    fun lock() = setLock(true)
    fun flash() { app?.let { send(it, "OPEN", "LIGHT_FLASH", "闪灯") } }
    fun findCar() { app?.let { send(it, "OPEN", "FIND_VEHICLE", "寻车闪灯") } }
    fun toggleTrunk() { app?.let { toggle(it, "TRUNK", "后备箱", HqCar.trunkOpen == true) } }
    fun toggleWindow() { app?.let { toggle(it, "WINDOW", "车窗", HqCar.windowsOpen == true) } }
    fun toggleSunroof() { app?.let { toggle(it, "SUNROOF", "天窗", HqCar.sunroofOpen == true) } }
    fun toggleAc() { app?.let { toggle(it, "AC_CONTROL", "空调", HqCar.acOn == true) } }
    fun toggleSeatHeat() { app?.let { toggle(it, "HOSTSEAT_HEAT", "主驾加热", HqCar.hostHeat == true) } }
    fun toggleEngine() { app?.let { toggle(it, "ENGINE", "远程启动", HqCar.engineOn == true) } }
    fun setToggle(opType: String, label: String, on: Boolean) {
        val c = app ?: return
        val seats = setOf("HOSTSEAT_HEAT", "VICESEAT_HEAT", "DRIVER_SEAT_VENTILATION", "PASSENGER_SEAT_VENTILATION")
        if (on) send(c, "OPEN", opType, "开启$label")
        else if (opType in seats) send(c, "CLOSE", "SEAT_CLOSE", "关闭座椅")
        else send(c, "CLOSE", opType, "关闭$label")
    }

    /** 开关类：当前已开启则发 CLOSE，否则发 OPEN；座椅类关闭统一发 SEAT_CLOSE。 */
    fun toggle(ctx: Context, opType: String, label: String, isOn: Boolean, onDone: ((Boolean) -> Unit)? = null) {
        val seats = setOf("HOSTSEAT_HEAT", "VICESEAT_HEAT", "DRIVER_SEAT_VENTILATION", "PASSENGER_SEAT_VENTILATION")
        if (isOn) {
            if (opType in seats) send(ctx, "CLOSE", "SEAT_CLOSE", "关闭$label", onDone)
            else send(ctx, "CLOSE", opType, "关闭$label", onDone)
        } else {
            send(ctx, "OPEN", opType, "开启$label", onDone)
        }
    }
}