package com.hqzl.car;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** 把下载好的 update.apk 通过 content:// 临时授权给系统安装器读取（Android 7+ 禁止 file://）。 */
public class ApkProvider extends ContentProvider {
    public static final String AUTHORITY = "com.yumi.hqlink.apkfile";
    public static final String FILE_NAME = "update.apk";

    public static File file(Context c) {
        File d = c.getExternalFilesDir("apk");
        if (d == null) d = new File(c.getFilesDir(), "apk");
        if (!d.exists()) d.mkdirs();
        return new File(d, FILE_NAME);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        String p = uri == null ? "" : (uri.getPath() == null ? "" : uri.getPath());
        if (p.startsWith("/chooser/")) return "image/jpeg";
        return "application/vnd.android.package-archive";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String p = uri == null ? "" : (uri.getPath() == null ? "" : uri.getPath());
        if (p.startsWith("/chooser/")) {
            String name = p.substring("/chooser/".length());
            if (name.isEmpty() || name.contains("/") || name.contains("..")) throw new FileNotFoundException("bad name");
            File d = new File(getContext().getCacheDir(), "chooser");
            if (!d.exists()) d.mkdirs();
            File cf = new File(d, name);
            int m;
            if ("r".equals(mode)) m = ParcelFileDescriptor.MODE_READ_ONLY;
            else if ("w".equals(mode) || "wt".equals(mode)) m = ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_TRUNCATE;
            else m = ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_TRUNCATE;
            return ParcelFileDescriptor.open(cf, m);
        }
        File f = file(getContext());
        if (!f.exists()) throw new FileNotFoundException("apk not found");
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }
}