package com.jiaxiang.apihub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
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
import java.util.UUID;

public class ConfigActivity extends Activity {

    private EditText inName;
    private EditText inBase;
    private EditText inKey;
    private EditText inModel;
    private EditText inSystem;
    private EditText inPortal;
    private EditText inPortalUser;
    private EditText inPortalPass;
    private TextView status;
    private TextView streamTag;
    private boolean stream = true;

    private String editId = "";
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        String id = getIntent().getStringExtra("id");
        Store.Profile p = null;
        if (id != null && id.length() > 0) {
            p = Store.find(this, id);
        }
        if (p != null) {
            editId = p.id;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        setContentView(root);

        // 顶栏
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

        TextView title = Ui.text(this, editId.length() > 0 ? "编辑配置" : "新建配置", 19f, Ui.TEXT, true);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView saveTop = Ui.text(this, "保存", 14f, Ui.PRIMARY, true);
        saveTop.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        saveTop.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save();
            }
        });
        bar.addView(saveTop);

        ScrollView scroll = new ScrollView(this);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 20));
        scroll.addView(box);

        // 快捷预设
        box.addView(sectionLabel("快速填充"));
        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(presetRow);
        addPreset(presetRow, "DeepSeek", "https://api.deepseek.com", "deepseek-chat");
        addPreset(presetRow, "OpenAI", "https://api.openai.com", "gpt-4o-mini");
        addPreset(presetRow, "硅基流动", "https://api.siliconflow.cn/v1", "Qwen/Qwen2.5-7B-Instruct");
        addPreset(presetRow, "OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini");

        LinearLayout presetRow2 = new LinearLayout(this);
        presetRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams pr2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pr2.topMargin = Ui.dp(this, 8);
        box.addView(presetRow2, pr2);
        addPreset(presetRow2, "中转站 /v1", "https://your-proxy.com/v1", "gpt-4o-mini");
        addPreset(presetRow2, "中转站根地址", "https://your-proxy.com", "gpt-4o-mini");
        addPreset(presetRow2, "本地 Ollama", "http://127.0.0.1:11434/v1", "qwen2.5");

        inName = field(box, "配置名称", "例如：我的中转站", p == null ? "新配置" : p.name, InputType.TYPE_CLASS_TEXT);
        inBase = field(box, "接口地址", "https://api.deepseek.com 或 https://xxx.com/v1",
                p == null ? "" : p.baseUrl, InputType.TYPE_TEXT_VARIATION_URI);
        inKey = field(box, "API Key", "sk-... 粘贴即可", p == null ? "" : p.key,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        inPortal = field(box, "Key 获取地址（可留空）", "留空就用接口地址的根域名，例如 https://haihai.rqez.cn/panel",
                p == null ? "" : p.portal, InputType.TYPE_TEXT_VARIATION_URI);

        inPortalUser = field(box, "站点账号（可留空）", "登录中转站用的账号",
                p == null ? "" : p.portalUser, InputType.TYPE_CLASS_TEXT);
        inPortalPass = field(box, "站点密码（可留空）", "存本机，用于 App 内自动填登录框",
                p == null ? "" : p.portalPass, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        TextView openKey = Ui.text(this, "打开 Key 获取地址 ↗　（App 内打开，自动填账号密码）", 12.5f, Ui.PRIMARY, false);
        openKey.setPadding(Ui.dp(this, 2), Ui.dp(this, 8), 0, Ui.dp(this, 2));
        openKey.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Store.Profile tmp = collect();
                if (tmp.portalUrl().length() == 0) {
                    setStatus("先填接口地址，或直接填 Key 获取地址", Ui.DANGER);
                    return;
                }
                Ui.openPortal(ConfigActivity.this, tmp);
            }
        });
        box.addView(openKey);

        inModel = field(box, "模型名称", "例如 deepseek-chat",
                p == null ? "" : p.model, InputType.TYPE_CLASS_TEXT);
        inSystem = field(box, "系统提示词（可留空）", "例如：你是一个简洁的中文助手",
                p == null ? "" : p.system, InputType.TYPE_CLASS_TEXT);

        // 流式开关
        box.addView(sectionLabel("输出方式"));
        LinearLayout streamRow = new LinearLayout(this);
        streamRow.setOrientation(LinearLayout.HORIZONTAL);
        streamRow.setGravity(Gravity.CENTER_VERTICAL);
        streamRow.setBackground(Ui.roundStroke(this, Ui.CARD, 14, Ui.BORDER));
        streamRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        streamRow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                stream = !stream;
                paintStream();
            }
        });
        box.addView(streamRow);

        TextView streamTitle = Ui.text(this, "流式输出（打字机效果）", 14f, Ui.TEXT, false);
        streamRow.addView(streamTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        streamTag = Ui.badge(this, "开", Ui.OK);
        streamRow.addView(streamTag);
        stream = p == null ? true : p.stream;

        // 状态提示
        status = Ui.text(this, "", 12f, Ui.SUB, false);
        status.setPadding(Ui.dp(this, 2), Ui.dp(this, 12), Ui.dp(this, 2), 0);
        status.setLineSpacing(Ui.dp(this, 3), 1f);
        box.addView(status);

        // 操作按钮
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.topMargin = Ui.dp(this, 16);
        box.addView(btnRow, brp);

        btnRow.addView(ghost("测试连接", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                doTest();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));

        btnRow.addView(ghost("拉取模型", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                doListModels();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));

        btnRow.addView(ghost("查额度", Ui.PRIMARY, new View.OnClickListener() {
            public void onClick(View v) {
                doQuota();
            }
        }), new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));

        LinearLayout.LayoutParams brp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp2.topMargin = Ui.dp(this, 12);
        LinearLayout saveBox = new LinearLayout(this);
        saveBox.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(saveBox, brp2);

        TextView save = Ui.text(this, "保存并使用", 16f, Color.WHITE, true);
        save.setGravity(Gravity.CENTER);
        save.setBackground(Ui.round(this, Ui.PRIMARY, 14));
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save();
            }
        });
        saveBox.addView(save, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50)));

        TextView tip = Ui.text(this,
                "提示：填完整聊天地址也能识别，例如 …/v1/chat/completions；http 与 https 都支持。Key 只保存在本机。",
                11.5f, 0xFF9AA4B5, false);
        tip.setLineSpacing(Ui.dp(this, 4), 1f);
        tip.setPadding(Ui.dp(this, 2), Ui.dp(this, 14), Ui.dp(this, 2), 0);
        box.addView(tip);

        paintStream();
    }

    private void paintStream() {
        if (streamTag == null) {
            return;
        }
        streamTag.setText(stream ? "开" : "关");
        streamTag.setBackground(Ui.round(this, stream ? Ui.OK : 0xFF9AA4B5, 30));
    }

    private TextView sectionLabel(String s) {
        TextView t = Ui.text(this, s, 12f, Ui.SUB, true);
        t.setPadding(Ui.dp(this, 2), Ui.dp(this, 14), 0, Ui.dp(this, 8));
        return t;
    }

    private void addPreset(LinearLayout row, String label, final String base, final String model) {
        TextView t = Ui.text(this, label, 12f, Ui.TEXT, false);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.roundStroke(this, Ui.CARD, 12, Ui.BORDER));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                inBase.setText(base);
                inModel.setText(model);
                if (inName.getText().toString().trim().length() == 0
                        || "新配置".equals(inName.getText().toString().trim())) {
                    inName.setText(modelLabel(base));
                }
                setStatus("已填充 " + base, Ui.SUB);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        row.addView(t, lp);
    }

    private String modelLabel(String base) {
        if (base.contains("deepseek")) {
            return "DeepSeek";
        }
        if (base.contains("openai")) {
            return "OpenAI";
        }
        if (base.contains("siliconflow")) {
            return "硅基流动";
        }
        if (base.contains("openrouter")) {
            return "OpenRouter";
        }
        if (base.contains("11434")) {
            return "本地模型";
        }
        return "中转站";
    }

    private EditText field(LinearLayout box, String label, String hint, String value, int inputType) {
        box.addView(sectionLabel(label));
        EditText et = new EditText(this);
        et.setText(value == null ? "" : value);
        et.setHint(hint);
        et.setTextSize(14f);
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(0xFFB6BFCB);
        et.setInputType(inputType);
        et.setSingleLine(true);
        et.setBackground(Ui.roundStroke(this, Ui.CARD, 14, Ui.BORDER));
        et.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        box.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return et;
    }

    private TextView ghost(String label, int color, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 14f, color, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.roundStroke(this, 0xFFFFFFFF, 14, Ui.BORDER));
        t.setOnClickListener(l);
        return t;
    }

    private Store.Profile collect() {
        Store.Profile p = new Store.Profile();
        p.id = editId.length() > 0 ? editId : UUID.randomUUID().toString();
        p.name = inName.getText().toString().trim();
        if (p.name.length() == 0) {
            p.name = "未命名";
        }
        p.baseUrl = inBase.getText().toString().trim();
        p.key = inKey.getText().toString().trim();
        p.model = inModel.getText().toString().trim();
        p.system = inSystem.getText().toString().trim();
        p.portal = inPortal == null ? "" : inPortal.getText().toString().trim();
        p.portalUser = inPortalUser == null ? "" : inPortalUser.getText().toString().trim();
        p.portalPass = inPortalPass == null ? "" : inPortalPass.getText().toString();
        p.stream = stream;
        return p;
    }

    private boolean checkBase(String base) {
        if (base.length() == 0) {
            setStatus("请先填接口地址", Ui.DANGER);
            return false;
        }
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            setStatus("接口地址要以 http:// 或 https:// 开头", Ui.DANGER);
            return false;
        }
        return true;
    }

    private void setStatus(String s, int color) {
        status.setText(s);
        status.setTextColor(color);
    }

    private void doTest() {
        final Store.Profile p = collect();
        if (!checkBase(p.baseUrl)) {
            return;
        }
        if (p.model.length() == 0) {
            setStatus("请先填模型名称，或点「拉取模型」选一个", Ui.DANGER);
            return;
        }
        setStatus("测试中…", Ui.SUB);
        new Thread(new Runnable() {
            public void run() {
                ApiClient.test(p, new ApiClient.ResultCallback() {
                    public void onResult(final String text) {
                        ui.post(new Runnable() {
                            public void run() {
                                setStatus("✓ " + text, Ui.OK);
                            }
                        });
                    }

                    public void onError(final String msg) {
                        ui.post(new Runnable() {
                            public void run() {
                                setStatus("✗ 失败：" + msg, Ui.DANGER);
                            }
                        });
                    }
                });
            }
        }).start();
    }

    private void doListModels() {
        final Store.Profile p = collect();
        if (!checkBase(p.baseUrl)) {
            return;
        }
        setStatus("正在拉取模型列表…", Ui.SUB);
        new Thread(new Runnable() {
            public void run() {
                try {
                    final ArrayList<String> models = ApiClient.listModels(p);
                    ui.post(new Runnable() {
                        public void run() {
                            setStatus("共 " + models.size() + " 个模型，点一个填进去", Ui.OK);
                            String[] arr = models.toArray(new String[0]);
                            new AlertDialog.Builder(ConfigActivity.this)
                                    .setTitle("选择模型")
                                    .setItems(arr, new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface d, int which) {
                                            inModel.setText(arr[which]);
                                        }
                                    })
                                    .setNegativeButton("关闭", null)
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            setStatus("拉取失败：" + ApiClient.friendly(e)
                                    + "\n（有的中转站没有 /models，直接手填模型名即可）", Ui.DANGER);
                        }
                    });
                }
            }
        }).start();
    }

    private void doQuota() {
        final Store.Profile p = collect();
        if (!checkBase(p.baseUrl)) {
            return;
        }
        setStatus("正在查询额度…", Ui.SUB);
        new Thread(new Runnable() {
            public void run() {
                final ApiClient.Quota q = ApiClient.queryQuota(p);
                ui.post(new Runnable() {
                    public void run() {
                        setStatus(q.ok ? "✓ " + q.text.replace("\n", "  ") : "额度查询结果见弹窗", q.ok ? Ui.OK : Ui.SUB);
                        Store.saveQuota(ConfigActivity.this, p.id, q.text);
                        new AlertDialog.Builder(ConfigActivity.this)
                                .setTitle("当前 Key 额度")
                                .setMessage(q.text)
                                .setPositiveButton("知道了", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    private void save() {
        Store.Profile p = collect();
        if (!checkBase(p.baseUrl)) {
            return;
        }
        boolean isNew = editId.length() == 0;
        Store.upsert(this, p);
        Store.setCurrentId(this, p.id);
        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
        if (isNew) {
            Intent it = new Intent(this, ChatActivity.class);
            it.putExtra("id", p.id);
            startActivity(it);
        }
        finish();
    }
}
