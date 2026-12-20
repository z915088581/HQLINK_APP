package com.hqzl.car;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.fingerprint.FingerprintManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.provider.MediaStore;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

/** 红旗LINK：WebView 界面（HTML/CSS/JS）+ 原生薄壳（mTLS / 签名 / 存储 / JS 桥 / 在线更新 / 扫码）。 */
public class MainActivity extends Activity {

    private static final int REQ_SCAN = 1001;
    private static final int REQ_PICK_IMG = 1002;
    private static final int REQ_PICK_AVATAR = 1003;
    private static final int REQ_FILE_CHOOSER = 1004;
    private static final int REQ_CHOOSER_CAM_PERM = 1005;
    private WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences sp;
    private String versionName = "0.0.0.11";
    private String scanCbId = null;
    private String pickCbId = null;
    private String avatarCbId = null;
    private boolean waitingInstallPerm = false;
    private android.webkit.ValueCallback<Uri[]> filePathCallback = null;
    private Uri chooserCamUri = null;
    private boolean chooserWantCam = false;
    private boolean chooserWantMulti = false;
    private CancellationSignal fpSignal = null;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("hq", MODE_PRIVATE);
        try {
            versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setTextZoom(100);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.setBackgroundColor(0xFFEDF1F8);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, android.webkit.WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("https://hqlink.local/pano/")) {
                    String name = url.substring("https://hqlink.local/pano/".length());
                    try {
                        java.io.InputStream in = getAssets().open("www/car360/" + name);
                        android.webkit.WebResourceResponse r = new android.webkit.WebResourceResponse("image/jpeg", null, in);
                        java.util.Map<String, String> h = new java.util.HashMap<>();
                        h.put("Access-Control-Allow-Origin", "*");
                        h.put("Cache-Control", "no-cache");
                        r.setResponseHeaders(h);
                        return r;
                    } catch (Exception e) {
                        android.util.Log.d("HQJS", "pano intercept fail " + name);
                        return null;
                    }
                }
                if (url.startsWith("https://hqlink.local/paint/")) {
                    String name = url.substring("https://hqlink.local/paint/".length());
                    try {
                        java.io.InputStream in = getAssets().open("www/paint/" + name);
                        android.webkit.WebResourceResponse r = new android.webkit.WebResourceResponse("image/jpeg", null, in);
                        java.util.Map<String, String> h = new java.util.HashMap<>();
                        h.put("Access-Control-Allow-Origin", "*");
                        h.put("Cache-Control", "no-cache");
                        r.setResponseHeaders(h);
                        return r;
                    } catch (Exception e) {
                        android.util.Log.d("HQJS", "paint intercept fail " + name);
                        return null;
                    }
                }
                if (url.startsWith("https://hqlink.local/glb/")) {
                    String name = url.substring("https://hqlink.local/glb/".length());
                    try {
                        java.io.InputStream in = getAssets().open("www/" + name);
                        android.webkit.WebResourceResponse r = new android.webkit.WebResourceResponse("model/gltf-binary", null, in);
                        java.util.Map<String, String> h = new java.util.HashMap<>();
                        h.put("Access-Control-Allow-Origin", "*");
                        h.put("Cache-Control", "no-cache");
                        r.setResponseHeaders(h);
                        return r;
                    } catch (Exception e) {
                        android.util.Log.d("HQJS", "glb intercept fail " + name);
                        return null;
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }
        });
        WebView.setWebContentsDebuggingEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
                android.util.Log.d("HQJS", m.message() + " @" + m.lineNumber());
                return true;
            }

            /** 页面里的 <input type="file">（停车拍照 / 相册选图）必须由原生接管，否则点击毫无反应。 */
            @Override
            public boolean onShowFileChooser(WebView view, android.webkit.ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    try { filePathCallback.onReceiveValue(null); } catch (Exception ignored) {}
                }
                filePathCallback = callback;
                chooserWantCam = params != null && params.isCaptureEnabled();
                chooserWantMulti = params != null && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE;
                if (chooserWantCam && checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{android.Manifest.permission.CAMERA}, REQ_CHOOSER_CAM_PERM);
                    return true;
                }
                openImageChooser();
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "HQ");

        setContentView(web);
        Api.calibrateClock(this);
        web.loadUrl("file:///android_asset/www/index.html");
    }

    @Override
    public void onBackPressed() {
        // 先让页面处理（关闭弹层 / 返回上一页），未处理再退出
        web.evaluateJavascript("(window.__onBack && window.__onBack()) ? '1' : '0'", value -> {
            if (!"\"1\"".equals(value)) {
                MainActivity.super.onBackPressed();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CHOOSER_CAM_PERM) {
            boolean granted = grantResults != null && grantResults.length > 0
                    && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (!granted) {
                // 没给相机权限：退化为仅从相册选择，不让点击无反应
                chooserWantCam = false;
                toastShort("未授予相机权限，已改为从相册选择");
            }
            openImageChooser();
        }
    }

    private void toastShort(final String msg) {
        try { Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show(); } catch (Exception ignored) {}
    }

    /** 弹出系统图片选择器：带拍照（ACTION_IMAGE_CAPTURE 输出到自有 provider）与相册（ACTION_GET_CONTENT）。 */
    private void openImageChooser() {
        Intent gallery = new Intent(Intent.ACTION_GET_CONTENT);
        gallery.addCategory(Intent.CATEGORY_OPENABLE);
        gallery.setType("image/*");
        if (chooserWantMulti) gallery.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        Intent cam = null;
        chooserCamUri = null;
        if (chooserWantCam) {
            try {
                java.io.File dir = new java.io.File(getCacheDir(), "chooser");
                if (!dir.exists()) dir.mkdirs();
                java.io.File f = new java.io.File(dir, "cam_" + System.currentTimeMillis() + ".jpg");
                chooserCamUri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/chooser/" + f.getName());
                cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                cam.putExtra(MediaStore.EXTRA_OUTPUT, chooserCamUri);
                cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                java.util.List<android.content.pm.ResolveInfo> acts = getPackageManager()
                        .queryIntentActivities(cam, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
                for (android.content.pm.ResolveInfo ri : acts) {
                    try {
                        grantUriPermission(ri.activityInfo.packageName, chooserCamUri,
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) {}
                }
            } catch (Exception e) { cam = null; chooserCamUri = null; }
        }
        try {
            Intent chooser;
            if (cam != null) {
                chooser = Intent.createChooser(gallery, "拍照或从相册选择");
                chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cam});
            } else {
                chooser = Intent.createChooser(gallery, "选择照片");
            }
            startActivityForResult(chooser, REQ_FILE_CHOOSER);
        } catch (Exception e) {
            // 某些精简系统没有相册选择器：再尝试直接拍照
            if (cam != null) {
                try { startActivityForResult(cam, REQ_FILE_CHOOSER); return; } catch (Exception ignored) {}
            }
            toastShort("当前设备没有可用的图片选择器");
            finishFileChooser(null);
        }
    }

    private void finishFileChooser(Uri[] result) {
        android.webkit.ValueCallback<Uri[]> cbk = filePathCallback;
        filePathCallback = null;
        if (cbk != null) {
            try { cbk.onReceiveValue(result); } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (waitingInstallPerm) {
            if (Updater.canInstall(this)) {
                waitingInstallPerm = false;
                boolean ok = Updater.install(this);
                updateEvent("{\"type\":\"perm\",\"ok\":" + ok + "}");
            }
        }
        if (web != null) web.evaluateJavascript("window.__onResume&&window.__onResume()", null);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE_CHOOSER) {
            Uri camUri = chooserCamUri;
            chooserCamUri = null;
            Uri[] result = null;
            try {
                if (resultCode == RESULT_OK) {
                    java.util.ArrayList<Uri> uris = new java.util.ArrayList<>();
                    if (data != null) {
                        android.content.ClipData cd = data.getClipData();
                        if (cd != null) {
                            for (int i = 0; i < cd.getItemCount(); i++) {
                                if (cd.getItemAt(i) != null && cd.getItemAt(i).getUri() != null) uris.add(cd.getItemAt(i).getUri());
                            }
                        }
                        if (data.getData() != null) uris.add(data.getData());
                    }
                    if (uris.isEmpty() && camUri != null) {
                        String name = camUri.getLastPathSegment();
                        java.io.File f = new java.io.File(new java.io.File(getCacheDir(), "chooser"), name == null ? "" : name);
                        if (f.exists() && f.length() > 0) uris.add(camUri);
                    }
                    if (!uris.isEmpty()) result = uris.toArray(new Uri[0]);
                }
            } catch (Exception ignored) {}
            finishFileChooser(result);
            return;
        }
        if (requestCode == REQ_SCAN) {
            String cid = scanCbId;
            scanCbId = null;
            if (cid == null) return;
            if (resultCode == RESULT_OK && data != null && data.getStringExtra("text") != null) {
                cb(cid, "{\"ok\":true,\"text\":" + JSONObject.quote(data.getStringExtra("text")) + "}");
            } else {
                cb(cid, "{\"ok\":false,\"msg\":\"已取消扫码\"}");
            }
        } else if (requestCode == REQ_PICK_IMG) {
            final String cid = pickCbId;
            pickCbId = null;
            if (cid == null) return;
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                cb(cid, "{\"ok\":false,\"msg\":\"未选择图片\"}");
                return;
            }
            final Uri uri = data.getData();
            new Thread(() -> {
                try {
                    android.graphics.Bitmap bmp;
                    try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                        bmp = android.graphics.BitmapFactory.decodeStream(in);
                    }
                    String text = QRCodeUtil.decodeBitmap(bmp);
                    if (text != null && !text.isEmpty()) {
                        cb(cid, "{\"ok\":true,\"text\":" + JSONObject.quote(text) + "}");
                    } else {
                        cb(cid, "{\"ok\":false,\"msg\":\"图片中没有识别到二维码\"}");
                    }
                } catch (Exception e) {
                    cb(cid, "{\"ok\":false,\"msg\":\"读取图片失败\"}");
                }
            }).start();
        } else if (requestCode == REQ_PICK_AVATAR) {
            final String cid = avatarCbId;
            avatarCbId = null;
            if (cid == null) return;
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                cb(cid, "{\"ok\":false,\"msg\":\"未选择图片\"}");
                return;
            }
            final Uri uri = data.getData();
            new Thread(() -> {
                try {
                    Bitmap src;
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        src = BitmapFactory.decodeStream(in);
                    }
                    if (src == null) { cb(cid, "{\"ok\":false,\"msg\":\"无法读取图片\"}"); return; }
                    int side = Math.min(src.getWidth(), src.getHeight());
                    int sx = (src.getWidth() - side) / 2, sy = (src.getHeight() - side) / 2;
                    Bitmap sq = Bitmap.createBitmap(src, sx, sy, side, side);
                    Bitmap out = Bitmap.createScaledBitmap(sq, 192, 192, true);
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    out.compress(Bitmap.CompressFormat.JPEG, 86, bo);
                    final byte[] jpg = bo.toByteArray();
                    final String dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(jpg, Base64.NO_WRAP);
                    final String phone = sp.getString("phone", "");
                    Api.hqUploadAvatar(MainActivity.this, jpg, up -> {
                        if (!up.ok) {
                            String m = up.error != null && !up.error.isEmpty() ? up.error : "上传失败";
                            cb(cid, "{\"ok\":false,\"msg\":" + JSONObject.quote("头像上传失败：" + m) + "}");
                            return;
                        }
                        final String remoteUrl = Api.avatarUrlOf(up.body);
                        if (remoteUrl.isEmpty()) {
                            cb(cid, "{\"ok\":false,\"msg\":\"头像上传失败：云端未返回地址\"}");
                            return;
                        }
                        Api.hqModifyProfile(MainActivity.this, null, null, remoteUrl, mod -> {
                            if (!mod.ok) {
                                String m = mod.error != null && !mod.error.isEmpty() ? mod.error : "同步失败";
                                cb(cid, "{\"ok\":false,\"msg\":" + JSONObject.quote("头像同步失败：" + m) + "}");
                                return;
                            }
                            sp.edit().putString("avatar", dataUrl)
                                    .putString("avatarPhone", phone)
                                    .putString("cloudAvatarUrl", remoteUrl).apply();
                            try {
                                JSONObject r = new JSONObject();
                                r.put("ok", true);
                                r.put("avatar", dataUrl);
                                r.put("avatarUrl", remoteUrl);
                                cb(cid, r.toString());
                            } catch (Exception e) {
                                cb(cid, "{\"ok\":false,\"msg\":\"头像处理失败\"}");
                            }
                        });
                    });
                } catch (Exception e) {
                    cb(cid, "{\"ok\":false,\"msg\":\"头像处理失败\"}");
                }
            }).start();
        }
    }

    // ---------------- JS 桥 ----------------

    private class Bridge {

        @JavascriptInterface
        public String boot() {
            try {
                JSONObject o = new JSONObject();
                String ph = sp.getString("phone", "");
                boolean profOk = !ph.isEmpty() && ph.equals(sp.getString("avatarPhone", ""));
                o.put("loggedIn", !Api.token(MainActivity.this).isEmpty());
                o.put("phone", ph);
                o.put("nickName", (profOk && !sp.getString("localNick", "").isEmpty()) ? sp.getString("localNick", "") : sp.getString("nickName", ""));
                o.put("bio", profOk ? sp.getString("localBio", "") : "");
                o.put("aid", sp.getString("aid", ""));
                o.put("hqAid", Api.kcId(MainActivity.this));
                o.put("vin", Api.vin(MainActivity.this));
                o.put("pin", Api.pin(MainActivity.this));
                o.put("version", versionName);
                if (profOk) {
                    o.put("avatar", sp.getString("avatar", ""));
                }
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        /** 实时抓取官方云端个人资料（昵称 / 简介 / 头像），并缓存到本机供离线显示。 */
        @JavascriptInterface
        public void cloudProfile(final String cbId) {
            Api.hqProfile(MainActivity.this, r -> {
                if (!r.ok) {
                    JSONObject e = new JSONObject();
                    try {
                        e.put("ok", false);
                        e.put("msg", r.error != null && !r.error.isEmpty() ? r.error : "获取云端资料失败");
                    } catch (Exception ignored) {
                    }
                    cb(cbId, e.toString());
                    return;
                }
                try {
                    JSONObject o = new JSONObject(r.body);
                    JSONObject d = o.optJSONObject("data");
                    if (d == null) {
                        cb(cbId, "{\"ok\":false,\"msg\":\"云端资料为空\"}");
                        return;
                    }
                    String nick = d.optString("nickname", "");
                    String bio = d.optString("userSignature", "");
                    final String imgUrl = d.optString("userImg", "");
                    final String phone = sp.getString("phone", "");
                    final String oldUrl = sp.getString("cloudAvatarUrl", "");
                    final String cached = sp.getString("avatar", "");
                    boolean samePhone = phone.equals(sp.getString("avatarPhone", ""));
                    final String cachedAvatar = (samePhone && imgUrl.equals(oldUrl)) ? cached : "";
                    SharedPreferences.Editor ed = sp.edit()
                            .putString("nickName", nick)
                            .putString("localNick", nick)
                            .putString("localBio", bio)
                            .putString("cloudNick", nick)
                            .putString("cloudBio", bio)
                            .putString("cloudAvatarUrl", imgUrl);
                    if (imgUrl.isEmpty()) {
                        ed.remove("avatar").remove("avatarPhone");
                    }
                    ed.apply();
                    if (imgUrl.isEmpty() || !cachedAvatar.isEmpty()) {
                        JSONObject res = new JSONObject();
                        res.put("ok", true);
                        res.put("nickName", nick);
                        res.put("bio", bio);
                        res.put("avatar", imgUrl.isEmpty() ? "" : cachedAvatar);
                        res.put("avatarUrl", imgUrl);
                        res.put("phone", phone);
                        cb(cbId, res.toString());
                        return;
                    }
                    final String rNick = nick, rBio = bio, rPhone = phone;
                    new Thread(() -> {
                        String dataUrl = Api.fetchAvatarDataUrl(MainActivity.this, imgUrl);
                        if (!dataUrl.isEmpty()) {
                            sp.edit().putString("avatar", dataUrl)
                                    .putString("avatarPhone", rPhone)
                                    .putString("cloudAvatarUrl", imgUrl).apply();
                        }
                        try {
                            JSONObject res = new JSONObject();
                            res.put("ok", true);
                            res.put("nickName", rNick);
                            res.put("bio", rBio);
                            res.put("avatar", dataUrl);
                            res.put("avatarUrl", imgUrl);
                            res.put("phone", rPhone);
                            cb(cbId, res.toString());
                        } catch (Exception ignored) {
                        }
                    }).start();
                } catch (Exception e) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"解析云端资料失败\"}");
                }
            });
        }

        /** 保存个人资料并同步到官方云端（昵称 / 简介；头像在选图时已上传同步）。 */
        @JavascriptInterface
        public void saveProfile(final String nick, final String bio, final String cbId) {
            final String n = nick == null ? "" : nick.trim();
            final String b = bio == null ? "" : bio.trim();
            if (n.isEmpty()) { cb(cbId, "{\"ok\":false,\"msg\":\"请输入昵称\"}"); return; }
            if (n.length() > 20) { cb(cbId, "{\"ok\":false,\"msg\":\"昵称最多 20 个字\"}"); return; }
            if (b.length() > 80) { cb(cbId, "{\"ok\":false,\"msg\":\"简介最多 80 个字\"}"); return; }
            final String oldNick = sp.getString("cloudNick", sp.getString("nickName", ""));
            final String nickToSend = n.equals(oldNick) ? null : n;
            Api.hqModifyProfile(MainActivity.this, nickToSend, b, null, r -> {
                if (!r.ok) {
                    String m = r.error != null && !r.error.isEmpty() ? r.error : "同步失败";
                    if (m.contains("昵称已存在") && n.equals(oldNick)) m = "保存失败，请稍后重试";
                    cb(cbId, "{\"ok\":false,\"msg\":" + JSONObject.quote("云端同步失败：" + m) + "}");
                    return;
                }
                String ph = sp.getString("phone", "");
                sp.edit().putString("localNick", n).putString("localBio", b)
                        .putString("nickName", n).putString("avatarPhone", ph)
                        .putString("cloudNick", n).putString("cloudBio", b).apply();
                try {
                    JSONObject res = new JSONObject();
                    res.put("ok", true);
                    res.put("nickName", n);
                    res.put("bio", b);
                    res.put("avatar", sp.getString("avatar", ""));
                    cb(cbId, res.toString());
                } catch (Exception e) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"保存失败\"}");
                }
            });
        }

        @JavascriptInterface
        public void sendCode(final String phone, final String cbId) {
            Api.sendCode(MainActivity.this, phone, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void login(final String phone, final String code, final String cbId) {
            Api.login(MainActivity.this, phone, code, r -> {
                if (!r.ok) {
                    cb(cbId, resultJson(r));
                    return;
                }
                try {
                    JSONObject o = new JSONObject(r.body);
                    JSONObject d = o.optJSONObject("data");
                    String token = d != null ? d.optString("token", "") : "";
                    if (token.isEmpty()) {
                        cb(cbId, "{\"ok\":false,\"msg\":\"登录失败，请稍后重试\"}");
                        return;
                    }
                    String nick = d.optString("nickName", "");
                    String aid = d.optString("aid", "");
                    String cid = d.optString("cid", "");
                    boolean sameProf = phone.equals(sp.getString("avatarPhone", ""));
                    String bio = sameProf ? sp.getString("localBio", "") : "";
                    if (sameProf && !sp.getString("localNick", "").isEmpty()) nick = sp.getString("localNick", "");
                    android.content.SharedPreferences.Editor led = sp.edit()
                            .putString("token", token)
                            .putString("phone", phone)
                            .putString("nickName", nick)
                            .putString("aid", aid)
                            .putString("kcId", cid)
                            .putString("grayRefreshToken", d.optString("grayRefreshToken", ""));
                    if (!sameProf) {
                        led.remove("avatar").remove("avatarPhone").remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl").remove("vin");
                    }
                    led.apply();
                    JSONObject res = new JSONObject();
                    res.put("ok", true);
                    res.put("nickName", nick);
                    res.put("bio", bio);
                    res.put("phone", phone);
                    res.put("aid", aid);
                    res.put("vin", sp.getString("vin", ""));
                    res.put("avatar", sameProf ? sp.getString("avatar", "") : "");
                    cb(cbId, res.toString());
                } catch (Exception e) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"解析登录结果失败\"}");
                }
            });
        }

        @JavascriptInterface
        public void logout() {
            sp.edit().remove("token").remove("nickName").remove("aid").remove("grayRefreshToken")
                    .remove("kcId").remove("localNick").remove("localBio")
                    .remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl")
                    .remove("avatar").remove("avatarPhone").remove("vin").apply();
        }

        @JavascriptInterface
        public void pickAvatar(final String cbId) {
            avatarCbId = cbId;
            ui.post(() -> {
                try {
                    Intent it = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                    it.setType("image/*");
                    startActivityForResult(it, REQ_PICK_AVATAR);
                } catch (Exception e) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"无法打开相册\"}");
                }
            });
        }

        @JavascriptInterface
        public String setPhone(String phone) {
            try {
                String p = phone == null ? "" : phone.replaceAll("[^0-9]", "");
                if (p.length() != 11) return "{\"ok\":false,\"msg\":\"请输入 11 位手机号\"}";
                sp.edit().putString("phone", p).putString("avatarPhone", p).apply();
                JSONObject r = new JSONObject();
                r.put("ok", true);
                r.put("phone", p);
                return r.toString();
            } catch (Exception e) {
                return "{\"ok\":false,\"msg\":\"保存失败\"}";
            }
        }

        /** 导出本机登录态为同步码（HQ1. 前缀 + Base64 JSON），供其他设备免短信导入、共用同一令牌同时在线。 */
        @JavascriptInterface
        public String exportSession() {
            try {
                if (sp.getString("token", "").isEmpty()) return "";
                JSONObject o = new JSONObject();
                o.put("phone", sp.getString("phone", ""));
                o.put("nickName", sp.getString("nickName", ""));
                o.put("aid", sp.getString("aid", ""));
                o.put("kcId", sp.getString("kcId", ""));
                o.put("token", sp.getString("token", ""));
                o.put("grayRefreshToken", sp.getString("grayRefreshToken", ""));
                o.put("vin", Api.vin(MainActivity.this));
                o.put("pin", Api.pin(MainActivity.this));
                String b64 = android.util.Base64.encodeToString(o.toString().getBytes("UTF-8"), android.util.Base64.NO_WRAP);
                return "HQ1." + b64;
            } catch (Exception e) {
                return "";
            }
        }

        /** 导入其他设备的同步码：直接复用其令牌写入本地，不触发服务器登录，因此不会把原设备顶下线。 */
        @JavascriptInterface
        public String importSession(String code) {
            try {
                if (code == null) return "{\"ok\":false,\"msg\":\"同步码为空\"}";
                String c = code.trim();
                if (c.startsWith("HQ1.")) c = c.substring(4);
                byte[] raw = android.util.Base64.decode(c, android.util.Base64.DEFAULT);
                JSONObject o = new JSONObject(new String(raw, "UTF-8"));
                String token = o.optString("token", "");
                if (token.isEmpty()) return "{\"ok\":false,\"msg\":\"同步码无效\"}";
                String phone = o.optString("phone", "");
                String nick = o.optString("nickName", "");
                String aid = o.optString("aid", "");
                String kcId = o.optString("kcId", "");
                String vinIn = o.optString("vin", "");
                String pinIn = o.optString("pin", "").trim();
                boolean sameProf = !phone.isEmpty() && phone.equals(sp.getString("avatarPhone", ""));
                String bio = sameProf ? sp.getString("localBio", "") : "";
                if (sameProf && !sp.getString("localNick", "").isEmpty()) nick = sp.getString("localNick", "");
                android.content.SharedPreferences.Editor ied = sp.edit()
                        .putString("token", token).putString("phone", phone)
                        .putString("nickName", nick).putString("aid", aid)
                        .putString("kcId", kcId)
                        .putString("grayRefreshToken", o.optString("grayRefreshToken", ""));
                if (vinIn.length() == 17) ied.putString("vin", vinIn);
                // 安全码随登录态一起同步：源设备有则覆盖，没有则清掉本机旧码，避免继续用旧 PIN 控车
                if (pinIn.matches("\\d{6}")) ied.putString("pin", pinIn); else ied.remove("pin");
                if (!sameProf) {
                    ied.remove("avatar").remove("avatarPhone").remove("cloudNick").remove("cloudBio").remove("cloudAvatarUrl");
                    if (vinIn.length() != 17) ied.remove("vin");
                }
                ied.apply();
                JSONObject r = new JSONObject();
                r.put("ok", true);
                r.put("nickName", nick);
                r.put("bio", bio);
                r.put("phone", phone);
                r.put("aid", aid);
                r.put("hqAid", kcId);
                r.put("vin", Api.vin(MainActivity.this));
                r.put("pin", Api.pin(MainActivity.this));
                r.put("avatar", sameProf ? sp.getString("avatar", "") : "");
                return r.toString();
            } catch (Exception e) {
                return "{\"ok\":false,\"msg\":\"同步码无效\"}";
            }
        }

        @JavascriptInterface
        public void copyText(final String text) {
            ui.post(() -> {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("hqlink", text));
                    Toast.makeText(MainActivity.this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
                } catch (Exception ignored) {
                }
            });
        }

        /** 通用 hqapp（fawcshop）业务接口：服务预约 / 服务记录 / 保养计划 / 服务权益等云端数据同步。 */
        @JavascriptInterface
        public void hqRequest(final String method, final String path, final String body, final String cbId) {
            Api.hqRequest(MainActivity.this, method, path, body, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void sendPinCode(final String cbId) {
            Api.resetPinSendCode(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }
        @JavascriptInterface
        public void resetOfficialPin(final String code, final String pin, final String cbId) {
            Api.resetPin(MainActivity.this, code, pin, r -> {
                if (r != null && r.ok && pin != null && pin.trim().length() == 6) Api.setPin(MainActivity.this, pin);
                cb(cbId, resultJson(r));
            });
        }
        private java.io.File parkDir() {
            java.io.File d = new java.io.File(getFilesDir(), "parkphotos");
            if (!d.exists()) d.mkdirs();
            return d;
        }
        private String parkListJson() {
            try {
                java.io.File[] fs = parkDir().listFiles((dir, name) -> name.endsWith(".jpg"));
                java.util.Arrays.sort(fs, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                org.json.JSONArray arr = new org.json.JSONArray();
                for (int i = 0; i < fs.length && i < 9; i++) {
                    byte[] raw = java.nio.file.Files.readAllBytes(fs[i].toPath());
                    String url = "data:image/jpeg;base64," + android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP);
                    org.json.JSONObject p = new org.json.JSONObject();
                    p.put("id", fs[i].getName().replace(".jpg", ""));
                    p.put("name", "停车照片 " + (i + 1));
                    p.put("url", url);
                    p.put("time", fs[i].lastModified());
                    p.put("ts", fs[i].lastModified());
                    arr.put(p);
                }
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("ok", true);
                o.put("photos", arr);
                return o.toString();
            } catch (Exception e) { return "{\"ok\":false,\"msg\":\"读取停车照片失败\"}"; }
        }
        @JavascriptInterface
        public void parkPhotoList(final String cbId) { cb(cbId, parkListJson()); }
        @JavascriptInterface
        public void parkPhotoUpload(final String name, final String dataUrl, final String cbId) {
            try {
                java.io.File[] fs = parkDir().listFiles((dir, n) -> n.endsWith(".jpg"));
                if (fs != null && fs.length >= 9) { cb(cbId, "{\"ok\":false,\"msg\":\"最多保存 9 张停车照片\"}"); return; }
                String d = dataUrl == null ? "" : dataUrl;
                int k = d.indexOf(",");
                if (k >= 0) d = d.substring(k + 1);
                byte[] raw = android.util.Base64.decode(d, android.util.Base64.DEFAULT);
                java.io.File f = new java.io.File(parkDir(), System.currentTimeMillis() + ".jpg");
                try (java.io.FileOutputStream fo = new java.io.FileOutputStream(f)) { fo.write(raw); }
                cb(cbId, parkListJson());
            } catch (Exception e) { cb(cbId, "{\"ok\":false,\"msg\":\"照片保存失败\"}"); }
        }
        @JavascriptInterface
        public void parkPhotoDelete(final String id, final String cbId) {
            try {
                if (id != null && id.matches("[0-9]{6,20}")) {
                    java.io.File f = new java.io.File(parkDir(), id + ".jpg");
                    if (f.exists()) f.delete();
                }
                cb(cbId, parkListJson());
            } catch (Exception e) { cb(cbId, parkListJson()); }
        }

        /* ---------------- 在线反馈广场（需自建反馈服务，见 HQBridge.FEEDBACK_BASE） ---------------- */
        private String feedbackHttp(String method, String path, JSONObject body) {
            java.net.HttpURLConnection conn = null;
            try {
                java.net.URL u = new java.net.URL("https://feedback.example.com/hqapi" + path);
                conn = (java.net.HttpURLConnection) u.openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(12000);
                conn.setRequestMethod(method);
                conn.setRequestProperty("Accept", "application/json");
                if (body != null && !"GET".equals(method)) {
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    byte[] out = body.toString().getBytes("UTF-8");
                    try (java.io.OutputStream os = conn.getOutputStream()) { os.write(out); os.flush(); }
                }
                int code = conn.getResponseCode();
                java.io.InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
                String txt = "";
                if (is != null) {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) != -1) bo.write(buf, 0, n);
                    is.close();
                    txt = bo.toString("UTF-8");
                }
                if (txt == null || txt.trim().isEmpty()) return "{\"ok\":false,\"msg\":\"反馈广场无响应，请稍后重试\"}";
                return txt;
            } catch (Exception e) {
                return "{\"ok\":false,\"msg\":\"反馈广场连接失败，请检查网络后重试\"}";
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        @JavascriptInterface
        public void feedbackList(final String type, final String query, final String cbId) {
            new Thread(() -> {
                try {
                    String p = "/api/hq/feedback?type=" + java.net.URLEncoder.encode(type == null ? "" : type, "UTF-8")
                            + "&q=" + java.net.URLEncoder.encode(query == null ? "" : query, "UTF-8");
                    cb(cbId, feedbackHttp("GET", p, null));
                } catch (Exception e) { cb(cbId, "{\"ok\":false,\"msg\":\"反馈广场参数错误\"}"); }
            }).start();
        }
        @JavascriptInterface
        public void feedbackCreate(final String type, final String content, final String author, final String clientId, final String imagesJson, final String cbId) {
            new Thread(() -> {
                try {
                    String c = content == null ? "" : content.trim();
                    if (c.isEmpty()) { cb(cbId, "{\"ok\":false,\"msg\":\"请填写反馈内容\"}"); return; }
                    JSONObject o = new JSONObject();
                    o.put("type", type == null ? "其他" : type);
                    o.put("content", c.length() > 500 ? c.substring(0, 500) : c);
                    o.put("author", author == null ? "匿名车友" : author);
                    o.put("clientId", clientId == null ? "" : clientId);
                    if (imagesJson != null && !imagesJson.trim().isEmpty()) {
                        try {
                            org.json.JSONArray imgs = new org.json.JSONArray(imagesJson);
                            if (imgs.length() > 0) o.put("images", imgs);
                        } catch (Exception ignored) {}
                    }
                    cb(cbId, feedbackHttp("POST", "/api/hq/feedback", o));
                } catch (Exception e) { cb(cbId, "{\"ok\":false,\"msg\":\"发布失败\"}"); }
            }).start();
        }
        @JavascriptInterface
        public void feedbackReply(final String id, final String content, final String author, final String clientId, final String cbId) {
            new Thread(() -> {
                try {
                    String c = content == null ? "" : content.trim();
                    if (c.isEmpty()) { cb(cbId, "{\"ok\":false,\"msg\":\"请填写回复内容\"}"); return; }
                    JSONObject o = new JSONObject();
                    o.put("id", id == null ? "" : id);
                    o.put("content", c.length() > 300 ? c.substring(0, 300) : c);
                    o.put("author", author == null ? "匿名车友" : author);
                    o.put("clientId", clientId == null ? "" : clientId);
                    cb(cbId, feedbackHttp("POST", "/api/hq/feedback/reply", o));
                } catch (Exception e) { cb(cbId, "{\"ok\":false,\"msg\":\"回复失败\"}"); }
            }).start();
        }

        /** 用系统浏览器打开官方页面（服务评价等外部 H5）。 */
        @JavascriptInterface
        public void openUrl(final String url) {
            final String u = url == null ? "" : url.trim();
            if (u.isEmpty()) return;
            ui.post(() -> {
                try {
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u));
                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "无法打开浏览器", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void resolveVehicle(final String cbId) {
            Api.resolveVin(MainActivity.this, r -> {
                String v = r != null && r.ok ? Api.vin(MainActivity.this) : "";
                cb(cbId, "{\"ok\":" + (v.length() == 17 ? "true" : "false") + ",\"vin\":\"" + v + "\"}");
            });
        }
        @JavascriptInterface
        public void snapshot(final String cbId) {
            Api.snapshot(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void location(final String cbId) {
            Api.location(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void regeo(final String lat, final String lng, final String cbId) {
            Api.reverseGeocode(lat, lng, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void vhl(final String cbId) {
            Api.vhlInfo(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void vehicleInfo(final String cbId) {
            Api.vehicleInfo(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void driveSta(final String cbId) {
            Api.driveSta(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void driveHistory(final String cbId) {
            Api.driveHistory(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void driveSummary(final String period, final String cbId) {
            Api.driveSummary(MainActivity.this, period, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void driveList(final String pageIndex, final String pageSize, final String cbId) {
            int pi = 1, ps = 10;
            try { pi = Integer.parseInt(pageIndex); } catch (Exception ignored) {}
            try { ps = Integer.parseInt(pageSize); } catch (Exception ignored) {}
            Api.driveList(MainActivity.this, pi, ps, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void parking(final String cbId) {
            Api.parkingPhoto(MainActivity.this, r -> cb(cbId, resultJson(r)));
        }

        @JavascriptInterface
        public void setPin(final String pin) {
            Api.setPin(MainActivity.this, pin);
        }

        /* ---------------- 本机指纹验证（绑定后可用于多设备同步码 / 控车二次验证） ---------------- */
        private FingerprintManager fpMgr() {
            try { return (FingerprintManager) getSystemService(FINGERPRINT_SERVICE); } catch (Exception e) { return null; }
        }
        private boolean fpReady(FingerprintManager m) {
            try { return m != null && m.isHardwareDetected() && m.hasEnrolledFingerprints(); } catch (Exception e) { return false; }
        }
        @JavascriptInterface
        public String fingerprintStatus() {
            try {
                FingerprintManager m = fpMgr();
                boolean hw = false, enrolled = false;
                try { hw = m != null && m.isHardwareDetected(); } catch (Exception ignored) {}
                try { enrolled = m != null && m.hasEnrolledFingerprints(); } catch (Exception ignored) {}
                JSONObject o = new JSONObject();
                o.put("available", hw && enrolled);
                o.put("hardware", hw);
                o.put("enrolled", enrolled);
                o.put("bound", sp.getBoolean("fp_bound", false));
                return o.toString();
            } catch (Exception e) {
                return "{\"available\":false,\"hardware\":false,\"enrolled\":false,\"bound\":false}";
            }
        }
        @JavascriptInterface
        public void fingerprintAuth(final String mode, final String cbId) {
            ui.post(() -> {
                final FingerprintManager m = fpMgr();
                if (!fpReady(m)) {
                    boolean hw = false;
                    try { hw = m != null && m.isHardwareDetected(); } catch (Exception ignored) {}
                    cb(cbId, "{\"ok\":false,\"msg\":\"" + (hw ? "请先在系统设置中录入指纹" : "当前设备不支持指纹识别") + "\"}");
                    return;
                }
                if (fpSignal != null) { try { fpSignal.cancel(); } catch (Exception ignored) {} }
                final boolean isBind = "bind".equals(mode);
                fpSignal = new CancellationSignal();
                try {
                    m.authenticate(null, fpSignal, 0, new FingerprintManager.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                            fpSignal = null;
                            if (isBind) sp.edit().putBoolean("fp_bound", true).apply();
                            cb(cbId, "{\"ok\":true}");
                        }
                        @Override
                        public void onAuthenticationError(int errorCode, CharSequence errString) {
                            fpSignal = null;
                            String msg = errString == null ? "" : String.valueOf(errString);
                            cb(cbId, "{\"ok\":false,\"msg\":" + JSONObject.quote(msg.isEmpty() ? "指纹验证已取消" : msg) + "}");
                        }
                        @Override public void onAuthenticationHelp(int helpCode, CharSequence helpString) {}
                        @Override public void onAuthenticationFailed() {}
                    }, null);
                } catch (Exception e) {
                    fpSignal = null;
                    cb(cbId, "{\"ok\":false,\"msg\":\"指纹验证无法启动\"}");
                }
            });
        }
        @JavascriptInterface
        public String fingerprintUnbind() {
            sp.edit().remove("fp_bound").apply();
            return "{\"ok\":true}";
        }
        @JavascriptInterface
        public void fingerprintCancel() {
            ui.post(() -> {
                if (fpSignal != null) { try { fpSignal.cancel(); } catch (Exception ignored) {} fpSignal = null; }
            });
        }

        @JavascriptInterface
        public void openMap(final String lat, final String lng) {
            ui.post(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng));
                    i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "未找到可用的地图应用", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void openMapSearch(final String addr) {
            ui.post(() -> {
                try {
                    String q = addr == null ? "" : addr.trim();
                    if (q.isEmpty()) return;
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(q)));
                    i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "未找到可用的地图应用", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void callPhone(final String number) {
            ui.post(() -> {
                try {
                    String tel = number == null ? "" : number.replaceAll("[^0-9+]", "");
                    if (tel.isEmpty()) return;
                    Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + tel));
                    i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "未找到可用的拨号应用", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void toast(final String msg) {
            ui.post(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
        }

        // ---------- 在线更新 ----------

        @JavascriptInterface
        public void checkUpdate(final String cbId) {
            new Thread(() -> cb(cbId, Updater.checkSync(MainActivity.this).toString())).start();
        }

        @JavascriptInterface
        public void downloadUpdate(final String url, final String cbId) {
            new Thread(() -> {
                try {
                    Updater.download(MainActivity.this, url, (got, total) -> {
                        try {
                            JSONObject e = new JSONObject();
                            e.put("type", "progress");
                            double pct = total > 0 ? (got * 100.0 / total) : 0;
                            e.put("pct", Math.round(pct * 10) / 10.0);
                            e.put("got", got);
                            e.put("total", total);
                            updateEvent(e.toString());
                        } catch (Exception ignored) {
                        }
                    });
                    cb(cbId, "{\"ok\":true}");
                } catch (Exception e) {
                    String m = e.getMessage() == null ? "下载失败" : e.getMessage();
                    cb(cbId, "{\"ok\":false,\"msg\":" + JSONObject.quote(m) + "}");
                }
            }).start();
        }

        @JavascriptInterface
        public void installUpdate(final String cbId) {
            ui.post(() -> {
                try {
                    if (!Updater.canInstall(MainActivity.this)) {
                        waitingInstallPerm = true;
                        cb(cbId, "{\"ok\":false,\"needPermission\":true}");
                        Updater.openInstallPermission(MainActivity.this);
                        return;
                    }
                    boolean ok = Updater.install(MainActivity.this);
                    cb(cbId, ok ? "{\"ok\":true}" : "{\"ok\":false,\"msg\":\"无法唤起系统安装器\"}");
                } catch (Exception e) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"安装启动失败\"}");
                }
            });
        }

        /** 同步码 → 二维码 PNG Base64。 */
        @JavascriptInterface
        public String makeQr(final String text) {
            try {
                return QRCodeUtil.makePngBase64(text == null ? "" : text, 720);
            } catch (Exception e) {
                return "";
            }
        }

        /** 打开扫码页识别二维码。 */
        @JavascriptInterface
        public void scanQr(final String cbId) {
            ui.post(() -> {
                try {
                    scanCbId = cbId;
                    Intent i = new Intent(MainActivity.this, ScanActivity.class);
                    startActivityForResult(i, REQ_SCAN);
                } catch (Exception e) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"无法打开扫码页面\"}");
                }
            });
        }

        /** 从相册选一张图片识别其中的二维码。 */
        @JavascriptInterface
        public void pickQrImage(final String cbId) {
            ui.post(() -> {
                try {
                    pickCbId = cbId;
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(i, REQ_PICK_IMG);
                } catch (Exception e) {
                    cb(cbId, "{\"ok\":false,\"msg\":\"无法打开相册\"}");
                }
            });
        }

        /** 控车：下发指令 → 自动轮询执行结果（最多 15 秒）。 */
        @JavascriptInterface
        public void control(final String op, final String opType, final String ext, final String cbId) {
            Api.control(MainActivity.this, op, opType, ext == null ? "{}" : ext, r -> {
                if (!r.ok) {
                    cb(cbId, resultJson(r));
                    return;
                }
                String opId = "";
                try {
                    opId = new JSONObject(r.body).optString("operationId", "");
                } catch (Exception ignored) {
                }
                if (opId.isEmpty()) {
                    cb(cbId, "{\"ok\":true,\"state\":\"SUCCEED\",\"msg\":\"指令已下发\"}");
                    return;
                }
                final String id = opId;
                new Thread(() -> {
                    long deadline = System.currentTimeMillis() + 45000;
                    while (System.currentTimeMillis() < deadline) {
                        try {
                            Thread.sleep(1200);
                        } catch (InterruptedException ignored) {
                        }
                        Api.Result pr = Api.pollSync(MainActivity.this, id);
                        if (pr.code != 200 || pr.body.isEmpty()) continue;
                        try {
                            JSONObject po = new JSONObject(pr.body);
                            JSONObject res = po.optJSONObject("result");
                            String st = res != null ? res.optString("status", "") : "";
                            if ("SUCCEED".equals(st)) {
                                cb(cbId, "{\"ok\":true,\"state\":\"SUCCEED\",\"msg\":\"执行成功\"}");
                                return;
                            }
                            if ("FAILED".equals(st)) {
                                String em = res.optString("errMessage", "");
                                if (em.isEmpty()) em = res.optString("errorMessage", "");
                                if (em.isEmpty()) em = "车辆执行失败";
                                cb(cbId, "{\"ok\":false,\"state\":\"FAILED\",\"msg\":" + JSONObject.quote(em) + "}");
                                return;
                            }
                        } catch (Exception ignored) {
                        }
                    }
                    cb(cbId, "{\"ok\":true,\"state\":\"IN_PROGRESS\",\"msg\":\"指令已下发，车辆长时间无响应（可能已离线）\"}");
                }).start();
            });
        }
    }

    // ---------------- 工具 ----------------

    private void cb(final String id, final String json) {
        ui.post(() -> {
            if (web == null) return;
            web.evaluateJavascript("window.__native&&window.__native(" + JSONObject.quote(id) + "," + json + ")", null);
        });
    }

    /** 向页面推送更新进度 / 安装授权结果（window.__update）。 */
    private void updateEvent(final String json) {
        ui.post(() -> {
            if (web == null) return;
            web.evaluateJavascript("window.__update&&window.__update(" + json + ")", null);
        });
    }

    private static String firstMsg(JSONObject o) {
        String[] keys = {"errorMessage", "statusMessage", "errMessage", "message"};
        for (String k : keys) {
            String v = o.optString(k, "");
            if (v != null && !v.isEmpty() && !"null".equals(v)) return v;
        }
        return "";
    }

    private String messageOf(Api.Result r) {
        if (r.error != null && !r.error.isEmpty()) return r.error;
        String b = r.body;
        if (b == null || b.isEmpty()) return "网络异常，请重试";
        try {
            JSONObject o = new JSONObject(b);
            String m = firstMsg(o);
            if (!m.isEmpty()) return m;
            JSONObject res = o.optJSONObject("result");
            if (res != null) {
                m = firstMsg(res);
                if (!m.isEmpty()) return m;
            }
        } catch (Exception ignored) {
        }
        return "请求失败（HTTP " + r.code + "）";
    }

    private String resultJson(Api.Result r) {
        try {
            JSONObject o = new JSONObject();
            o.put("ok", r.ok);
            o.put("code", r.code);
            o.put("expired", r.sessionExpired);
            o.put("body", r.body == null ? "" : r.body);
            if (!r.ok) o.put("msg", messageOf(r));
            return o.toString();
        } catch (Exception e) {
            return "{\"ok\":false,\"msg\":\"内部错误\"}";
        }
    }
}