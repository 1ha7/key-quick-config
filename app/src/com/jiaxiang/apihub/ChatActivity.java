package com.jiaxiang.apihub;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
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

import org.json.JSONArray;
import org.json.JSONObject;

public class ChatActivity extends Activity {

    private Store.Profile profile;
    private JSONArray history;
    private LinearLayout msgBox;
    private ScrollView scroll;
    private EditText input;
    private TextView sendBtn;
    private boolean busy = false;
    private TextView statsText;
    private TextView quotaLabel;
    private int tokensTotal = 0;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        String id = getIntent().getStringExtra("id");
        profile = id == null ? Store.current(this) : Store.find(this, id);
        if (profile == null) {
            Toast.makeText(this, "没有可用配置，先建一个", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        history = Store.loadChat(this, profile.id);

        buildUi();
        renderHistory();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        setContentView(root);

        // 顶栏
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 16), Ui.dp(this, 22), Ui.dp(this, 14), Ui.dp(this, 10));
        bar.setBackgroundColor(Ui.BG);
        root.addView(bar);

        TextView back = Ui.text(this, "‹", 26f, Ui.TEXT, false);
        back.setPadding(0, 0, Ui.dp(this, 10), Ui.dp(this, 2));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        bar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        titleBox.addView(Ui.text(this, profile.name, 16.5f, Ui.TEXT, true));
        TextView sub = Ui.text(this, profile.model + "  ·  " + profile.host(), 11.5f, Ui.SUB, false);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        titleBox.addView(sub);

        TextView clear = Ui.text(this, "清空", 13f, Ui.SUB, false);
        clear.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                history = new JSONArray();
                Store.clearChat(ChatActivity.this, profile.id);
                msgBox.removeAllViews();
                hint("对话已清空，重新开始吧");
            }
        });
        bar.addView(clear);

        TextView gear = Ui.text(this, "⚙", 17f, Ui.SUB, false);
        gear.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
        gear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent it = new Intent(ChatActivity.this, ConfigActivity.class);
                it.putExtra("id", profile.id);
                startActivity(it);
            }
        });
        bar.addView(gear);

        // 状态条：累计 tokens / 查额度
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setGravity(Gravity.CENTER_VERTICAL);
        stats.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(stats);

        statsText = Ui.text(this, "本次对话 0 tokens", 11.5f, Ui.SUB, false);
        stats.addView(statsText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        quotaLabel = Ui.text(this, "查额度", 12f, Ui.PRIMARY, false);
        quotaLabel.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        quotaLabel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                queryQuota();
            }
        });
        stats.addView(quotaLabel);

        String cached = Store.quotaLine(this, profile.id);
        if (cached.length() > 0) {
            quotaLabel.setText("额度 " + cached);
        }

        // 消息区
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        msgBox = new LinearLayout(this);
        msgBox.setOrientation(LinearLayout.VERTICAL);
        msgBox.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 10));
        scroll.addView(msgBox, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 输入区
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.BOTTOM);
        bottom.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 14));
        bottom.setBackgroundColor(0xFFFFFFFF);
        root.addView(bottom);

        input = new EditText(this);
        input.setHint("说点什么…");
        input.setTextSize(14.5f);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(0xFFB6BFCB);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(1);
        input.setMaxLines(4);
        input.setBackground(Ui.roundStroke(this, 0xFFF6F7FA, 16, Ui.BORDER));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        bottom.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        sendBtn = Ui.text(this, "发送", 14.5f, Color.WHITE, true);
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setBackground(Ui.round(this, Ui.PRIMARY, 16));
        sendBtn.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        sendBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                send();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(this, 8);
        bottom.addView(sendBtn, slp);
    }

    private void renderHistory() {
        tokensTotal = 0;
        if (history.length() == 0) {
            hint("Key 已就绪，直接发消息就能用。\n当前模型：" + profile.model);
            return;
        }
        for (int i = 0; i < history.length(); i++) {
            JSONObject m = history.optJSONObject(i);
            if (m == null) {
                continue;
            }
            String role = m.optString("role", "user");
            String content = m.optString("content", "");
            if ("system".equals(role)) {
                continue;
            }
            addBubble("user".equals(role), content);
            if ("assistant".equals(role)) {
                int tt = m.optInt("tok", 0);
                if (tt > 0) {
                    addFooter(m.optInt("ptok", 0), m.optInt("ctok", 0), tt);
                    tokensTotal += tt;
                }
            }
        }
        updateStats();
        scrollDown();
    }

    private void addFooter(int pt, int ct, int tt) {
        String s = "输入 " + fmt(pt) + " · 输出 " + fmt(ct) + " · 共 " + fmt(tt) + " tokens";
        TextView t = Ui.text(this, s, 10.5f, 0xFFA2ABBA, false);
        t.setPadding(0, Ui.dp(this, 3), Ui.dp(this, 44), 0);
        msgBox.addView(t);
    }

    private String fmt(int n) {
        return String.format(java.util.Locale.US, "%,d", n);
    }

    private void updateStats() {
        if (statsText == null) {
            return;
        }
        int[] all = Store.getUsage(this, profile.id);
        String cum = all[2] > 0 ? fmt(all[2]) + " tokens" : (all[3] + " 次调用");
        if (tokensTotal > 0) {
            statsText.setText("本次 " + fmt(tokensTotal) + " · 累计 " + cum);
        } else if (all[3] > 0) {
            statsText.setText("本次暂无用量 · 累计 " + cum);
        } else {
            statsText.setText("本次对话 暂无用量数据");
        }
    }

    private void queryQuota() {
        quotaLabel.setText("查询中…");
        new Thread(new Runnable() {
            public void run() {
                final ApiClient.Quota q = ApiClient.queryQuota(profile);
                ui.post(new Runnable() {
                    public void run() {
                        Store.saveQuota(ChatActivity.this, profile.id, q.text);
                        quotaLabel.setText(q.ok ? "额度 " + q.text.replace("\n", "  ") : "查额度");
                        if (quotaLabel.getText().length() > 26) {
                            quotaLabel.setText(quotaLabel.getText().subSequence(0, 26) + "…");
                        }
                        new android.app.AlertDialog.Builder(ChatActivity.this)
                                .setTitle("当前 Key 额度")
                                .setMessage(q.text)
                                .setPositiveButton("知道了", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    private void hint(String s) {
        TextView t = Ui.text(this, s, 12.5f, 0xFF98A2B3, false);
        t.setGravity(Gravity.CENTER);
        t.setLineSpacing(Ui.dp(this, 4), 1f);
        t.setPadding(Ui.dp(this, 18), Ui.dp(this, 30), Ui.dp(this, 18), Ui.dp(this, 10));
        msgBox.addView(t);
    }

    private TextView addBubble(boolean mine, String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 7);
        msgBox.addView(row, rlp);

        final TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14.5f);
        tv.setTextColor(mine ? Color.WHITE : Ui.TEXT);
        tv.setLineSpacing(Ui.dp(this, 4), 1f);
        tv.setTextIsSelectable(false);
        int pad = Ui.dp(this, 12);
        tv.setPadding(pad, pad - Ui.dp(this, 2), pad, pad - Ui.dp(this, 2));
        if (mine) {
            tv.setBackground(Ui.round(this, Ui.PRIMARY, 14));
        } else {
            tv.setBackground(Ui.roundStroke(this, 0xFFFFFFFF, 14, Ui.BORDER));
        }
        int maxW = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 74);
        tv.setMaxWidth(maxW);

        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = mine ? Ui.dp(this, 40) : 0;
        tlp.rightMargin = mine ? 0 : Ui.dp(this, 40);
        row.addView(tv, tlp);

        tv.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                copy(tv.getText().toString());
                return true;
            }
        });

        scrollDown();
        return tv;
    }

    private void copy(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("reply", s));
            Toast.makeText(this, "已复制", Toast.LENGTH_SHORT).show();
        }
    }

    private void scrollDown() {
        scroll.post(new Runnable() {
            public void run() {
                scroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void send() {
        if (busy) {
            return;
        }
        final String text = input.getText().toString().trim();
        if (text.length() == 0) {
            return;
        }
        input.setText("");
        addBubble(true, text);

        try {
            JSONObject u = new JSONObject();
            u.put("role", "user");
            u.put("content", text);
            history.put(u);
        } catch (Exception e) {
            // ignore
        }

        final TextView reply = addBubble(false, "…");
        busy = true;
        sendBtn.setAlpha(0.5f);

        final JSONArray payload = new JSONArray();
        try {
            if (profile.system != null && profile.system.trim().length() > 0) {
                JSONObject sys = new JSONObject();
                sys.put("role", "system");
                sys.put("content", profile.system.trim());
                payload.put(sys);
            }
            for (int i = 0; i < history.length(); i++) {
                payload.put(history.getJSONObject(i));
            }
        } catch (Exception e) {
            // ignore
        }

        final StringBuilder acc = new StringBuilder();
        final int[] usage = new int[3];

        new Thread(new Runnable() {
            public void run() {
                ApiClient.chat(profile, payload, profile.stream, usage, new ApiClient.StreamCallback() {
                    public void onDelta(final String piece) {
                        acc.append(piece);
                        ui.post(new Runnable() {
                            public void run() {
                                reply.setText(acc.toString());
                                scrollDown();
                            }
                        });
                    }

                    public void onDone(final String full) {
                        final String content = full == null ? "" : full.trim();
                        ui.post(new Runnable() {
                            public void run() {
                                if (content.length() == 0) {
                                    reply.setText("（接口没有返回内容）");
                                    reply.setTextColor(Ui.DANGER);
                                } else {
                                    reply.setText(content);
                                }
                                Store.addUsage(ChatActivity.this, profile.id, usage[0], usage[1], usage[2]);
                                if (usage[2] > 0) {
                                    addFooter(usage[0], usage[1], usage[2]);
                                    tokensTotal += usage[2];
                                }
                                updateStats();
                                finishTurn(content, usage);
                            }
                        });
                    }

                    public void onError(final String msg) {
                        ui.post(new Runnable() {
                            public void run() {
                                reply.setText("请求失败：" + msg);
                                reply.setTextColor(Ui.DANGER);
                                finishTurn(null, usage);
                            }
                        });
                    }
                });
            }
        }).start();
    }

    private void finishTurn(String content, int[] usage) {
        busy = false;
        sendBtn.setAlpha(1f);
        if (content != null && content.length() > 0) {
            try {
                JSONObject a = new JSONObject();
                a.put("role", "assistant");
                a.put("content", content);
                if (usage != null && usage[2] > 0) {
                    a.put("ptok", usage[0]);
                    a.put("ctok", usage[1]);
                    a.put("tok", usage[2]);
                }
                history.put(a);
                Store.saveChat(ChatActivity.this, profile.id, history);
            } catch (Exception e) {
                // ignore
            }
        }
        scrollDown();
    }
}
