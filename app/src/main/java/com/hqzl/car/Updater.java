package com.hqzl.car;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** 在线检测更新 / 下载新版本 APK / 唤起系统授权安装。 */
public class Updater {

    /** 更新清单（纯文本 JSON）：versionCode / versionName / url / size / notes。 */
    public static final String MANIFEST_URL = "https://hqlink-upd.surge.sh/update.json";

    public interface ProgressCb {
        void onProgress(long got, long total);
    }

    private static int curVersionCode(Context c) {
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) return (int) pi.getLongVersionCode();
            return pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private static String curVersionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private static String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "HQLINK/" + "update");
        conn.setRequestProperty("Cache-Control", "no-cache");
        conn.setUseCaches(false);
        try {
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            InputStream in = conn.getInputStream();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return new String(bo.toByteArray(), "UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    /** 同步请求更新清单并与当前版本比较。 */
    public static JSONObject checkSync(Context c) {
        JSONObject o = new JSONObject();
        try {
            String body = httpGet(MANIFEST_URL);
            int start = body.indexOf('{');
            if (start > 0) body = body.substring(start);
            JSONObject m = new JSONObject(body.trim());
            int code = m.optInt("versionCode", 0);
            int cur = curVersionCode(c);
            o.put("ok", true);
            o.put("currentCode", cur);
            o.put("currentName", curVersionName(c));
            boolean has = code > cur && !m.optString("url", "").isEmpty();
            o.put("hasUpdate", has);
            if (has) {
                o.put("versionCode", code);
                o.put("versionName", m.optString("versionName", String.valueOf(code)));
                o.put("url", m.optString("url", ""));
                o.put("size", m.optLong("size", 0));
                o.put("notes", m.optString("notes", ""));
                o.put("force", m.optBoolean("force", false));
            }
        } catch (Exception e) {
            try {
                o.put("ok", false);
                o.put("msg", "无法连接更新服务器：" + e.getMessage());
            } catch (Exception ignored) {
            }
        }
        return o;
    }

    /** 下载 APK 到应用专属目录（通过 ApkProvider 授权安装器读取）。 */
    public static void download(Context c, String url, ProgressCb pcb) throws Exception {
        File out = ApkProvider.file(c);
        File tmp = new File(out.getParentFile(), "update.apk.part");
        if (tmp.exists()) tmp.delete();
        OkHttpClient cli = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .followRedirects(true)
                .build();
        Request req = new Request.Builder().url(url).header("User-Agent", "HQLINK").build();
        try (Response resp = cli.newCall(req).execute()) {
            if (!resp.isSuccessful()) throw new Exception("HTTP " + resp.code());
            ResponseBody body = resp.body();
            if (body == null) throw new Exception("服务器返回为空");
            long total = body.contentLength();
            long lastPct = -1;
            try (InputStream in = body.byteStream(); FileOutputStream fo = new FileOutputStream(tmp)) {
                byte[] buf = new byte[16384];
                long got = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    fo.write(buf, 0, n);
                    got += n;
                    if (pcb != null && total > 0) {
                        long pct = got * 100 / total;
                        if (pct != lastPct) {
                            lastPct = pct;
                            pcb.onProgress(got, total);
                        }
                    }
                }
                fo.flush();
            }
            if (total > 0 && tmp.length() != total) throw new Exception("下载不完整");
            try (FileInputStream vin = new FileInputStream(tmp)) {
                byte[] h = new byte[2];
                if (vin.read(h) != 2 || h[0] != 0x50 || h[1] != 0x4B) throw new Exception("安装包校验失败");
            }
            if (out.exists()) out.delete();
            if (!tmp.renameTo(out)) throw new Exception("保存安装包失败");
        }
    }

    /** 是否已获得「安装未知应用」授权。 */
    public static boolean canInstall(Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                return c.getPackageManager().canRequestPackageInstalls();
            } catch (Exception e) {
                return false;
            }
        }
        return true;
    }

    /** 跳到系统的「安装未知应用」授权页。 */
    public static void openInstallPermission(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception e) {
            try {
                Intent i2 = new Intent(Settings.ACTION_SECURITY_SETTINGS);
                i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i2);
            } catch (Exception ignored) {
            }
        }
    }

    /** 唤起系统安装器。 */
    public static boolean install(Context c) {
        try {
            File f = ApkProvider.file(c);
            if (!f.exists() || f.length() < 1000) return false;
            Uri u = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + ApkProvider.FILE_NAME);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            // 优先直接唤起系统软件包安装器，避免弹出「打开方式」选择框
            String[] pkgs = {"com.android.packageinstaller", "com.google.android.packageinstaller",
                    "com.miui.packageinstaller", "com.huawei.packageinstaller",
                    "com.oppo.packageinstaller", "com.vivo.packageinstaller",
                    "com.samsung.android.packageinstaller"};
            for (String p : pkgs) {
                try {
                    Intent t = new Intent(i);
                    t.setPackage(p);
                    if (t.resolveActivity(c.getPackageManager()) != null) {
                        c.startActivity(t);
                        return true;
                    }
                } catch (Exception ignored) {
                }
            }
            c.startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}