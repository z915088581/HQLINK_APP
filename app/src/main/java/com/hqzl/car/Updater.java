package com.hqzl.car;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.system.Os;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** 在线检测更新 / 下载新版本 APK / 唤起系统授权安装。 */
public class Updater {

    /** 更新清单（纯文本 JSON）：versionCode / versionName / url / size / notes。 */
    public static final String MANIFEST_URL = "https://hqlink-upd.surge.sh/update.json";

    private static final ReentrantLock STAGING = new ReentrantLock();
    public interface ProgressCb {
        void onProgress(long got, long total);
    }

    private static long curVersionCode(Context c) {
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return versionCode(pi);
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
            long code = m.optLong("versionCode", 0);
            long cur = curVersionCode(c);
            o.put("ok", true);
            o.put("currentCode", cur);
            o.put("currentName", curVersionName(c));
            String url = m.optString("url", "");
            boolean has = code > cur && !url.isEmpty();
            if (has) httpsUrl(url);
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
    public static File download(Context c, String url, long expectedVersion, ProgressCb pcb) throws Exception {
        if (expectedVersion <= 0) throw new IOException("更新版本号无效，请重新检查");
        if (!STAGING.tryLock()) throw new IOException("另一个更新操作正在进行");
        File tmp = null;
        try {
            File dir = ApkProvider.directory(c);
            File out = new File(dir, "update-" + expectedVersion + "-" + UUID.randomUUID() + ".apk");
            tmp = File.createTempFile("download-", ".apk", dir);
            OkHttpClient cli = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(false)
                    .build();
            Request req = new Request.Builder().url(httpsUrl(url)).header("User-Agent", "HQLINK").build();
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
                    fo.getFD().sync();
                }
                if (total > 0 && tmp.length() != total) throw new Exception("下载不完整");
                validateUpdate(c, tmp, expectedVersion);
                // Same-directory rename is atomic; never unlink the previous package first.
                Os.rename(tmp.getAbsolutePath(), out.getAbsolutePath());
                pruneOldPackages(dir, out);
                return out;
            }
        } finally {
            if (tmp != null) tmp.delete();
            STAGING.unlock();
        }
    }

    private static HttpUrl httpsUrl(String raw) throws IOException {
        HttpUrl url = raw == null ? null : HttpUrl.parse(raw);
        if (url == null || !url.isHttps()) throw new IOException("更新下载地址必须使用 HTTPS");
        return url;
    }

    private static long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private static Signature[] currentSigners(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28) {
            return info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
        }
        return info.signatures;
    }

    private static void validateUpdate(Context c, File apk, long expectedVersion) throws Exception {
        PackageManager pm = c.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES
                : PackageManager.GET_SIGNATURES;
        PackageInfo installed = pm.getPackageInfo(c.getPackageName(), flags);
        PackageInfo candidate = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        if (candidate == null || !c.getPackageName().equals(candidate.packageName)) {
            throw new IOException("安装包无效或应用不匹配");
        }
        long version = versionCode(candidate);
        if (version <= versionCode(installed) || (expectedVersion > 0 && version != expectedVersion)) {
            throw new IOException("安装包版本与更新清单或已安装版本不符");
        }
        Signature[] installedSigners = currentSigners(installed);
        Signature[] candidateSigners = currentSigners(candidate);
        if (installedSigners == null || candidateSigners == null || installedSigners.length == 0
                || candidateSigners.length == 0 || !new HashSet<>(Arrays.asList(installedSigners))
                        .equals(new HashSet<>(Arrays.asList(candidateSigners)))) {
            throw new IOException("安装包签名与当前应用不一致");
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

    private static void pruneOldPackages(File dir, File keep) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7);
        for (File entry : files) {
            if (!entry.equals(keep) && ApkProvider.isPackageName(entry.getName()) && entry.lastModified() < cutoff) {
                entry.delete();
            }
        }
    }

    /** 后台校验固定的暂存版本，安装器只读取该文件对应的 URI。 */
    public static Intent prepareInstall(Context c, File apk, long expectedVersion) throws Exception {
        if (expectedVersion <= 0 || apk == null || !apk.isFile()
                || !ApkProvider.isPackageName(apk.getName())
                || !ApkProvider.directory(c).getCanonicalFile().equals(apk.getCanonicalFile().getParentFile())) {
            throw new IOException("更新包不可用，请重新下载");
        }
        validateUpdate(c, apk, expectedVersion);
        Uri u = new Uri.Builder().scheme("content").authority(ApkProvider.AUTHORITY)
                .appendPath(apk.getName()).build();
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** 主线程只负责发出已经准备好的系统安装请求，不解析 APK。 */
    public static boolean launchInstall(Context c, Intent i) {
        try {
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