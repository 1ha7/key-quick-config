package com.jiaxiang.apihub;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * 聊天附件：拍照 / 相册图片 / 文本类文件。
 * 图片在发请求时按需压缩成 base64 data URL；文本类文件内联成 text 内容块；
 * 其他二进制类型（PDF、压缩包、docx…）如实拒绕，不做假装能发。
 */
public class Attach {

    public static final int MAX_TEXT_CHARS = 40000;
    public static final int MAX_IMAGE_SIDE = 1024;
    public static final long MAX_FILE_BYTES = 20L * 1024 * 1024;

    public String kind = "text";   // image / text
    public String name = "";
    public String path = "";
    public long size = 0;

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "attach");
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    /** 拍照前先建一个空文件，相机通过 AttachProvider 往里写 */
    public static Attach cameraTarget(Context c) throws Exception {
        String n = "cam_" + System.currentTimeMillis() + ".jpg";
        File f = new File(dir(c), n);
        if (!f.createNewFile()) {
            f.delete();
            f.createNewFile();
        }
        Attach a = new Attach();
        a.kind = "image";
        a.name = n;
        a.path = f.getAbsolutePath();
        a.size = 0;
        return a;
    }

    public static Uri uriOf(Attach a) {
        return AttachProvider.uriFor(new File(a.path).getName());
    }

    /** 从相册 / 文件选择器拿到的 Uri 复制到应用私有目录 */
    public static Attach fromUri(Context c, Uri uri) throws Exception {
        String name = queryName(c, uri);
        String mime = null;
        try {
            mime = c.getContentResolver().getType(uri);
        } catch (Exception e) {
            // ignore
        }
        String safe = System.currentTimeMillis() + "_"
                + name.replaceAll("[^0-9A-Za-z._\\u4e00-\\u9fa5-]", "_");
        File f = new File(dir(c), safe);

        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new Exception("读不到这个文件（可能是权限被回收）");
        }
        FileOutputStream out = new FileOutputStream(f);
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            total += n;
            if (total > MAX_FILE_BYTES) {
                out.close();
                in.close();
                f.delete();
                throw new Exception("文件太大（超过 20 MB）");
            }
        }
        out.close();
        in.close();

        Attach a = new Attach();
        a.name = name;
        a.path = f.getAbsolutePath();
        a.size = f.length();
        a.kind = looksImage(name, mime) ? "image" : "text";
        if ("text".equals(a.kind) && !looksText(f)) {
            f.delete();
            throw new Exception("这个类型（" + (mime == null ? "未知" : mime)
                    + "）没法直接发送：目前只支持图片和文本类文件，PDF/压缩包/Office 文档请先截图或转成文本");
        }
        return a;
    }

    private static String queryName(Context c, Uri uri) {
        String name = null;
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(uri, null, null, null, null);
            if (cur != null && cur.moveToFirst()) {
                int idx = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    name = cur.getString(idx);
                }
            }
        } catch (Exception e) {
            // ignore
        } finally {
            if (cur != null) {
                cur.close();
            }
        }
        if (name == null || name.length() == 0) {
            name = uri.getLastPathSegment();
        }
        if (name == null || name.length() == 0) {
            name = "file";
        }
        int cut = name.lastIndexOf('/');
        if (cut >= 0) {
            name = name.substring(cut + 1);
        }
        return name;
    }

    private static boolean looksImage(String name, String mime) {
        if (mime != null && mime.toLowerCase().startsWith("image/")) {
            return true;
        }
        String n = name == null ? "" : name.toLowerCase();
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".webp") || n.endsWith(".gif") || n.endsWith(".bmp")
                || n.endsWith(".heic") || n.endsWith(".heif");
    }

    /** 粗判是不是文本：前 4KB 里出现 NUL 就当二进制 */
    private static boolean looksText(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] buf = new byte[4096];
            int n = in.read(buf);
            if (n <= 0) {
                return true;
            }
            for (int i = 0; i < n; i++) {
                if (buf[i] == 0) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception e) {
                    // ignore
                }
            }
        }
    }

    public String readText() throws Exception {
        File f = new File(path);
        if (!f.exists()) {
            throw new Exception("附件已丢失：" + name);
        }
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        in.close();
        String s = new String(bos.toByteArray(), "UTF-8");
        if (s.length() > MAX_TEXT_CHARS) {
            s = s.substring(0, MAX_TEXT_CHARS) + "\n…（文件太长，已截断到 " + MAX_TEXT_CHARS + " 字）";
        }
        return s;
    }

    public String imageDataUrl() throws Exception {
        File f = new File(path);
        if (!f.exists() || f.length() == 0) {
            throw new Exception("图片是空的（拍照没保存成功？）");
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        int sample = 1;
        while (bounds.outWidth / (sample * 2) > MAX_IMAGE_SIDE
                || bounds.outHeight / (sample * 2) > MAX_IMAGE_SIDE) {
            sample *= 2;
        }
        BitmapFactory.Options opt = new BitmapFactory.Options();
        opt.inSampleSize = sample;
        Bitmap bm = BitmapFactory.decodeFile(path, opt);
        if (bm == null) {
            throw new Exception("图片解码失败（格式可能不支持）");
        }
        int w = bm.getWidth();
        int h = bm.getHeight();
        int maxSide = Math.max(w, h);
        if (maxSide > MAX_IMAGE_SIDE) {
            float s = (float) MAX_IMAGE_SIDE / maxSide;
            Bitmap scaled = Bitmap.createScaledBitmap(bm, Math.max(1, (int) (w * s)),
                    Math.max(1, (int) (h * s)), true);
            if (scaled != bm) {
                bm.recycle();
            }
            bm = scaled;
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        bm.compress(Bitmap.CompressFormat.JPEG, 80, bos);
        bm.recycle();
        String b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        return "data:image/jpeg;base64," + b64;
    }

    /** 气泡里的缩略图，按目标宽度采样，避免大图爆内存 */
    public Bitmap thumb(int targetPx) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        int sample = 1;
        if (bounds.outWidth > 0) {
            while (bounds.outWidth / (sample * 2) >= targetPx) {
                sample *= 2;
            }
        }
        BitmapFactory.Options opt = new BitmapFactory.Options();
        opt.inSampleSize = sample;
        try {
            return BitmapFactory.decodeFile(path, opt);
        } catch (Exception e) {
            return null;
        }
    }

    public String label() {
        String sizeText = size <= 0 ? "" : " · " + human(size);
        return ("image".equals(kind) ? "📷 " : "📄 ") + name + sizeText;
    }

    public static String human(long b) {
        if (b < 1024) {
            return b + " B";
        }
        if (b < 1024 * 1024) {
            return String.format(java.util.Locale.US, "%.0f KB", b / 1024.0);
        }
        return String.format(java.util.Locale.US, "%.1f MB", b / (1024.0 * 1024.0));
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("kind", kind);
            o.put("name", name);
            o.put("path", path);
            o.put("size", size);
        } catch (Exception e) {
            // ignore
        }
        return o;
    }

    public static Attach fromJson(JSONObject o) {
        Attach a = new Attach();
        a.kind = o.optString("kind", "text");
        a.name = o.optString("name", "附件");
        a.path = o.optString("path", "");
        a.size = o.optLong("size", 0);
        return a;
    }
}
