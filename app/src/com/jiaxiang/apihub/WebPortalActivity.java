package com.jiaxiang.apihub;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** App 内置浏览器：打开 Key 获取地址，并尝试自动填入保存的站点账号密码 */
public class WebPortalActivity extends Activity {

    private WebView web;
    private String url;
    private String user;
    private String pass;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        url = getIntent().getStringExtra("url");
        user = getIntent().getStringExtra("user");
        pass = getIntent().getStringExtra("pass");
        if (url == null || url.length() == 0) {
            Toast.makeText(this, "没有可打开的地址", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        setContentView(root);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 10));
        root.addView(bar);

        TextView close = Ui.text(this, "✕", 18f, Ui.TEXT, false);
        close.setPadding(0, Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(close);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        bar.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        titleBox.addView(Ui.text(this, "Key 获取地址", 15.5f, Ui.TEXT, true));

        String shown = url;
        int cut = shown.indexOf("://");
        if (cut > 0) {
            shown = shown.substring(cut + 3);
        }
        TextView sub = Ui.text(this, shown, 11f, Ui.SUB, false);
        sub.setPadding(0, Ui.dp(this, 3), 0, 0);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        titleBox.addView(sub);

        TextView fill = Ui.text(this, "填账号", 13f, Ui.PRIMARY, false);
        fill.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        fill.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                fillCredential(true);
            }
        });
        bar.addView(fill);

        TextView reload = Ui.text(this, "刷新", 13f, Ui.SUB, false);
        reload.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        reload.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                web.reload();
            }
        });
        bar.addView(reload);

        final ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        root.addView(pb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 3)));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        if (Build.VERSION.SDK_INT >= 21) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        try {
            CookieManager.getInstance().setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= 21) {
                CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
            }
        } catch (Exception e) {
            // ignore
        }

        web.setWebViewClient(new WebViewClient() {
            public void onPageFinished(WebView v, String u) {
                pb.setProgress(100);
                fillCredential(false);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            public void onProgressChanged(WebView v, int p) {
                pb.setProgress(p);
            }
        });

        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        web.loadUrl(url);
    }

    private void fillCredential(boolean manual) {
        if (web == null) {
            return;
        }
        if (user == null || user.trim().length() == 0) {
            if (manual) {
                Toast.makeText(this, "还没保存账号，去配置页填「站点账号」和「站点密码」", Toast.LENGTH_LONG).show();
            }
            return;
        }
        String js = "javascript:(function(){try{"
                + "var U=" + quote(user.trim()) + ",P=" + quote(pass == null ? "" : pass) + ";"
                + "var pws=document.querySelectorAll('input[type=password]');"
                + "if(!pws.length){return 'nopw';}"
                + "var pw=pws[0];"
                + "var scope=pw.form||document;"
                + "var all=scope.querySelectorAll('input');"
                + "var idx=-1;for(var i=0;i<all.length;i++){if(all[i]===pw){idx=i;break;}}"
                + "var un=null;for(var j=idx-1;j>=0;j--){var t=(all[j].type||'text').toLowerCase();"
                + "if(t==='text'||t==='email'||t==='tel'){un=all[j];break;}}"
                + "function set(el,val){if(!el){return;}el.value=val;"
                + "var e1=document.createEvent('HTMLEvents');e1.initEvent('input',true,true);el.dispatchEvent(e1);"
                + "var e2=document.createEvent('HTMLEvents');e2.initEvent('change',true,true);el.dispatchEvent(e2);}"
                + "set(un,U);set(pw,P);"
                + "return 'ok';}catch(e){return 'err';}})()";
        web.evaluateJavascript(js, null);
        if (manual) {
            Toast.makeText(this, "已填入账号密码，点页面上的登录按钮即可", Toast.LENGTH_SHORT).show();
        }
    }

    private String quote(String s) {
        try {
            return JSONObject.quote(s);
        } catch (Exception e) {
            return "\"\"";
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && web != null && web.canGoBack()) {
            web.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            CookieManager.getInstance().flush();
        } catch (Exception e) {
            // ignore
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.stopLoading();
            web.destroy();
        }
        super.onDestroy();
    }
}
