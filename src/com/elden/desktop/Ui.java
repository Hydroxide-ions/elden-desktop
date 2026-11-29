package com.elden.desktop;

import android.content.Context;
import android.graphics.Typeface;
import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.util.TypedValue;
import android.widget.TextView;

final class Ui {

    /** Global layout scale: the design canvas is 436dp wide, phones are often 320-400dp. */
    private static float textScale = 1f;

    static int dp(Context c, float v) {
        return (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v * textScale,
                c.getResources().getDisplayMetrics()) + 0.5f);
    }

    static GradientDrawable shape(Context c, int fill, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static GradientDrawable shapeStroke(Context c, int fill, float radiusDp, int stroke, float strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        d.setStroke(dp(c, strokeDp), stroke);
        return d;
    }

    static GradientDrawable circle(Context c, int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        return d;
    }

    /** Global text scale: the design was drawn on a 436dp-wide canvas. */
    static void initScale(Context c) {
        try {
            int w = c.getResources().getConfiguration().screenWidthDp;
            float k = w > 0 ? w / 436f : 1f;
            textScale = Math.max(0.72f, Math.min(1.15f, k));
        } catch (Throwable t) {
            textScale = 1f;
        }
    }

    static TextView tv(Context c, String text, float sizeDp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp * textScale);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    /** Text size (dp) that keeps a 1-4 character name inside a circle. */
    static float nameSize(String name, float base) {
        int n = name == null ? 0 : name.length();
        if (n <= 1) return base;
        if (n == 2) return base * 0.80f;
        if (n == 3) return base * 0.58f;
        return base * 0.46f;
    }

    /** Hide the navigation bar only; the status bar stays. */
    static void hideNav(Activity a) {
        if (a == null) return;
        try {
            WindowInsetsController c = a.getWindow().getInsetsController();
            if (c == null) return;
            c.hide(WindowInsets.Type.navigationBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        } catch (Throwable ignored) {
            // window not attached yet; retried on focus change
        }
    }
}
