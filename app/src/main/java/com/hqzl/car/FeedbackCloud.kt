package com.hqzl.car

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

internal data class FbReply(
    val id: String,
    val content: String,
    val author: String,
    val clientId: String,
    val ts: Long,
)

internal data class FbItem(
    val id: String,
    val type: String,
    val content: String,
    val author: String,
    val clientId: String,
    val ts: Long,
    val replies: List<FbReply>,
    val images: List<String>,
    val ip: String = "",
    val version: String = "",
)

/** 云端返回 ok=false 时用于把服务端提示原样展示给用户。 */
internal class FbServerException(message: String) : Exception(message)

/**
 * 旧版 0.0.0.162 的反馈广场接口（moibox 云端，无鉴权，所有用户可见）。
 * 接口、字段与 162 的 native bridge 保持一致：
 *   GET  /api/hq/feedback?type=&q=
 *   POST /api/hq/feedback            {type, content, author, clientId, images[]}
 *   POST /api/hq/feedback/reply      {id, content, author, clientId}
 */
internal object FeedbackCloud {
    /** 当前生效线路（主线路 moibox.fnos.net / 备用线路 hqlink.yokois.top）。 */
    val API_BASE: String get() = HqEndpoints.active()
    private const val CLIENT_PREFS = "hq_feedback"
    private const val CLIENT_KEY = "hq_fb_client"

    private val jsonType = "application/json; charset=utf-8".toMediaType()
    internal val http: OkHttpClient = HqPinnedHttp.pinMoibox(OkHttpClient.Builder())
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun author(): String = HqAccount.nickName.trim().ifEmpty { "匿名车友" }

    fun clientId(ctx: Context): String {
        val sp = ctx.applicationContext.getSharedPreferences(CLIENT_PREFS, Context.MODE_PRIVATE)
        val saved = sp.getString(CLIENT_KEY, null).orEmpty()
        if (saved.isNotEmpty()) return saved
        val rnd = (1..6).map { (('a'.code) + (Math.random() * 26).toInt()).toChar() }.joinToString("")
        val id = "u" + java.lang.Long.toString(System.currentTimeMillis(), 36) + rnd
        sp.edit().putString(CLIENT_KEY, id).apply()
        return id
    }

    /** 与 162 的 fbImgUrl 一致：data:image / http(s) 原样，其余拼 moibox 基址。 */
    fun imageUrl(raw: String): String {
        val u = raw.trim()
        if (u.isEmpty()) return ""
        if (u.startsWith("data:image/", ignoreCase = true) || u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true)) return u
        return API_BASE + if (u.startsWith("/")) u else "/$u"
    }

    fun list(): Result<List<FbItem>> = runCatching {
        var lastError: Throwable? = null
        for (base in HqEndpoints.candidates()) {
            try {
                val url = "$base/api/hq/feedback?type=${URLEncoder.encode("", "UTF-8")}&q=${URLEncoder.encode("", "UTF-8")}"
                val req = Request.Builder().url(url).header("Accept", "application/json").get().build()
                val text = executeText(req)
                val obj = JSONObject(text)
                if (!obj.optBoolean("ok", false)) {
                    throw FbServerException(obj.optString("msg", "").ifBlank { "反馈广场暂时无法连接，请稍后重试" })
                }
                val arr = obj.optJSONArray("items") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(parseItem(o))
                    }
                }.sortedByDescending { it.ts }
                HqEndpoints.markOk(base)
                return@runCatching list
            } catch (e: FbServerException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                HqEndpoints.markDown(base)
            }
        }
        throw lastError ?: FbServerException("反馈广场暂时无法连接，请稍后重试")
    }

    fun create(
        type: String,
        content: String,
        author: String,
        clientId: String,
        images: List<String>,
        version: String = "",
    ): Result<Unit> = runCatching {
        val body = JSONObject().apply {
            put("type", type.ifBlank { "其他" })
            put("content", content.trim().take(500))
            put("author", author.ifBlank { "匿名车友" })
            put("clientId", clientId)
            if (version.isNotBlank()) put("version", version.trim())
            if (images.isNotEmpty()) put("images", JSONArray(images))
        }
        val obj = JSONObject(executePost("/api/hq/feedback", body.toString()))
        if (!obj.optBoolean("ok", false)) {
            throw FbServerException(obj.optString("msg", "").ifBlank { "发布失败" })
        }
    }

    fun reply(
        feedbackId: String,
        content: String,
        author: String,
        clientId: String,
    ): Result<Unit> = runCatching {
        val body = JSONObject().apply {
            put("id", feedbackId)
            put("content", content.trim().take(300))
            put("author", author.ifBlank { "匿名车友" })
            put("clientId", clientId)
        }
        val obj = JSONObject(executePost("/api/hq/feedback/reply", body.toString()))
        if (!obj.optBoolean("ok", false)) {
            throw FbServerException(obj.optString("msg", "").ifBlank { "回复失败" })
        }
    }

    /** POST 不做自动重试，避免网络抖动时重复发帖/回复；连接失败仅切换下一条线路供后续请求使用。 */
    private fun executePost(path: String, json: String): String {
        val base = HqEndpoints.active()
        val token = HqCloudAttest.sessionToken()
        val dev = try { HqDeviceKey.deviceId() } catch (_: Throwable) { "" }
        val builder = Request.Builder()
            .url(base + path)
            .header("Accept", "application/json")
        if (token.isNotEmpty()) builder.header("X-Hq-Attest", token)
        if (dev.isNotEmpty()) builder.header("X-Hq-Device", dev)
        val req = builder.post(json.toRequestBody(jsonType)).build()
        return try {
            val text = executeText(req)
            HqEndpoints.markOk(base)
            text
        } catch (e: FbServerException) {
            throw e
        } catch (e: java.io.IOException) {
            HqEndpoints.markDown(base)
            throw e
        }
    }

    private fun executeText(req: Request): String {
        http.newCall(req).execute().use { resp ->
            val stream = if (resp.isSuccessful) resp.body?.byteStream() else resp.body?.byteStream()
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            if (text.isNotBlank()) return text
            if (!resp.isSuccessful) throw FbServerException("服务暂时不可用（${resp.code}）")
            return "{}"
        }
    }

    private fun parseItem(o: JSONObject): FbItem {
        val repliesArr = o.optJSONArray("replies")
        val replies = buildList {
            if (repliesArr != null) {
                for (i in 0 until repliesArr.length()) {
                    val r = repliesArr.optJSONObject(i) ?: continue
                    add(
                        FbReply(
                            id = r.optString("id", ""),
                            content = r.optString("content", ""),
                            author = r.optString("author", "").ifBlank { "匿名车友" },
                            clientId = r.optString("clientId", ""),
                            ts = parseTs(r),
                        )
                    )
                }
            }
        }
        val imagesArr = o.optJSONArray("images")
        val images = buildList {
            if (imagesArr != null) {
                for (i in 0 until imagesArr.length()) {
                    val u = imagesArr.optString(i, "").trim()
                    if (u.isNotEmpty()) add(u)
                }
            }
        }
        return FbItem(
            id = o.optString("id", ""),
            type = o.optString("type", "").ifBlank { "其他" },
            content = o.optString("content", ""),
            author = o.optString("author", "").ifBlank { "匿名车友" },
            clientId = o.optString("clientId", ""),
            ts = parseTs(o),
            replies = replies,
            images = images,
            ip = o.optString("ip", ""),
            version = o.optString("version", ""),
        )
    }

    private fun parseTs(o: JSONObject): Long {
        val raw = o.opt("ts")
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.toLongOrNull() ?: 0L
            else -> 0L
        }
    }
}