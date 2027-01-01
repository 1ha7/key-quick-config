package com.jiaxiang.apihub;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 给相机 / 系统文件选择器 / 分享用的极简 ContentProvider（替代 androidx 的 FileProvider，
 * 本工程不带任何第三方库）。只开放 filesDir/attach 与 exports 目录下的文件。
 */
public class AttachProvider extends ContentProvider {

    public static final String AUTHORITY = "com.jiaxiang.apihub.files";

    public static Uri uriFor(String fileName) {
        return Uri.parse("content://" + AUTHORITY + "/" + fileName);
    }

    /** 导出到 exports 目录的文件（给分享用） */
    public static Uri exportUri(String fileName) {
        return Uri.parse("content://" + AUTHORITY + "/export/" + fileName);
    }

    private File fileFor(Uri uri) {
        java.util.List<String> segs = uri.getPathSegments();
        if (segs.isEmpty()) {
            return null;
        }
        for (int i = 0; i < segs.size(); i++) {
            String s = segs.get(i);
            if (s == null || s.length() == 0 || s.contains("..") || s.contains("/")) {
                return null;
            }
        }
        if (segs.size() == 2 && "export".equals(segs.get(0))) {
            return new File(Exporter.dir(getContext()), segs.get(1));
        }
        String n = segs.get(segs.size() - 1);
        return new File(Attach.dir(getContext()), n);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File f = fileFor(uri);
        if (f == null) {
            return null;
        }
        String[] cols = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) {
                row[i] = f.getName();
            } else if (OpenableColumns.SIZE.equals(cols[i])) {
                row[i] = f.length();
            } else if ("_display_name".equals(cols[i])) {
                row[i] = f.getName();
            } else if ("_size".equals(cols[i])) {
                row[i] = f.length();
            } else {
                row[i] = null;
            }
        }
        c.addRow(row);
        return c;
    }

    @Override
    public String getType(Uri uri) {
        return null;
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
        File f = fileFor(uri);
        if (f == null) {
            throw new FileNotFoundException("URI 不对：" + uri);
        }
        int flags;
        if (mode != null && mode.indexOf('w') >= 0) {
            flags = ParcelFileDescriptor.MODE_WRITE_ONLY
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE;
        } else {
            flags = ParcelFileDescriptor.MODE_READ_ONLY;
        }
        return ParcelFileDescriptor.open(f, flags);
    }
}
