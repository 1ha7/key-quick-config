package com.jiaxiang.apihub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

public class ChatActivity extends Activity {

    private static final int REQ_CAMERA = 0x501;
    private static final int REQ_IMAGE = 0x502;
    private static final int REQ_FILE = 0x503;
    private static final int MAX_ATTACH = 5;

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

    // 附件相关
    private HorizontalScrollView chipHost;
    private LinearLayout chipBox;
    private final ArrayList<Attach> pending = new ArrayList<Attach>();
    private Attach camTarget;
    private boolean lastHadImage = false;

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
                msgBox.removeAllViews();
                history = new JSONArray();
                Store.clearChat(ChatActivity.this, profile.id);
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

        // 待发附件区
        chipHost = new HorizontalScrollView(this);
        chipHost.setHorizontalScrollBarEnabled(false);
        chipHost.setVisibility(View.GONE);
        chipHost.setBackgroundColor(Ui.BG);
        root.addView(chipHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        chipBox = new LinearLayout(this);
        chipBox.setOrientation(LinearLayout.HORIZONTAL);
        chipBox.setPadding(Ui.dp(this, 12), Ui.dp(this, 2), Ui.dp(this, 12), Ui.dp(this, 4));
        chipHost.addView(chipBox);

        // 输入区
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 14));
        bottom.setBackgroundColor(0xFFFFFFFF);
        root.addView(bottom);

        TextView plus = Ui.text(this, "＋", 22f, Ui.SUB, false);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(Ui.roundStroke(this, 0xFFF6F7FA, 16, Ui.BORDER));
        plus.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 3));
        plus.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickSource();
            }
        });
        bottom.addView(plus, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));

        input = new EditText(this);
        input.setHint("说点什么，点 ＋ 可拍照 / 图片 / 文件…");
        input.setTextSize(14.5f);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(0xFFB6BFCB);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(1);
        input.setMaxLines(4);
        input.setBackground(Ui.roundStroke(this, 0xFFF6F7FA, 16, Ui.BORDER));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ilp.leftMargin = Ui.dp(this, 8);
        bottom.addView(input, ilp);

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

    // ================= 附件：拍照 / 相册 / 文件 =================

    private void pickSource() {
        if (busy) {
            Toast.makeText(this, "正在等回复，稍后再加", Toast.LENGTH_SHORT).show();
            return;
        }
        if (pending.size() >= MAX_ATTACH) {
            Toast.makeText(this, "一条消息最多带 " + MAX_ATTACH + " 个附件", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[]{"拍照", "从相册选图片", "选择文件（txt / md / json / csv / 代码等）"};
        new AlertDialog.Builder(this)
                .setTitle("添加内容")
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            openCamera();
                        } else if (which == 1) {
                            openPicker("image/*", REQ_IMAGE);
                        } else {
                            openPicker("*/*", REQ_FILE);
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openCamera() {
        try {
            camTarget = Attach.cameraTarget(this);
            Intent it = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            it.putExtra(MediaStore.EXTRA_OUTPUT, Attach.uriOf(camTarget));
            it.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(it, REQ_CAMERA);
        } catch (ActivityNotFoundException e) {
            camTarget = null;
            Toast.makeText(this, "这台手机没有可用的相机 App", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            camTarget = null;
            Toast.makeText(this, "打开相机失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void openPicker(String type, int req) {
        try {
            Intent it = new Intent(Intent.ACTION_GET_CONTENT);
            it.setType(type);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(it, "选择内容"), req);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "这台手机没有可用的文件选择器", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);

        if (req == REQ_CAMERA) {
            if (result != RESULT_OK || camTarget == null) {
                if (camTarget != null) {
                    new java.io.File(camTarget.path).delete();
                }
                camTarget = null;
                return;
            }
            final Attach a = camTarget;
            camTarget = null;
            java.io.File f = new java.io.File(a.path);
            if (!f.exists() || f.length() == 0) {
                Toast.makeText(this, "相机没有返回照片", Toast.LENGTH_SHORT).show();
                return;
            }
            a.size = f.length();
            addPending(a);
            return;
        }

        if (req == REQ_IMAGE || req == REQ_FILE) {
            if (result != RESULT_OK || data == null || data.getData() == null) {
                return;
            }
            final Uri uri = data.getData();
            Toast.makeText(this, "正在读取…", Toast.LENGTH_SHORT).show();
            new Thread(new Runnable() {
                public void run() {
                    try {
                        final Attach a = Attach.fromUri(ChatActivity.this, uri);
                        ui.post(new Runnable() {
                            public void run() {
                                addPending(a);
                            }
                        });
                    } catch (final Exception e) {
                        ui.post(new Runnable() {
                            public void run() {
                                new AlertDialog.Builder(ChatActivity.this)
                                        .setTitle("加不进来")
                                        .setMessage(e.getMessage() == null ? "读取失败" : e.getMessage())
                                        .setPositiveButton("知道了", null)
                                        .show();
                            }
                        });
                    }
                }
            }).start();
        }
    }

    private void addPending(Attach a) {
        if (pending.size() >= MAX_ATTACH) {
            Toast.makeText(this, "一条消息最多带 " + MAX_ATTACH + " 个附件", Toast.LENGTH_SHORT).show();
            return;
        }
        pending.add(a);
        refreshChips();
    }

    private void refreshChips() {
        chipBox.removeAllViews();
        if (pending.isEmpty()) {
            chipHost.setVisibility(View.GONE);
            return;
        }
        chipHost.setVisibility(View.VISIBLE);
        for (int i = 0; i < pending.size(); i++) {
            final Attach a = pending.get(i);
            TextView chip = Ui.text(this, a.label() + "  ✕", 11.5f, Ui.TEXT, false);
            chip.setBackground(Ui.roundStroke(this, Ui.CARD, 12, Ui.BORDER));
            chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
            chip.setSingleLine(true);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    pending.remove(a);
                    new java.io.File(a.path).delete();
                    refreshChips();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            chipBox.addView(chip, lp);
        }
    }

    private JSONArray filesJson(ArrayList<Attach> list) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < list.size(); i++) {
            arr.put(list.get(i).toJson());
        }
        return arr;
    }

    // ================= 消息渲染 =================

    private void renderHistory() {
        tokensTotal = 0;
        if (history.length() == 0) {
            hint("Key 已就绪，直接发消息就能用。\n点输入框左边的 ＋ 可以拍照、从相册选图，或选 txt/md/json 这类文本文件一起发。\n长按回复可存成 txt/md/html/py/apk/exe 等任意文件。\n当前模型：" + profile.model);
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
            addBubble("user".equals(role), content, m.optJSONArray("files"));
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
                        new AlertDialog.Builder(ChatActivity.this)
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

    private TextView addBubble(boolean mine, String text, JSONArray files) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 7);
        msgBox.addView(row, rlp);

        boolean hasFiles = files != null && files.length() > 0;
        boolean hasText = text != null && text.length() > 0;

        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 12);
        bubble.setPadding(pad, pad - Ui.dp(this, 2), pad, pad - Ui.dp(this, 2));
        if (mine) {
            bubble.setBackground(Ui.round(this, Ui.PRIMARY, 14));
        } else {
            bubble.setBackground(Ui.roundStroke(this, 0xFFFFFFFF, 14, Ui.BORDER));
        }
        int maxW = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 74);
        bubble.setLayoutParams(new LinearLayout.LayoutParams(maxW, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextView tv = new TextView(this);
        tv.setText(hasText ? text : "");
        tv.setTextSize(14.5f);
        tv.setTextColor(mine ? Color.WHITE : Ui.TEXT);
        tv.setLineSpacing(Ui.dp(this, 4), 1f);
        tv.setMaxWidth(maxW - pad * 2);
        if (hasText) {
            bubble.addView(tv);
        }

        if (hasFiles) {
            for (int i = 0; i < files.length(); i++) {
                JSONObject fo = files.optJSONObject(i);
                if (fo == null) {
                    continue;
                }
                Attach a = Attach.fromJson(fo);
                if ("image".equals(a.kind)) {
                    ImageView iv = new ImageView(this);
                    Bitmap bm = a.thumb(560);
                    if (bm != null) {
                        iv.setImageBitmap(bm);
                    }
                    iv.setAdjustViewBounds(true);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            Ui.dp(this, 190), ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.topMargin = hasText ? Ui.dp(this, 6) : 0;
                    bubble.addView(iv, lp);
                } else {
                    TextView ft = Ui.text(this, a.label(), 11.5f,
                            mine ? 0xFFE4ECFF : Ui.SUB, false);
                    ft.setPadding(0, Ui.dp(this, 5), 0, 0);
                    bubble.addView(ft);
                }
            }
        }

        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = mine ? Ui.dp(this, 40) : 0;
        tlp.rightMargin = mine ? 0 : Ui.dp(this, 40);
        row.addView(bubble, tlp);

        tv.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                String body = tv.getText().toString();
                if (mine) {
                    copy(body);
                } else {
                    replyMenu(body);
                }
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

    // ================= 把回复存成文件（任意扩展名） =================

    private void replyMenu(final String content) {
        String[] items = new String[]{"复制全文", "保存为文件（txt/md/html/json/py/apk/exe…）", "分享文本"};
        new AlertDialog.Builder(this)
                .setTitle("这条回复")
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            copy(content);
                        } else if (which == 1) {
                            saveDialog(content);
                        } else {
                            shareText(content);
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private String stamp() {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("MMdd_HHmmss", java.util.Locale.US);
        return f.format(new java.util.Date());
    }

    private void saveDialog(final String content) {
        final String[] labels = new String[]{
                "txt 纯文本", "md Markdown", "html 网页", "json 数据", "csv 表格",
                "py Python", "java 源码", "js JavaScript", "sql", "sh Shell",
                "bat Windows 脚本", "xml", "apk 安卓包", "exe Windows 程序", "自定义扩展名…"};
        final String[] exts = new String[]{
                "txt", "md", "html", "json", "csv",
                "py", "java", "js", "sql", "sh",
                "bat", "xml", "apk", "exe", ""};
        new AlertDialog.Builder(this)
                .setTitle("保存为哪种格式")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        String ext = exts[which];
                        if (ext.length() == 0) {
                            askName(content, "reply_" + stamp() + ".txt");
                        } else {
                            askName(content, "reply_" + stamp() + "." + ext);
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void askName(final String content, String preset) {
        final EditText et = new EditText(this);
        et.setText(preset);
        et.setSelection(preset.length());
        et.setSingleLine(true);
        et.setTextSize(14.5f);
        new AlertDialog.Builder(this)
                .setTitle("文件名（可以自己改扩展名）")
                .setView(et)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        doSave(content, et.getText().toString());
                    }
                })
                .show();
    }

    private void doSave(final String content, final String name) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    final Exporter.Result r = Exporter.save(ChatActivity.this, name, content);
                    ui.post(new Runnable() {
                        public void run() {
                            String path = r.file.getAbsolutePath();
                            String size = Attach.human(r.file.length());
                            new AlertDialog.Builder(ChatActivity.this)
                                    .setTitle("已保存")
                                    .setMessage(r.file.getName() + "（" + size + "）\n\n" + r.note
                                            + "\n\n位置：\n" + path
                                            + "\n\nAndroid 里在「文件」App 的 Android/data/"
                                            + getPackageName() + "/files/exports 下能找到。")
                                    .setPositiveButton("分享", new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface d, int w) {
                                            Exporter.share(ChatActivity.this, r.file);
                                        }
                                    })
                                    .setNegativeButton("知道了", null)
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            Toast.makeText(ChatActivity.this, "保存失败：" + e.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private void shareText(String content) {
        try {
            Intent it = new Intent(Intent.ACTION_SEND);
            it.setType("text/plain");
            it.putExtra(Intent.EXTRA_TEXT, content);
            startActivity(Intent.createChooser(it, "分享文本"));
        } catch (Exception e) {
            Toast.makeText(this, "分享失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void scrollDown() {
        scroll.post(new Runnable() {
            public void run() {
                scroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    // ================= 发送 =================

    private void send() {
        if (busy) {
            return;
        }
        final String text = input.getText().toString().trim();
        if (text.length() == 0 && pending.isEmpty()) {
            return;
        }
        input.setText("");

        final ArrayList<Attach> batch = new ArrayList<Attach>(pending);
        pending.clear();
        refreshChips();

        addBubble(true, text, filesJson(batch));

        lastHadImage = false;
        for (int i = 0; i < batch.size(); i++) {
            if ("image".equals(batch.get(i).kind)) {
                lastHadImage = true;
            }
        }

        try {
            JSONObject u = new JSONObject();
            u.put("role", "user");
            u.put("content", text);
            if (!batch.isEmpty()) {
                u.put("files", filesJson(batch));
            }
            history.put(u);
        } catch (Exception e) {
            // ignore
        }

        final TextView reply = addBubble(false, "…", null);
        busy = true;
        sendBtn.setAlpha(0.5f);

        final StringBuilder acc = new StringBuilder();
        final int[] usage = new int[3];

        new Thread(new Runnable() {
            public void run() {
                JSONArray payload;
                try {
                    payload = buildPayload();
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            reply.setText("附件处理失败：" + e.getMessage());
                            reply.setTextColor(Ui.DANGER);
                            finishTurn(null, usage);
                        }
                    });
                    return;
                }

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
                                String tips = msg == null ? "未知错误" : msg;
                                if (lastHadImage) {
                                    tips = tips + "\n\n提示：这条消息带图片，纯文本模型（如 deepseek-chat）看不了图，"
                                            + "换成支持视觉的模型（gpt-4o / qwen-vl / glm-4v 等）再发一次即可。";
                                }
                                reply.setText("请求失败：" + tips);
                                reply.setTextColor(Ui.DANGER);
                                finishTurn(null, usage);
                            }
                        });
                    }
                });
            }
        }).start();
    }

    /** 历史消息 -> 接口 messages；带附件时 content 换成内容块数组 */
    private JSONArray buildPayload() throws Exception {
        JSONArray payload = new JSONArray();
        if (profile.system != null && profile.system.trim().length() > 0) {
            JSONObject sys = new JSONObject();
            sys.put("role", "system");
            sys.put("content", profile.system.trim());
            payload.put(sys);
        }
        for (int i = 0; i < history.length(); i++) {
            JSONObject m = history.optJSONObject(i);
            if (m == null) {
                continue;
            }
            String role = m.optString("role", "user");
            String text = m.optString("content", "");
            JSONArray files = m.optJSONArray("files");
            JSONObject out = new JSONObject();
            out.put("role", role);

            if (files == null || files.length() == 0) {
                out.put("content", text);
                payload.put(out);
                continue;
            }

            JSONArray blocks = new JSONArray();
            if (text.length() > 0) {
                JSONObject t = new JSONObject();
                t.put("type", "text");
                t.put("text", text);
                blocks.put(t);
            }
            for (int k = 0; k < files.length(); k++) {
                JSONObject fo = files.optJSONObject(k);
                if (fo == null) {
                    continue;
                }
                Attach a = Attach.fromJson(fo);
                if ("image".equals(a.kind)) {
                    JSONObject urlObj = new JSONObject();
                    urlObj.put("url", a.imageDataUrl());
                    JSONObject img = new JSONObject();
                    img.put("type", "image_url");
                    img.put("image_url", urlObj);
                    blocks.put(img);
                } else {
                    JSONObject t = new JSONObject();
                    t.put("type", "text");
                    t.put("text", "【文件：" + a.name + "】\n" + a.readText());
                    blocks.put(t);
                }
            }
            out.put("content", blocks.length() > 0 ? blocks : text);
            payload.put(out);
        }
        return payload;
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
