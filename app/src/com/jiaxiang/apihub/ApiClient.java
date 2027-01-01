package com.jiaxiang.apihub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;

public class ApiClient {

    public interface StreamCallback {
        void onDelta(String text);

        void onDone(String full);

        void onError(String msg);
    }

    public interface ResultCallback {
        void onResult(String text);

        void onError(String msg);
    }

    public static String normalizeBase(String base) {
        String b = base == null ? "" : base.trim();
        while (b.endsWith("/")) {
            b = b.substring(0, b.length() - 1);
        }
        return b;
    }

    public static String chatUrl(String base) {
        String orig = normalizeBase(base);
        String low = orig.toLowerCase();
        if (low.endsWith("/chat/completions") || low.endsWith("/completions")) {
            return orig;
        }
        if (low.endsWith("/v1")) {
            return orig + "/chat/completions";
        }
        if (low.endsWith("/v1beta") || low.endsWith("/openai") || low.endsWith("/api")) {
            return orig + "/chat/completions";
        }
        return orig + "/v1/chat/completions";
    }

    public static String modelsUrl(String base) {
        String orig = normalizeBase(base);
        String low = orig.toLowerCase();
        if (low.endsWith("/models")) {
            return orig;
        }
        if (low.endsWith("/chat/completions") || low.endsWith("/completions")) {
            String cut = orig.substring(0, orig.lastIndexOf('/'));
            return cut + "/models";
        }
        if (low.endsWith("/v1")) {
            return orig + "/models";
        }
        return orig + "/v1/models";
    }

    private static HttpURLConnection open(String url, String key, String method, int connectTimeout, int readTimeout) throws Exception {
        URL u = new URL(url);
        HttpURLConnection conn = (HttpURLConnection) u.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(connectTimeout);
        conn.setReadTimeout(readTimeout);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        String k = key == null ? "" : key.trim();
        if (k.length() > 0) {
            conn.setRequestProperty("Authorization", "Bearer " + k);
        }
        return conn;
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

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        if (s.length() > max) {
            return s.substring(0, max) + "…";
        }
        return s;
    }

    public static String cutPublic(String s, int max) {
        return cut(s, max);
    }

    public static void chat(Store.Profile p, JSONArray messages, boolean stream, StreamCallback cb) {
        chat(p, messages, stream, null, cb);
    }

    /**
     * @param usageOut 可传长度 >= 3 的数组，回填 [prompt, completion, total]；站点没返回用量则保持 0
     */
    public static void chat(Store.Profile p, JSONArray messages, boolean stream, int[] usageOut, StreamCallback cb) {
        boolean wantUsage = stream;
        for (int attempt = 0; attempt < 2; attempt++) {
            String err = perform(p, messages, stream, wantUsage, usageOut, cb);
            if (err == null) {
                return;
            }
            if (attempt == 0 && (err.toLowerCase().contains("stream_options")
                    || err.toLowerCase().contains("include_usage"))) {
                // 部分老中转站不认 stream_options，去掉再试一次
                wantUsage = false;
                continue;
            }
            cb.onError(err);
            return;
        }
    }

    private static String perform(Store.Profile p, JSONArray messages, boolean stream, boolean withUsage,
                                  int[] usageOut, StreamCallback cb) {
        HttpURLConnection conn = null;
        try {
            JSONObject body = new JSONObject();
            body.put("model", p.model);
            body.put("messages", messages);
            body.put("stream", stream);
            if (messages.length() > 0) {
                body.put("temperature", 0.7);
            }
            if (withUsage) {
                JSONObject so = new JSONObject();
                so.put("include_usage", true);
                body.put("stream_options", so);
            }
            byte[] data = body.toString().getBytes("UTF-8");

            conn = open(chatUrl(p.baseUrl), p.key, "POST", 20000, 180000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Accept", stream ? "text/event-stream" : "application/json");
            OutputStream os = conn.getOutputStream();
            os.write(data);
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String err = readAll(conn.getErrorStream());
                return "HTTP " + code + (err.length() > 0 ? "\n" + err : "（无返回内容）");
            }

            if (!stream) {
                String text = readAll(conn.getInputStream());
                try {
                    JSONObject o = new JSONObject(text);
                    if (o.has("error")) {
                        return compactError(o);
                    }
                    readUsage(o, usageOut);
                    cb.onDone(pickContent(o));
                    return null;
                } catch (Exception pe) {
                    return "返回解析失败：\n" + cut(text, 300);
                }
            }

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder full = new StringBuilder();
            StringBuilder raw = new StringBuilder();
            String line;
            String streamErr = null;
            int guard = 0;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.length() == 0) {
                    continue;
                }
                if (line.startsWith("data:")) {
                    String payload = line.substring(5).trim();
                    if ("[DONE]".equals(payload)) {
                        break;
                    }
                    try {
                        JSONObject o = new JSONObject(payload);
                        if (o.has("error")) {
                            streamErr = compactError(o);
                            break;
                        }
                        readUsage(o, usageOut);
                        String piece = pickDelta(o);
                        if (piece.length() > 0) {
                            full.append(piece);
                            cb.onDelta(piece);
                        }
                    } catch (Exception e) {
                        // 忽略非 JSON 的 data 行
                    }
                } else {
                    raw.append(line).append("\n");
                }
                guard++;
                if (guard > 200000) {
                    break;
                }
            }
            br.close();

            if (streamErr != null) {
                return streamErr;
            }
            if (full.length() == 0 && raw.length() > 0) {
                // 部分中转站不认 stream，直接返回完整 JSON
                try {
                    JSONObject o = new JSONObject(raw.toString());
                    if (o.has("error")) {
                        return compactError(o);
                    }
                    readUsage(o, usageOut);
                    String content = pickContent(o);
                    if (content.length() > 0) {
                        cb.onDone(content);
                        return null;
                    }
                } catch (Exception e) {
                    // 落到下面
                }
            }
            cb.onDone(full.toString());
            return null;
        } catch (Exception e) {
            return friendly(e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static void readUsage(JSONObject o, int[] usageOut) {
        if (usageOut == null || usageOut.length < 3) {
            return;
        }
        JSONObject u = o.optJSONObject("usage");
        if (u == null) {
            return;
        }
        int pt = u.optInt("prompt_tokens", 0);
        int ct = u.optInt("completion_tokens", 0);
        int tt = u.optInt("total_tokens", 0);
        if (tt == 0) {
            tt = pt + ct;
        }
        if (tt > 0) {
            usageOut[0] = pt;
            usageOut[1] = ct;
            usageOut[2] = tt;
        }
    }

    private static String compactError(JSONObject o) {
        JSONObject err = o.optJSONObject("error");
        if (err != null) {
            String m = err.optString("message", "");
            String t = err.optString("type", "");
            if (m.length() > 0) {
                return "接口报错：" + m + (t.length() > 0 ? "（" + t + "）" : "");
            }
        }
        return cut(o.toString(), 300);
    }

    private static String pickDelta(JSONObject o) {
        JSONArray choices = o.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            return "";
        }
        JSONObject c = choices.optJSONObject(0);
        if (c == null) {
            return "";
        }
        JSONObject delta = c.optJSONObject("delta");
        if (delta != null) {
            String s = delta.optString("content", "");
            if (s.length() > 0) {
                return s;
            }
        }
        JSONObject msg = c.optJSONObject("message");
        if (msg != null) {
            return msg.optString("content", "");
        }
        return c.optString("text", "");
    }

    private static String pickContent(JSONObject o) {
        JSONArray choices = o.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            return "";
        }
        JSONObject c = choices.optJSONObject(0);
        if (c == null) {
            return "";
        }
        JSONObject msg = c.optJSONObject("message");
        if (msg != null) {
            String s = msg.optString("content", "");
            if (s.length() > 0) {
                return s;
            }
        }
        return c.optString("text", "");
    }

    // ================= 额度查询 =================

    public static class Quota {
        public boolean ok = false;
        public String text = "";
    }

    private static String rootOf(String base) {
        String s = normalizeBase(base);
        int i = s.indexOf("/v1");
        if (i > 0) {
            s = s.substring(0, i);
        }
        int j = s.indexOf("/chat/completions");
        if (j > 0) {
            s = s.substring(0, j);
        }
        return s;
    }

    private static JSONObject getJsonQuiet(String url, String key) {
        HttpURLConnection conn = null;
        try {
            conn = open(url, key, "GET", 10000, 15000);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                return null;
            }
            String text = readAll(conn.getInputStream());
            if (text.length() == 0 || text.charAt(0) != '{') {
                return null;
            }
            return new JSONObject(text);
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static double pickNum(JSONObject o, String[] keys) {
        for (int i = 0; i < keys.length; i++) {
            if (o.has(keys[i])) {
                double v = o.optDouble(keys[i], Double.MIN_VALUE);
                if (v != Double.MIN_VALUE) {
                    return v;
                }
            }
        }
        return Double.MIN_VALUE;
    }

    private static String money(double v) {
        if (v >= 100) {
            return String.format(java.util.Locale.US, "%.0f", v);
        }
        if (v >= 1) {
            return String.format(java.util.Locale.US, "%.2f", v);
        }
        return String.format(java.util.Locale.US, "%.3f", v);
    }

    public static Quota queryQuota(Store.Profile p) {
        Quota q = new Quota();
        String base = normalizeBase(p.baseUrl);
        String root = rootOf(p.baseUrl);

        String[] subUrls = new String[]{base + "/dashboard/billing/subscription",
                root + "/v1/dashboard/billing/subscription",
                root + "/dashboard/billing/subscription"};

        JSONObject sub = null;
        for (int i = 0; i < subUrls.length && sub == null; i++) {
            sub = getJsonQuiet(subUrls[i], p.key);
        }

        if (sub == null) {
            q.text = "这个站没有开放额度查询接口（中转站常见）。\n\n可以登录后台看：\n"
                    + root + "/panel\n" + root + "/dashboard\n（也可能在 /console 里）\n\n"
                    + "若后台也没有，直接问站长：这条 Key 还剩多少额度。";
            return q;
        }

        double limit = pickNum(sub, new String[]{"hard_limit_usd", "system_hard_limit_usd", "soft_limit_usd"});
        double quota = pickNum(sub, new String[]{"quota", "remain_quota", "balance", "total_available", "credit"});

        double used = Double.MIN_VALUE;
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(new java.util.Date());
        String from = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(new java.util.Date(System.currentTimeMillis() - 100L * 24 * 3600 * 1000));
        String[] usageUrls = new String[]{
                base + "/dashboard/billing/usage?start_date=" + from + "&end_date=" + today,
                root + "/v1/dashboard/billing/usage?start_date=" + from + "&end_date=" + today,
                root + "/dashboard/billing/usage?start_date=" + from + "&end_date=" + today};
        for (int i = 0; i < usageUrls.length && used == Double.MIN_VALUE; i++) {
            JSONObject u = getJsonQuiet(usageUrls[i], p.key);
            if (u != null) {
                used = pickNum(u, new String[]{"total_usage", "used_quota", "usage"});
            }
        }
        double usedUsd = used == Double.MIN_VALUE ? Double.MIN_VALUE : used / 100.0;

        StringBuilder sb = new StringBuilder();
        if (limit != Double.MIN_VALUE && usedUsd != Double.MIN_VALUE) {
            double left = limit - usedUsd;
            if (left >= -0.01) {
                sb.append("剩余 ≈ $").append(money(left))
                        .append("\n总额 $").append(money(limit))
                        .append("　已用 $").append(money(usedUsd));
            } else {
                sb.append("站点返回：可用 $").append(money(limit))
                        .append("\n近 100 天已用 $").append(money(usedUsd));
            }
            q.ok = true;
        } else if (limit != Double.MIN_VALUE) {
            sb.append("剩余 ≈ $").append(money(limit));
            q.ok = true;
        } else if (quota != Double.MIN_VALUE) {
            sb.append("剩余额度 ").append(money(quota));
            q.ok = true;
        } else if (usedUsd != Double.MIN_VALUE) {
            sb.append("近 100 天已用 $").append(money(usedUsd));
            q.ok = true;
        }

        if (!q.ok) {
            sb.append("接口有返回，但没识别出额度字段：\n").append(cut(sub.toString(), 200));
        }
        q.text = sb.toString();
        return q;
    }

    // ================= 模型列表 =================

    public static ArrayList<String> listModels(Store.Profile p) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = open(modelsUrl(p.baseUrl), p.key, "GET", 15000, 30000);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String err = readAll(conn.getErrorStream());
                throw new Exception("HTTP " + code + (err.length() > 0 ? "\n" + cut(err, 200) : ""));
            }
            String text = readAll(conn.getInputStream());
            JSONObject o = new JSONObject(text);
            JSONArray arr = o.optJSONArray("data");
            if (arr == null) {
                arr = o.optJSONArray("models");
            }
            if (arr == null) {
                throw new Exception("返回里没有模型列表：\n" + cut(text, 200));
            }
            ArrayList<String> ids = new ArrayList<String>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.optJSONObject(i);
                if (m == null) {
                    continue;
                }
                String id = m.optString("id", "");
                if (id.length() == 0) {
                    id = m.optString("name", "");
                }
                if (id.length() > 0 && !ids.contains(id)) {
                    ids.add(id);
                }
            }
            Collections.sort(ids);
            if (ids.isEmpty()) {
                throw new Exception("模型列表是空的");
            }
            return ids;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public static void test(final Store.Profile p, final ResultCallback cb) {
        try {
            ArrayList<String> models = listModels(p);
            cb.onResult("连接正常，可用模型 " + models.size() + " 个\n例如：" + cut(models.get(0), 60));
            return;
        } catch (Exception e) {
            // 没有 /models 的站，退回聊天接口试探
        }
        JSONArray msgs = new JSONArray();
        try {
            JSONObject m = new JSONObject();
            m.put("role", "user");
            m.put("content", "ping");
            msgs.put(m);
        } catch (Exception e) {
            // ignore
        }
        chat(p, msgs, false, new StreamCallback() {
            public void onDelta(String text) {
            }

            public void onDone(String full) {
                cb.onResult("连接正常，模型 " + p.model + " 已响应");
            }

            public void onError(String msg) {
                cb.onError(msg);
            }
        });
    }

    public static String friendly(Exception e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        String low = m.toLowerCase();
        if (low.contains("unable to resolve host") || low.contains("unknownhost")) {
            return "域名解析失败，检查接口地址是否写错：\n" + m;
        }
        if (low.contains("failed to connect") || low.contains("econnrefused") || low.contains("connection refused")) {
            return "连不上服务器，地址或端口可能不对：\n" + m;
        }
        if (low.contains("timeout") || low.contains("timed out")) {
            return "请求超时，网络慢或服务端无响应：\n" + m;
        }
        if (low.contains("ssl") || low.contains("certificate") || low.contains("trust")) {
            return "证书校验失败，可能是中转站证书异常：\n" + m;
        }
        if (low.contains("cleartext")) {
            return "系统拦截了 http 明文请求：\n" + m;
        }
        return m;
    }
}
