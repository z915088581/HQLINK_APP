package com.hqzl.car;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** 直连红旗官方网关：mTLS + atsCode 动态签名 + 短信验证码登录。 */
public class Api {

    public static final String HOST = "https://fawtsp-appgw.faw.cn";
    private static final String AES_KEY = "12A63EDBA74F77CF";
    private static final String AES_IV = "51C1A11FFB006C10";
    private static final String APP_KEY = "7261076202";
    private static final String APP_VER = "6.1.01";
    private static final String APP_VER_CODE = "2026120213";
    private static final String P12_PASS = "car123";
    private static final String DEFAULT_VIN = "";

    private static OkHttpClient client;
    private static OkHttpClient geoClient;
    private static volatile long serverOffsetMs = 0L;
    private static volatile boolean clockSynced = false;

    public static class Result {
        public int code;
        public String body = "";
        public boolean ok;
        public String error = "";
        public boolean sessionExpired;
        // Lookup result only; the read-side coordinator decides whether it still owns this response.
        String resolvedVehicleVin = "";
        boolean resolvedVehiclePreferred;
    }

    public interface Cb {
        void onResult(Result r);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("hq", Context.MODE_PRIVATE);
    }

    public static String token(Context c) {
        String t = prefs(c).getString("token", "");
        return t == null ? "" : t;
    }

    public static void setToken(Context c, String t) {
        prefs(c).edit().putString("token", t == null ? "" : t.trim()).apply();
    }

    public static String aid(Context c) {
        String a = prefs(c).getString("aid", "");
        return a == null ? "" : a;
    }

    public static String vin(Context c) {
        String v = prefs(c).getString("vin", DEFAULT_VIN);
        return v == null || v.isEmpty() ? DEFAULT_VIN : v;
    }

    public static void setVin(Context c, String v) {
        prefs(c).edit().putString("vin", v == null ? "" : v.trim()).apply();
    }

    /** 当前登录官方账号的隔离标识（优先手机号，其次 aid）；未登录时为空。 */
    public static String accountKey(Context c) {
        String phone = prefs(c).getString("phone", "");
        phone = phone == null ? "" : phone.replaceAll("\\D", "");
        if (!phone.isEmpty()) return phone;
        String a = aid(c).trim();
        return a.isEmpty() ? "" : a;
    }

    private static String pinKey(Context c) {
        String key = accountKey(c);
        return key.isEmpty() ? "" : "pin_" + key;
    }

    /**
     * 读取当前官方账号的安全码缓存。
     * 旧版设备全局 pin 直接丢弃，避免换账号后沿用上一个账号的安全码；
     * 安全码是否有效始终以官方控车接口按当前账号云端校验的结果为准。
     */
    public static String pin(Context c) {
        SharedPreferences sp = prefs(c);
        if (sp.contains("pin")) sp.edit().remove("pin").apply();
        String key = pinKey(c);
        if (key.isEmpty()) return "";
        String p = sp.getString(key, "");
        return p == null ? "" : p.trim();
    }

    public static void setPin(Context c, String p) {
        SharedPreferences sp = prefs(c);
        SharedPreferences.Editor ed = sp.edit().remove("pin");
        String key = pinKey(c);
        String v = p == null ? "" : p.trim();
        if (!key.isEmpty()) {
            if (v.isEmpty()) ed.remove(key); else ed.putString(key, v);
        }
        ed.apply();
    }

    /** 退出登录或切换账号时清除所有本地安全码缓存，避免跨账号串用。 */
    public static void clearAllPins(Context c) {
        SharedPreferences sp = prefs(c);
        SharedPreferences.Editor ed = sp.edit().remove("pin");
        for (String k : sp.getAll().keySet()) {
            if (k != null && k.startsWith("pin_")) ed.remove(k);
        }
        ed.apply();
    }

    public static String deviceId(Context c) {
        String id = null;
        try {
            id = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
        } catch (Exception ignored) {
        }
        if (id == null || id.isEmpty()) id = "hqzl000000000000";
        return id;
    }

    // ---------- 加解密（手机号 / 验证码 / PIN / atsCode 同一套 AES-128-CBC） ----------

    private static byte[] aes(byte[] in, boolean enc) throws Exception {
        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        SecretKeySpec k = new SecretKeySpec(AES_KEY.getBytes("UTF-8"), "AES");
        IvParameterSpec iv = new IvParameterSpec(AES_IV.getBytes("UTF-8"));
        c.init(enc ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE, k, iv);
        return c.doFinal(in);
    }

    public static String aesEnc(String s) {
        try {
            return Base64.encodeToString(aes(s.getBytes("UTF-8"), true), Base64.NO_WRAP);
        } catch (Exception e) {
            Log.e("HQ", "aesEnc fail", e);
            return "";
        }
    }

    public static String atsCode(long signt, String nonce) {
        return aesEnc(signt + nonce);
    }

    public static String encPin(String pin) {
        return aesEnc(pin);
    }

    public static String nonce() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    // ---------- 网络 ----------

    /** 读取 assets 下的固定证书（DER）字节。 */
    private static byte[] readAsset(Context c, String name) {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        } catch (Exception e) {
            Log.e("HQ", "read asset fail: " + name, e);
            return null;
        }
    }

    /**
     * 红旗网关（fawtsp-appgw.faw.cn）下发的是私有 CA“CN=FAW-mobile”签发的证书，
     * 服务端不下发中间/根证书，公共系统信任库不认，真机会报 Trust anchor not found。
     * 这里在系统默认信任之外，额外把网关叶子证书固定为信任锚（仅当 chain[0] 字节完全一致时放行）。
     */
    private static X509TrustManager pinnedTrustManager(final X509TrustManager base, Context c) {
        final byte[] pinned = readAsset(c, "pinned_leaf.der");
        if (pinned == null || pinned.length == 0) return base;
        return new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                base.checkClientTrusted(chain, authType);
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                try {
                    base.checkServerTrusted(chain, authType);
                    return;
                } catch (CertificateException e) {
                    if (chain != null && chain.length > 0) {
                        try {
                            byte[] enc = chain[0].getEncoded();
                            if (MessageDigest.isEqual(enc, pinned)) {
                                return;
                            }
                        } catch (Exception ignored) {
                        }
                    }
                    throw e;
                }
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                X509Certificate[] a = base.getAcceptedIssuers();
                return a == null ? new X509Certificate[0] : a;
            }
        };
    }

    static synchronized void resetClient() {
        client = null;
    }

    private static synchronized OkHttpClient client(Context c) {
        if (client != null) return client;
        try {
            KeyStore ks = KeyStore.getInstance("PKCS12");
            // v3: the official gateway PKCS#12 bundle is delivered by moibox encrypted to this
            // install's AndroidKeyStore RSA key, never shipped as a plaintext APK asset.
            byte[] p12 = HqP12Vault.INSTANCE.loadP12Bytes(c);
            if (p12 == null || p12.length == 0) throw new IllegalStateException("安全证书未就绪");
            ks.load(new ByteArrayInputStream(p12), P12_PASS.toCharArray());

            KeyManagerFactory kmf = KeyManagerFactory.getInstance("X509");
            kmf.init(ks, P12_PASS.toCharArray());

            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init((KeyStore) null);

            X509TrustManager baseTm = null;
            for (TrustManager t : tmf.getTrustManagers()) {
                if (t instanceof X509TrustManager) {
                    baseTm = (X509TrustManager) t;
                    break;
                }
            }
            X509TrustManager tm = baseTm != null ? pinnedTrustManager(baseTm, c) : null;

            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(kmf.getKeyManagers(), tm != null ? new TrustManager[]{tm} : tmf.getTrustManagers(), null);

            final String gatewayHost = "fawtsp-appgw.faw.cn";
            final String hqAppHost = "hqapp.faw.cn";
            client = new OkHttpClient.Builder()
                    .sslSocketFactory(ctx.getSocketFactory(), tm)
                    // Gateway certificate CN is tsp-appgw.faw.cn (private CA); only allow the two fixed official hosts.
                    .hostnameVerifier((h, s) -> gatewayHost.equalsIgnoreCase(h) || hqAppHost.equalsIgnoreCase(h))
                    .connectTimeout(12, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("安全校验失败");
        }
        return client;
    }

    /** 用网关响应头的服务器时间校正本机时钟偏差（模拟器/旧设备时间不准会让 signt 失效被风控拦截）。 */
    public static void calibrateClock(Context c) {
        new Thread(() -> ensureClock(c)).start();
    }

    private static boolean calibrateClockSync(Context c) {
        try (Response resp = client(c).newCall(new Request.Builder().url(HOST + "/").get().build()).execute()) {
            String d = resp.header("Date");
            if (d != null && !d.isEmpty()) {
                java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", java.util.Locale.US);
                f.setTimeZone(java.util.TimeZone.getTimeZone("GMT"));
                long server = f.parse(d).getTime();
                long offset = server - System.currentTimeMillis();
                serverOffsetMs = offset;
                clockSynced = true;
                Log.i("HQ", "服务器时间校正 offset=" + offset + "ms");
                return true;
            }
        } catch (Exception e) {
            Log.w("HQ", "服务器时间校正失败", e);
        }
        return false;
    }

    private static void ensureClock(Context c) {
        if (clockSynced) return;
        synchronized (Api.class) {
            if (!clockSynced) calibrateClockSync(c);
        }
    }

    private static void forceCalibrateClock(Context c) {
        synchronized (Api.class) {
            clockSynced = false;
            calibrateClockSync(c);
        }
    }

    private static Request.Builder baseHeaders(Context c, String url) {
        long signt = System.currentTimeMillis() + serverOffsetMs;
        String nc = nonce();
        String code = "";
        try {
            code = RustAppCore.apiAtsCode(c, signt, nc);
        } catch (Throwable ignored) {
        }
        return new Request.Builder()
                .url(url)
                .addHeader("signt", String.valueOf(signt))
                .addHeader("devModel", "HBP-AL00")
                .addHeader("simAudit", "SUCCEED")
                .addHeader("os", "android")
                .addHeader("appVer", APP_VER)
                .addHeader("appkey", APP_KEY)
                .addHeader("nonce", nc)
                .addHeader("atsCode", code == null ? "" : code)
                .addHeader("appVerCode", APP_VER_CODE)
                .addHeader("manufacturer", "HUAWEI");
    }

    /** 需要登录态的请求头。 */
    private static Request.Builder headers(Context c, String url) {
        String tk = token(c);
        return baseHeaders(c, url)
                .addHeader("token", tk)
                .addHeader("Authorization", "Bearer " + tk)
                .addHeader("vin", vin(c));
    }

    private static Result parse(Response resp) throws Exception {
        Result r = new Result();
        r.code = resp.code();
        r.body = resp.body() != null ? resp.body().string() : "";
        r.ok = r.code == 200 && (r.body.contains("\"SUCCEED\"") || r.body.contains("\"statusCode\":\"0\""));
        r.sessionExpired = r.body.contains("user.0032") || r.body.contains("登录信息已过期");
        return r;
    }

    private static void exec(Context c, Request req, Cb cb) {
        new Thread(() -> {
            Result r = new Result();
            try (Response resp = client(c).newCall(req).execute()) {
                r = parse(resp);
            } catch (Exception e) {
                r.error = e.toString();
            }
            if (r.sessionExpired) HqAccount.markExpired(c);
            cb.onResult(r);
        }).start();
    }

    // ---------- 登录 ----------

    /** 发送短信验证码。GET /faw-gaia/user/verifyCode/getVerifyCode */
    public static void sendCode(Context c, String phone, Cb cb) {
        new Thread(() -> {
            Result r = new Result();
            try {
                ensureClock(c);
                r = doSendCode(c, phone);
                if (!r.ok && r.body != null && r.body.contains("非法请求拦截")) {
                    forceCalibrateClock(c);
                    r = doSendCode(c, phone);
                }
            } catch (Exception e) {
                r.error = e.toString();
            }
            cb.onResult(r);
        }).start();
    }

    private static Result doSendCode(Context c, String phone) throws Exception {
        String enc = URLEncoder.encode(aesEnc(phone), "UTF-8");
        String url = HOST + "/faw-gaia/user/verifyCode/getVerifyCode?useFlag=carOwner_app_verifyLogin&mobile=" + enc;
        Request req = baseHeaders(c, url).addHeader("Content-Type", "*/*").get().build();
        Result r = new Result();
        try (Response resp = client(c).newCall(req).execute()) {
            r = parse(resp);
        }
        return r;
    }

    /** 验证码登录。POST /faw-gaia/user/account/vc/login */
    public static void login(Context c, String phone, String code, Cb cb) {
        new Thread(() -> {
            Result r = new Result();
            try {
                ensureClock(c);
                r = doLogin(c, phone, code);
                if (!r.ok && r.body != null && r.body.contains("非法请求拦截")) {
                    forceCalibrateClock(c);
                    r = doLogin(c, phone, code);
                }
            } catch (Exception e) {
                r.error = e.toString();
            }
            cb.onResult(r);
        }).start();
    }

    private static Result doLogin(Context c, String phone, String code) throws Exception {
        JSONObject o = new JSONObject();
        o.put("inviteCode", "");
        o.put("mobile", aesEnc(phone));
        o.put("deviceId", deviceId(c) + "tsp2");
        o.put("verificationCode", aesEnc(code));
        RequestBody b = RequestBody.create(MediaType.parse("application/json"),
                o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Request req = baseHeaders(c, HOST + "/faw-gaia/user/account/vc/login").post(b).build();
        Result r = new Result();
        try (Response resp = client(c).newCall(req).execute()) {
            r = parse(resp);
        }
        return r;
    }

    // ---------- 官方会员资料（hqapp.faw.cn，与红旗智联同一套云端资料） ----------

    private static final String HQAPP = "https://hqapp.faw.cn/fawcshop";

    /** 会员中心用户 id（登录响应里的 cid；老版本登录态未保存时对当前账号做一次兼容补偿）。 */
    public static String kcId(Context c) {
        String kid = prefs(c).getString("kcId", "");
        if (kid == null) kid = "";
        if (kid.isEmpty()) {


        }
        return kid;
    }

    private static Request.Builder hqHeaders(Context c, String kid) {
        String dev = deviceId(c);
        if (dev == null || dev.length() < 12) dev = "d936a85e6d3dd799";
        return new Request.Builder()
                .addHeader("Authorization", token(c))
                .addHeader("aid", kid)
                .addHeader("platform", "2")
                .addHeader("o35xzbbp", "qjzsuioa")
                .addHeader("version", APP_VER)
                .addHeader("X-Feature", "sprint3-demo")
                .addHeader("anonymousId", dev)
                .addHeader("tenantId", "03001001")
                .addHeader("Content-Type", "application/json");
    }

    private static Result parseHq(Response resp) throws Exception {
        Result r = new Result();
        r.code = resp.code();
        r.body = resp.body() != null ? resp.body().string() : "";
        r.ok = false;
        if (r.code == 200 && !r.body.isEmpty()) {
            try {
                JSONObject o = new JSONObject(r.body);
                String code = o.optString("code", o.optString("statusCode", ""));
                r.ok = "000000".equals(code) || "0".equals(code);
                if (!r.ok) {
                    String m = o.optString("msg", o.optString("statusMessage", ""));
                    r.error = m.isEmpty() ? "云端返回异常" : m;
                }
            } catch (Exception ignored) {
            }
        } else if (r.code != 200) {
            r.error = "HTTP " + r.code;
        }
        r.sessionExpired = r.body.contains("user.0032") || r.body.contains("登录信息已过期");
        return r;
    }

    private static void execHq(final Context c, final Request req, final Cb cb) {
        new Thread(() -> {
            Result r = new Result();
            try (Response resp = client(c).newCall(req).execute()) {
                r = parseHq(resp);
            } catch (Exception e) {
                r.error = e.toString();
            }
            if (r.sessionExpired) HqAccount.markExpired(c);
            cb.onResult(r);
        }).start();
    }

    /** 拉取官方云端个人资料：昵称、简介、头像地址。 */
    public static void hqProfile(Context c, Cb cb) {
        try {
            String kid = kcId(c);
            if (kid.isEmpty()) {
                Result r = new Result();
                r.error = "当前登录态缺少云端资料标识，请重新登录";
                cb.onResult(r);
                return;
            }
            String url = HQAPP + "/members/nova/visitor/queryHomePageInfo?interviewId=" + kid
                    + "&refreshTime=" + System.currentTimeMillis();
            Request req = hqHeaders(c, kid).url(url).get().build();
            execHq(c, req, cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    /** 调用 hqapp（fawcshop）业务接口：path 为 /fawcshop 之后的路径（如 /collect-public/...），body 仅 POST 使用。 */
    public static void hqRequest(Context c, String method, String path, String body, Cb cb) {
        try {
            String kid = kcId(c);
            if (kid.isEmpty()) kid = aid(c);
            if (kid.isEmpty()) {
                Result r = new Result();
                r.error = "当前登录态缺少云端账号标识，请重新登录";
                cb.onResult(r);
                return;
            }
            String p = path == null ? "" : path.trim();
            if (p.isEmpty()) {
                Result r = new Result();
                r.error = "接口路径为空";
                cb.onResult(r);
                return;
            }
            String url = p.startsWith("http://") || p.startsWith("https://")
                    ? p
                    : HQAPP + (p.startsWith("/") ? p : "/" + p);
            String m = method == null ? "GET" : method.trim().toUpperCase();
            Request.Builder b = hqHeaders(c, kid).url(url);
            if ("POST".equals(m)) {
                String json = (body == null || body.trim().isEmpty()) ? "{}" : body;
                RequestBody rb = RequestBody.create(MediaType.parse("application/json; charset=utf-8"),
                        json.getBytes(StandardCharsets.UTF_8));
                b.post(rb);
            } else {
                b.get();
            }
            execHq(c, b.build(), cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    /** 修改官方云端资料（只提交非 null 项）：nickname / userSignature / userImg。 */
    public static void hqModifyProfile(Context c, String nickname, String signature, String userImg, Cb cb) {
        try {
            String kid = kcId(c);
            if (kid.isEmpty()) {
                Result r = new Result();
                r.error = "当前登录态缺少云端资料标识，请重新登录";
                cb.onResult(r);
                return;
            }
            JSONObject o = new JSONObject();
            if (nickname != null) o.put("nickname", nickname);
            if (signature != null) o.put("userSignature", signature);
            if (userImg != null) o.put("userImg", userImg);
            if (o.length() == 0) {
                Result r = new Result();
                r.ok = true;
                r.body = "{\"code\":\"000000\"}";
                cb.onResult(r);
                return;
            }
            RequestBody body = RequestBody.create(MediaType.parse("application/json; charset=utf-8"),
                    o.toString().getBytes(StandardCharsets.UTF_8));
            Request req = hqHeaders(c, kid).url(HQAPP + "/mall/v1/apiCus/jc_user_ext/modifyUserExt").post(body).build();
            execHq(c, req, cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    /** 上传头像到官方图片存储，返回媒体完整 URL（data.result[0].mediaFullPath）。 */
    public static void hqUploadAvatar(Context c, byte[] jpeg, Cb cb) {
        try {
            String kid = kcId(c);
            if (kid.isEmpty()) {
                Result r = new Result();
                r.error = "当前登录态缺少云端资料标识，请重新登录";
                cb.onResult(r);
                return;
            }
            RequestBody file = RequestBody.create(MediaType.parse("image/jpeg"), jpeg);
            MultipartBody mb = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("imgFile", "avatar.jpg", file)
                    .build();
            Request req = hqHeaders(c, kid).url(HQAPP + "/contentcenter/base/v2/content/uploadPicUtils").post(mb).build();
            execHq(c, req, cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    private static OkHttpClient imgClient;

    /** 图片下载专用：不再信任所有证书/任意主机名，仅使用系统信任库与默认主机名校验。 */
    private static synchronized OkHttpClient imageClient() {
        if (imgClient != null) return imgClient;
        imgClient = new OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build();
        return imgClient;
    }

    /** 下载头像并压缩成 192 的 dataURL，避免 WebView 不信任私有 CA 导致头像裂图。 */
    public static String fetchAvatarDataUrl(Context c, String url) {
        if (url == null || url.isEmpty()) return "";
        try {
            Request req = new Request.Builder().url(url).build();
            try (Response resp = imageClient().newCall(req).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) return "";
                byte[] raw = resp.body().bytes();
                if (raw.length == 0 || raw.length > 8 * 1024 * 1024) return "";
                android.graphics.Bitmap src = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length);
                if (src == null) return "";
                int side = Math.min(src.getWidth(), src.getHeight());
                int sx = (src.getWidth() - side) / 2, sy = (src.getHeight() - side) / 2;
                android.graphics.Bitmap sq = android.graphics.Bitmap.createBitmap(src, sx, sy, side, side);
                android.graphics.Bitmap out = android.graphics.Bitmap.createScaledBitmap(sq, 192, 192, true);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 86, bo);
                return "data:image/jpeg;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
            }
        } catch (Exception e) {
            Log.w("HQ", "fetchAvatar fail: " + e);
            return "";
        }
    }

    /** 解析上传响应里的头像 URL。 */
    public static String avatarUrlOf(String body) {
        try {
            JSONObject o = new JSONObject(body);
            JSONObject data = o.optJSONObject("data");
            JSONArray arr = data != null ? data.optJSONArray("result") : null;
            if (arr != null && arr.length() > 0) {
                return arr.getJSONObject(0).optString("mediaFullPath", "");
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    /** 从当前账号车辆列表读取 VIN。这里不写偏好，避免旧会话回调改写当前车辆。 */
    public static void resolveVin(Context c, Cb cb) {
        try {
            final String kid = kcId(c).isEmpty() ? aid(c) : kcId(c);
            JSONObject body = new JSONObject();
            body.put("current", "1");
            body.put("pageSize", "10000");
            body.put("aid", kid);
            hqRequest(c, "POST", "/carcenter/internalVehicleList", body.toString(), resp -> {
                Result out = new Result();
                out.code = resp.code; out.body = resp.body; out.ok = resp.ok; out.error = resp.error;
                VehicleVinLookup.Match match = resp.ok && resp.body != null
                        ? VehicleVinLookup.parse(resp.body) : null;
                out.ok = match != null;
                if (match != null) {
                    out.resolvedVehicleVin = match.getVin();
                    out.resolvedVehiclePreferred = match.getPreferred();
                    out.error = null;
                }
                cb.onResult(out);
            });
        } catch (Exception e) {
            Result r = new Result(); r.ok = false; r.error = e.toString(); cb.onResult(r);
        }
    }

    // ---------- 官方安全码（短信验证码 + resetPinCode） ----------
    public static void resetPinSendCode(Context c, Cb cb) {
        new Thread(() -> {
            Result r = new Result();
            try {
                ensureClock(c);
                r = doResetPinSendCode(c);
                if (!r.ok && r.body != null && r.body.contains("非法请求拦截")) {
                    forceCalibrateClock(c);
                    r = doResetPinSendCode(c);
                }
            } catch (Exception e) { r.error = e.toString(); }
            cb.onResult(r);
        }).start();
    }
    private static Result doResetPinSendCode(Context c) throws Exception {
        String ph = prefs(c).getString("phone", "").replaceAll("\\D", "");
        String url = HOST + "/user/verifyCode/getVerifyCode?ruleFlag=defaultRule&useFlag=carOwner_app_resetPinCode&mobile=" + URLEncoder.encode(ph, "UTF-8");
        Request req = headers(c, url).addHeader("Content-Type", "*/*").get().build();
        try (Response resp = client(c).newCall(req).execute()) {
            return parse(resp);
        }
    }
    public static void resetPin(Context c, String code, String pin, Cb cb) {
        new Thread(() -> {
            Result r = new Result();
            try {
                ensureClock(c);
                okhttp3.FormBody fb = new okhttp3.FormBody.Builder()
                        .add("verifyCode", aesEnc(code))
                        .add("ruleFlag", "defaultRule")
                        .add("useFlag", "carOwner_app_resetPinCode")
                        .add("pinCode", encPin(pin))
                        .add("vin", vin(c))
                        .add("dealType", "encrypt")
                        .add("version", "1")
                        .build();
                Request req = headers(c, HOST + "/vehicle-customer/vehicleAccRel/resetPinCode").post(fb).build();
                try (Response resp = client(c).newCall(req).execute()) {
                    r = parse(resp);
                    if (r.body != null && (r.body.contains("SUCCEED") || r.body.contains("\"statusCode\":\"0\""))) r.ok = true;
                    if (r.body != null && r.body.contains("FAILED")) r.ok = false;
                }
            } catch (Exception e) { r.error = e.toString(); }
            cb.onResult(r);
        }).start();
    }

    // ---------- 业务接口 ----------

    public static void snapshot(Context c, Cb cb) {
        try {
            JSONObject o = new JSONObject();
            o.put("vin", vin(c));
            RequestBody b = RequestBody.create(MediaType.parse("application/json"),
                    o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            exec(c, headers(c, HOST + "/vehicle-status/public/condition/getSnapshotV2").post(b).build(), cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    public static void location(Context c, Cb cb) {
        exec(c, headers(c, HOST + "/location/public/location/getLastLocation?uniqueId=" + vin(c)).get().build(), cb);
    }

    private static synchronized OkHttpClient geoClient() {
        if (geoClient == null) {
            geoClient = new OkHttpClient.Builder()
                    .connectTimeout(6, TimeUnit.SECONDS)
                    .readTimeout(6, TimeUnit.SECONDS)
                    .build();
        }
        return geoClient;
    }

    /** 车辆经纬度逆地理编码为中文地址（高德网页服务，无需登录态）。 */
    public static void reverseGeocode(String lat, String lng, Cb cb) {
        new Thread(() -> {
            Result r = new Result();
            try {
                String url = "https://www.amap.com/service/regeo?longitude=" + URLEncoder.encode(lng, "UTF-8")
                        + "&latitude=" + URLEncoder.encode(lat, "UTF-8");
                Request req = new Request.Builder()
                        .url(url)
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36")
                        .header("Referer", "https://www.amap.com/")
                        .build();
                try (Response resp = geoClient().newCall(req).execute()) {
                    r.code = resp.code();
                    r.body = resp.body() != null ? resp.body().string() : "";
                    r.ok = r.code == 200 && r.body.contains("\"status\":\"1\"");
                }
            } catch (Exception e) {
                r.error = e.toString();
            }
            cb.onResult(r);
        }).start();
    }

    public static void vhlInfo(Context c, Cb cb) {
        exec(c, headers(c, HOST + "/vehicle-customer/vehCusRelation/getVhlInfo?vin=" + vin(c)).get().build(), cb);
    }

    private static String maintenanceUrl(String path, Context c) {
        try {
            return HOST + path + "?vin=" + URLEncoder.encode(vin(c), "UTF-8");
        } catch (Exception e) {
            return HOST + path + "?vin=" + vin(c);
        }
    }

    /** 官方云端保养计划（按 VIN）：GET /maintain-service/v1/plan/maintenance-by-vin */
    public static void maintenancePlan(Context c, Cb cb) {
        exec(c, headers(c, maintenanceUrl("/maintain-service/v1/plan/maintenance-by-vin", c)).get().build(), cb);
    }

    /** 官方云端维保记录列表（按 VIN）：GET /maintain-service/v1/plan/maintenance-list-by-vin */
    public static void maintenanceList(Context c, Cb cb) {
        exec(c, headers(c, maintenanceUrl("/maintain-service/v1/plan/maintenance-list-by-vin", c)).get().build(), cb);
    }

    /** 官方附近红旗门店（按官方城市编码）：POST /hqService/api/thirdparty/dealer/getDealerListByPostion */
    public static void dealerList(Context c, String cityCode, Cb cb) {
        try {
            String kid = kcId(c);
            if (kid.isEmpty()) kid = aid(c);
            if (kid.isEmpty()) {
                Result r = new Result();
                r.error = "当前登录态缺少云端账号标识，请重新登录";
                cb.onResult(r);
                return;
            }
            JSONObject o = new JSONObject();
            o.put("cityCode", cityCode == null ? "" : cityCode);
            RequestBody body = RequestBody.create(MediaType.parse("application/json; charset=utf-8"),
                    o.toString().getBytes(StandardCharsets.UTF_8));
            Request req = hqHeaders(c, kid).url(HQAPP + "/hqService/api/thirdparty/dealer/getDealerListByPostion")
                    .post(body).build();
            execHq(c, req, cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    /** 用户名下默认车辆详情：车系/年款/配置/车牌/官方车图等。GET /fusionLayer/ownership/queryDefaultVinByUserId */
    public static void vehicleInfo(Context c, Cb cb) {
        try {
            String url = HOST + "/fusionLayer/ownership/queryDefaultVinByUserId?aid=" + aid(c) + "&token=" + token(c);
            Request req = headers(c, url).addHeader("Content-Type", "application/json").get().build();
            exec(c, req, cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    public static void driveSta(Context c, Cb cb) {
        try {
            JSONObject o = new JSONObject();
            o.put("vin", vin(c));
            RequestBody b = RequestBody.create(MediaType.parse("application/json"),
                    o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            exec(c, headers(c, HOST + "/drive-behavior/public/drive/getAppDriveSta").post(b).build(), cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    /** 驾驶数据：累计驾驶报告。POST /drive-behavior/public/ev-drive/getHistoryDriveInfos */
    public static void driveHistory(Context c, Cb cb) {
        postJson(c, HOST + "/drive-behavior/public/ev-drive/getHistoryDriveInfos", "vin", vin(c), cb);
    }

    /** 驾驶数据：本周/本月/今年汇总。period = week | month | year */
    public static void driveSummary(Context c, String period, Cb cb) {
        String path;
        if ("week".equals(period)) path = "/drive-behavior/public/ev-drive/getWeekDriveInfos";
        else if ("month".equals(period)) path = "/drive-behavior/public/ev-drive/getMonthDriveInfos";
        else path = "/drive-behavior/public/ev-drive/getYearDriveInfos";
        postJson(c, HOST + path, "vin", vin(c), cb);
    }

    /** 驾驶数据：历史行程列表（服务端每页最多返回 10 条，pageIndex 从 1 开始）。 */
    public static void driveList(Context c, int pageIndex, int pageSize, Cb cb) {
        try {
            JSONObject o = new JSONObject();
            o.put("vin", vin(c));
            o.put("pageIndex", pageIndex < 1 ? 1 : pageIndex);
            o.put("pageSize", pageSize < 1 ? 10 : Math.min(pageSize, 50));
            RequestBody b = RequestBody.create(MediaType.parse("application/json"),
                    o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            exec(c, headers(c, HOST + "/drive-behavior/public/ev-drive/getDriveInfoList").post(b).build(), cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    private static void postJson(Context c, String url, String key, String val, Cb cb) {
        try {
            JSONObject o = new JSONObject();
            o.put(key, val);
            RequestBody b = RequestBody.create(MediaType.parse("application/json"),
                    o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            exec(c, headers(c, url).post(b).build(), cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    public static void parkingPhoto(Context c, Cb cb) {
        try {
            JSONObject o = new JSONObject();
            o.put("opId", "");
            o.put("vin", vin(c));
            RequestBody b = RequestBody.create(MediaType.parse("application/json"),
                    o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            exec(c, headers(c, HOST + "/parkingphoto/queryParkingPhoto").post(b).build(), cb);
        } catch (Exception e) {
            Result r = new Result();
            r.error = e.toString();
            cb.onResult(r);
        }
    }

    /** 控车。op 如 LOCK/UNLOCK/OPEN/CLOSE，opType 如 LOCK/WINDOW/AC_CONTROL。 */
    public static void control(Context c, String op, String opType, String extJson, Cb cb) {
        if (!HqGuard.ready()) {
            Result denied = new Result();
            denied.error = "安全校验已失效，请重新打开应用完成云端验证";
            cb.onResult(denied);
            return;
        }
        new Thread(() -> {
            Result r = new Result();
            try {
                ensureClock(c);
                r = doControl(c, op, opType, extJson);
                if (!r.ok && r.body != null && r.body.contains("非法请求拦截")) {
                    forceCalibrateClock(c);
                    r = doControl(c, op, opType, extJson);
                }
            } catch (Exception e) {
                r = new Result();
                r.error = e.toString();
            }
            if (r.sessionExpired) HqAccount.markExpired(c);
            cb.onResult(r);
        }).start();
    }

    private static Result doControl(Context c, String op, String opType, String extJson) throws Exception {
        boolean allowed = false;
        try {
            allowed = RustAppCore.authorizeControl(
                    c, vin(c), op == null ? "" : op,
                    opType == null ? "" : opType, extJson == null ? "" : extJson);
        } catch (Throwable ignored) {
        }
        if (!allowed || !HqGuard.ready()) throw new SecurityException("安全校验已失效");
        JSONObject o = new JSONObject();
        o.put("vin", vin(c));
        o.put("op", op);
        if (opType != null && !opType.isEmpty()) o.put("opType", opType);
        o.put("pin", encPin(pin(c)));
        o.put("source", "APP");
        o.put("deviceId", deviceId(c));
        JSONObject ext = new JSONObject();
        if (extJson != null && !extJson.isEmpty()) {
            try {
                ext = new JSONObject(extJson);
            } catch (Exception ignored) {
            }
        }
        o.put("extendAttribute", ext);
        o.put("version", 1);
        o.put("needVehStateOnResp", true);
        RequestBody b = RequestBody.create(MediaType.parse("application/json"),
                o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Request req = headers(c, HOST + "/ca-vehicle-control/public/control/control?source=user").post(b).build();
        try (Response resp = client(c).newCall(req).execute()) {
            return parse(resp);
        }
    }

    /** 同步轮询（在后台线程调用）：查询控车指令执行结果。 */
    public static Result pollSync(Context c, String operationId) {
        return pollSync(c, "", operationId);
    }

    /** 带官方 appId 的同步轮询。 */
    public static Result pollSync(Context c, String appId, String operationId) {
        Result r = new Result();
        try {
            ensureClock(c);
            r = doPollSync(c, appId, operationId);
            if (!r.ok && r.body != null && r.body.contains("非法请求拦截")) {
                forceCalibrateClock(c);
                r = doPollSync(c, appId, operationId);
            }
        } catch (Exception e) {
            r = new Result();
            r.error = e.toString();
        }
        if (r.sessionExpired) HqAccount.markExpired(c);
        return r;
    }

    private static Result doPollSync(Context c, String appId, String operationId) throws Exception {
        String url = HOST + "/ca-vehicle-control/public/control/polling?appId="
                + (appId == null ? "" : appId) + "&operationid=" + operationId;
        Request req = headers(c, url).post(RequestBody.create(MediaType.parse("application/json"), new byte[0])).build();
        try (Response resp = client(c).newCall(req).execute()) {
            return parse(resp);
        }
    }

    /** 官方行驶证信息：GET /repair-maintenance/driveLicense/find?pageIndex=1&pageSize=20（官方按账号分页查询，无 vin 参数） */
    public static void driveLicenseFind(Context c, Cb cb) {
        try {
            String url = HOST + "/repair-maintenance/driveLicense/find?pageIndex=1&pageSize=20";
            exec(c, headers(c, url).get().build(), cb);
        } catch (Exception e) {
            Result r = new Result(); r.error = e.toString(); cb.onResult(r);
        }
    }

    /** 官方年检信息：GET /repair-maintenance/annualInspection/find?vin= */
    public static void annualInspectionFind(Context c, Cb cb) {
        try {
            String url = HOST + "/repair-maintenance/annualInspection/find?vin=" + URLEncoder.encode(vin(c), "UTF-8");
            exec(c, headers(c, url).get().build(), cb);
        } catch (Exception e) {
            Result r = new Result(); r.error = e.toString(); cb.onResult(r);
        }
    }

    /** 官方最新故障：POST /vehicle-alarm/fault/queryLatestFaults */
    public static void faultLatest(Context c, Cb cb) {
        try {
            JSONObject o = new JSONObject();
            o.put("vin", vin(c));
            RequestBody body = RequestBody.create(MediaType.parse("application/json"),
                    o.toString().getBytes(StandardCharsets.UTF_8));
            exec(c, headers(c, HOST + "/vehicle-alarm/fault/queryLatestFaults").post(body).build(), cb);
        } catch (Exception e) {
            Result r = new Result(); r.error = e.toString(); cb.onResult(r);
        }
    }
}