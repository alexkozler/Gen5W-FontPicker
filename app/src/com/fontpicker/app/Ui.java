package com.fontpicker.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.shapes.PathShape;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The look, EQ Engine's: Material's shapes on Android 4.4, dark, with a cyan accent. */
final class Ui {
    static final int BG = Color.BLACK;
    static final int RAIL = Color.rgb(13, 16, 20);
    static final int SURFACE = Color.rgb(24, 29, 36);
    static final int SURFACE_HI = Color.rgb(33, 39, 48);
    static final int SURFACE_TOP = Color.rgb(43, 50, 61);
    static final int OUTLINE = Color.rgb(52, 61, 73);
    static final int PRIMARY = Color.rgb(79, 195, 247);
    static final int ON_PRIMARY = Color.rgb(0, 42, 60);
    static final int PRIMARY_CONTAINER = Color.rgb(13, 61, 84);
    static final int ON_PRIMARY_CONTAINER = Color.rgb(196, 236, 255);
    static final int ON_SURFACE = Color.rgb(230, 234, 240);
    static final int ON_SURFACE_VAR = Color.rgb(156, 166, 178);
    static final int SECONDARY = Color.rgb(255, 183, 77);
    static final int OK = Color.rgb(108, 214, 140);
    static final int ON_RED = Color.rgb(255, 222, 218);
    static final int ERROR = Color.rgb(255, 138, 128);

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** A size from side to side: less on a screen narrower than the 10.25 inch units' 1280 dp, but not under three quarters. */
    static int wdp(Context c, float v) {
        float wide = c.getResources().getDisplayMetrics().widthPixels / (float) dp(c, 1280);
        return dp(c, v * Math.max(0.75f, Math.min(1, wide)));
    }

    static GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    static GradientDrawable outlined(int fill, int stroke, int width, float radius) {
        GradientDrawable g = round(fill, radius);
        g.setStroke(width, stroke);
        return g;
    }

    /** selected (Android calls it activated), disabled: null for the same as normal. */
    static Drawable states(Drawable normal, Drawable pressed, Drawable selected, Drawable disabled) {
        StateListDrawable s = new StateListDrawable();
        if (disabled != null) s.addState(new int[] {-android.R.attr.state_enabled}, disabled);
        s.addState(new int[] {android.R.attr.state_pressed}, pressed);
        if (selected != null) s.addState(new int[] {android.R.attr.state_activated}, selected);
        s.addState(new int[0], normal);
        return s;
    }

    static TextView text(Context c, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        // the font is the one the head unit gives any app's text, never named here (Typeface.DEFAULT is another one on these units)
        if (bold) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** The 8-inch screen: there is less room beside the list. */
    static boolean narrow(Context c) {
        return wdp(c, 100) != dp(c, 100);
    }

    /** A trash can. */
    static Drawable bin(Context c, int color) {
        Path p = new Path();
        float[][] lines = {{4, 6, 20, 6}, {9, 6, 9, 3, 15, 3, 15, 6}, {6, 6, 7, 21, 17, 21, 18, 6}, {10, 10, 10, 17}, {14, 10, 14, 17}};
        for (float[] l : lines) {
            p.moveTo(l[0], l[1]);
            for (int i = 2; i < l.length; i += 2) p.lineTo(l[i], l[i + 1]);
        }
        ShapeDrawable d = new ShapeDrawable(new PathShape(p, 24, 24));
        d.getPaint().setColor(color);
        d.getPaint().setStyle(Paint.Style.STROKE);
        d.getPaint().setStrokeWidth(2);
        d.getPaint().setStrokeCap(Paint.Cap.ROUND);
        d.getPaint().setStrokeJoin(Paint.Join.ROUND);
        int s = dp(c, 24);
        d.setBounds(0, 0, s, s);
        return d;
    }

    static final int FILLED = 0, OUTLINED = 1, PLAIN = 2, RED = 3;

    static TextView button(Context c, int style, View.OnClickListener l) {
        TextView b = text(c, 18, style == FILLED ? ON_PRIMARY : style == RED ? ON_RED : PRIMARY, true);
        float r = dp(c, 20);
        int w = dp(c, 1.5f);
        if (style == FILLED)
            b.setBackground(states(round(PRIMARY, r), round(Color.rgb(130, 214, 250), r), null, round(SURFACE_TOP, r)));
        else if (style == RED)
            b.setBackground(states(round(Color.rgb(140, 29, 24), r), round(Color.rgb(172, 45, 38), r), null, null));
        else if (style == OUTLINED)
            b.setBackground(states(outlined(0, OUTLINE, w, r), outlined(SURFACE_HI, OUTLINE, w, r), null, outlined(0, SURFACE_HI, w, r)));
        else
            b.setBackground(states(round(0, r), round(SURFACE_TOP, r), null, null));
        b.setGravity(Gravity.CENTER);
        b.setPadding(wdp(c, 22), 0, wdp(c, 22), 0);
        b.setMinHeight(dp(c, 46));
        b.setOnClickListener(l);
        return b;
    }

    static TextView chip(Context c, View.OnClickListener l) {
        TextView t = text(c, 17, ON_SURFACE, false);
        float r = dp(c, 10);
        t.setBackground(states(outlined(0, OUTLINE, dp(c, 1), r), outlined(SURFACE_HI, OUTLINE, dp(c, 1), r), round(PRIMARY_CONTAINER, r), null));
        t.setGravity(Gravity.CENTER);
        t.setPadding(wdp(c, 14), 0, wdp(c, 14), 0);
        t.setMinHeight(dp(c, 42));
        t.setOnClickListener(l);
        return t;
    }

    static void pick(TextView chip, boolean on) {
        chip.setActivated(on);
        chip.setTextColor(on ? ON_PRIMARY_CONTAINER : ON_SURFACE);
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Layout values for a child of either: w and h in pixels or MATCH_PARENT/WRAP_CONTENT, the space before it in dp. */
    static LinearLayout.LayoutParams at(Context c, int w, int h, float weight, float left, float top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(wdp(c, left), dp(c, top), 0, 0);
        return p;
    }
}
