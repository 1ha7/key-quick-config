package com.jiaxiang.apihub;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 用 GitHub 私有 Gist 做跨机同步（用户自己的 GitHub 账号，App 不接触任何服务器） */
public class CloudSync {

    public static final String FILE_NAME = "key快捷配置-backup.json";

    /** 便于本地联调；正式打包保持 api.github.com */
    public static String API = "https://api.github.com";

    private static HttpURLConnection open(String url, String token, String method) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("Authorization", "token " + token.trim());
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "key-kuaijiepeizhi");
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        return conn;
    }

    private static String read(InputStream in) {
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

    /**
     * 上传：新建一个私有 Gist（旧的删掉），返回新的 gist id。
     * 不用 PATCH：安卓的 HttpURLConnection 默认不允许 PATCH，会抛 ProtocolException。
     */
    public static String push(String token, String oldGistId, String content, String desc) throws Exception {
        if (token == null || token.trim().length() == 0) {
            throw new Exception("先填 GitHub Token（需要 gist 权限）");
        }
        JSONObject files = new JSONObject();
        JSONObject file = new JSONObject();
        file.put("content", content);
        files.put(FILE_NAME, file);

        JSONObject body = new JSONObject();
        body.put("description", desc == null ? "key快捷配置 备份" : desc);
        body.put("public", false);
        body.put("files", files);

        HttpURLConnection conn = open(API + "/gists", token, "POST");
        conn.setDoOutput(true);
        OutputStream os = conn.getOutputStream();
        os.write(body.toString().getBytes("UTF-8"));
        os.flush();
        os.close();

        int code = conn.getResponseCode();
        String resp = read(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
        conn.disconnect();

        if (code == 401) {
            throw new Exception("Token 无效或已过期（401）。重新生成一个，勾选 gist 权限");
        }
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code + "\n" + ApiClient.cutPublic(resp, 200));
        }

        String newId = new JSONObject(resp).optString("id", "");
        if (newId.length() == 0) {
            throw new Exception("创建成功但没拿到 Gist ID");
        }
        if (oldGistId != null && oldGistId.length() > 0 && !oldGistId.equals(newId)) {
            delete(token, oldGistId);
        }
        return newId;
    }

    private static void delete(String token, String gistId) {
        try {
            HttpURLConnection conn = open(API + "/gists/" + gistId, token, "DELETE");
            conn.getResponseCode();
            conn.disconnect();
        } catch (Exception e) {
            // 删不掉不影响同步
        }
    }

    /** 在自己账号下找带备份文件的 Gist（换机只记得 token 时用） */
    public static String discover(String token) throws Exception {
        if (token == null || token.trim().length() == 0) {
            return "";
        }
        HttpURLConnection conn = open(API + "/gists?per_page=100", token, "GET");
        int code = conn.getResponseCode();
        String resp = read(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
        conn.disconnect();

        if (code == 401) {
            throw new Exception("Token 无效或已过期（401）");
        }
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code + "\n" + ApiClient.cutPublic(resp, 160));
        }
        JSONArray arr = new JSONArray(resp);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject g = arr.optJSONObject(i);
            if (g == null) {
                continue;
            }
            JSONObject files = g.optJSONObject("files");
            if (files != null && files.has(FILE_NAME)) {
                String id = g.optString("id", "");
                if (id.length() > 0) {
                    return id;
                }
            }
        }
        return "";
    }

    /** 下载：gistId 为空或失效时，自动在自己账号下找备份 */
    public static String pull(String token, String gistId) throws Exception {
        if (token == null || token.trim().length() == 0) {
            throw new Exception("先填 GitHub Token");
        }
        String id = gistId == null ? "" : gistId.trim();
        if (id.length() == 0) {
            id = discover(token);
            if (id.length() == 0) {
                throw new Exception("你的 GitHub 账号下没找到备份，先在原手机点「上传备份」");
            }
        }

        HttpURLConnection conn = open(API + "/gists/" + id, token, "GET");
        int code = conn.getResponseCode();
        String resp = read(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
        conn.disconnect();

        if (code == 404) {
            String found = discover(token);
            if (found.length() > 0 && !found.equals(id)) {
                return pull(token, found);
            }
            throw new Exception("找不到备份（404），先在原手机点「上传备份」");
        }
        if (code == 401) {
            throw new Exception("Token 无效或已过期（401）");
        }
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code + "\n" + ApiClient.cutPublic(resp, 200));
        }

        JSONObject o = new JSONObject(resp);
        JSONObject filesObj = o.optJSONObject("files");
        if (filesObj == null) {
            throw new Exception("Gist 里没有文件");
        }
        JSONObject f = filesObj.optJSONObject(FILE_NAME);
        if (f == null) {
            java.util.Iterator<String> it = filesObj.keys();
            if (it.hasNext()) {
                f = filesObj.optJSONObject(it.next());
            }
        }
        if (f == null) {
            throw new Exception("备份文件不在这个 Gist 里");
        }
        if (f.optBoolean("truncated", false)) {
            throw new Exception("备份太大被截断，改用「迁移码」");
        }
        String content = f.optString("content", "");
        if (content.length() == 0) {
            throw new Exception("备份内容是空的");
        }
        return content;
    }
}
