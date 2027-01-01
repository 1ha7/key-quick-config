package com.jiaxiang.apihub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class AccountActivity extends Activity {

    private LinearLayout box;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        setContentView(root);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 18), Ui.dp(this, 24), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);

        TextView back = Ui.text(this, "‹ 返回", 14f, Ui.SUB, false);
        back.setPadding(0, Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);
        bar.addView(Ui.text(this, "用户中心", 19f, Ui.TEXT, true));

        ScrollView scroll = new ScrollView(this);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 24));
        scroll.addView(box);

        rebuild();
    }

    private void rebuild() {
        box.removeAllViews();

        String curId = Store.currentAccountId(this);
        String curName = Store.currentAccountName(this);
        ArrayList<JSONObject> accounts = Store.accounts(this);
        ArrayList<Store.Profile> profiles = Store.load(this);
        int[] usage = Store.totalUsage(this, profiles);

        // ===== 账号卡 =====
        LinearLayout card = card();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(row);

        row.addView(Ui.text(this, curName, 18f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.badge(this, "已登录", Ui.OK));

        TextView meta = Ui.text(this, profiles.size() + " 个配置 · 本机累计 "
                + Store.fmtNum(usage[2]) + " tokens", 11.5f, Ui.SUB, false);
        meta.setPadding(0, Ui.dp(this, 6), 0, 0);
        card.addView(meta);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 12);
        card.addView(btns, blp);

        btns.addView(miniBtn("切换账号", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                showSwitch();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));

        btns.addView(miniBtn("新建账号", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                showCreate();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));

        btns.addView(miniBtn("重命名", 0xFF66707F, new View.OnClickListener() {
            public void onClick(View v) {
                showRename();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));

        if (accounts.size() > 1) {
            btns.addView(miniBtn("删除", Ui.DANGER, new View.OnClickListener() {
                public void onClick(View v) {
                    showDelete();
                }
            }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        }
        box.addView(card);

        // ===== 换机迁移 =====
        box.addView(sectionTitle("换机迁移"));

        LinearLayout migrate = card();
        migrate.addView(Ui.text(this, "换手机不用重新配 Key", 15f, Ui.TEXT, true));
        TextView t1 = Ui.text(this,
                "「迁移码」是一段文本，把本机所有配置（接口地址 / Key / 模型 / 站点账号）打包。\n"
                        + "新手机装好 App → 用户中心 → 用迁移码恢复 → 粘贴即可直接聊天。",
                12f, Ui.SUB, false);
        t1.setLineSpacing(Ui.dp(this, 4), 1f);
        t1.setPadding(0, Ui.dp(this, 7), 0, 0);
        migrate.addView(t1);

        LinearLayout mrow = new LinearLayout(this);
        mrow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(this, 12);
        migrate.addView(mrow, mlp);

        mrow.addView(miniBtn("生成迁移码", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                showExportCode();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));

        mrow.addView(miniBtn("用迁移码恢复", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                showImportCode();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));

        box.addView(migrate);

        // ===== 云同步 =====
        box.addView(sectionTitle("云同步（GitHub 私有 Gist）"));

        LinearLayout sync = card();
        sync.addView(Ui.text(this, "登录同一个 GitHub 账号，换机自动拉回配置", 15f, Ui.TEXT, true));

        TextView t2 = Ui.text(this,
                "在 GitHub → Settings → Developer settings → Personal access tokens 生成一个带 gist 权限的 token（只勾 gist 就够）。"
                        + "填进来点「上传备份」，会创建一个私有 Gist；换机时填同样 token 点「下载恢复」即可。\n"
                        + "备份只存在你自己的 GitHub 私有 Gist 里，任何第三方服务器都拿不到。",
                12f, Ui.SUB, false);
        t2.setLineSpacing(Ui.dp(this, 4), 1f);
        t2.setPadding(0, Ui.dp(this, 7), 0, 0);
        sync.addView(t2);

        final EditText inToken = new EditText(this);
        inToken.setText(Store.syncToken(this));
        inToken.setHint("ghp_... 或 github_pat_...");
        inToken.setTextSize(13f);
        inToken.setSingleLine(true);
        inToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        inToken.setTextColor(Ui.TEXT);
        inToken.setHintTextColor(0xFFB6BFCB);
        inToken.setBackground(Ui.roundStroke(this, 0xFFF6F7FA, 12, Ui.BORDER));
        inToken.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 12);
        sync.addView(inToken, tlp);

        final EditText inGist = new EditText(this);
        inGist.setText(Store.syncGist(this));
        inGist.setHint("Gist ID（首次上传后自动填）");
        inGist.setTextSize(13f);
        inGist.setSingleLine(true);
        inGist.setTextColor(Ui.TEXT);
        inGist.setHintTextColor(0xFFB6BFCB);
        inGist.setBackground(Ui.roundStroke(this, 0xFFF6F7FA, 12, Ui.BORDER));
        inGist.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = Ui.dp(this, 8);
        sync.addView(inGist, glp);

        String st = Store.syncTime(this);
        TextView last = Ui.text(this, st.length() > 0 ? "上次同步：" + st : "还没同步过", 11.5f, 0xFF9AA4B5, false);
        last.setPadding(0, Ui.dp(this, 8), 0, 0);
        sync.addView(last);

        LinearLayout srow = new LinearLayout(this);
        srow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 10);
        sync.addView(srow, slp);

        srow.addView(miniBtn("上传备份", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                doUpload(inToken.getText().toString().trim(), inGist.getText().toString().trim());
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));

        srow.addView(miniBtn("下载恢复", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                doDownload(inToken.getText().toString().trim(), inGist.getText().toString().trim());
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));

        box.addView(sync);

        // ===== 关于 =====
        box.addView(sectionTitle("关于"));
        LinearLayout about = card();
        String[] lines = new String[]{
                "key快捷配置 v2.0",
                "每个账号一套独立配置；同一账号的数据只在本机（除非你主动同步到自己的 Gist）。",
                "Key、站点账号密码都以明文存在应用私有目录，别的 App 读不到，但手机被 root 就能看到。",
                "站点不给额度接口时，用「本机累计 token」估算用量。"
        };
        for (int i = 0; i < lines.length; i++) {
            TextView t = Ui.text(this, lines[i], 12f, i == 0 ? Ui.TEXT : Ui.SUB, i == 0);
            t.setLineSpacing(Ui.dp(this, 4), 1f);
            t.setPadding(0, i == 0 ? 0 : Ui.dp(this, 7), 0, 0);
            about.addView(t);
        }
        box.addView(about);
    }

    // ================= 账号操作 =================

    private void showSwitch() {
        final ArrayList<JSONObject> list = Store.accounts(this);
        if (list.size() <= 1) {
            Toast.makeText(this, "只有一个账号，先「新建账号」", Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] names = new String[list.size()];
        int cur = -1;
        String curId = Store.currentAccountId(this);
        for (int i = 0; i < list.size(); i++) {
            JSONObject o = list.get(i);
            boolean isCur = curId.equals(o.optString("id", ""));
            names[i] = o.optString("name", "账号") + (isCur ? "（当前）" : "");
            if (isCur) {
                cur = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("切换账号")
                .setSingleChoiceItems(names, cur, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        d.dismiss();
                        JSONObject o = list.get(which);
                        final String id = o.optString("id", "");
                        if (Store.hasPass(AccountActivity.this, id)) {
                            askPass(id);
                        } else {
                            Store.switchAccount(AccountActivity.this, id);
                            rebuild();
                            Toast.makeText(AccountActivity.this, "已切换到「"
                                    + o.optString("name", "账号") + "」", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void askPass(final String id) {
        final EditText et = new EditText(this);
        et.setHint("账号密码");
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("输入密码")
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("进入", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        if (Store.checkPass(AccountActivity.this, id, et.getText().toString())) {
                            Store.switchAccount(AccountActivity.this, id);
                            rebuild();
                        } else {
                            Toast.makeText(AccountActivity.this, "密码不对", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    private void showCreate() {
        LinearLayout boxv = new LinearLayout(this);
        boxv.setOrientation(LinearLayout.VERTICAL);
        boxv.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);

        final EditText name = new EditText(this);
        name.setHint("账号名，例如：我的中转站");
        name.setSingleLine(true);
        boxv.addView(name);

        final EditText pass = new EditText(this);
        pass.setHint("密码（可留空，留空则切号不用密码）");
        pass.setSingleLine(true);
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        boxv.addView(pass);

        new AlertDialog.Builder(this)
                .setTitle("新建账号")
                .setView(boxv)
                .setNegativeButton("取消", null)
                .setPositiveButton("创建并切换", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String n = name.getText().toString().trim();
                        if (n.length() == 0) {
                            Toast.makeText(AccountActivity.this, "账号名不能空", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        String id = Store.createAccount(AccountActivity.this, n, pass.getText().toString());
                        Store.switchAccount(AccountActivity.this, id);
                        rebuild();
                        Toast.makeText(AccountActivity.this, "已创建并切换（新账号是空的，去添加配置）",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    private void showRename() {
        final String id = Store.currentAccountId(this);
        final EditText et = new EditText(this);
        et.setText(Store.currentAccountName(this));
        et.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("重命名当前账号")
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String n = et.getText().toString().trim();
                        if (n.length() == 0) {
                            return;
                        }
                        Store.renameAccount(AccountActivity.this, id, n);
                        rebuild();
                    }
                })
                .show();
    }

    private void showDelete() {
        final String id = Store.currentAccountId(this);
        new AlertDialog.Builder(this)
                .setTitle("删除当前账号")
                .setMessage("会删除这个账号的全部配置和用量记录，不能撤销。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        boolean ok = Store.deleteAccount(AccountActivity.this, id);
                        Toast.makeText(AccountActivity.this,
                                ok ? "已删除" : "至少要留一个账号", Toast.LENGTH_SHORT).show();
                        rebuild();
                    }
                })
                .show();
    }

    // ================= 迁移码 =================

    private void showExportCode() {
        final String code = Store.exportCode(this);
        if (code.length() == 0) {
            Toast.makeText(this, "导出失败", Toast.LENGTH_SHORT).show();
            return;
        }
        TextView tv = new TextView(this);
        tv.setText(code);
        tv.setTextSize(11f);
        tv.setTextIsSelectable(true);
        tv.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);

        new AlertDialog.Builder(this)
                .setTitle("迁移码（共 " + code.length() + " 字符）")
                .setMessage("复制后发到自己微信/备忘录，新手机粘进去就能恢复。别发给别人——里面含你的 Key。")
                .setView(sv)
                .setNegativeButton("关闭", null)
                .setPositiveButton("复制", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        copy(code);
                    }
                })
                .show();
    }

    private void showImportCode() {
        final EditText et = new EditText(this);
        et.setHint("粘贴以 KQC1: 开头的迁移码");
        et.setTextSize(12f);
        et.setMinLines(3);
        et.setMaxLines(6);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        new AlertDialog.Builder(this)
                .setTitle("用迁移码恢复")
                .setMessage("覆盖 = 清空本账号再导入；合并 = 只补充还没有的配置。")
                .setView(et)
                .setNegativeButton("取消", null)
                .setNeutralButton("合并", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        doImport(et.getText().toString(), false);
                    }
                })
                .setPositiveButton("覆盖", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        doImport(et.getText().toString(), true);
                    }
                })
                .show();
    }

    private void doImport(String code, boolean replace) {
        try {
            int n = Store.importCode(this, code, replace);
            rebuild();
            Toast.makeText(this, replace ? ("已恢复 " + n + " 个配置") : ("新增 " + n + " 个配置"),
                    Toast.LENGTH_LONG).show();
        } catch (final Exception e) {
            new AlertDialog.Builder(this)
                    .setTitle("恢复失败")
                    .setMessage(e.getMessage() == null ? "迁移码格式不对" : e.getMessage())
                    .setPositiveButton("知道了", null)
                    .show();
        }
    }

    // ================= 云同步 =================

    private void doUpload(final String token, final String gistId) {
        if (token.length() == 0) {
            Toast.makeText(this, "先填 GitHub Token", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "正在上传…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                try {
                    final String content = Store.exportAll(AccountActivity.this).toString();
                    final String id = CloudSync.push(token, gistId, content,
                            "key快捷配置备份 · " + Store.currentAccountName(AccountActivity.this));
                    final String time = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date());
                    ui.post(new Runnable() {
                        public void run() {
                            Store.saveSync(AccountActivity.this, token, id, time);
                            rebuild();
                            new AlertDialog.Builder(AccountActivity.this)
                                    .setTitle("上传成功")
                                    .setMessage("已存到你的私有 Gist。\n\nGist ID：\n" + id
                                            + "\n\n换手机时填这个 Token + Gist ID 就能拉回全部配置。")
                                    .setPositiveButton("知道了", null)
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            new AlertDialog.Builder(AccountActivity.this)
                                    .setTitle("上传失败")
                                    .setMessage(e.getMessage() == null ? "网络或权限问题" : e.getMessage())
                                    .setPositiveButton("知道了", null)
                                    .show();
                        }
                    });
                }
            }
        }).start();
    }

    private void doDownload(final String token, final String gistId) {
        if (token.length() == 0 || gistId.length() == 0) {
            Toast.makeText(this, "Token 和 Gist ID 都要填（Gist ID 可留空自动找，见 v2.1 计划）", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "正在下载…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                try {
                    final String content = CloudSync.pull(token, gistId);
                    final JSONObject obj = new JSONObject(content);
                    final JSONObject data = obj.optJSONObject("data");
                    if (data == null) {
                        throw new Exception("备份内容不完整");
                    }
                    ui.post(new Runnable() {
                        public void run() {
                            new AlertDialog.Builder(AccountActivity.this)
                                    .setTitle("下载到备份")
                                    .setMessage("备份来自账号：" + obj.optString("account", "未知")
                                            + "\n含 " + countProfiles(data) + " 个配置。\n\n"
                                            + "覆盖本机 = 清空当前账号再导入；合并 = 只补新配置。")
                                    .setNegativeButton("取消", null)
                                    .setNeutralButton("合并", new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface d, int w) {
                                            applyRemote(content, false, token, gistId);
                                        }
                                    })
                                    .setPositiveButton("覆盖", new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface d, int w) {
                                            applyRemote(content, true, token, gistId);
                                        }
                                    })
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            new AlertDialog.Builder(AccountActivity.this)
                                    .setTitle("下载失败")
                                    .setMessage(e.getMessage() == null ? "网络或权限问题" : e.getMessage())
                                    .setPositiveButton("知道了", null)
                                    .show();
                        }
                    });
                }
            }
        }).start();
    }

    private int countProfiles(JSONObject data) {
        try {
            return new org.json.JSONArray(data.optString("profiles", "[]")).length();
        } catch (Exception e) {
            return 0;
        }
    }

    private void applyRemote(String content, boolean replace, String token, String gistId) {
        try {
            JSONObject obj = new JSONObject(content);
            JSONObject data = obj.optJSONObject("data");
            if (data == null) {
                throw new Exception("备份内容不完整");
            }
            JSONObject wrap = new JSONObject();
            wrap.put("data", data);
            byte[] raw = wrap.toString().getBytes("UTF-8");
            String code = "KQC1:" + android.util.Base64.encodeToString(raw,
                    android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
            int n = Store.importCode(this, code, replace);
            String time = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date());
            Store.saveSync(this, token, gistId, time);
            rebuild();
            Toast.makeText(this, replace ? ("已覆盖，共 " + n + " 个配置") : ("合并新增 " + n + " 个配置"),
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "导入失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ================= 小工具 =================

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(Ui.roundStroke(this, Ui.CARD, 16, Ui.BORDER));
        l.setPadding(Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 4);
        l.setLayoutParams(lp);
        return l;
    }

    private TextView sectionTitle(String s) {
        TextView t = Ui.text(this, s, 12.5f, Ui.SUB, true);
        t.setPadding(Ui.dp(this, 3), Ui.dp(this, 14), 0, Ui.dp(this, 8));
        return t;
    }

    private TextView miniBtn(String label, int color, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 13f, color, false);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(this, 0xFFF4F6FB, 12));
        t.setOnClickListener(l);
        return t;
    }

    private void copy(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("迁移码", s));
            Toast.makeText(this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
        }
    }
}
