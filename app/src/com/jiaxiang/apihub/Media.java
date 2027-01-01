package com.jiaxiang.apihub;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 除了纯文本，把 Key 背后模型的其他能力也用起来：
 * - 生图：POST /v1/images/generations，支持 b64_json 与 url 两种返回
 * - 语音：POST /v1/audio/speech，返回 mp3 二进制
 * - 从对话回复里认出图片（markdown 图片、裸图片 URL、data:image base64）并单独渲染
 */
public class Media {

    // ---------- 地址归一化 ----------

    public static String imagesUrl(String base) {
        String b = ApiClient.normalizeBase(base);
        String low = b.toLowerCase();
        if (low.endsWith("/images/generations")) {
            return b;
        }
        if (low.endsWith("/chat/completions") || low.endsWith("/completions") || low.endsWith("/models")) {
            b = b.substring(0, b.lastIndexOf('/'));
            low = b.toLowerCase();
        }
        if (low.endsWith("/v1") || low.endsWith("/v1beta") || low.endsWith("/openai") || low.endsWith("/api")) {
            return b + "/images/generations";
        }
        return b + "/v1/images/generations";
    }

    public static String speechUrl(String base) {
        String b = ApiClient.normalizeBase(base);
        String low = b.toLowerCase();
        if (low.endsWith("/audio/speech")) {
            return b;
        }
        if (low.endsWith("/chat/completions") || low.endsWith("/completions") || low.endsWith("/models")) {
            b = b.substring(0, b.lastIndexOf('/'));
            low = b.toLowerCase();
        }
        if (low.endsWith("/v1") || low.endsWith("/v1beta") || low.endsWith("/openai") || low.endsWith("/api")) {
            return b + "/audio/speech";
        }
        return b + "/v1/audio/speech";
    }

    private static HttpURLConnection open(String url, String key, int connectMs, int readMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        c.setDoOutput(true);
        String k = key == null ? "" : key.trim();
        if (k.length() > 0) {
            c.setRequestProperty("Authorization", "Bearer " + k);
        }
        return c;
    }

    private static String readAll(InputStream in) {
        if (in == null) {
            return "";
        }
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    // ---------- 生图 ----------

    public static class Gen {
        public String b64 = "";
        public String url = "";
        public byte[] bytes;
        public String note = "";
    }

    public static Gen generate(Store.Profile p, String prompt) throws Exception {
        String[] sizes = new String[]{"1024x1024", null};
        String[] fmts = new String[]{"b64_json", "url"};
        String lastErr = null;
        for (int f = 0; f < fmts.length; f++) {
            for (int s = 0; s < sizes.length; s++) {
                try {
                    return one(p, prompt, sizes[s], fmts[f]);
                } catch (Exception e) {
                    lastErr = e.getMessage();
                }
            }
        }
        throw new Exception(lastErr == null ? "生图接口没返回图片" : lastErr);
    }

    private static Gen one(Store.Profile p, String prompt, String size, String fmt) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", p.model);
        body.put("prompt", prompt);
        body.put("n", 1);
        if (size != null) {
            body.put("size", size);
        }
        body.put("response_format", fmt);

        HttpURLConnection c = open(imagesUrl(p.baseUrl), p.key, 20000, 180000);
        OutputStream os = c.getOutputStream();
        os.write(body.toString().getBytes("UTF-8"));
        os.close();

        int code = c.getResponseCode();
        String resp = readAll(code >= 400 ? c.getErrorStream() : c.getInputStream());
        if (code >= 400) {
            throw new Exception("HTTP " + code + " · " + ApiClient.cutPublic(resp, 240));
        }

        Gen g = new Gen();
        try {
            JSONObject o = new JSONObject(resp);
            JSONArray data = o.optJSONArray("data");
            if (data != null && data.length() > 0) {
                JSONObject it = data.optJSONObject(0);
                if (it != null) {
                    g.b64 = it.optString("b64_json", "");
                    g.url = it.optString("url", "");
                }
            }
            if (g.b64.length() == 0 && g.url.length() == 0) {
                JSONArray imgs = o.optJSONArray("images");
                if (imgs != null && imgs.length() > 0) {
                    JSONObject it = imgs.optJSONObject(0);
                    if (it != null) {
                        g.url = it.optString("url", "");
                        g.b64 = it.optString("b64_json", "");
                    }
                }
            }
        } catch (Exception e) {
            throw new Exception("返回不是 JSON：" + ApiClient.cutPublic(resp, 200));
        }

        if (g.b64.length() == 0 && g.url.length() == 0) {
            throw new Exception("接口没返回图片：" + ApiClient.cutPublic(resp, 200));
        }
        if (g.b64.length() > 0) {
            byte[] raw = Base64.decode(g.b64, Base64.DEFAULT);
            Bitmap bm = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (bm == null) {
                throw new Exception("base64 图片解码失败");
            }
            g.bytes = toPng(bm);
            bm.recycle();
            g.note = "base64 返回";
        } else {
            g.bytes = downloadBytes(g.url);
            g.note = "URL 返回，已下载";
        }
        return g;
    }

    private static byte[] toPng(Bitmap bm) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        bm.compress(Bitmap.CompressFormat.PNG, 100, bos);
        return bos.toByteArray();
    }

    // ---------- 语音合成 ----------

    public static String pickTtsModel(String model) {
        String low = model == null ? "" : model.toLowerCase();
        if (low.contains("tts") || low.contains("audio") || low.contains("speech") || low.contains("voice")) {
            return model;
        }
        return "tts-1";
    }

    public static byte[] speak(Store.Profile p, String text, String voice) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", pickTtsModel(p.model));
        body.put("input", text);
        body.put("voice", voice);

        HttpURLConnection c = open(speechUrl(p.baseUrl), p.key, 20000, 120000);
        OutputStream os = c.getOutputStream();
        os.write(body.toString().getBytes("UTF-8"));
        os.close();

        int code = c.getResponseCode();
        if (code >= 400) {
            throw new Exception("HTTP " + code + " · " + ApiClient.cutPublic(readAll(c.getErrorStream()), 240));
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        InputStream in = c.getInputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        in.close();
        byte[] data = bos.toByteArray();
        if (data.length < 512) {
            String s = new String(data, "UTF-8");
            if (s.trim().startsWith("{")) {
                throw new Exception("接口没返回音频：" + ApiClient.cutPublic(s, 200));
            }
        }
        return data;
    }

    // ---------- 图片解码 ----------

    public static Bitmap decodeDataUrl(String s) {
        byte[] raw = dataUrlBytes(s);
        if (raw == null) {
            return null;
        }
        return BitmapFactory.decodeByteArray(raw, 0, raw.length);
    }

    public static byte[] dataUrlBytes(String s) {
        int comma = s.indexOf(',');
        if (comma < 0) {
            return null;
        }
        try {
            return Base64.decode(s.substring(comma + 1).replaceAll("\\s", ""), Base64.DEFAULT);
        } catch (Exception e) {
            return null;
        }
    }

    public static byte[] downloadBytes(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) key-quick-config");
        int code = c.getResponseCode();
        if (code >= 400) {
            throw new Exception("下载图片失败：HTTP " + code);
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        InputStream in = c.getInputStream();
        byte[] buf = new byte[8192];
        int n;
        long total = 0;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
            total += n;
            if (total > 30L * 1024 * 1024) {
                break;
            }
        }
        in.close();
        return bos.toByteArray();
    }

    public static Bitmap decodeBytes(byte[] raw, int maxSide) {
        if (raw == null || raw.length == 0) {
            return null;
        }
        BitmapFactory.Options b = new BitmapFactory.Options();
        b.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(raw, 0, raw.length, b);
        int sample = 1;
        while (b.outWidth / (sample * 2) > maxSide || b.outHeight / (sample * 2) > maxSide) {
            sample *= 2;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        return BitmapFactory.decodeByteArray(raw, 0, raw.length, o);
    }

    // ---------- 从回复里认出图片 ----------

    public static class Split {
        public String text = "";
        public ArrayList<String> images = new ArrayList<String>();
    }

    public static Split split(String s) {
        Split sp = new Split();
        if (s == null) {
            return sp;
        }
        String t = s;

        Matcher m = Pattern.compile("!\\[[^\\]]*\\]\\((https?://[^)\\s]+)\\)").matcher(t);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            sp.images.add(m.group(1).replaceAll("\\s", ""));
            m.appendReplacement(sb, "");
        }
        m.appendTail(sb);
        t = sb.toString();

        Matcher d = Pattern.compile("data:image/[a-zA-Z+]+;base64,[A-Za-z0-9+/=\\s]{200,}").matcher(t);
        sb = new StringBuffer();
        while (d.find()) {
            sp.images.add(d.group().replaceAll("\\s", ""));
            d.appendReplacement(sb, "");
        }
        d.appendTail(sb);
        t = sb.toString();

        Matcher u = Pattern.compile("(?m)^\\s*(https?://\\S+\\.(?:png|jpg|jpeg|webp|gif))\\s*$").matcher(t);
        sb = new StringBuffer();
        while (u.find()) {
            sp.images.add(u.group(1));
            u.appendReplacement(sb, "");
        }
        u.appendTail(sb);
        t = sb.toString();

        t = t.replaceAll("\\n{3,}", "\n\n");
        sp.text = t.trim();
        return sp;
    }
}
