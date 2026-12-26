package com.hqzl.car

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * moibox 云端安装包认证：启动时走一次挑战-响应，原始签名与令牌校验都在原生库完成，
 * Kotlin 只负责 HTTP 传输与界面状态。令牌绑定本机 Keystore 公钥，最长 4 小时有效，
 * 离线仅在有效期内放行；证书固定防止代理/用户 CA 劫持。
 */
internal object HqCloudAttest {
    private const val PREFS = "hq_cloud_attest"
    private const val KEY_TOKEN = "token"
    private const val KEY_PROXY = "gateway_proxy"

    @Volatile
    var lastRefreshFailedByServer: Boolean = false
        private set

    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val http: OkHttpClient = HqPinnedHttp.pinMoibox(OkHttpClient.Builder())
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun cachedToken(ctx: Context): String = prefs(ctx).getString(KEY_TOKEN, "").orEmpty()

    @Volatile
    private var memToken: String = ""

    /** 供受认证网关代理和反馈写入等需要附加到请求头的短时 attestation 令牌。 */
    fun currentToken(ctx: Context): String {
        val t = cachedToken(ctx.applicationContext)
        if (t.isNotEmpty()) memToken = t
        return t
    }

    /** 进程内缓存的当前令牌，供不持有 Context 的云端写接口使用。 */
    fun sessionToken(): String = memToken

    private fun deviceId(ctx: Context): String? = try {
        HqDeviceKey.deviceId().takeIf { it.length == 64 }
    } catch (_: Throwable) {
        null
    }

    /** 只校验本机缓存令牌（原生验证签名、设备绑定、证书、版本、时钟回拨与有效期），不联网。 */
    fun verifyCached(ctx: Context): Boolean {
        val token = cachedToken(ctx)
        if (token.isEmpty()) return false
        val dev = deviceId(ctx) ?: return false
        val ok = try {
            RustAppCore.attestVerifyToken(ctx.applicationContext, token, dev) && RustAppCore.attestUnlocked()
        } catch (_: Throwable) {
            false
        }
        if (ok) memToken = token else if (memToken == token) memToken = ""
        return ok
    }

    /** 控车等敏感操作前调用：本地令牌、原生解锁态与不透明句柄必须同时有效。 */
    fun requireValid(ctx: Context): Boolean = try {
        RustAppCore.attestUnlocked() && HqSecureSession.valid() && verifyCached(ctx)
    } catch (_: Throwable) {
        false
    }

    private fun installFingerprint(ctx: Context, dev: String): String {
        return try {
            val androidId = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest("hq-install-v3|$androidId|$dev".toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            dev
        }
    }

    fun revokeLocal() {
        memToken = ""
        try {
            RustAppCore.revokeCloudSession()
        } catch (_: Throwable) {
        }
    }

    /** 同步向云端申请挑战并完成认证（v3：Ed25519 令牌 + Key Attestation + 证书密文下发）。 */
    fun refresh(ctx: Context): Boolean {
        val app = ctx.applicationContext
        lastRefreshFailedByServer = false
        for (base in HqEndpoints.candidates()) {
            when (refreshOnBase(app, base)) {
                1 -> {
                    HqEndpoints.markOk(base)
                    return true
                }
                -1 -> return false
                else -> HqEndpoints.markDown(base)
            }
        }
        return false
    }

    /** 返回 1=成功，0=网络/传输失败（可切备用线路），-1=服务端明确拒绝或本地状态失败。 */
    private fun refreshOnBase(app: Context, base: String): Int {
        return try {
            var forceReset = false
            for (attempt in 0..1) {
                val challengeReq = Request.Builder()
                    .url("$base/api/hq/attest/challenge")
                    .header("Accept", "application/json")
                    .get()
                    .build()
                val challengeObj = JSONObject(executeText(challengeReq))
                if (!challengeObj.optBoolean("ok", false)) return 0
                val challenge = challengeObj.optString("challenge", "").trim()
                if (challenge.isEmpty()) return 0

                val prepare = try {
                    if (forceReset) {
                        HqDeviceKey.resetForChallenge(challenge)
                        forceReset = false
                    } else {
                        HqDeviceKey.prepare(challenge)
                    }
                    true
                } catch (_: Throwable) {
                    false
                }
                if (!prepare) return -1
                val dev = deviceId(app) ?: return -1
                val pub = try { HqDeviceKey.publicKeyBase64() } catch (_: Throwable) { return -1 }
                val deviceSig = try { HqDeviceKey.signChallenge(challenge) } catch (_: Throwable) { return -1 }
                val installFp = installFingerprint(app, dev)
                val wrapKey = try { HqP12Vault.publicKeyBase64() } catch (_: Throwable) { return -1 }
                val chainJson = try { HqDeviceKey.attestationChainJson() } catch (_: Throwable) { "[]" }
                val requestJson = try {
                    RustAppCore.attestSignRequestV3(
                        app, challenge, dev, pub, deviceSig, installFp, wrapKey, chainJson,
                    )
                } catch (_: Throwable) {
                    null
                }
                if (requestJson.isNullOrBlank()) return -1

                val attestReq = Request.Builder()
                    .url("$base/api/hq/attest")
                    .header("Accept", "application/json")
                    .post(requestJson.toRequestBody(jsonType))
                    .build()
                val attestObj = JSONObject(executeText(attestReq))
                if (!attestObj.optBoolean("ok", false)) {
                    val code = attestObj.optString("code", "")
                    if (code == "ATTEST_REVOKED") {
                        lastRefreshFailedByServer = true
                        return -1
                    }
                    if (code == "ATTEST_KEY_ATTESTATION" && attempt == 0) {
                        // 当前挑战已被服务端消费；下一轮取新挑战后再重建带新挑战的硬件密钥
                        forceReset = true
                        continue
                    }
                    return -1
                }
                val token = attestObj.optString("token", "").trim()
                if (token.isEmpty()) return 0
                val wrappedP12 = attestObj.optString("wrappedP12", "").trim()
                if (wrappedP12.isNotEmpty()) HqP12Vault.storeWrapped(app, wrappedP12)
                val gatewayProxy = attestObj.optBoolean("gatewayProxy", false)

                val verified = try {
                    RustAppCore.attestVerifyToken(app, token, dev) && RustAppCore.attestUnlocked()
                } catch (_: Throwable) {
                    false
                }
                if (!verified) return -1
                memToken = token
                prefs(app).edit().putString(KEY_TOKEN, token).putBoolean(KEY_PROXY, gatewayProxy).apply()
                return if (gatewayProxy || HqP12Vault.loadP12Bytes(app) != null) 1 else -1
            }
            -1
        } catch (_: Throwable) {
            0
        }
    }

    private fun executeText(req: Request): String {
        http.newCall(req).execute().use { resp ->
            val text = resp.body?.byteStream()?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            if (text.isNotBlank()) return text
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return "{}"
        }
    }
}

private enum class CloudGatePhase { CHECKING, READY, FAILED }

@Composable
internal fun HqRootGate() {
    val ctx = LocalContext.current
    var phase by remember { mutableStateOf(CloudGatePhase.CHECKING) }
    var message by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    var refreshInBackground by remember { mutableStateOf(false) }

    LaunchedEffect(attempt) {
        if (phase == CloudGatePhase.READY) return@LaunchedEffect
        phase = CloudGatePhase.CHECKING
        val cached = withContext(Dispatchers.IO) { HqCloudAttest.verifyCached(ctx) }
        if (cached) {
            val opened = withContext(Dispatchers.IO) { HqSecureSession.open(ctx) }
            if (opened) {
                try { HqThemeState.init(ctx) } catch (_: Exception) {}
                refreshInBackground = true
                phase = CloudGatePhase.READY
                return@LaunchedEffect
            }
        }
        val refreshed = withContext(Dispatchers.IO) { HqCloudAttest.refresh(ctx) }
        val opened = refreshed && withContext(Dispatchers.IO) { HqSecureSession.open(ctx) }
        if (opened) {
            try { HqThemeState.init(ctx) } catch (_: Exception) {}
            phase = CloudGatePhase.READY
        } else {
            message = "无法连接云端安全校验服务（主线路与备用线路均不可用），或当前安装包未通过认证。请联网后重试；离线仅支持令牌有效期内使用。"
            phase = CloudGatePhase.FAILED
        }
    }

    // 周期体检：句柄失效、令牌过期、时钟回拨或服务端吊销都会退回拦截页；
    // 在线时每 15 分钟续期一次，缩短“吊销后仍可离线使用”的窗口。
    LaunchedEffect(phase) {
        if (phase != CloudGatePhase.READY) return@LaunchedEffect
        if (refreshInBackground) {
            withContext(Dispatchers.IO) { HqCloudAttest.refresh(ctx) }
            refreshInBackground = false
        }
        var lastRefreshAt = SystemClock.elapsedRealtime()
        while (true) {
            delay(45_000L + Random.nextLong(0L, 30_000L))
            val status = withContext(Dispatchers.IO) {
                val localAlive = try {
                    RustAppCore.attestUnlocked() && HqCloudAttest.verifyCached(ctx) && HqSecureSession.valid()
                } catch (_: Throwable) {
                    false
                }
                if (!localAlive) return@withContext 0
                val elapsed = SystemClock.elapsedRealtime() - lastRefreshAt
                if (elapsed >= 15 * 60 * 1000L) {
                    if (HqCloudAttest.lastRefreshFailedByServer) {
                        HqCloudAttest.revokeLocal()
                        return@withContext 2
                    }
                    if (HqCloudAttest.refresh(ctx)) {
                        if (!HqSecureSession.open(ctx)) return@withContext 0
                        lastRefreshAt = SystemClock.elapsedRealtime()
                    } else if (HqCloudAttest.lastRefreshFailedByServer) {
                        HqCloudAttest.revokeLocal()
                        return@withContext 2
                    }
                }
                1
            }
            if (status != 1) {
                HqSecureSession.close()
                HqCloudAttest.revokeLocal()
                message = if (status == 2)
                    "当前设备或安装包的云端授权已被吊销，请前往官方渠道获取最新版本。"
                else
                    "安全校验令牌已过期或设备时钟异常，请联网重新验证。"
                phase = CloudGatePhase.FAILED
                break
            }
        }
    }

    if (phase == CloudGatePhase.READY) {
        if (HqSecureSession.valid() && RustAppCore.attestUnlocked()) {
            HqApp()
        } else {
            HqCloudGateScreen(
                checking = false,
                message = "安全校验令牌已过期，请联网重新验证。",
                onRetry = { phase = CloudGatePhase.CHECKING; attempt += 1 },
                onExit = { exitTamperedApp(ctx) },
            )
        }
    } else {
        HqCloudGateScreen(
            checking = phase == CloudGatePhase.CHECKING,
            message = message,
            onRetry = { phase = CloudGatePhase.CHECKING; attempt += 1 },
            onExit = { exitTamperedApp(ctx) },
        )
    }
}

/** 云端安全校验页：校验中/失败时无法进入主界面。 */
@Composable
internal fun HqCloudGateScreen(
    checking: Boolean,
    message: String,
    onRetry: () -> Unit,
    onExit: () -> Unit,
) {
    BackHandler(enabled = true) { onExit() }
    val red = Color(0xFFFF453A)
    val blue = Color(0xFF0A84FF)
    val bgTop = Color(0xFF15171F)
    val bgBottom = Color(0xFF090A0E)
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bgTop, bgBottom))).padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF181A20))
                .border(0.8.dp, (if (checking) blue else red).copy(alpha = 0.35f), RoundedCornerShape(28.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(58.dp).clip(RoundedCornerShape(16.dp))
                    .background((if (checking) blue else red).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                if (checking) {
                    CircularProgressIndicator(color = blue, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                } else {
                    Icon(Icons.Default.Warning, null, tint = red, modifier = Modifier.size(32.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (checking) "安全校验中" else "安全校验失败",
                color = Color(0xFFF5F5F7), fontSize = 22.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (checking) "正在通过 moibox 云端验证官方安装包，请稍候…" else message,
                color = Color(0xCCFFFFFF), fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
            )
            if (!checking) {
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp))
                            .background(Color.White.copy(alpha = 0.10f)).thTap { onExit() },
                        contentAlignment = Alignment.Center,
                    ) { Text("退出应用", color = Color(0xFFF5F5F7), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp))
                            .background(blue).thTap { onRetry() },
                        contentAlignment = Alignment.Center,
                    ) { Text("重新校验", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                }
            } else {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = Color(0x8FFFFFFF), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("官方签名 · moibox 云端认证", color = Color(0x8FFFFFFF), fontSize = 11.sp)
                }
            }
        }
    }
}