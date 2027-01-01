package com.jiaxiang.apihub;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

public class Ui {

    public static final int BG = 0xFFF3F5F9;
    public static final int CARD = 0xFFFFFFFF;
    public static final int PRIMARY = 0xFF3A6BFF;
    public static final int PRIMARY_DARK = 0xFF2B52D6;
    public static final int TEXT = 0xFF171C28;
    public static final int SUB = 0xFF7C8798;
    public static final int BORDER = 0xFFE6EAF3;
    public static final int DANGER = 0xFFE0544B;
    public static final int OK = 0xFF1FAF6A;

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable roundStroke(Context c, int color, float radiusDp, int strokeColor) {
        GradientDrawable d = round(c, color, radiusDp);
        d.setStroke(dp(c, 1), strokeColor);
        return d;
    }

    public static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    public static TextView badge(Context c, String s, int color) {
        TextView t = text(c, s, 11f, Color.WHITE, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
        t.setBackground(round(c, color, 30));
        return t;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    public static void openPortal(Context c, Store.Profile p) {
        String url = p.portalUrl();
        if (url.length() == 0) {
            android.widget.Toast.makeText(c, "先填接口地址或 Key 获取地址", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        android.content.Intent it = new android.content.Intent(c, WebPortalActivity.class);
        it.putExtra("url", url);
        it.putExtra("user", p.portalUser);
        it.putExtra("pass", p.portalPass);
        it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(it);
    }

    public static void openUrl(Context c, String url) {
        try {
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(url));
            it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(it);
        } catch (Exception e) {
            android.widget.Toast.makeText(c, "打不开这个网址，请手动复制到浏览器：\n" + url,
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    public static LinearLayout.LayoutParams mw(Context c, int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }
}
