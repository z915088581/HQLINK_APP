package com.hqzl.car;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;

/** 只允许系统安装器按 URI 读取一个已经暂存的 APK。 */
public class ApkProvider extends ContentProvider {
    public static final String AUTHORITY = "com.yumi.hqlink.apkfile";
    private static final Pattern STAGED_NAME =
            Pattern.compile("update-[1-9][0-9]{0,18}-[a-f0-9-]{36}\\.apk");

    static boolean isPackageName(String name) {
        return name != null && STAGED_NAME.matcher(name).matches();
    }

    static File directory(Context context) throws IOException {
        File dir = new File(context.getFilesDir(), "updates");
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("无法创建更新缓存目录");
        }
        return dir;
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
    @Override public String getType(Uri uri) { return "application/vnd.android.package-archive"; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (uri == null || !"r".equals(mode) || !AUTHORITY.equals(uri.getAuthority())) {
            throw new FileNotFoundException("只支持读取更新包");
        }
        List<String> parts = uri.getPathSegments();
        if (parts.size() != 1 || !isPackageName(parts.get(0))) throw new FileNotFoundException("更新包不存在");
        try {
            File dir = directory(getContext()).getCanonicalFile();
            File apk = new File(dir, parts.get(0)).getCanonicalFile();
            if (!dir.equals(apk.getParentFile()) || !apk.isFile()) throw new FileNotFoundException("更新包不存在");
            return ParcelFileDescriptor.open(apk, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (IOException e) {
            FileNotFoundException result = new FileNotFoundException("无法读取更新包");
            result.initCause(e);
            throw result;
        }
    }
}
