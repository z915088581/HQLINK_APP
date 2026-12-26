package com.hqzl.car;

import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.system.Os;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Arrays;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import okhttp3.CertificatePinner;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** 在线检测更新 / 下载新版本 APK / 唤起系统授权安装。 */
public class Updater {

    /** 更新清单（Ed25519 签名信封，payload 为十六进制 UTF-8 JSON）。 */
    public static final String MANIFEST_URL = "https://moibox.fnos.net/hqapi/api/hq/update/manifest";
    public static final String MANIFEST_URL_BACKUP = "https://hqlink.yokois.top/api/hq/update/manifest";

    private static final ReentrantLock STAGING = new ReentrantLock();
    private static final long MAX_APK_BYTES = 128L << 20;
    private static final long MAX_STAGE_BYTES = 384L << 20;
    // XOR-masked official signing certificate SHA-256 (avoids plaintext digest in dex).
    private static final byte[] OFFICIAL_CERT_SHA256_XOR = new byte[]{ 57, 105, 98, 99, 107, 56, 104, 60, 109, 98, 59, 63, 111, 99, 107, 60, 105, 57, 111, 62, 106, 98, 56, 99, 107, 59, 98, 108, 109, 63, 59, 110, 63, 63, 56, 63, 109, 107, 107, 60, 99, 57, 57, 110, 60, 105, 104, 109, 105, 56, 107, 57, 110, 105, 57, 107, 105, 107, 104, 105, 63, 104, 107, 110 };
    private static final long FREE_SPACE_RESERVE = 16L << 20;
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

    private static final CertificatePinner UPDATE_PINNER = new CertificatePinner.Builder()
            // Stable CA/root pins only; leaf certificates rotate normally.
            .add("moibox.fnos.net",
                    "sha256/nWN7PSep5XDQdge5zK24CnCRXHr3KvzhKEGxsdqCX9E=",
                    "sha256/fk6IOKit1ild5647BH06ujSIq5XbCgqlbYl6ANhhi88=",
                    "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=")
            .add("hqlink.yokois.top",
                    "sha256/s/tdAOmUzd8syaTuqfgGvFcn6DzA5Cmb+Vby1ST+U3Y=",
                    "sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=",
                    "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=",
                    "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=")
            .add("aka.doubaocdn.com",
                    "sha256/SDG5orEv8iX6MNenIAxa8nQFNpROB/6+llsZdXHZNqs=",
                    "sha256/i7WTqTvh0OioIruIfFR4kMPnBqrS2rdiVPl/s2uC/CY=")
            .build();

    private static final OkHttpClient MANIFEST_CLIENT = new OkHttpClient.Builder()
            .certificatePinner(UPDATE_PINNER)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build();

    private static String httpGet(String urlStr) throws Exception {
        Request req = new Request.Builder()
                .url(httpsUrl(urlStr))
                .header("User-Agent", "HQLINK/update")
                .header("Cache-Control", "no-cache")
                .build();
        try (Response resp = MANIFEST_CLIENT.newCall(req).execute()) {
            if (!resp.isSuccessful()) throw new Exception("HTTP " + resp.code());
            ResponseBody body = resp.body();
            if (body == null) throw new IOException("更新清单为空");
            long len = body.contentLength();
            if (len > 1024L * 1024L) throw new IOException("更新清单过大");
            try (InputStream in = body.byteStream()) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (bo.size() + n > 1024 * 1024) throw new IOException("更新清单过大");
                    bo.write(buf, 0, n);
                }
                return bo.toString("UTF-8");
            }
        }
    }

    /** 同步请求更新清单并与当前版本比较。 */
    public static JSONObject checkSync(Context c) {
        JSONObject o = new JSONObject();
        try {
            String envelopeText = null;
            Exception lastError = null;
            for (String manifestUrl : new String[]{MANIFEST_URL, MANIFEST_URL_BACKUP}) {
                try {
                    envelopeText = httpGet(manifestUrl);
                    if (envelopeText != null && !envelopeText.trim().isEmpty()) break;
                } catch (Exception e) {
                    lastError = e;
                }
            }
            if (envelopeText == null || envelopeText.trim().isEmpty()) {
                throw lastError != null ? lastError : new IOException("更新清单不可用");
            }
            int start = envelopeText.indexOf('{');
            if (start > 0) envelopeText = envelopeText.substring(start);
            JSONObject envelope = new JSONObject(envelopeText.trim());
            if (!envelope.optBoolean("ok", false)) throw new IOException("更新服务不可用");
            String payloadHex = envelope.optString("payload", "").trim();
            String sigHex = envelope.optString("sig", "").trim();
            // Ed25519 signature verification and payload decoding happen only in native code.
            String payloadText = RustAppCore.verifySignedPayload(payloadHex, sigHex, "hq-update-v1");
            if (payloadText == null || payloadText.trim().isEmpty()) {
                // Rotation fallback: 204+ clients pin both the active and standby public keys.
                String sigNext = envelope.optString("sigNext", "").trim();
                if (!sigNext.isEmpty()) {
                    payloadText = RustAppCore.verifySignedPayload(payloadHex, sigNext, "hq-update-v1");
                }
            }
            if (payloadText == null || payloadText.trim().isEmpty()) {
                throw new IOException("更新清单签名校验失败");
            }
            JSONObject m = new JSONObject(payloadText.trim());
            long code = m.optLong("versionCode", 0);
            long cur = curVersionCode(c);
            o.put("ok", true);
            o.put("currentCode", cur);
            o.put("currentName", curVersionName(c));
            String url = m.optString("url", "");
            String sha256 = m.optString("sha256", "").trim().toLowerCase(Locale.ROOT);
            if (!sha256.isEmpty() && !sha256.matches("[0-9a-f]{64}")) {
                throw new IOException("更新清单校验值无效");
            }
            boolean has = code > cur && !url.isEmpty();
            if (has) {
                if (sha256.isEmpty()) throw new IOException("更新清单缺少校验值");
                httpsUrl(url);
            }
            o.put("hasUpdate", has);
            if (has) {
                o.put("versionCode", code);
                o.put("versionName", m.optString("versionName", String.valueOf(code)));
                o.put("url", m.optString("url", ""));
                o.put("size", m.optLong("size", 0));
                o.put("notes", m.optString("notes", ""));
                o.put("force", m.optBoolean("force", false));
                o.put("sha256", sha256);
            }
        } catch (Exception e) {
            try {
                o.put("ok", false);
                o.put("msg", "检查更新失败，请稍后重试");
            } catch (Exception ignored) {
            }
        }
        return o;
    }

    /** 下载 APK 到应用专属目录（通过 ApkProvider 授权安装器读取）。 */
    public static File download(Context c, String url, long expectedVersion, ProgressCb pcb) throws Exception {
        return downloadInternal(c, url, expectedVersion, pcb, false, "");
    }

    /** 下载更新 APK，并校验更新清单声明的 SHA-256。 */
    public static File download(Context c, String url, long expectedVersion,
                                String expectedSha256, ProgressCb pcb) throws Exception {
        return downloadInternal(c, url, expectedVersion, pcb, false, expectedSha256);
    }

    /** 下载固定历史版本 APK：仅允许清单指定版本的降级，不降低签名与包名校验。 */
    public static File downloadHistory(Context c, String url, long expectedVersion, ProgressCb pcb) throws Exception {
        return downloadHistory(c, url, expectedVersion, "", pcb);
    }

    public static File downloadHistory(Context c, String url, long expectedVersion,
                                       String expectedSha256, ProgressCb pcb) throws Exception {
        return downloadInternal(c, url, expectedVersion, pcb, true, expectedSha256);
    }

    private static File downloadInternal(Context c, String url, long expectedVersion, ProgressCb pcb,
                                         boolean allowDowngrade, String expectedSha256) throws Exception {
        if (expectedVersion <= 0) throw new IOException("更新版本号无效，请重新检查");
        if (!STAGING.tryLock()) throw new IOException("另一个更新操作正在进行");
        File tmp = null;
        try {
            File dir = ApkProvider.directory(c);
            long limit = availableDownloadBudget(dir);
            File out = new File(dir, "update-" + expectedVersion + "-" + UUID.randomUUID() + ".apk");
            tmp = File.createTempFile("download-", ".apk", dir);
            OkHttpClient cli = new OkHttpClient.Builder()
                    .certificatePinner(UPDATE_PINNER)
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .callTimeout(5, TimeUnit.MINUTES)
                    .followRedirects(true)
                    .followSslRedirects(false)
                    .build();
            Request req = new Request.Builder().url(httpsUrl(url)).header("User-Agent", "HQLINK").build();
            try (Response resp = cli.newCall(req).execute()) {
                if (!resp.isSuccessful()) throw new Exception("HTTP " + resp.code());
                ResponseBody body = resp.body();
                if (body == null) throw new Exception("服务器返回为空");
                long total = body.contentLength();
                if (total > limit) throw new IOException("更新包超过大小限制或缓存剩余容量");
                long lastPct = -1;
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = body.byteStream(); FileOutputStream fo = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    long got = 0;
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        if (got > limit - n) throw new IOException("更新包超过大小限制或缓存剩余容量");
                        fo.write(buf, 0, n);
                        digest.update(buf, 0, n);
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
                String wantSha = expectedSha256 == null ? "" : expectedSha256.trim().toLowerCase(Locale.ROOT);
                if (!wantSha.isEmpty()) {
                    StringBuilder actual = new StringBuilder(64);
                    for (byte b : digest.digest()) actual.append(String.format(Locale.ROOT, "%02x", b & 0xff));
                    if (!MessageDigest.isEqual(actual.toString().getBytes("UTF-8"), wantSha.getBytes("UTF-8"))) {
                        throw new InvalidStagedUpdateException("安装包 SHA-256 校验失败，已拒绝安装");
                    }
                }
                validateUpdate(c, tmp, expectedVersion, allowDowngrade);
                // Same-directory rename is atomic; never unlink the previous package first.
                Os.rename(tmp.getAbsolutePath(), out.getAbsolutePath());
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

    private static boolean hasOfficialSigner(Signature[] signers) {
        if (signers == null) return false;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            for (Signature signer : signers) {
                if (signer == null) continue;
                byte[] digest = md.digest(signer.toByteArray());
                StringBuilder hex = new StringBuilder(digest.length * 2);
                for (byte b : digest) hex.append(String.format("%02x", b));
                byte[] raw = new byte[OFFICIAL_CERT_SHA256_XOR.length];
                for (int i = 0; i < raw.length; i++) raw[i] = (byte) (OFFICIAL_CERT_SHA256_XOR[i] ^ 0x5A);
                String expected = new String(raw, "US-ASCII");
                if (expected.equalsIgnoreCase(hex.toString())) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static Signature[] currentSigners(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28) {
            return info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
        }
        return info.signatures;
    }

    public static final class InvalidStagedUpdateException extends IOException {
        InvalidStagedUpdateException(String message) { super(message); }
    }

    public enum LaunchResult { LAUNCHED, NOT_LAUNCHED, UNCERTAIN }

    private static void validateUpdate(Context c, File apk, long expectedVersion) throws Exception {
        validateUpdate(c, apk, expectedVersion, false);
    }

    private static void validateUpdate(Context c, File apk, long expectedVersion,
                                       boolean allowDowngrade) throws Exception {
        PackageManager pm = c.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES
                : PackageManager.GET_SIGNATURES;
        PackageInfo installed = pm.getPackageInfo(c.getPackageName(), flags);
        PackageInfo candidate = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        // Archive parsing can also fail because of transient I/O. Keep ambiguous records for retry.
        if (candidate == null) throw new IOException("暂时无法解析安装包");
        if (!c.getPackageName().equals(candidate.packageName)) {
            throw new InvalidStagedUpdateException("安装包与当前应用不匹配");
        }
        if (candidate.applicationInfo == null) throw new IOException("安装包缺少应用信息");
        if (candidate.applicationInfo.minSdkVersion > Build.VERSION.SDK_INT) {
            throw new InvalidStagedUpdateException("此更新包要求 Android API " + candidate.applicationInfo.minSdkVersion
                    + "，当前为 API " + Build.VERSION.SDK_INT);
        }
        long version = versionCode(candidate);
        boolean versionMismatch = allowDowngrade
                ? (expectedVersion <= 0 || version != expectedVersion)
                : (version <= versionCode(installed) || (expectedVersion > 0 && version != expectedVersion));
        if (versionMismatch) {
            throw new InvalidStagedUpdateException(allowDowngrade
                    ? "历史安装包版本与指定版本不符" : "安装包版本与更新清单或已安装版本不符");
        }
        Signature[] installedSigners = currentSigners(installed);
        Signature[] candidateSigners = currentSigners(candidate);
        if (installedSigners == null || candidateSigners == null || installedSigners.length == 0
                || candidateSigners.length == 0) {
            throw new IOException("暂时无法读取安装包签名");
        }
        if (!hasOfficialSigner(installedSigners) || !hasOfficialSigner(candidateSigners)) {
            throw new InvalidStagedUpdateException("安装包不是官方签名");
        }
        if (!new HashSet<>(Arrays.asList(installedSigners))
                .equals(new HashSet<>(Arrays.asList(candidateSigners)))) {
            throw new InvalidStagedUpdateException("安装包签名与当前应用不一致");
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

    /** 调用方已持 STAGING 锁，旧的临时下载不可能仍在写入。 */
    private static long availableDownloadBudget(File dir) throws IOException {
        File[] entries = dir.listFiles();
        if (entries == null) throw new IOException("无法读取更新缓存");
        long budget = MAX_STAGE_BYTES;
        long expiry = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7);
        for (File entry : entries) {
            if (!entry.isFile()) continue;
            String name = entry.getName();
            boolean temporary = name.startsWith("download-") && name.endsWith(".apk");
            if ((temporary || (ApkProvider.isPackageName(name) && entry.lastModified() < expiry))
                    && entry.delete()) continue;
            budget -= Math.min(budget, entry.length());
        }
        long limit = Math.min(MAX_APK_BYTES, Math.min(budget, dir.getUsableSpace() - FREE_SPACE_RESERVE));
        if (limit <= 0) throw new IOException("更新缓存已满或设备存储空间不足");
        return limit;
    }

    private static File checkedStagedFile(Context c, File apk) throws IOException {
        if (apk == null || !ApkProvider.isPackageName(apk.getName())
                || !ApkProvider.directory(c).getCanonicalFile().equals(apk.getCanonicalFile().getParentFile())) {
            throw new InvalidStagedUpdateException("更新包记录无效");
        }
        final BasicFileAttributes attrs;
        try {
            attrs = Files.readAttributes(apk.toPath(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException e) {
            throw new InvalidStagedUpdateException("更新包已经不存在");
        }
        if (!attrs.isRegularFile()) throw new InvalidStagedUpdateException("更新包不是普通文件");
        return apk;
    }

    /** 恢复前在后台重新核对；不启动安装器。 */
    public static File restoreStaged(Context c, String name, long expectedVersion) throws Exception {
        if (expectedVersion <= 0 || !ApkProvider.isPackageName(name)) throw new InvalidStagedUpdateException("更新记录无效");
        File apk = checkedStagedFile(c, new File(ApkProvider.directory(c), name));
        validateUpdate(c, apk, expectedVersion);
        return apk;
    }

    /** 恢复历史版本安装包：只允许精确匹配指定历史版本号。 */
    public static File restoreHistoryStaged(Context c, String name, long expectedVersion) throws Exception {
        if (expectedVersion <= 0 || !ApkProvider.isPackageName(name)) throw new InvalidStagedUpdateException("更新记录无效");
        File apk = checkedStagedFile(c, new File(ApkProvider.directory(c), name));
        validateUpdate(c, apk, expectedVersion, true);
        return apk;
    }

    /** 只允许清理调用方确认从未授权给系统安装器的文件。 */
    public static void discardUnissued(Context c, File apk) {
        if (!STAGING.tryLock()) return;
        try {
            checkedStagedFile(c, apk).delete();
        } catch (IOException ignored) {
        } finally {
            STAGING.unlock();
        }
    }

    /** 后台校验固定版本；刷新保留期，避免本轮授权的 APK 被常规清理。 */
    public static Intent prepareInstall(Context c, File apk, long expectedVersion) throws Exception {
        if (expectedVersion <= 0) throw new IOException("更新版本号无效");
        checkedStagedFile(c, apk);
        validateUpdate(c, apk, expectedVersion);
        if (!apk.setLastModified(System.currentTimeMillis())) throw new IOException("无法保留当前更新包");
        Uri u = new Uri.Builder().scheme("content").authority(ApkProvider.AUTHORITY)
                .appendPath(apk.getName()).build();
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** 后台校验固定历史版本；仅放行精确匹配的历史版本降级安装。 */
    public static Intent prepareHistoryInstall(Context c, File apk, long expectedVersion) throws Exception {
        if (expectedVersion <= 0) throw new IOException("历史版本号无效");
        checkedStagedFile(c, apk);
        validateUpdate(c, apk, expectedVersion, true);
        if (!apk.setLastModified(System.currentTimeMillis())) throw new IOException("无法保留当前更新包");
        Uri u = new Uri.Builder().scheme("content").authority(ApkProvider.AUTHORITY)
                .appendPath(apk.getName()).build();
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /**
     * 通过 PackageInstaller 会话请求降级安装固定历史版本。
     * 普通 VIEW/ACTION_VIEW 安装器不会带降级标志，会被系统以 VERSION_DOWNGRADE 拒绝。
     */
    public static void startHistorySession(Context c, File apk, long expectedVersion) throws Exception {
        if (expectedVersion <= 0) throw new IOException("历史版本号无效");
        checkedStagedFile(c, apk);
        validateUpdate(c, apk, expectedVersion, true);
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        if (installer == null) throw new IOException("系统不支持安装会话");
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setSize(apk.length());
        params.setAppPackageName(c.getPackageName());
        params.setInstallReason(PackageManager.INSTALL_REASON_USER);
        requestDowngradeFlag(params);
        int sessionId = installer.createSession(params);
        boolean committed = false;
        PackageInstaller.Session session = null;
        try {
            session = installer.openSession(sessionId);
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                out.flush();
                session.fsync(out);
            }
            Intent result = new Intent(c, HistoryInstallReceiver.class)
                    .setAction(HistoryInstallReceiver.ACTION_RESULT);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(c, 198162, result, flags);
            session.commit(pending.getIntentSender());
            committed = true;
        } finally {
            if (session != null) session.close();
            if (!committed) installer.abandonSession(sessionId);
        }
    }

    /** 当前设备是否可用 root 提权。 */
    public static boolean hasRoot() {
        try {
            Process p = new ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start();
            if (!p.waitFor(30, TimeUnit.SECONDS)) {
                p.destroy();
                return false;
            }
            String out = readProcess(p.getInputStream());
            return p.exitValue() == 0 && out.contains("uid=0");
        } catch (Exception e) {
            return false;
        }
    }

    /** root 备用通道：正式版系统会剥离普通应用的降级标志，root 的 pm install -d 可放行。 */
    public static void rootInstallHistory(Context c, File apk, long expectedVersion) throws Exception {
        if (expectedVersion <= 0) throw new IOException("历史版本号无效");
        checkedStagedFile(c, apk);
        validateUpdate(c, apk, expectedVersion, true);
        String path = apk.getAbsolutePath().replace("'", "'\\''");
        String cmd = "pm install -r -d '" + path + "'";
        Process p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
        if (!p.waitFor(120, TimeUnit.SECONDS)) {
            p.destroy();
            throw new IOException("root 安装超时，请重试");
        }
        String out = readProcess(p.getInputStream());
        if (p.exitValue() != 0 || !out.contains("Success")) {
            String summary = out.trim();
            if (summary.length() > 240) summary = summary.substring(summary.length() - 240);
            throw new IOException(summary.isEmpty() ? "root 安装失败" : summary);
        }
    }

    private static String readProcess(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
        }
        return sb.toString();
    }

    /** 请求系统在非 debuggable 构建上仍允许降级；隐藏接口不可用时直接写入 installFlags。 */
    private static void requestDowngradeFlag(PackageInstaller.SessionParams params) throws IOException {
        String lastError = null;
        for (String name : new String[]{"setRequestDowngrade", "setAllowDowngrade"}) {
            try {
                Method m = PackageInstaller.SessionParams.class.getDeclaredMethod(name, boolean.class);
                m.invoke(params, true);
                return;
            } catch (NoSuchMethodException e) {
                lastError = e.getClass().getSimpleName();
            } catch (Exception e) {
                lastError = e.getCause() != null ? e.getCause().toString() : e.toString();
            }
        }
        try {
            Field f = PackageInstaller.SessionParams.class.getDeclaredField("installFlags");
            f.setAccessible(true);
            f.setInt(params, f.getInt(params) | 0x00000080 /* INSTALL_REQUEST_DOWNGRADE */);
            return;
        } catch (Exception e) {
            lastError = e.toString();
        }
        throw new IOException("当前系统不支持请求降级安装" + (lastError != null ? "（" + lastError + "）" : ""));
    }

    /** 主线程只发系统请求；未知异常不能当作确定未交付。 */
    public static LaunchResult launchInstall(Context c, Intent i) {
        String[] pkgs = {"com.android.packageinstaller", "com.google.android.packageinstaller",
                "com.miui.packageinstaller", "com.huawei.packageinstaller",
                "com.oppo.packageinstaller", "com.vivo.packageinstaller",
                "com.samsung.android.packageinstaller"};
        for (String p : pkgs) {
            Intent t = new Intent(i).setPackage(p);
            try {
                if (t.resolveActivity(c.getPackageManager()) == null) continue;
            } catch (RuntimeException ignored) {
                continue; // No dispatch was attempted.
            }
            LaunchResult result = dispatch(c, t);
            if (result != LaunchResult.NOT_LAUNCHED) return result;
        }
        return dispatch(c, i);
    }

    private static LaunchResult dispatch(Context c, Intent i) {
        try {
            c.startActivity(i);
            return LaunchResult.LAUNCHED;
        } catch (ActivityNotFoundException | SecurityException knownFailure) {
            return LaunchResult.NOT_LAUNCHED;
        } catch (RuntimeException uncertain) {
            return LaunchResult.UNCERTAIN;
        }
    }
}
