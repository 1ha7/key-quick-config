package com.jiaxiang.apihub;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class Store {

    private static final String META = "apihub_meta";
    private static final String LEGACY = "apihub_store";
    private static final String DEFAULT_ID = "default";

    private static final String K_LIST = "profiles";
    private static final String K_CUR = "current";
    private static final String K_CHAT = "chat_";

    // ================= 账号 =================

    private static SharedPreferences meta(Context c) {
        return c.getSharedPreferences(META, Context.MODE_PRIVATE);
    }

    public static ArrayList<JSONObject> accounts(Context c) {
        ArrayList<JSONObject> list = new ArrayList<JSONObject>();
        String raw = meta(c).getString("accounts", "");
        if (raw != null && raw.length() > 0) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    list.add(arr.getJSONObject(i));
                }
            } catch (Exception e) {
                // ignore
            }
        }
        if (list.isEmpty()) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", DEFAULT_ID);
                o.put("name", "我的账号");
                o.put("pass", "");
            } catch (Exception e) {
                // ignore
            }
            list.add(o);
            saveAccounts(c, list);
            meta(c).edit().putString("current", DEFAULT_ID).apply();
        }
        return list;
    }

    private static void saveAccounts(Context c, ArrayList<JSONObject> list) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < list.size(); i++) {
            arr.put(list.get(i));
        }
        meta(c).edit().putString("accounts", arr.toString()).apply();
    }

    public static String currentAccountId(Context c) {
        ArrayList<JSONObject> list = accounts(c);
        String id = meta(c).getString("current", DEFAULT_ID);
        boolean ok = false;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).optString("id", ""))) {
                ok = true;
            }
        }
        if (!ok) {
            id = list.get(0).optString("id", DEFAULT_ID);
            meta(c).edit().putString("current", id).apply();
        }
        return id;
    }

    public static String currentAccountName(Context c) {
        ArrayList<JSONObject> list = accounts(c);
        String id = currentAccountId(c);
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).optString("id", ""))) {
                return list.get(i).optString("name", "我的账号");
            }
        }
        return "我的账号";
    }

    public static JSONObject accountById(Context c, String id) {
        ArrayList<JSONObject> list = accounts(c);
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).optString("id", ""))) {
                return list.get(i);
            }
        }
        return null;
    }

    public static String createAccount(Context c, String name, String pass) {
        String id = "u" + UUID.randomUUID().toString().substring(0, 8);
        ArrayList<JSONObject> list = accounts(c);
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("pass", hash(pass, id));
        } catch (Exception e) {
            // ignore
        }
        list.add(o);
        saveAccounts(c, list);
        return id;
    }

    public static void switchAccount(Context c, String id) {
        meta(c).edit().putString("current", id).apply();
    }

    public static void renameAccount(Context c, String id, String name) {
        ArrayList<JSONObject> list = accounts(c);
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.get(i).optString("id", ""))) {
                try {
                    list.get(i).put("name", name);
                } catch (Exception e) {
                    // ignore
                }
            }
        }
        saveAccounts(c, list);
    }

    public static boolean deleteAccount(Context c, String id) {
        ArrayList<JSONObject> list = accounts(c);
        if (list.size() <= 1) {
            return false;
        }
        ArrayList<JSONObject> next = new ArrayList<JSONObject>();
        for (int i = 0; i < list.size(); i++) {
            if (!id.equals(list.get(i).optString("id", ""))) {
                next.add(list.get(i));
            }
        }
        saveAccounts(c, next);
        c.getSharedPreferences(prefName(id), Context.MODE_PRIVATE).edit().clear().apply();
        if (currentAccountId(c).equals(id)) {
            switchAccount(c, next.get(0).optString("id", DEFAULT_ID));
        }
        return true;
    }

    public static boolean checkPass(Context c, String id, String pass) {
        JSONObject o = accountById(c, id);
        if (o == null) {
            return false;
        }
        String saved = o.optString("pass", "");
        if (saved.length() == 0) {
            return true;
        }
        return saved.equals(hash(pass, id));
    }

    public static boolean hasPass(Context c, String id) {
        JSONObject o = accountById(c, id);
        return o != null && o.optString("pass", "").length() > 0;
    }

    private static String hash(String pass, String id) {
        if (pass == null || pass.length() == 0) {
            return "";
        }
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((pass + "|" + id).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < d.length; i++) {
                sb.append(Integer.toHexString((d[i] & 0xff) + 0x100).substring(1));
            }
            return sb.toString();
        } catch (Exception e) {
            return pass;
        }
    }

    private static String prefName(String accountId) {
        if (accountId == null || accountId.length() == 0 || DEFAULT_ID.equals(accountId)) {
            return LEGACY;
        }
        return "apihub_u_" + accountId;
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(prefName(currentAccountId(c)), Context.MODE_PRIVATE);
    }

    // ================= 配置 =================

    public static class Profile {
        public String id = "";
        public String name = "新配置";
        public String baseUrl = "https://api.deepseek.com";
        public String key = "";
        public String model = "deepseek-chat";
        public String system = "";
        public String portal = "";
        public String portalUser = "";
        public String portalPass = "";
        public boolean stream = true;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("name", name);
                o.put("baseUrl", baseUrl);
                o.put("key", key);
                o.put("model", model);
                o.put("system", system);
                o.put("portal", portal);
                o.put("portalUser", portalUser);
                o.put("portalPass", portalPass);
                o.put("stream", stream);
            } catch (Exception e) {
                // ignore
            }
            return o;
        }

        public static Profile fromJson(JSONObject o) {
            Profile p = new Profile();
            p.id = o.optString("id", "");
            p.name = o.optString("name", "配置");
            p.baseUrl = o.optString("baseUrl", "");
            p.key = o.optString("key", "");
            p.model = o.optString("model", "");
            p.system = o.optString("system", "");
            p.portal = o.optString("portal", "");
            p.portalUser = o.optString("portalUser", "");
            p.portalPass = o.optString("portalPass", "");
            p.stream = o.optBoolean("stream", true);
            if (p.id.length() == 0) {
                p.id = UUID.randomUUID().toString();
            }
            return p;
        }

        public String portalUrl() {
            String custom = portal == null ? "" : portal.trim();
            if (custom.length() > 0) {
                if (!custom.startsWith("http://") && !custom.startsWith("https://")) {
                    custom = "https://" + custom;
                }
                return custom;
            }
            String b = baseUrl == null ? "" : baseUrl.trim();
            if (b.length() == 0) {
                return "";
            }
            int i = b.indexOf("/v1");
            if (i > 0) {
                b = b.substring(0, i);
            }
            int j = b.indexOf("/chat/completions");
            if (j > 0) {
                b = b.substring(0, j);
            }
            while (b.endsWith("/")) {
                b = b.substring(0, b.length() - 1);
            }
            return b;
        }

        public String host() {
            String b = baseUrl == null ? "" : baseUrl.trim();
            b = b.replace("https://", "").replace("http://", "");
            int i = b.indexOf('/');
            if (i > 0) {
                b = b.substring(0, i);
            }
            return b;
        }
    }

    public static ArrayList<Profile> load(Context c) {
        ArrayList<Profile> list = new ArrayList<Profile>();
        String raw = sp(c).getString(K_LIST, "");
        if (raw != null && raw.length() > 0) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    list.add(Profile.fromJson(arr.getJSONObject(i)));
                }
            } catch (Exception e) {
                // ignore
            }
        }
        return list;
    }

    public static void save(Context c, ArrayList<Profile> list) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < list.size(); i++) {
            arr.put(list.get(i).toJson());
        }
        sp(c).edit().putString(K_LIST, arr.toString()).apply();
    }

    public static String currentId(Context c) {
        return sp(c).getString(K_CUR, "");
    }

    public static void setCurrentId(Context c, String id) {
        sp(c).edit().putString(K_CUR, id).apply();
    }

    public static Profile find(Context c, String id) {
        ArrayList<Profile> list = load(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                return list.get(i);
            }
        }
        return null;
    }

    public static Profile current(Context c) {
        ArrayList<Profile> list = load(c);
        if (list.isEmpty()) {
            return null;
        }
        String id = currentId(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                return list.get(i);
            }
        }
        return list.get(0);
    }

    public static void upsert(Context c, Profile p) {
        ArrayList<Profile> list = load(c);
        boolean hit = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(p.id)) {
                list.set(i, p);
                hit = true;
            }
        }
        if (!hit) {
            list.add(p);
        }
        save(c, list);
        if (list.size() == 1) {
            setCurrentId(c, p.id);
        }
    }

    public static void remove(Context c, String id) {
        ArrayList<Profile> list = load(c);
        ArrayList<Profile> next = new ArrayList<Profile>();
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).id.equals(id)) {
                next.add(list.get(i));
            }
        }
        save(c, next);
        if (currentId(c).equals(id)) {
            setCurrentId(c, next.isEmpty() ? "" : next.get(0).id);
        }
        sp(c).edit().remove(K_CHAT + id).apply();
    }

    public static JSONArray loadChat(Context c, String id) {
        JSONArray arr = new JSONArray();
        String raw = sp(c).getString(K_CHAT + id, "");
        if (raw != null && raw.length() > 0) {
            try {
                arr = new JSONArray(raw);
            } catch (Exception e) {
                arr = new JSONArray();
            }
        }
        return arr;
    }

    public static void saveChat(Context c, String id, JSONArray arr) {
        sp(c).edit().putString(K_CHAT + id, arr.toString()).apply();
    }

    public static void clearChat(Context c, String id) {
        sp(c).edit().remove(K_CHAT + id).apply();
    }

    // ================= 本机累计用量 =================

    public static int[] getUsage(Context c, String id) {
        int[] u = new int[]{0, 0, 0, 0};
        String raw = sp(c).getString("usage_" + id, "");
        if (raw != null && raw.length() > 0) {
            String[] p = raw.split("\\|");
            for (int i = 0; i < p.length && i < 4; i++) {
                try {
                    u[i] = Integer.parseInt(p[i].trim());
                } catch (Exception e) {
                    u[i] = 0;
                }
            }
        }
        return u;
    }

    public static void addUsage(Context c, String id, int pt, int ct, int tt) {
        int[] u = getUsage(c, id);
        String v = (u[0] + pt) + "|" + (u[1] + ct) + "|" + (u[2] + tt) + "|" + (u[3] + 1);
        sp(c).edit().putString("usage_" + id, v).apply();
    }

    public static void clearUsage(Context c, String id) {
        sp(c).edit().remove("usage_" + id).apply();
    }

    public static int[] totalUsage(Context c, ArrayList<Profile> list) {
        int[] t = new int[]{0, 0, 0, 0};
        for (int i = 0; i < list.size(); i++) {
            int[] u = getUsage(c, list.get(i).id);
            for (int k = 0; k < 4; k++) {
                t[k] += u[k];
            }
        }
        return t;
    }

    public static String fmtNum(int n) {
        return String.format(java.util.Locale.US, "%,d", n);
    }

    public static void saveQuota(Context c, String id, String text) {
        long t = System.currentTimeMillis();
        sp(c).edit().putString("quota_" + id, text + "\n@" + t).apply();
    }

    public static String quotaLine(Context c, String id) {
        String raw = sp(c).getString("quota_" + id, "");
        if (raw == null || raw.length() == 0) {
            return "";
        }
        int at = raw.lastIndexOf("\n@");
        String body = raw;
        long t = 0;
        if (at > 0) {
            body = raw.substring(0, at);
            try {
                t = Long.parseLong(raw.substring(at + 2).trim());
            } catch (Exception e) {
                t = 0;
            }
        }
        body = body.replace("\n", "  ").trim();
        String time = "";
        if (t > 0) {
            time = new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US)
                    .format(new java.util.Date(t));
        }
        return body + (time.length() > 0 ? "（" + time + "）" : "");
    }

    // ================= 备份 / 迁移 =================

    /** 导出当前账号数据（不含同步 token、不含对话记录） */
    public static JSONObject exportAll(Context c) {
        JSONObject out = new JSONObject();
        try {
            JSONObject data = new JSONObject();
            Map<String, ?> all = sp(c).getAll();
            Iterator<? extends Map.Entry<String, ?>> it = all.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, ?> e = it.next();
                String k = e.getKey();
                if (k.startsWith("sync_") || k.startsWith("chat_")) {
                    continue;
                }
                Object v = e.getValue();
                if (v instanceof String) {
                    data.put(k, (String) v);
                }
            }
            out.put("app", "key快捷配置");
            out.put("ver", 2);
            out.put("account", currentAccountName(c));
            out.put("time", System.currentTimeMillis());
            out.put("data", data);
        } catch (Exception e) {
            // ignore
        }
        return out;
    }

    public static String exportCode(Context c) {
        try {
            byte[] b = exportAll(c).toString().getBytes("UTF-8");
            String b64 = android.util.Base64.encodeToString(b,
                    android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
            return "KQC1:" + b64;
        } catch (Exception e) {
            return "";
        }
    }

    /** replace=true 覆盖本账号；false 只补充新配置，返回新增条数 */
    public static int importCode(Context c, String code, boolean replace) throws Exception {
        String s = code == null ? "" : code.trim();
        int p = s.indexOf("KQC1:");
        if (p >= 0) {
            s = s.substring(p + 5);
        }
        s = s.replace("\n", "").replace("\r", "").replace(" ", "");
        if (s.length() == 0) {
            throw new Exception("迁移码是空的");
        }
        byte[] raw = android.util.Base64.decode(s,
                android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
        JSONObject obj = new JSONObject(new String(raw, "UTF-8"));
        JSONObject data = obj.optJSONObject("data");
        if (data == null) {
            throw new Exception("迁移码内容不完整");
        }

        if (!replace) {
            ArrayList<Profile> mine = load(c);
            int added = 0;
            String incRaw = data.optString(K_LIST, "");
            if (incRaw.length() > 0) {
                JSONArray arr = new JSONArray(incRaw);
                for (int i = 0; i < arr.length(); i++) {
                    Profile np = Profile.fromJson(arr.getJSONObject(i));
                    boolean hit = false;
                    for (int k = 0; k < mine.size(); k++) {
                        if (mine.get(k).id.equals(np.id)) {
                            hit = true;
                        }
                    }
                    if (!hit) {
                        mine.add(np);
                        added++;
                    }
                }
                save(c, mine);
            }
            return added;
        }

        SharedPreferences.Editor ed = sp(c).edit();
        ed.clear();
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            ed.putString(k, data.optString(k, ""));
        }
        ed.apply();
        return load(c).size();
    }

    // ================= 同步记录 =================

    public static void saveSync(Context c, String token, String gistId, String time) {
        SharedPreferences.Editor ed = sp(c).edit();
        ed.putString("sync_token", token == null ? "" : token);
        ed.putString("sync_gist", gistId == null ? "" : gistId);
        ed.putString("sync_time", time == null ? "" : time);
        ed.apply();
    }

    public static String syncToken(Context c) {
        return sp(c).getString("sync_token", "");
    }

    public static String syncGist(Context c) {
        return sp(c).getString("sync_gist", "");
    }

    public static String syncTime(Context c) {
        return sp(c).getString("sync_time", "");
    }
}
