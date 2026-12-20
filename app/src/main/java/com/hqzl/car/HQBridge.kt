package com.hqzl.car

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.fingerprint.FingerprintManager
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** 自建云端服务（在线反馈广场、停车照片等）的基地址，部署自己的后端后替换为实际地址。 */
private const val FEEDBACK_BASE = "https://feedback.example.com/hqapi"

/**
 * v162 原版 JS 桥（HQ）的完整 Kotlin 移植：
 * 把 MainActivity.Bridge 的 48 个 @JavascriptInterface 方法原样搬过来，底层调用同模块的 Api / Updater / QRCodeUtil / ScanActivity / ApkProvider。
 */
class HQBridge(private val act: Activity, private val wv: WebView) {

    private val ui = Handler(Looper.getMainLooper())
    private val sp: SharedPreferences = act.getSharedPreferences("hq", Context.MODE_PRIVATE)
    private var scanCbId: String? = null
    private var pickCbId: String? = null
    private var avatarCbId: String? = null
    private var waitingInstallPerm = false
    private var fpSignal: CancellationSignal? = null
    private var filePathCallback: android.webkit.ValueCallback<Array<Uri>>? = null
    private var chooserCamUri: Uri? = null
    private var chooserWantCam = false
    private var chooserWantMulti = false

    init {
        current = this
    }

    // ---------------- 工具 ----------------
    private fun cb(id: String?, json: String) {
        ui.post {
            try {
                wv.evaluateJavascript("window.__native&&window.__native(" + JSONObject.quote(id ?: "") + "," + json + ")", null)
            } catch (ignored: Exception) {
            }
        }
    }

    private fun updateEvent(json: String) {
        ui.post {
            try {
                wv.evaluateJavascript("window.__update&&window.__update($json)", null)
            } catch (ignored: Exception) {
            }
        }
    }

    private fun firstMsg(o: JSONObject): String {
        val keys = arrayOf("errorMessage", "statusMessage", "errMessage", "message")
        for (k in keys) {
            val v = o.optString(k, "")
            if (v.isNotEmpty() && v != "null") return v
        }
        return ""
    }

    private fun messageOf(r: Api.Result): String {
        if (r.error != null && r.error.isNotEmpty()) return r.error
        val b = r.body
        if (b == null || b.isEmpty()) return "网络异常，请重试"
        try {
            val o = JSONObject(b)
            var m = firstMsg(o)
            if (m.isNotEmpty()) return m
            val res = o.optJSONObject("result")
            if (res != null) {
                m = firstMsg(res)
                if (m.isNotEmpty()) return m
            }
        } catch (ignored: Exception) {
        }
        return "请求失败（HTTP " + r.code + "）"
    }

    private fun resultJson(r: Api.Result): String {
        return try {
            val o = JSONObject()
            o.put("ok", r.ok)
            o.put("code", r.code)
            o.put("expired", r.sessionExpired)
            o.put("body", r.body ?: "")
            if (!r.ok) o.put("msg", messageOf(r))
            o.toString()
        } catch (e: Exception) {
            "{\"ok\":false,\"msg\":\"内部错误\"}"
        }
    }

    // ---------------- 启动 / 账号 ----------------
    @JavascriptInterface
    fun boot(): String {
        return try {
            val o = JSONObject()
            val ph = sp.getString("phone", "") ?: ""
            val profOk = ph.isNotEmpty() && ph == (sp.getString("avatarPhone", "") ?: "")
            o.put("loggedIn", Api.token(act).isNotEmpty())
            o.put("phone", ph)
            o.put("nickName", if (profOk && !sp.getString("localNick", "").isNullOrEmpty()) sp.getString("localNick", "") else sp.getString("nickName", ""))
            o.put("bio", if (profOk) sp.getString("localBio", "") else "")
            o.put("aid", sp.getString("aid", ""))
            o.put("hqAid", Api.kcId(act))
            o.put("vin", Api.vin(act))
            o.put("pin", Api.pin(act))
            var ver = "0.0.0.163"
            try {
                ver = act.packageManager.getPackageInfo(act.packageName, 0).versionName ?: ver
            } catch (ignored: Exception) {
            }
            o.put("version", ver)
            if (profOk) o.put("avatar", sp.getString("avatar", ""))
            o.toString()
        } catch (e: Exception) {
            "{}"
        }
    }

    @JavascriptInterface
    fun cloudProfile(cbId: String?) {
        Api.hqProfile(act) { r ->
            if (!r.ok) {
                val e = JSONObject()
                try {
                    e.put("ok", false)
                    e.put("msg", if (r.error != null && r.error.isNotEmpty()) r.error else "获取云端资料失败")
                } catch (ignored: Exception) {
                }
                cb(cbId, e.toString())
                return@hqProfile
            }
            try {
                val o = JSONObject(r.body)
                val d = o.optJSONObject("data")
                if (d == null) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"云端资料为空\"}")
                    return@hqProfile
                }
                val nick = d.optString("nickname", "")
                val bio = d.optString("userSignature", "")
                val imgUrl = d.optString("userImg", "")
                val phone = sp.getString("phone", "") ?: ""
                val oldUrl = sp.getString("cloudAvatarUrl", "") ?: ""
                val cached = sp.getString("avatar", "") ?: ""
                val samePhone = phone == (sp.getString("avatarPhone", "") ?: "")
                val cachedAvatar = if (samePhone && imgUrl == oldUrl) cached else ""
                val ed = sp.edit()
                    .putString("nickName", nick)
                    .putString("localNick", nick)
                    .putString("localBio", bio)
                    .putString("cloudNick", nick)
                    .putString("cloudBio", bio)
                    .putString("cloudAvatarUrl", imgUrl)
                if (imgUrl.isEmpty()) {
                    ed.remove("avatar").remove("avatarPhone")
                }
                ed.apply()
                if (imgUrl.isEmpty() || cachedAvatar.isNotEmpty()) {
                    val res = JSONObject()
                    res.put("ok", true)
                    res.put("nickName", nick)
                    res.put("bio", bio)
                    res.put("avatar", if (imgUrl.isEmpty()) "" else cachedAvatar)
                    res.put("avatarUrl", imgUrl)
                    res.put("phone", phone)
                    cb(cbId, res.toString())
                    return@hqProfile
                }
                Thread {
                    val dataUrl = Api.fetchAvatarDataUrl(act, imgUrl)
                    if (dataUrl.isNotEmpty()) {
                        sp.edit().putString("avatar", dataUrl)
                            .putString("avatarPhone", phone)
                            .putString("cloudAvatarUrl", imgUrl).apply()
                    }
                    try {
                        val res = JSONObject()
                        res.put("ok", true)
                        res.put("nickName", nick)
                        res.put("bio", bio)
                        res.put("avatar", dataUrl)
                        res.put("avatarUrl", imgUrl)
                        res.put("phone", phone)
                        cb(cbId, res.toString())
                    } catch (ignored: Exception) {
                    }
                }.start()
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"解析云端资料失败\"}")
            }
        }
    }

    @JavascriptInterface
    fun saveProfile(nick: String?, bio: String?, cbId: String?) {
        val n = (nick ?: "").trim()
        val b = (bio ?: "").trim()
        if (n.isEmpty()) {
            cb(cbId, "{\"ok\":false,\"msg\":\"请输入昵称\"}")
            return
        }
        if (n.length > 20) {
            cb(cbId, "{\"ok\":false,\"msg\":\"昵称最多 20 个字\"}")
            return
        }
        if (b.length > 80) {
            cb(cbId, "{\"ok\":false,\"msg\":\"简介最多 80 个字\"}")
            return
        }
        val oldNick = sp.getString("cloudNick", sp.getString("nickName", "")) ?: ""
        val nickToSend = if (n == oldNick) null else n
        Api.hqModifyProfile(act, nickToSend, b, null) { r ->
            if (!r.ok) {
                var m = if (r.error != null && r.error.isNotEmpty()) r.error else "同步失败"
                if (m.contains("昵称已存在") && n == oldNick) m = "保存失败，请稍后重试"
                cb(cbId, "{\"ok\":false,\"msg\":" + JSONObject.quote("云端同步失败：" + m) + "}")
                return@hqModifyProfile
            }
            val ph = sp.getString("phone", "") ?: ""
            sp.edit().putString("localNick", n).putString("localBio", b)
                .putString("nickName", n).putString("avatarPhone", ph)
                .putString("cloudNick", n).putString("cloudBio", b).apply()
            try {
                val res = JSONObject()
                res.put("ok", true)
                res.put("nickName", n)
                res.put("bio", b)
                res.put("avatar", sp.getString("avatar", ""))
                cb(cbId, res.toString())
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"保存失败\"}")
            }
        }
    }

    @JavascriptInterface
    fun sendCode(phone: String?, cbId: String?) {
        Api.sendCode(act, phone) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun login(phone: String?, code: String?, cbId: String?) {
        Api.login(act, phone, code) { r ->
            if (!r.ok) {
                cb(cbId, resultJson(r))
                return@login
            }
            try {
                val o = JSONObject(r.body)
                val d = o.optJSONObject("data")
                val token = d?.optString("token", "") ?: ""
                if (token.isEmpty()) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"登录失败，请稍后重试\"}")
                    return@login
                }
                var nick = d?.optString("nickName", "") ?: ""
                val aid = d?.optString("aid", "") ?: ""
                val cid = d?.optString("cid", "") ?: ""
                val sameProf = (phone ?: "") == (sp.getString("avatarPhone", "") ?: "")
                val bio = if (sameProf) (sp.getString("localBio", "") ?: "") else ""
                if (sameProf && !sp.getString("localNick", "").isNullOrEmpty()) nick = sp.getString("localNick", "") ?: ""
                val led = sp.edit()
                    .putString("token", token)
                    .putString("phone", phone)
                    .putString("nickName", nick)
                    .putString("aid", aid)
                    .putString("kcId", cid)
                    .putString("grayRefreshToken", d?.optString("grayRefreshToken", "") ?: "")
                if (!sameProf) {
                    led.remove("avatar").remove("avatarPhone").remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl").remove("vin")
                }
                led.apply()
                val res = JSONObject()
                res.put("ok", true)
                res.put("nickName", nick)
                res.put("bio", bio)
                res.put("phone", phone)
                res.put("aid", aid)
                res.put("vin", sp.getString("vin", ""))
                res.put("avatar", if (sameProf) sp.getString("avatar", "") else "")
                cb(cbId, res.toString())
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"解析登录结果失败\"}")
            }
        }
    }

    @JavascriptInterface
    fun logout() {
        sp.edit().remove("token").remove("nickName").remove("aid").remove("grayRefreshToken")
            .remove("kcId").remove("localNick").remove("localBio")
            .remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl")
            .remove("avatar").remove("avatarPhone").remove("vin").apply()
    }

    @JavascriptInterface
    fun pickAvatar(cbId: String?) {
        avatarCbId = cbId
        ui.post {
            try {
                val it = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                it.type = "image/*"
                act.startActivityForResult(it, REQ_PICK_AVATAR)
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"无法打开相册\"}")
            }
        }
    }

    @JavascriptInterface
    fun setPhone(phone: String?): String {
        return try {
            val p = (phone ?: "").replace(Regex("[^0-9]"), "")
            if (p.length != 11) return "{\"ok\":false,\"msg\":\"请输入 11 位手机号\"}"
            sp.edit().putString("phone", p).putString("avatarPhone", p).apply()
            val r = JSONObject()
            r.put("ok", true)
            r.put("phone", p)
            r.toString()
        } catch (e: Exception) {
            "{\"ok\":false,\"msg\":\"保存失败\"}"
        }
    }

    @JavascriptInterface
    fun exportSession(): String {
        return try {
            if (sp.getString("token", "").isNullOrEmpty()) return ""
            val o = JSONObject()
            o.put("phone", sp.getString("phone", ""))
            o.put("nickName", sp.getString("nickName", ""))
            o.put("aid", sp.getString("aid", ""))
            o.put("kcId", sp.getString("kcId", ""))
            o.put("token", sp.getString("token", ""))
            o.put("grayRefreshToken", sp.getString("grayRefreshToken", ""))
            o.put("vin", Api.vin(act))
            o.put("pin", Api.pin(act))
            val b64 = Base64.encodeToString(o.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            "HQ1.$b64"
        } catch (e: Exception) {
            ""
        }
    }

    @JavascriptInterface
    fun importSession(code: String?): String {
        return try {
            if (code == null) return "{\"ok\":false,\"msg\":\"同步码为空\"}"
            var c = code.trim()
            if (c.startsWith("HQ1.")) c = c.substring(4)
            val raw = Base64.decode(c, Base64.DEFAULT)
            val o = JSONObject(String(raw, Charsets.UTF_8))
            val token = o.optString("token", "")
            if (token.isEmpty()) return "{\"ok\":false,\"msg\":\"同步码无效\"}"
            val phone = o.optString("phone", "")
            var nick = o.optString("nickName", "")
            val aid = o.optString("aid", "")
            val kcId = o.optString("kcId", "")
            val vinIn = o.optString("vin", "")
            val pinIn = o.optString("pin", "").trim()
            val sameProf = phone.isNotEmpty() && phone == (sp.getString("avatarPhone", "") ?: "")
            val bio = if (sameProf) (sp.getString("localBio", "") ?: "") else ""
            if (sameProf && !sp.getString("localNick", "").isNullOrEmpty()) nick = sp.getString("localNick", "") ?: ""
            val ied = sp.edit()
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
            val r = JSONObject()
            r.put("ok", true)
            r.put("nickName", nick)
            r.put("bio", bio)
            r.put("phone", phone)
            r.put("aid", aid)
            r.put("hqAid", kcId)
            r.put("vin", Api.vin(act))
            r.put("pin", Api.pin(act))
            r.put("avatar", if (sameProf) sp.getString("avatar", "") else "")
            r.toString()
        } catch (e: Exception) {
            "{\"ok\":false,\"msg\":\"同步码无效\"}"
        }
    }

    @JavascriptInterface
    fun openThemeStore() {
        ui.post { hqOpenThemeStore = true }
    }

    @JavascriptInterface
    fun copyText(text: String?) {
        ui.post {
            try {
                val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("hqlink", text ?: ""))
                Toast.makeText(act, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
            } catch (ignored: Exception) {
            }
        }
    }

    @JavascriptInterface
    fun hqRequest(method: String?, path: String?, body: String?, cbId: String?) {
        Api.hqRequest(act, method, path, body) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun sendPinCode(cbId: String?) {
        Api.resetPinSendCode(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun resetOfficialPin(code: String?, pin: String?, cbId: String?) {
        Api.resetPin(act, code, pin) { r ->
            if (r != null && r.ok && pin != null && pin.trim().length == 6) Api.setPin(act, pin)
            cb(cbId, resultJson(r))
        }
    }

    // ---------------- 停车照片 ----------------
    private fun parkDir(): File {
        val d = File(act.filesDir, "parkphotos")
        if (!d.exists()) d.mkdirs()
        return d
    }

    private fun parkListJson(): String {
        return try {
            val fs = parkDir().listFiles { _, name -> name.endsWith(".jpg") } ?: emptyArray()
            fs.sortWith(Comparator { a, b -> java.lang.Long.compare(b.lastModified(), a.lastModified()) })
            val arr = JSONArray()
            var i = 0
            while (i < fs.size && i < 9) {
                val raw = fs[i].readBytes()
                val url = "data:image/jpeg;base64," + Base64.encodeToString(raw, Base64.NO_WRAP)
                val p = JSONObject()
                p.put("id", fs[i].name.replace(".jpg", ""))
                p.put("name", "停车照片 " + (i + 1))
                p.put("url", url)
                p.put("time", fs[i].lastModified())
                p.put("ts", fs[i].lastModified())
                arr.put(p)
                i++
            }
            val o = JSONObject()
            o.put("ok", true)
            o.put("photos", arr)
            o.toString()
        } catch (e: Exception) {
            "{\"ok\":false,\"msg\":\"读取停车照片失败\"}"
        }
    }

    @JavascriptInterface
    fun parkPhotoList(cbId: String?) {
        cb(cbId, parkListJson())
    }

    @JavascriptInterface
    fun parkPhotoUpload(name: String?, dataUrl: String?, cbId: String?) {
        try {
            val fs = parkDir().listFiles { _, n -> n.endsWith(".jpg") }
            if (fs != null && fs.size >= 9) {
                cb(cbId, "{\"ok\":false,\"msg\":\"最多保存 9 张停车照片\"}")
                return
            }
            var d = dataUrl ?: ""
            val k = d.indexOf(",")
            if (k >= 0) d = d.substring(k + 1)
            val raw = Base64.decode(d, Base64.DEFAULT)
            val f = File(parkDir(), System.currentTimeMillis().toString() + ".jpg")
            FileOutputStream(f).use { fo -> fo.write(raw) }
            cb(cbId, parkListJson())
        } catch (e: Exception) {
            cb(cbId, "{\"ok\":false,\"msg\":\"照片保存失败\"}")
        }
    }

    @JavascriptInterface
    fun parkPhotoDelete(id: String?, cbId: String?) {
        try {
            if (id != null && id.matches(Regex("[0-9]{6,20}"))) {
                val f = File(parkDir(), "$id.jpg")
                if (f.exists()) f.delete()
            }
            cb(cbId, parkListJson())
        } catch (e: Exception) {
            cb(cbId, parkListJson())
        }
    }

    // ---------------- 在线反馈广场 ----------------
    private fun feedbackHttp(method: String, path: String, body: JSONObject?): String {
        var conn: HttpURLConnection? = null
        return try {
            val u = URL(FEEDBACK_BASE + path)
            conn = u.openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 12000
            conn.requestMethod = method
            conn.setRequestProperty("Accept", "application/json")
            if (body != null && method != "GET") {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val out = body.toString().toByteArray(Charsets.UTF_8)
                conn.outputStream.use { os -> os.write(out); os.flush() }
            }
            val code = conn.responseCode
            val is_ = if (code in 200..399) conn.inputStream else conn.errorStream
            var txt = ""
            if (is_ != null) {
                val bo = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                while (true) {
                    val n = is_.read(buf)
                    if (n == -1) break
                    bo.write(buf, 0, n)
                }
                is_.close()
                txt = bo.toString("UTF-8")
            }
            if (txt.trim().isEmpty()) "{\"ok\":false,\"msg\":\"反馈广场无响应，请稍后重试\"}" else txt
        } catch (e: Exception) {
            "{\"ok\":false,\"msg\":\"反馈广场连接失败，请检查网络后重试\"}"
        } finally {
            try {
                conn?.disconnect()
            } catch (ignored: Exception) {
            }
        }
    }

    @JavascriptInterface
    fun feedbackList(type: String?, query: String?, cbId: String?) {
        Thread {
            try {
                val p = "/api/hq/feedback?type=" + URLEncoder.encode(type ?: "", "UTF-8") +
                        "&q=" + URLEncoder.encode(query ?: "", "UTF-8")
                cb(cbId, feedbackHttp("GET", p, null))
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"反馈广场参数错误\"}")
            }
        }.start()
    }

    @JavascriptInterface
    fun feedbackCreate(type: String?, content: String?, author: String?, clientId: String?, imagesJson: String?, cbId: String?) {
        Thread {
            try {
                val c = (content ?: "").trim()
                if (c.isEmpty()) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"请填写反馈内容\"}")
                    return@Thread
                }
                val o = JSONObject()
                o.put("type", type ?: "其他")
                o.put("content", if (c.length > 500) c.substring(0, 500) else c)
                o.put("author", author ?: "匿名车友")
                o.put("clientId", clientId ?: "")
                if (!imagesJson.isNullOrBlank()) {
                    try {
                        val imgs = JSONArray(imagesJson)
                        if (imgs.length() > 0) o.put("images", imgs)
                    } catch (ignored: Exception) {
                    }
                }
                cb(cbId, feedbackHttp("POST", "/api/hq/feedback", o))
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"发布失败\"}")
            }
        }.start()
    }

    @JavascriptInterface
    fun feedbackReply(id: String?, content: String?, author: String?, clientId: String?, cbId: String?) {
        Thread {
            try {
                val c = (content ?: "").trim()
                if (c.isEmpty()) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"请填写回复内容\"}")
                    return@Thread
                }
                val o = JSONObject()
                o.put("id", id ?: "")
                o.put("content", if (c.length > 300) c.substring(0, 300) else c)
                o.put("author", author ?: "匿名车友")
                o.put("clientId", clientId ?: "")
                cb(cbId, feedbackHttp("POST", "/api/hq/feedback/reply", o))
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"回复失败\"}")
            }
        }.start()
    }

    // ---------------- 打开外部 / 系统能力 ----------------
    @JavascriptInterface
    fun openUrl(url: String?) {
        val u = (url ?: "").trim()
        if (u.isEmpty()) return
        ui.post {
            try {
                val i = Intent(Intent.ACTION_VIEW, Uri.parse(u))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                act.startActivity(i)
            } catch (e: Exception) {
                Toast.makeText(act, "无法打开浏览器", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JavascriptInterface
    fun openMap(lat: String?, lng: String?) {
        ui.post {
            try {
                val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng"))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                act.startActivity(i)
            } catch (e: Exception) {
                Toast.makeText(act, "未找到可用的地图应用", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JavascriptInterface
    fun openMapSearch(addr: String?) {
        ui.post {
            try {
                val q = (addr ?: "").trim()
                if (q.isEmpty()) return@post
                val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(q)))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                act.startActivity(i)
            } catch (e: Exception) {
                Toast.makeText(act, "未找到可用的地图应用", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JavascriptInterface
    fun callPhone(number: String?) {
        ui.post {
            try {
                val tel = (number ?: "").replace(Regex("[^0-9+]"), "")
                if (tel.isEmpty()) return@post
                val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                act.startActivity(i)
            } catch (e: Exception) {
                Toast.makeText(act, "未找到可用的拨号应用", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JavascriptInterface
    fun toast(msg: String?) {
        ui.post {
            try {
                Toast.makeText(act, msg ?: "", Toast.LENGTH_SHORT).show()
            } catch (ignored: Exception) {
            }
        }
    }

    // ---------------- 车辆数据 / 控车 ----------------
    @JavascriptInterface
    fun resolveVehicle(cbId: String?) {
        Api.resolveVin(act) { r ->
            val v = if (r != null && r.ok) Api.vin(act) else ""
            cb(cbId, "{\"ok\":" + (if (v.length == 17) "true" else "false") + ",\"vin\":\"$v\"}")
        }
    }

    @JavascriptInterface
    fun snapshot(cbId: String?) {
        Api.snapshot(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun location(cbId: String?) {
        Api.location(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun regeo(lat: String?, lng: String?, cbId: String?) {
        Api.reverseGeocode(lat, lng) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun vhl(cbId: String?) {
        Api.vhlInfo(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun vehicleInfo(cbId: String?) {
        Api.vehicleInfo(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun driveSta(cbId: String?) {
        Api.driveSta(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun driveHistory(cbId: String?) {
        Api.driveHistory(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun driveSummary(period: String?, cbId: String?) {
        Api.driveSummary(act, period) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun driveList(pageIndex: String?, pageSize: String?, cbId: String?) {
        var pi = 1
        var ps = 10
        try {
            pi = pageIndex!!.toInt()
        } catch (ignored: Exception) {
        }
        try {
            ps = pageSize!!.toInt()
        } catch (ignored: Exception) {
        }
        Api.driveList(act, pi, ps) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun parking(cbId: String?) {
        Api.parkingPhoto(act) { r -> cb(cbId, resultJson(r)) }
    }

    @JavascriptInterface
    fun setPin(pin: String?) {
        Api.setPin(act, pin)
    }

    // ---------------- 指纹 ----------------
    private fun fpMgr(): FingerprintManager? {
        return try {
            act.getSystemService(Context.FINGERPRINT_SERVICE) as? FingerprintManager
        } catch (e: Exception) {
            null
        }
    }

    private fun fpReady(m: FingerprintManager?): Boolean {
        return try {
            m != null && m.isHardwareDetected && m.hasEnrolledFingerprints()
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun fingerprintStatus(): String {
        return try {
            val m = fpMgr()
            var hw = false
            var enrolled = false
            try {
                hw = m != null && m.isHardwareDetected
            } catch (ignored: Exception) {
            }
            try {
                enrolled = m != null && m.hasEnrolledFingerprints()
            } catch (ignored: Exception) {
            }
            val o = JSONObject()
            o.put("available", hw && enrolled)
            o.put("hardware", hw)
            o.put("enrolled", enrolled)
            o.put("bound", sp.getBoolean("fp_bound", false))
            o.toString()
        } catch (e: Exception) {
            "{\"available\":false,\"hardware\":false,\"enrolled\":false,\"bound\":false}"
        }
    }

    @JavascriptInterface
    fun fingerprintAuth(mode: String?, cbId: String?) {
        ui.post {
            val m = fpMgr()
            if (!fpReady(m)) {
                var hw = false
                try {
                    hw = m != null && m.isHardwareDetected
                } catch (ignored: Exception) {
                }
                cb(cbId, "{\"ok\":false,\"msg\":\"" + (if (hw) "请先在系统设置中录入指纹" else "当前设备不支持指纹识别") + "\"}")
                return@post
            }
            if (fpSignal != null) {
                try {
                    fpSignal!!.cancel()
                } catch (ignored: Exception) {
                }
            }
            val isBind = "bind" == mode
            fpSignal = CancellationSignal()
            try {
                @Suppress("DEPRECATION")
                m!!.authenticate(null, fpSignal, 0, object : FingerprintManager.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: FingerprintManager.AuthenticationResult?) {
                        fpSignal = null
                        if (isBind) sp.edit().putBoolean("fp_bound", true).apply()
                        cb(cbId, "{\"ok\":true}")
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        fpSignal = null
                        val msg = if (errString == null) "" else errString.toString()
                        cb(cbId, "{\"ok\":false,\"msg\":" + JSONObject.quote(if (msg.isEmpty()) "指纹验证已取消" else msg) + "}")
                    }

                    override fun onAuthenticationHelp(helpCode: Int, helpString: CharSequence?) {}
                    override fun onAuthenticationFailed() {}
                }, null)
            } catch (e: Exception) {
                fpSignal = null
                cb(cbId, "{\"ok\":false,\"msg\":\"指纹验证无法启动\"}")
            }
        }
    }

    @JavascriptInterface
    fun fingerprintUnbind(): String {
        sp.edit().remove("fp_bound").apply()
        return "{\"ok\":true}"
    }

    @JavascriptInterface
    fun fingerprintCancel() {
        ui.post {
            if (fpSignal != null) {
                try {
                    fpSignal!!.cancel()
                } catch (ignored: Exception) {
                }
                fpSignal = null
            }
        }
    }

    // ---------------- 在线更新 ----------------
    @JavascriptInterface
    fun checkUpdate(cbId: String?) {
        Thread { cb(cbId, Updater.checkSync(act).toString()) }.start()
    }

    @JavascriptInterface
    fun downloadUpdate(url: String?, cbId: String?) {
        Thread {
            try {
                Updater.download(act, url) { got, total ->
                    try {
                        val e = JSONObject()
                        e.put("type", "progress")
                        val pct = if (total > 0) (got * 100.0 / total) else 0.0
                        e.put("pct", Math.round(pct * 10) / 10.0)
                        e.put("got", got)
                        e.put("total", total)
                        updateEvent(e.toString())
                    } catch (ignored: Exception) {
                    }
                }
                cb(cbId, "{\"ok\":true}")
            } catch (e: Exception) {
                val m = e.message ?: "下载失败"
                cb(cbId, "{\"ok\":false,\"msg\":" + JSONObject.quote(m) + "}")
            }
        }.start()
    }

    @JavascriptInterface
    fun installUpdate(cbId: String?) {
        ui.post {
            try {
                if (!Updater.canInstall(act)) {
                    waitingInstallPerm = true
                    cb(cbId, "{\"ok\":false,\"needPermission\":true}")
                    Updater.openInstallPermission(act)
                    return@post
                }
                val ok = Updater.install(act)
                cb(cbId, if (ok) "{\"ok\":true}" else "{\"ok\":false,\"msg\":\"无法唤起系统安装器\"}")
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"安装启动失败\"}")
            }
        }
    }

    @JavascriptInterface
    fun makeQr(text: String?): String {
        return try {
            QRCodeUtil.makePngBase64(text ?: "", 720)
        } catch (e: Exception) {
            ""
        }
    }

    @JavascriptInterface
    fun scanQr(cbId: String?) {
        ui.post {
            try {
                scanCbId = cbId
                val i = Intent(act, ScanActivity::class.java)
                act.startActivityForResult(i, REQ_SCAN)
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"无法打开扫码页面\"}")
            }
        }
    }

    @JavascriptInterface
    fun pickQrImage(cbId: String?) {
        ui.post {
            try {
                pickCbId = cbId
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
                i.addCategory(Intent.CATEGORY_OPENABLE)
                i.type = "image/*"
                act.startActivityForResult(i, REQ_PICK_IMG)
            } catch (e: Exception) {
                cb(cbId, "{\"ok\":false,\"msg\":\"无法打开相册\"}")
            }
        }
    }

    @JavascriptInterface
    fun control(op: String?, opType: String?, ext: String?, cbId: String?) {
        Api.control(act, op, opType, ext ?: "{}") { r ->
            if (!r.ok) {
                cb(cbId, resultJson(r))
                return@control
            }
            var opId = ""
            try {
                opId = JSONObject(r.body).optString("operationId", "")
            } catch (ignored: Exception) {
            }
            if (opId.isEmpty()) {
                cb(cbId, "{\"ok\":true,\"state\":\"SUCCEED\",\"msg\":\"指令已下发\"}")
                return@control
            }
            val id = opId
            Thread {
                val deadline = System.currentTimeMillis() + 45000
                while (System.currentTimeMillis() < deadline) {
                    try {
                        Thread.sleep(1200)
                    } catch (ignored: InterruptedException) {
                    }
                    val pr = Api.pollSync(act, id)
                    if (pr.code != 200 || pr.body.isEmpty()) continue
                    try {
                        val po = JSONObject(pr.body)
                        val res = po.optJSONObject("result")
                        val st = res?.optString("status", "") ?: ""
                        if ("SUCCEED" == st) {
                            cb(cbId, "{\"ok\":true,\"state\":\"SUCCEED\",\"msg\":\"执行成功\"}")
                            return@Thread
                        }
                        if ("FAILED" == st) {
                            var em = res?.optString("errMessage", "") ?: ""
                            if (em.isEmpty()) em = res?.optString("errorMessage", "") ?: ""
                            if (em.isEmpty()) em = "车辆执行失败"
                            cb(cbId, "{\"ok\":false,\"state\":\"FAILED\",\"msg\":" + JSONObject.quote(em) + "}")
                            return@Thread
                        }
                    } catch (ignored: Exception) {
                    }
                }
                cb(cbId, "{\"ok\":true,\"state\":\"IN_PROGRESS\",\"msg\":\"指令已下发，车辆长时间无响应（可能已离线）\"}")
            }.start()
        }
    }

    // ---------------- 网页 <input type=file> 图片选择（在线反馈配图 / 停车拍照） ----------------
    fun onShowFileChooser(callback: android.webkit.ValueCallback<Array<Uri>>?, params: android.webkit.WebChromeClient.FileChooserParams?): Boolean {
        val old = filePathCallback
        filePathCallback = callback
        if (old != null) {
            try {
                old.onReceiveValue(null)
            } catch (ignored: Exception) {
            }
        }
        chooserWantCam = params != null && params.isCaptureEnabled
        chooserWantMulti = params != null && params.mode == android.webkit.WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        if (chooserWantCam) {
            val granted = try {
                act.checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } catch (e: Exception) {
                false
            }
            if (!granted) {
                try {
                    act.requestPermissions(arrayOf(android.Manifest.permission.CAMERA), REQ_CHOOSER_CAM_PERM)
                    return true
                } catch (ignored: Exception) {
                }
            }
        }
        openImageChooser()
        return true
    }

    private fun openImageChooser() {
        var gallery: Intent? = Intent(Intent.ACTION_GET_CONTENT)
        gallery!!.addCategory(Intent.CATEGORY_OPENABLE)
        gallery.type = "image/*"
        if (chooserWantMulti) gallery.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        var cam: Intent? = null
        chooserCamUri = null
        if (chooserWantCam) {
            try {
                val dir = File(act.cacheDir, "chooser")
                if (!dir.exists()) dir.mkdirs()
                val f = File(dir, "cam_" + System.currentTimeMillis() + ".jpg")
                chooserCamUri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/chooser/" + f.name)
                cam = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                cam.putExtra(MediaStore.EXTRA_OUTPUT, chooserCamUri)
                cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val acts = act.packageManager.queryIntentActivities(cam, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
                for (ri in acts) {
                    try {
                        act.grantUriPermission(ri.activityInfo.packageName, chooserCamUri,
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (ignored: Exception) {
                    }
                }
            } catch (e: Exception) {
                cam = null
                chooserCamUri = null
            }
        }
        try {
            val chooser: Intent = if (cam != null) {
                Intent.createChooser(gallery, "拍照或从相册选择").apply {
                    putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(cam))
                }
            } else {
                Intent.createChooser(gallery, "选择照片")
            }
            act.startActivityForResult(chooser, REQ_FILE_CHOOSER)
        } catch (e: Exception) {
            if (cam != null) {
                try {
                    act.startActivityForResult(cam, REQ_FILE_CHOOSER)
                    return
                } catch (ignored: Exception) {
                }
            }
            Toast.makeText(act, "当前设备没有可用的图片选择器", Toast.LENGTH_SHORT).show()
            finishFileChooser(null)
        }
    }

    private fun finishFileChooser(result: Array<Uri>?) {
        val cbk = filePathCallback
        filePathCallback = null
        if (cbk != null) {
            try {
                cbk.onReceiveValue(result)
            } catch (ignored: Exception) {
            }
        }
    }

    fun onRequestPermissionsResult(requestCode: Int, grantResults: IntArray) {
        if (requestCode == REQ_CHOOSER_CAM_PERM) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                chooserWantCam = false
                Toast.makeText(act, "未授予相机权限，已改为从相册选择", Toast.LENGTH_SHORT).show()
            }
            openImageChooser()
        }
    }

    // ---------------- Activity 结果回调 ----------------
    fun onResume() {
        if (waitingInstallPerm) {
            if (Updater.canInstall(act)) {
                waitingInstallPerm = false
                val ok = Updater.install(act)
                updateEvent("{\"type\":\"perm\",\"ok\":" + ok + "}")
            }
        }
        ui.post {
            try {
                wv.evaluateJavascript("window.__onResume&&window.__onResume()", null)
            } catch (ignored: Exception) {
            }
        }
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        when (requestCode) {
            REQ_FILE_CHOOSER -> {
                val camUri = chooserCamUri
                chooserCamUri = null
                var result: Array<Uri>? = null
                try {
                    if (resultCode == Activity.RESULT_OK) {
                        val uris = ArrayList<Uri>()
                        if (data != null) {
                            val cd = data.clipData
                            if (cd != null) {
                                for (i in 0 until cd.itemCount) {
                                    val u = cd.getItemAt(i)?.uri
                                    if (u != null) uris.add(u)
                                }
                            }
                            if (data.data != null) uris.add(data.data!!)
                        }
                        if (uris.isEmpty() && camUri != null) {
                            val name = camUri.lastPathSegment
                            val f = File(File(act.cacheDir, "chooser"), name ?: "")
                            if (f.exists() && f.length() > 0) uris.add(camUri)
                        }
                        if (uris.isNotEmpty()) result = uris.toTypedArray()
                    }
                } catch (ignored: Exception) {
                }
                finishFileChooser(result)
                return true
            }
            REQ_SCAN -> {
                val cid = scanCbId
                scanCbId = null
                if (cid == null) return true
                val txt = data?.getStringExtra("text")
                if (resultCode == Activity.RESULT_OK && txt != null) {
                    cb(cid, "{\"ok\":true,\"text\":" + JSONObject.quote(txt) + "}")
                } else {
                    cb(cid, "{\"ok\":false,\"msg\":\"已取消扫码\"}")
                }
                return true
            }
            REQ_PICK_IMG -> {
                val cid = pickCbId ?: return true
                pickCbId = null
                val uri = data?.data
                if (resultCode != Activity.RESULT_OK || uri == null) {
                    cb(cid, "{\"ok\":false,\"msg\":\"未选择图片\"}")
                    return true
                }
                Thread {
                    try {
                        val bmp: Bitmap? = act.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        val text = QRCodeUtil.decodeBitmap(bmp)
                        if (text != null && text.isNotEmpty()) {
                            cb(cid, "{\"ok\":true,\"text\":" + JSONObject.quote(text) + "}")
                        } else {
                            cb(cid, "{\"ok\":false,\"msg\":\"图片中没有识别到二维码\"}")
                        }
                    } catch (e: Exception) {
                        cb(cid, "{\"ok\":false,\"msg\":\"读取图片失败\"}")
                    }
                }.start()
                return true
            }
            REQ_PICK_AVATAR -> {
                val cid = avatarCbId ?: return true
                avatarCbId = null
                val uri = data?.data
                if (resultCode != Activity.RESULT_OK || uri == null) {
                    cb(cid, "{\"ok\":false,\"msg\":\"未选择图片\"}")
                    return true
                }
                Thread {
                    try {
                        val src: Bitmap? = act.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        if (src == null) {
                            cb(cid, "{\"ok\":false,\"msg\":\"无法读取图片\"}")
                            return@Thread
                        }
                        val side = Math.min(src.width, src.height)
                        val sx = (src.width - side) / 2
                        val sy = (src.height - side) / 2
                        val sq = Bitmap.createBitmap(src, sx, sy, side, side)
                        val out = Bitmap.createScaledBitmap(sq, 192, 192, true)
                        val bo = ByteArrayOutputStream()
                        out.compress(Bitmap.CompressFormat.JPEG, 86, bo)
                        val jpg = bo.toByteArray()
                        val dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(jpg, Base64.NO_WRAP)
                        val phone = sp.getString("phone", "") ?: ""
                        Api.hqUploadAvatar(act, jpg) { up ->
                            if (!up.ok) {
                                val m = if (up.error != null && up.error.isNotEmpty()) up.error else "上传失败"
                                cb(cid, "{\"ok\":false,\"msg\":" + JSONObject.quote("头像上传失败：" + m) + "}")
                                return@hqUploadAvatar
                            }
                            val remoteUrl = Api.avatarUrlOf(up.body)
                            if (remoteUrl.isEmpty()) {
                                cb(cid, "{\"ok\":false,\"msg\":\"头像上传失败：云端未返回地址\"}")
                                return@hqUploadAvatar
                            }
                            Api.hqModifyProfile(act, null, null, remoteUrl) { mod ->
                                if (!mod.ok) {
                                    val m = if (mod.error != null && mod.error.isNotEmpty()) mod.error else "同步失败"
                                    cb(cid, "{\"ok\":false,\"msg\":" + JSONObject.quote("头像同步失败：" + m) + "}")
                                    return@hqModifyProfile
                                }
                                sp.edit().putString("avatar", dataUrl)
                                    .putString("avatarPhone", phone)
                                    .putString("cloudAvatarUrl", remoteUrl).apply()
                                try {
                                    val r = JSONObject()
                                    r.put("ok", true)
                                    r.put("avatar", dataUrl)
                                    r.put("avatarUrl", remoteUrl)
                                    cb(cid, r.toString())
                                } catch (e: Exception) {
                                    cb(cid, "{\"ok\":false,\"msg\":\"头像处理失败\"}")
                                }
                            }
                        }
                    } catch (e: Exception) {
                        cb(cid, "{\"ok\":false,\"msg\":\"头像处理失败\"}")
                    }
                }.start()
                return true
            }
        }
        return false
    }

    companion object {
        const val REQ_SCAN = 1001
        const val REQ_PICK_IMG = 1002
        const val REQ_PICK_AVATAR = 1003
        const val REQ_FILE_CHOOSER = 1004
        const val REQ_CHOOSER_CAM_PERM = 1005
        @Volatile
        var current: HQBridge? = null
    }
}