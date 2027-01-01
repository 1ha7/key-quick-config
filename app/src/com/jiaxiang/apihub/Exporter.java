package com.jiaxiang.apihub;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 把模型回复落成任意扩展名的文件（txt/md/html/json/py/java/sql/sh/bat/apk/exe…）。
 *
 * 说明（不糊弄）：聊天接口返回的一定是文本。存成 .apk/.exe 这类二进制格式时，
 * 只有当内容是 base64 时才会真正解码成二进制；否则存下来的是文本文件，
 * 能打开看但不能安装/运行——这一点会在保存后如实提示。
 */
public class Exporter {

    public static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) {
            base = c.getFilesDir();
        }
        File d = new File(base, "exports");
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    public static Uri uriOf(File f) {
        return AttachProvider.exportUri(f.getName());
    }

    public static boolean isBinaryExt(String name) {
        String n = name == null ? "" : name.toLowerCase();
        return n.endsWith(".apk") || n.endsWith(".exe") || n.endsWith(".dex")
                || n.endsWith(".so") || n.endsWith(".jar") || n.endsWith(".zip")
                || n.endsWith(".bin") || n.endsWith(".png") || n.endsWith(".jpg")
                || n.endsWith(".pdf") || n.endsWith(".mp3") || n.endsWith(".mp4");
    }

    /** 去掉 ```lang ... ``` 包起来的代码围栏 */
    public static String stripFence(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        if (!t.startsWith("```")) {
            return s;
        }
        int firstBreak = t.indexOf('\n');
        if (firstBreak < 0) {
            return s;
        }
        String body = t.substring(firstBreak + 1);
        int close = body.lastIndexOf("```");
        if (close >= 0) {
            body = body.substring(0, close);
        }
        return body;
    }

    public static boolean looksBase64(String s) {
        String t = stripFence(s).replaceAll("\\s", "");
        if (t.length() < 64 || t.length() % 4 != 0) {
            return false;
        }
        return t.matches("[A-Za-z0-9+/=]+");
    }

    public static String safeName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.length() == 0) {
            n = "reply.txt";
        }
        n = n.replaceAll("[\\\\/:*?\"<>|]", "_");
        return n;
    }

    /** 保存结果：文件 + 是否真的二进制 + 说明 */
    public static class Result {
        public File file;
        public boolean binary;
        public String note;
    }

    public static Result save(Context c, String fileName, String content) throws Exception {
        String name = safeName(fileName);
        File f = new File(dir(c), name);
        Result r = new Result();
        r.file = f;

        String body = stripFence(content);
        boolean wantBinary = isBinaryExt(name);
        boolean canBinary = wantBinary && looksBase64(content);

        byte[] data;
        if (canBinary) {
            data = Base64.decode(body.replaceAll("\\s", ""), Base64.DEFAULT);
            r.binary = true;
        } else {
            data = body.getBytes("UTF-8");
            r.binary = false;
        }

        FileOutputStream out = new FileOutputStream(f);
        out.write(data);
        out.close();

        if (!wantBinary) {
            r.note = "已保存（文本，UTF-8）";
        } else if (r.binary) {
            String head = "";
            if (data.length > 1 && data[0] == 'P' && data[1] == 'K') {
                head = "，文件头是 PK";
            }
            r.note = "已按 base64 解码成真二进制" + head;
        } else {
            r.note = "注意：保存的是文本内容（模型返回的不是 base64），"
                    + "所以这个文件能打开查看，但不能直接安装/运行。真要可运行的文件，"
                    + "得让它返回源码后自己编译，或让它返回 base64 二进制。";
        }
        if (c != null && f.length() == 0) {
            r.note = r.note + "（内容为空）";
        }
        return r;
    }

    public static void share(Context c, File f) {
        try {
            Intent it = new Intent(Intent.ACTION_SEND);
            it.setType("application/octet-stream");
            it.putExtra(Intent.EXTRA_STREAM, uriOf(f));
            it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(Intent.createChooser(it, "分享文件"));
        } catch (Exception e) {
            android.widget.Toast.makeText(c, "分享失败：" + e.getMessage(), android.widget.Toast.LENGTH_LONG).show();
        }
    }
}
