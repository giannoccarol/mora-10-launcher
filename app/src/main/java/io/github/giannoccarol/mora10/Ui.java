/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

/**
 * Metrics, colours and type for the whole launcher.
 *
 * Sizes are written in "design units": one unit is one pixel on the Classic's screen (720 px wide
 * at 240 dpi), that is two thirds of a dp. They follow the display density, so text and controls
 * keep the same physical size on a denser or larger screen; layouts take the width they find.
 */
public final class Ui {
    private Ui() {}

    public static final int BG = 0xFF101010;
    public static final int PANEL = 0xFF1A1A1A;
    public static final int PANEL_HI = 0xFF262626;
    public static final int LINE = 0xFF303030;
    public static final int TEXT = 0xFFF4F4F4;
    public static final int TEXT_DIM = 0xFFA6A6A6;
    public static final int TEXT_FAINT = 0xFF6E6E6E;
    public static final int ACCENT = 0xFF0C9FE0;
    public static final int ACCENT_DARK = 0xFF07699A;
    public static final int DANGER = 0xFFD9382C;
    public static final int SCRIM = 0x66000000;

    public static float scale = 1f;
    public static int screenW = 720;
    public static int screenH = 720;
    public static Typeface regular = Typeface.DEFAULT;
    public static Typeface semibold = Typeface.DEFAULT_BOLD;
    public static Typeface light = Typeface.DEFAULT;

    private static boolean fontsLoaded;

    public static void init(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        // One unit is two thirds of a dp: exactly one pixel on the Classic (720 px wide at 240 dpi),
        // and the same physical size on any other screen, as the rest of the system does.
        scale = dm.density * (2f / 3f);
        // Very narrow layouts (a large "display size") still get the width the screens need.
        float narrowest = 440f;
        if (Math.min(screenW, screenH) / scale < narrowest) scale = Math.min(screenW, screenH) / narrowest;
        if (!fontsLoaded) {
            try {
                regular = c.getResources().getFont(R.font.source_sans_3_regular);
                semibold = c.getResources().getFont(R.font.source_sans_3_semibold);
                light = c.getResources().getFont(R.font.source_sans_3_light);
            } catch (RuntimeException e) {
                regular = Typeface.DEFAULT;
                semibold = Typeface.DEFAULT_BOLD;
                light = Typeface.DEFAULT;
            }
            fontsLoaded = true;
        }
    }

    /** Design units to pixels. */
    public static int u(float units) {
        return Math.round(units * scale);
    }

    public static float uf(float units) {
        return units * scale;
    }

    /** The screen's width in design units: 720 on the Classic, about 540 on a common phone. */
    public static float widthUnits() {
        return screenW / scale;
    }

    public static TextView label(Context c, float sizeUnits, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, uf(sizeUnits));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView line(Context c, float sizeUnits, int color, Typeface face) {
        TextView t = label(c, sizeUnits, color, face);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** Flat background that lights up when pressed or focused with the trackpad. */
    public static StateListDrawable selector(int normal, int active) {
        StateListDrawable d = new StateListDrawable();
        GradientDrawable on = new GradientDrawable();
        on.setColor(active);
        GradientDrawable off = new GradientDrawable();
        off.setColor(normal);
        d.addState(new int[] {android.R.attr.state_pressed}, on);
        d.addState(new int[] {android.R.attr.state_focused}, on);
        d.addState(new int[] {android.R.attr.state_selected}, on);
        d.addState(new int[] {}, off);
        // Lit at once, and it fades away after the finger: the same as the keys (Motion).
        d.setEnterFadeDuration(Motion.TAP);
        d.setExitFadeDuration(Motion.MOVE);
        return d;
    }

    public static GradientDrawable rect(int color, float radiusUnits) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(uf(radiusUnits));
        return d;
    }

    public static void pad(View v, float l, float t, float r, float b) {
        v.setPadding(u(l), u(t), u(r), u(b));
    }

    public static int blend(int from, int to, float t) {
        float it = 1f - t;
        int a = Math.round(((from >>> 24) & 0xFF) * it + ((to >>> 24) & 0xFF) * t);
        int r = Math.round(((from >> 16) & 0xFF) * it + ((to >> 16) & 0xFF) * t);
        int g = Math.round(((from >> 8) & 0xFF) * it + ((to >> 8) & 0xFF) * t);
        int b = Math.round((from & 0xFF) * it + (to & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int color, float alpha) {
        return (Math.round(alpha * 255) << 24) | (color & 0x00FFFFFF);
    }
}
