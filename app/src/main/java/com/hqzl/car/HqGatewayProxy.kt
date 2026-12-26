package com.hqzl.car

import android.content.Context
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 受认证官方网关代理客户端。
 * 官方网关/hqapp 的请求不再由客户端直连，也不再在客户端保存 P12 客户端证书；
 * 每个请求都携带短时 attestation 令牌经 moibox /api/hq/gw 转发。
 */
object HqGatewayProxy {
    private const val PRIMARY_HOST = "fawtsp-appgw.faw.cn"
    private const val HQAPP_HOST = "hqapp.faw.cn"
    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val http: OkHttpClient = HqPinnedHttp.pinMoibox(OkHttpClient.Builder())
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @JvmStatic
    fun install(builder: OkHttpClient.Builder, ctx: Context): OkHttpClient.Builder {
        val app = ctx.applicationContext
        return builder.addInterceptor { chain ->
            val req = chain.request()
            val host = req.url.host.lowercase()
            if (host == PRIMARY_HOST || host == HQAPP_HOST) forward(app, req)
            else errorResponse(req, 403, "{\"ok\":false,\"msg\":\"非官方网关域名已拒绝\"}")
        }
    }

    private fun forward(ctx: Context, req: Request): Response {
        val token = HqCloudAttest.currentToken(ctx)
        if (token.isEmpty()) return errorResponse(req, 403, "{\"ok\":false,\"msg\":\"安全校验令牌缺失\"}")
        val dev = try { HqDeviceKey.deviceId() } catch (_: Throwable) { "" }
        val headers = JSONObject()
        for (name in req.headers.names()) {
            if (name.equals("Host", true) || name.equals("Content-Length", true) ||
                name.equals("Connection", true) || name.equals("Accept-Encoding", true)) continue
            val value = req.header(name) ?: continue
            headers.put(name, value)
        }
        val bodyBytes: ByteArray? = try {
            req.body?.let { b -> val buf = Buffer(); b.writeTo(buf); buf.readByteArray() }
        } catch (_: Throwable) { null }
        val path = req.url.encodedPath + (req.url.encodedQuery?.let { "?$it" } ?: "")
        val env = JSONObject()
            .put("method", req.method)
            .put("path", path)
            .put("headers", headers)
        if (bodyBytes != null && bodyBytes.isNotEmpty()) {
            env.put("bodyBase64", Base64.encodeToString(bodyBytes, Base64.NO_WRAP))
        }
        val base = HqEndpoints.active()
        val proxyReq = Request.Builder()
            .url(base + "/api/hq/gw")
            .header("Accept", "application/json")
            .header("X-Hq-Attest", token)
            .header("X-Hq-Device", dev)
            .post(env.toString().toRequestBody(JSON))
            .build()
        return try {
            http.newCall(proxyReq).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return errorResponse(req, resp.code, text.ifBlank { "{\"ok\":false,\"msg\":\"网关认证失败\"}" })
                }
                val obj = JSONObject(text)
                if (!obj.optBoolean("ok", false)) return errorResponse(req, 502, text)
                HqEndpoints.markOk(base)
                val code = obj.optInt("status", 200).let { if (it in 100..599) it else 200 }
                val out = obj.optString("body", "")
                val ct = obj.optString("contentType", "application/json")
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("gateway-proxy")
                    .body(out.toResponseBody(ct.toMediaTypeOrNull())).build()
            }
        } catch (_: java.io.IOException) {
            // 控车等请求不自动重放（避免重复执行），仅标记线路故障，下一次请求走另一条线路。
            HqEndpoints.markDown(base)
            errorResponse(req, 502, "{\"ok\":false,\"msg\":\"网关代理暂不可用，请检查网络后重试\"}")
        } catch (_: Throwable) {
            errorResponse(req, 502, "{\"ok\":false,\"msg\":\"网关代理暂不可用，请检查网络后重试\"}")
        }
    }

    private fun errorResponse(req: Request, code: Int, text: String): Response =
        Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("gateway-proxy")
            .body(text.toResponseBody(JSON)).build()
}
