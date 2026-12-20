package com.hqzl.car

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.fingerprint.FingerprintManager
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONObject
import java.io.ByteArrayOutputStream

internal fun hqToast(ctx: Context, text: String) {
    try {
        Toast.makeText(ctx.applicationContext, text, Toast.LENGTH_SHORT).show()
    } catch (ignored: Exception) {
    }
}

/**
 * 非经典主题（Compose）可用的原生「个人资料」后端：
 * 和经典界面 HQBridge.cloudProfile / saveProfile / 头像上传共用同一套 api 与 SharedPreferences("hq") 字段，
 * 所以经典界面里改头像/昵称、切到其他主题也能看到，不会两套数据。
 */
object HqProfile {
    var loading by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var uploading by mutableStateOf(false)
        private set
    var nickName by mutableStateOf("")
        private set
    var bio by mutableStateOf("")
        private set
    var avatar by mutableStateOf("")      // data:image/jpeg;base64,...
        private set
    var avatarUrl by mutableStateOf("")   // 云端头像原始地址
        private set
    var aid by mutableStateOf("")
        private set
    var phone by mutableStateOf("")
        private set
    var msg by mutableStateOf<String?>(null)
        private set
    var msgIsError by mutableStateOf(false)
        private set

    private val main = Handler(Looper.getMainLooper())

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE)

    fun clearMsg() {
        msg = null
        msgIsError = false
    }

    private fun postMsg(t: String, err: Boolean = false) {
        msg = t
        msgIsError = err
    }

    /** 先读本地缓存（和经典界面 HQBridge.boot 的取法一致） */
    fun loadCache(ctx: Context) {
        try {
            val p = sp(ctx)
            val ph = p.getString("phone", "") ?: ""
            val profOk = ph.isNotEmpty() && ph == (p.getString("avatarPhone", "") ?: "")
            phone = ph
            val localNick = p.getString("localNick", "") ?: ""
            nickName = if (profOk && localNick.isNotEmpty()) localNick else (p.getString("nickName", "") ?: "")
            bio = if (profOk) (p.getString("localBio", "") ?: "") else ""
            avatar = if (profOk) (p.getString("avatar", "") ?: "") else ""
            avatarUrl = p.getString("cloudAvatarUrl", "") ?: ""
            aid = p.getString("aid", "") ?: ""
        } catch (ignored: Exception) {
        }
    }

    /** 从红旗云端拉取个人资料（昵称 / 简介 / 头像）并回写本地缓存 */
    fun refreshCloud(ctx: Context, silent: Boolean = false) {
        if (loading) return
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            if (!silent) postMsg("请先登录红旗账号", true)
            return
        }
        loading = true
        if (!silent) {
            msg = "正在从云端同步资料…"
            msgIsError = false
        }
        try {
            Api.hqProfile(app, Api.Cb { r ->
                if (!r.ok) {
                    val m = if (r.error != null && r.error.isNotEmpty()) r.error else "获取云端资料失败"
                    main.post {
                        loading = false
                        if (!silent) postMsg("同步失败：$m", true)
                    }
                    return@Cb
                }
                try {
                    val d = JSONObject(r.body).optJSONObject("data")
                    if (d == null) {
                        main.post { loading = false; if (!silent) postMsg("云端资料为空", true) }
                        return@Cb
                    }
                    val nick = d.optString("nickname", "")
                    val sig = d.optString("userSignature", "")
                    val imgUrl = d.optString("userImg", "")
                    val p = sp(app)
                    val ph = p.getString("phone", "") ?: ""
                    val oldUrl = p.getString("cloudAvatarUrl", "") ?: ""
                    val cached = p.getString("avatar", "") ?: ""
                    val samePhone = ph == (p.getString("avatarPhone", "") ?: "")
                    val cachedAvatar = if (samePhone && imgUrl == oldUrl) cached else ""
                    val ed = p.edit()
                        .putString("nickName", nick)
                        .putString("localNick", nick)
                        .putString("localBio", sig)
                        .putString("cloudNick", nick)
                        .putString("cloudBio", sig)
                        .putString("cloudAvatarUrl", imgUrl)
                    if (imgUrl.isEmpty()) ed.remove("avatar").remove("avatarPhone")
                    ed.apply()
                    if (imgUrl.isEmpty() || cachedAvatar.isNotEmpty()) {
                        main.post {
                            loading = false
                            loadCache(app)
                            HqAccount.refresh(app)
                            if (!silent) postMsg("已从云端同步")
                        }
                        return@Cb
                    }
                    Thread {
                        val dataUrl = try {
                            Api.fetchAvatarDataUrl(app, imgUrl)
                        } catch (e: Exception) {
                            ""
                        }
                        if (dataUrl.isNotEmpty()) {
                            p.edit().putString("avatar", dataUrl).putString("avatarPhone", ph)
                                .putString("cloudAvatarUrl", imgUrl).apply()
                        }
                        main.post {
                            loading = false
                            loadCache(app)
                            HqAccount.refresh(app)
                            if (!silent) postMsg(if (dataUrl.isNotEmpty()) "已从云端同步" else "资料已同步，头像下载失败")
                        }
                    }.start()
                } catch (e: Exception) {
                    main.post { loading = false; if (!silent) postMsg("解析云端资料失败", true) }
                }
            })
        } catch (e: Exception) {
            loading = false
            if (!silent) postMsg("同步失败", true)
        }
    }

    /** 保存昵称 / 简介到红旗云端 */
    fun save(ctx: Context, nickIn: String, bioIn: String) {
        if (saving) return
        val n = nickIn.trim()
        val b = bioIn.trim()
        if (n.isEmpty()) {
            postMsg("请输入昵称", true)
            return
        }
        if (n.length > 20) {
            postMsg("昵称最多 20 个字", true)
            return
        }
        if (b.length > 80) {
            postMsg("简介最多 80 个字", true)
            return
        }
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            postMsg("请先登录红旗账号", true)
            return
        }
        val p = sp(app)
        val oldNick = p.getString("cloudNick", p.getString("nickName", "")) ?: ""
        val nickToSend: String? = if (n == oldNick) null else n
        saving = true
        postMsg("正在同步到云端…")
        try {
            Api.hqModifyProfile(app, nickToSend, b, null, Api.Cb { r ->
                if (!r.ok) {
                    var m = if (r.error != null && r.error.isNotEmpty()) r.error else "同步失败"
                    try {
                        val body = r.body ?: ""
                        if (body.isNotEmpty()) {
                            val o = JSONObject(body)
                            for (k in arrayOf("errorMessage", "statusMessage", "errMessage", "message")) {
                                val v = o.optString(k, "")
                                if (v.isNotEmpty() && v != "null") {
                                    m = v
                                    break
                                }
                            }
                        }
                    } catch (ignored: Exception) {
                    }
                    if (m.contains("昵称已存在") && n == oldNick) m = "保存失败，请稍后重试"
                    val fm = m
                    main.post { saving = false; postMsg("云端同步失败：$fm", true) }
                    return@Cb
                }
                val ph = p.getString("phone", "") ?: ""
                p.edit().putString("localNick", n).putString("localBio", b)
                    .putString("nickName", n).putString("avatarPhone", ph)
                    .putString("cloudNick", n).putString("cloudBio", b).apply()
                main.post {
                    saving = false
                    loadCache(app)
                    HqAccount.refresh(app)
                    postMsg("个人资料已同步到云端")
                }
            })
        } catch (e: Exception) {
            saving = false
            postMsg("保存失败，请稍后重试", true)
        }
    }

    /** 选图后：裁成方形 192px JPEG → 上传云端 → 回写云端资料 → 缓存成 dataUrl */
    fun uploadAvatar(ctx: Context, uri: Uri) {
        if (uploading) return
        val app = ctx.applicationContext
        if (Api.token(app).isEmpty()) {
            postMsg("请先登录红旗账号", true)
            return
        }
        uploading = true
        postMsg("正在上传头像…")
        Thread {
            try {
                val src: Bitmap? = app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                if (src == null) {
                    main.post { uploading = false; postMsg("无法读取图片", true) }
                    return@Thread
                }
                val side = Math.min(src.width, src.height)
                val sq = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
                val out = Bitmap.createScaledBitmap(sq, 192, 192, true)
                val bo = ByteArrayOutputStream()
                out.compress(Bitmap.CompressFormat.JPEG, 86, bo)
                val jpg = bo.toByteArray()
                val dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(jpg, Base64.NO_WRAP)
                Api.hqUploadAvatar(app, jpg, Api.Cb { up ->
                    if (!up.ok) {
                        val m = if (up.error != null && up.error.isNotEmpty()) up.error else "上传失败"
                        main.post { uploading = false; postMsg("头像上传失败：$m", true) }
                        return@Cb
                    }
                    val remoteUrl = Api.avatarUrlOf(up.body)
                    if (remoteUrl.isEmpty()) {
                        main.post { uploading = false; postMsg("头像上传失败：云端未返回地址", true) }
                        return@Cb
                    }
                    Api.hqModifyProfile(app, null, null, remoteUrl, Api.Cb { mod ->
                        if (!mod.ok) {
                            val m = if (mod.error != null && mod.error.isNotEmpty()) mod.error else "同步失败"
                            main.post { uploading = false; postMsg("头像同步失败：$m", true) }
                            return@Cb
                        }
                        val p = sp(app)
                        p.edit().putString("avatar", dataUrl)
                            .putString("avatarPhone", p.getString("phone", "") ?: "")
                            .putString("cloudAvatarUrl", remoteUrl).apply()
                        main.post {
                            uploading = false
                            loadCache(app)
                            postMsg("头像已同步到云端")
                        }
                    })
                })
            } catch (e: Exception) {
                main.post { uploading = false; postMsg("头像处理失败", true) }
            }
        }.start()
    }
}

/** dataUrl → ImageBitmap（头像展示用） */
@Composable
fun rememberAvatarBitmap(dataUrl: String): ImageBitmap? {
    return remember(dataUrl) {
        try {
            if (dataUrl.startsWith("data:")) {
                val b64 = dataUrl.substringAfter("base64,", "")
                if (b64.isEmpty()) null else {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            } else null
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * 非经典主题（Compose）可用的「指纹 / 生物识别」：
 * 与经典界面 HQBridge.fingerprintAuth 共用同一份 SharedPreferences("hq") 的 fp_bound 标记。
 */
object HqBio {
    var hardware by mutableStateOf(false)
        private set
    var enrolled by mutableStateOf(false)
        private set
    var available by mutableStateOf(false)
        private set
    var bound by mutableStateOf(false)
        private set
    var authenticating by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private var signal: CancellationSignal? = null
    private val main = Handler(Looper.getMainLooper())

    private fun mgr(ctx: Context): FingerprintManager? {
        return try {
            ctx.applicationContext.getSystemService(Context.FINGERPRINT_SERVICE) as? FingerprintManager
        } catch (e: Exception) {
            null
        }
    }

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE)

    fun refresh(ctx: Context) {
        val m = mgr(ctx)
        hardware = try {
            m != null && m.isHardwareDetected
        } catch (e: Exception) {
            false
        }
        enrolled = try {
            m != null && m.hasEnrolledFingerprints()
        } catch (e: Exception) {
            false
        }
        available = hardware && enrolled
        bound = try {
            sp(ctx).getBoolean("fp_bound", false)
        } catch (e: Exception) {
            false
        }
    }

    val statusText: String
        get() = when {
            !hardware -> "设备不支持"
            !enrolled -> "未录入指纹"
            bound -> "已开启"
            else -> "未开启"
        }

    val statusDetail: String
        get() = when {
            !hardware -> "当前设备没有指纹硬件，无法使用指纹验证"
            !enrolled -> "设备支持指纹，但还没有录入指纹"
            bound -> "已开启 · 敏感操作可用指纹验证"
            else -> "设备支持指纹验证，点击下方按钮开启"
        }

    /** mode: "bind" 绑定开启 / "verify" 仅验证一次；回调在主线程 */
    fun authenticate(ctx: Context, mode: String, onDone: (Boolean, String?) -> Unit) {
        val app = ctx.applicationContext
        refresh(app)
        if (!hardware) {
            message = "当前设备不支持指纹识别"
            onDone(false, message)
            return
        }
        if (!enrolled) {
            message = "请先在系统设置中录入指纹"
            onDone(false, message)
            return
        }
        val m = mgr(app)
        if (m == null) {
            message = "指纹服务不可用"
            onDone(false, message)
            return
        }
        cancelInternal()
        val s = CancellationSignal()
        signal = s
        authenticating = true
        message = null
        val isBind = "bind" == mode
        try {
            @Suppress("DEPRECATION")
            m.authenticate(null, s, 0, object : FingerprintManager.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: FingerprintManager.AuthenticationResult?) {
                    if (signal === s) signal = null
                    if (isBind) {
                        try {
                            sp(app).edit().putBoolean("fp_bound", true).apply()
                        } catch (ignored: Exception) {
                        }
                        bound = true
                    }
                    authenticating = false
                    message = if (isBind) "指纹验证已开启" else "指纹验证通过"
                    onDone(true, null)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (signal === s) signal = null
                    authenticating = false
                    val msg = when (errorCode) {
                        FingerprintManager.FINGERPRINT_ERROR_CANCELED, FingerprintManager.FINGERPRINT_ERROR_USER_CANCELED -> "已取消指纹验证"
                        FingerprintManager.FINGERPRINT_ERROR_LOCKOUT -> "尝试次数过多，请稍后再试"
                        else -> errString?.toString()?.takeIf { it.isNotEmpty() } ?: "指纹验证失败"
                    }
                    message = msg
                    onDone(false, msg)
                }

                override fun onAuthenticationHelp(helpCode: Int, helpString: CharSequence?) {}

                override fun onAuthenticationFailed() {
                    message = "未识别到指纹，请重试"
                }
            }, main)
        } catch (e: Exception) {
            signal = null
            authenticating = false
            message = "指纹验证无法启动"
            onDone(false, message)
        }
    }

    fun unbind(ctx: Context) {
        cancelInternal()
        authenticating = false
        try {
            sp(ctx).edit().remove("fp_bound").apply()
        } catch (ignored: Exception) {
        }
        bound = false
        message = "指纹验证已关闭"
    }

    fun cancel() {
        cancelInternal()
        authenticating = false
    }

    private fun cancelInternal() {
        try {
            signal?.cancel()
        } catch (ignored: Exception) {
        }
        signal = null
    }

    /** 未录入指纹时跳系统指纹录入设置 */
    fun openEnrollSettings(ctx: Context) {
        try {
            val i = Intent("android.settings.FINGERPRINT_ENROLL")
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.applicationContext.startActivity(i)
        } catch (e: Exception) {
            try {
                val i2 = Intent(Settings.ACTION_SECURITY_SETTINGS)
                i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.applicationContext.startActivity(i2)
            } catch (ignored: Exception) {
            }
        }
    }
}

/** 「我的」页 & 隐私页共用：已绑定 → 验证一次；未绑定 → 绑定开启；不可用 → 提示/跳录入设置 */
fun hqFingerprintQuickAction(ctx: Context, showToast: Boolean = true) {
    HqBio.refresh(ctx)
    if (!HqBio.hardware) {
        if (showToast) hqToast(ctx, "当前设备不支持指纹识别")
        return
    }
    if (!HqBio.enrolled) {
        if (showToast) hqToast(ctx, "请先在系统设置中录入指纹")
        HqBio.openEnrollSettings(ctx)
        return
    }
    val mode = if (HqBio.bound) "verify" else "bind"
    HqBio.authenticate(ctx, mode) { ok, err ->
        if (showToast) hqToast(
            ctx,
            when {
                ok && mode == "bind" -> "指纹验证已开启"
                ok -> "指纹验证通过"
                else -> err ?: "指纹验证未通过"
            }
        )
    }
}

/**
 * 多设备同步登录（非经典主题共用）：
 * 与经典界面 HQBridge.exportSession / importSession 完全同格式（HQ1. + base64(JSON)）与同字段，
 * 所以经典界面生成的同步码能在其他主题导入，反过来也可以。
 */
object HqSync {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("hq", Context.MODE_PRIVATE)

    /** 导出本机登录态为同步码；未登录返回空串 */
    fun export(ctx: Context): String {
        return try {
            val app = ctx.applicationContext
            val p = sp(app)
            if (p.getString("token", "").isNullOrEmpty()) return ""
            val o = JSONObject()
            o.put("phone", p.getString("phone", "") ?: "")
            o.put("nickName", p.getString("nickName", "") ?: "")
            o.put("aid", p.getString("aid", "") ?: "")
            o.put("kcId", p.getString("kcId", "") ?: "")
            o.put("token", p.getString("token", "") ?: "")
            o.put("grayRefreshToken", p.getString("grayRefreshToken", "") ?: "")
            o.put("vin", Api.vin(app))
            o.put("pin", Api.pin(app))
            val b64 = Base64.encodeToString(o.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            "HQ1.$b64"
        } catch (e: Exception) {
            ""
        }
    }

    /** 从同步码解析账号手机号（用于校验后四位） */
    fun phoneOf(code: String): String {
        return try {
            var c = code.trim()
            if (c.startsWith("HQ1.")) c = c.substring(4)
            if (c.isEmpty()) return ""
            val raw = Base64.decode(c, Base64.DEFAULT)
            val o = JSONObject(String(raw, Charsets.UTF_8))
            o.optString("phone", "").filter { it.isDigit() }
        } catch (e: Exception) {
            ""
        }
    }

    /** 导入同步码：成功返回 null 并刷新全站账号态，失败返回错误提示 */
    fun import(ctx: Context, codeIn: String): String? {
        return try {
            val app = ctx.applicationContext
            val p = sp(app)
            var c = codeIn.trim()
            if (c.isEmpty()) return "请先粘贴同步码"
            if (c.startsWith("HQ1.")) c = c.substring(4)
            val raw = Base64.decode(c, Base64.DEFAULT)
            val o = JSONObject(String(raw, Charsets.UTF_8))
            val token = o.optString("token", "")
            if (token.isEmpty()) return "同步码无效"
            val phone = o.optString("phone", "")
            var nick = o.optString("nickName", "")
            val aid = o.optString("aid", "")
            val kcId = o.optString("kcId", "")
            val vinIn = o.optString("vin", "")
            val pinIn = o.optString("pin", "").trim()
            val sameProf = phone.isNotEmpty() && phone == (p.getString("avatarPhone", "") ?: "")
            if (sameProf && !p.getString("localNick", "").isNullOrEmpty()) nick = p.getString("localNick", "") ?: ""
            val ied = p.edit()
                .putString("token", token).putString("phone", phone)
                .putString("nickName", nick).putString("aid", aid)
                .putString("kcId", kcId)
                .putString("grayRefreshToken", o.optString("grayRefreshToken", ""))
            if (vinIn.length == 17) ied.putString("vin", vinIn)
            if (pinIn.matches(Regex("\\d{6}"))) ied.putString("pin", pinIn) else ied.remove("pin")
            if (!sameProf) {
                ied.remove("avatar").remove("avatarPhone").remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl")
                if (vinIn.length != 17) ied.remove("vin")
            }
            ied.apply()
            HqAccount.refresh(app)
            HqProfile.loadCache(app)
            HqProfile.refreshCloud(app, true)
            HqBio.refresh(app)
            null
        } catch (e: Exception) {
            "同步码无效或已损坏"
        }
    }

    fun copyCode(ctx: Context, code: String) {
        try {
            val cm = ctx.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("hqlink", code))
            hqToast(ctx, "同步码已复制")
        } catch (e: Exception) {
            hqToast(ctx, "复制失败")
        }
    }

    fun qrBase64(code: String): String {
        return try {
            QRCodeUtil.makePngBase64(code, 720)
        } catch (e: Exception) {
            ""
        }
    }
}