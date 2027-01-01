package com.jiaxiang.apihub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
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

import java.util.ArrayList;

public class MainActivity extends Activity {

    private LinearLayout listBox;
    private TextView subTitle;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        setContentView(root);

        // 顶部标题区
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(Ui.dp(this, 20), Ui.dp(this, 26), Ui.dp(this, 20), Ui.dp(this, 14));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(titleRow);

        TextView dot = Ui.text(this, "●", 12f, Ui.PRIMARY, false);
        dot.setPadding(0, 0, Ui.dp(this, 6), 0);
        titleRow.addView(dot);

        TextView title = Ui.text(this, "欢迎使用", 25f, Ui.TEXT, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView center = Ui.text(this, "用户中心 ›", 13f, Ui.PRIMARY, false);
        center.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        center.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AccountActivity.class));
            }
        });
        titleRow.addView(center);

        subTitle = Ui.text(this, "填 Key 就能用 · 官方 / 中转站 / 自建 都行", 12.5f, Ui.SUB, false);
        subTitle.setPadding(0, Ui.dp(this, 6), 0, 0);
        header.addView(subTitle);

        // 列表
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scroll, slp);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 16));
        scroll.addView(listBox, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 底部按钮
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 18));
        bottom.setBackgroundColor(Ui.BG);
        root.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView add = Ui.text(this, "＋  新建配置", 16f, 0xFFFFFFFF, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(Ui.round(this, Ui.PRIMARY, 14));
        add.setPadding(0, Ui.dp(this, 15), 0, Ui.dp(this, 15));
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ConfigActivity.class));
            }
        });
        bottom.addView(add, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void refresh() {
        ArrayList<Store.Profile> list = Store.load(this);
        String curId = Store.currentId(this);
        if (curId.length() == 0 && !list.isEmpty()) {
            curId = list.get(0).id;
            Store.setCurrentId(this, curId);
        }
        int[] total = Store.totalUsage(this, list);
        String acc = Store.currentAccountName(this);
        if (list.isEmpty()) {
            subTitle.setText("账号 " + acc + " · 还没有配置，先添加一个 Key");
        } else if (total[3] > 0) {
            subTitle.setText("账号 " + acc + " · " + list.size() + " 个配置 · 本机累计 "
                    + Store.fmtNum(total[2]) + " tokens");
        } else {
            subTitle.setText("账号 " + acc + " · " + list.size() + " 个配置 · 点卡片直接开聊");
        }

        listBox.removeAllViews();

        TextView label = Ui.text(this, "我的配置", 13f, Ui.SUB, true);
        label.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), 0, Ui.dp(this, 10));
        listBox.addView(label);

        if (list.isEmpty()) {
            listBox.addView(emptyCard());
        } else {
            for (int i = 0; i < list.size(); i++) {
                final Store.Profile p = list.get(i);
                listBox.addView(card(p, p.id.equals(curId)));
            }
        }

        listBox.addView(footNote());
    }

    private View emptyCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.round(this, Ui.CARD, 16));
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));

        box.addView(Ui.text(this, "三步就能用起来", 15f, Ui.TEXT, true));

        String[] steps = new String[]{
                "1. 新建配置，粘贴接口地址（例如 https://api.deepseek.com）",
                "2. 粘贴你的 API Key，点「测试连接」确认能用",
                "3. 选模型（可一键拉取列表），保存后直接聊天"
        };
        for (int i = 0; i < steps.length; i++) {
            TextView t = Ui.text(this, steps[i], 12.5f, Ui.SUB, false);
            t.setPadding(0, Ui.dp(this, 9), 0, 0);
            t.setLineSpacing(Ui.dp(this, 3), 1f);
            box.addView(t);
        }
        return box;
    }

    private View footNote() {
        TextView t = Ui.text(this,
                "支持 OpenAI 兼容接口（/v1/chat/completions），官方与第三方中转站均可；Key 只存在本机，不会上传。",
                11.5f, 0xFF9AA4B5, false);
        t.setLineSpacing(Ui.dp(this, 4), 1f);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4), 0);
        return t;
    }

    private View card(final Store.Profile p, boolean isCurrent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.roundStroke(this, Ui.CARD, 16, isCurrent ? Ui.PRIMARY : Ui.BORDER));
        box.setPadding(Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 11);
        box.setLayoutParams(lp);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(row1);

        TextView name = Ui.text(this, p.name, 16.5f, Ui.TEXT, true);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row1.addView(name, nlp);

        if (isCurrent) {
            row1.addView(Ui.badge(this, "当前", Ui.PRIMARY));
        }

        TextView meta = Ui.text(this, "模型 " + safe(p.model) + "  ·  " + safe(p.host()), 11.5f, Ui.SUB, false);
        meta.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 4));
        box.addView(meta);

        TextView keyLine = Ui.text(this, "Key " + mask(p.key), 11.5f, 0xFF9AA4B5, false);
        box.addView(keyLine);

        final String portal = p.portalUrl();
        if (portal.length() > 0) {
            TextView link = Ui.text(this, "🔗 Key 获取地址 ↗", 12f, Ui.PRIMARY, false);
            link.setPadding(0, Ui.dp(this, 6), 0, 0);
            link.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Ui.openPortal(MainActivity.this, p);
                }
            });
            box.addView(link);
        }

        final String qline = Store.quotaLine(this, p.id);
        if (qline.length() > 0) {
            String shortLine = qline.length() > 34 ? qline.substring(0, 34) + "…" : qline;
            TextView q = Ui.text(this, "额度 " + shortLine, 11.5f, 0xFF6B7686, false);
            q.setPadding(0, Ui.dp(this, 4), 0, 0);
            q.setSingleLine(true);
            q.setEllipsize(android.text.TextUtils.TruncateAt.END);
            q.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(p.name + " · 额度")
                            .setMessage(Store.quotaLine(MainActivity.this, p.id))
                            .setPositiveButton("知道了", null)
                            .show();
                }
            });
            box.addView(q);
        }

        final int[] usage = Store.getUsage(this, p.id);
        if (usage[3] > 0) {
            String label = usage[2] > 0
                    ? "本机累计 " + Store.fmtNum(usage[2]) + " tokens · " + usage[3] + " 次调用"
                    : "本机调用 " + usage[3] + " 次 · 站点未返回 token";
            TextView u = Ui.text(this, label, 12f, 0xFF5C77C9, false);
            u.setPadding(0, Ui.dp(this, 5), 0, 0);
            u.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showUsage(p, usage);
                }
            });
            box.addView(u);
        }

        View line = Ui.divider(this);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        dlp.topMargin = Ui.dp(this, 11);
        box.addView(line, dlp);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(actions);

        actions.addView(action("聊天", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                openChat(p.id);
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));

        actions.addView(action("编辑", 0xFF66707F, new View.OnClickListener() {
            public void onClick(View v) {
                Intent it = new Intent(MainActivity.this, ConfigActivity.class);
                it.putExtra("id", p.id);
                startActivity(it);
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));

        actions.addView(action("查额度", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                queryQuota(p);
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));

        actions.addView(action("删除", Ui.DANGER, new View.OnClickListener() {
            public void onClick(View v) {
                confirmDelete(p);
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));

        if (!isCurrent) {
            box.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    Store.setCurrentId(MainActivity.this, p.id);
                    refresh();
                    Toast.makeText(MainActivity.this, "已设为当前配置", Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
        }

        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                openChat(p.id);
            }
        });
        return box;
    }

    private View action(String label, int color, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 13f, color, false);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        return t;
    }

    private void queryQuota(final Store.Profile p) {
        Toast.makeText(this, "正在查询额度…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                final ApiClient.Quota q = ApiClient.queryQuota(p);
                ui.post(new Runnable() {
                    public void run() {
                        Store.saveQuota(MainActivity.this, p.id, q.text);
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle(p.name + " · 当前额度")
                                .setMessage(q.text)
                                .setPositiveButton("知道了", null)
                                .show();
                        refresh();
                    }
                });
            }
        }).start();
    }

    private void showUsage(final Store.Profile p, int[] u) {
        String msg = "输入 " + Store.fmtNum(u[0]) + " tokens\n"
                + "输出 " + Store.fmtNum(u[1]) + " tokens\n"
                + "合计 " + Store.fmtNum(u[2]) + " tokens\n"
                + "调用 " + u[3] + " 次\n\n"
                + "这是本机记录的累计值，换手机或重装 App 会归零。";
        new AlertDialog.Builder(this)
                .setTitle(p.name + " · 本机累计")
                .setMessage(msg)
                .setNegativeButton("关闭", null)
                .setPositiveButton("清零", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Store.clearUsage(MainActivity.this, p.id);
                        refresh();
                        Toast.makeText(MainActivity.this, "已清零", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void openChat(String id) {
        Store.setCurrentId(this, id);
        Intent it = new Intent(this, ChatActivity.class);
        it.putExtra("id", id);
        startActivity(it);
    }

    private void confirmDelete(final Store.Profile p) {
        new AlertDialog.Builder(this)
                .setTitle("删除配置")
                .setMessage("确定删除「" + p.name + "」？对话记录也会一起删掉。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Store.remove(MainActivity.this, p.id);
                        refresh();
                    }
                })
                .show();
    }

    private String safe(String s) {
        return s == null || s.length() == 0 ? "未填" : s;
    }

    private String mask(String k) {
        if (k == null || k.length() == 0) {
            return "未填写";
        }
        if (k.length() <= 10) {
            return k.substring(0, 2) + "****";
        }
        return k.substring(0, 6) + "****" + k.substring(k.length() - 4);
    }
}
