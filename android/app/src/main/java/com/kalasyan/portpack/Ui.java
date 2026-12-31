package com.kalasyan.portpack;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Sizes, colours and small widgets. One unit is 1/420 of the screen's height: the same design on a phone, a handheld
 *  and a tablet. */
final class Ui {
    static final int TEXT = 0xFFF4F6FB, DIM = 0xB3E3E8F4, FAINT = 0x1FFFFFFF;
    private static Typeface sTitle;
    final Context c;
    final float unit;

    Ui(Activity a) {
        c = a;
        DisplayMetrics m = a.getResources().getDisplayMetrics();
        int w = Math.max(m.widthPixels, m.heightPixels), h = Math.min(m.widthPixels, m.heightPixels);
        unit = Math.min(h / 420f, w / 720f);
    }

    int u(float v) {
        return Math.round(v * unit);
    }

    static int alpha(int color, int a) {
        return color & 0xFFFFFF | a << 24;
    }

    Typeface title(int weight) {
        if (sTitle == null)
            sTitle = Typeface.createFromAsset(c.getAssets(), "oxanium.ttf");
        return new Typeface.Builder(c.getAssets(), "oxanium.ttf").setFontVariationSettings("'wght' " + weight).setWeight(weight).build();
    }

    TextView text(String s, float size, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * unit);
        t.setIncludeFontPadding(false);
        if (weight > 0)
            t.setTypeface(title(weight));
        return t;
    }

    GradientDrawable box(int fill, float radius, int stroke, float width) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(u(radius));
        if (width > 0)
            d.setStroke(Math.max(1, u(width)), stroke);
        return d;
    }

    static Drawable focusable(Drawable normal, Drawable focused) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_focused}, focused);
        s.addState(new int[] {android.R.attr.state_pressed}, focused);
        s.addState(new int[] {}, normal);
        return s;
    }

    TextView button(String label, int accent, boolean main, View.OnClickListener l) {
        TextView t = text(label, 14, main ? 0xFF14100A : TEXT, 700);
        t.setGravity(Gravity.CENTER);
        t.setPadding(u(20), 0, u(20), 0);
        t.setMinHeight(u(40));
        t.setMinWidth(u(main ? 130 : 0));
        t.setBackground(focusable(box(main ? alpha(accent, 0xE0) : FAINT, 20, 0, 0),
            box(main ? accent : 0x3DFFFFFF, 20, Color.WHITE, 2)));
        t.setFocusable(true);
        t.setOnClickListener(l);
        t.setOnFocusChangeListener((v, f) -> v.animate().scaleX(f ? 1.05f : 1).scaleY(f ? 1.05f : 1).setDuration(120));
        return t;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        return l;
    }

    static LinearLayout.LayoutParams at(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    /** A button's round badge and what it does: the hints at the bottom. */
    View hint(String key, String label) {
        LinearLayout r = row();
        TextView k = text(key, 10, 0xFF10131C, 700);
        k.setGravity(Gravity.CENTER);
        k.setBackground(box(0xD9FFFFFF, 9, 0, 0));
        k.setMinWidth(u(18));
        k.setPadding(u(5), 0, u(5), 0);
        r.addView(k, new LinearLayout.LayoutParams(-2, u(18)));
        r.addView(text(label, 11, DIM, 0), at(-2, -2, u(6), 0, u(16), 0));
        return r;
    }

    static void immersive(Activity a) {
        immersive(a.getWindow());
    }

    static void immersive(android.view.Window w) {
        View d = w.getDecorView();
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController i = d.getWindowInsetsController();
            if (i != null) {
                i.hide(WindowInsets.Type.systemBars());
                i.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else
            d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
}
