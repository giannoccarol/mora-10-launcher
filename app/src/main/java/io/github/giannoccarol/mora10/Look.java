/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.EditText;

/**
 * The look of everything that opens over the home: menus, the Hub, conversations, search.
 *
 * It grows out of the launcher's icon. Panels float clear of the screen edges with wide corners;
 * things one can press are shaped like the keys of the berry; one accent ({@link Accent}: a blue a
 * little deeper than that of its leaves with white on it, or a colour of the user's) marks what is
 * new or primary: on the home too, where it is the colour of the counts on icons and frames. Light or dark follows the system unless the
 * user fixed one; dark turns black where LineageOS's black theme ("Pure black") is on.
 *
 * Corners come in three sizes and no other: {@link #R_SMALL}, {@link #R_KEY}, {@link #R_PANEL}.
 * Beside them there is the circle (the disc that writes, round keys, faces, counts on the home)
 * and the pill, kept for the search bar, which grows out of a mark of the page indicator, and
 * for switches. The cards of the first-launch guide keep corners of their own.
 */
public final class Look {
    /** Corners of small things: the square behind a row's icon, a count, a day picked. */
    public static final float R_SMALL = 12;
    /** Corners of what is pressed or written in: keys, lit rows, bubbles, fields, frames. */
    public static final float R_KEY = 20;
    /** Corners of what holds other things: panels, the open folder, groups, cards of widgets. */
    public static final float R_PANEL = 30;
    /**
     * How far inside a panel or a group a lit row lies: with this its corner ({@link #R_KEY})
     * follows the panel's ({@link #R_PANEL}), one inside the other.
     */
    public static final float LIT_INSET = R_PANEL - R_KEY;
    /** The accent as a fill and the ink on it: the same in every theme, and on the home. */
    private static volatile int fill = Accent.BLUE;
    private static volatile int ink = 0xFFFFFFFF;
    /** 0 while the counts have no colour of their own. */
    private static volatile int count;

    /** The accent as a fill, for what is drawn on the home and has no look of its own. */
    public static int fill() {
        return fill;
    }

    /** What is written on {@link #fill()}. */
    public static int ink() {
        return ink;
    }

    /** The accent for a dot or a line on the home, where a fill as dark as the home would not be seen. */
    public static int dot() {
        return Accent.lost(fill, Ui.BG) ? Accent.words(fill, true, Ui.BG) : fill;
    }

    /** The counts of what is new on the home: in the accent, or in a colour chosen for them alone. */
    public static int count() {
        return count == 0 ? fill : count;
    }

    /** What is written on {@link #count()}. */
    public static int countInk() {
        return Accent.ink(count());
    }

    /** The same for a dot, which has nothing written on it. */
    static int countDot() {
        return count == 0 ? dot() : count;
    }

    /** The thin line of {@link #rimOnHome}, round a count. */
    public static void rimOnCount(Canvas c, float x, float y, float radius, Paint p, float amount) {
        if (Accent.lost(count(), Ui.BG)) rim(c, x - radius, y - radius, x + radius, y + radius, radius, p, 0x80FFFFFF, amount);
    }

    /** Takes the accent from the settings: at the start, and each time a look is made. */
    public static void readAccent(Context c) {
        count = Prefs.get(c).getInt(Prefs.COUNT_COLOUR, 0);
        int chosen = Prefs.accent(c);
        if (chosen == fill) return;
        ink = Accent.ink(chosen);
        fill = chosen;
    }

    /** The thin line round a count on the home, when the accent is as dark as the home is. */
    public static void rimOnHome(Canvas c, float x, float y, float radius, Paint p, float amount) {
        if (Accent.lost(fill, Ui.BG)) rim(c, x - radius, y - radius, x + radius, y + radius, radius, p, 0x80FFFFFF, amount);
    }

    private static void rim(Canvas c, float l, float t, float r, float b, float radius, Paint p, int colour, float amount) {
        float wide = Ui.uf(2);
        float in = wide / 2f;
        int before = p.getColor();
        Paint.Style style = p.getStyle();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(wide);
        p.setColor(Ui.withAlpha(colour, (colour >>> 24) / 255f * Math.max(0f, Math.min(1f, amount))));
        c.drawRoundRect(l + in, t + in, r - in, b - in, radius - in, radius - in, p);
        p.setStyle(style);
        p.setColor(before);
    }

    /** The colours an account of the Hub can be told by: blue, green, orange, pink, violet. */
    public static final int[] MARKS = {0xFF0092CC, 0xFF4FA83D, 0xFFE88B1A, 0xFFDD4B8E, 0xFF8A63D2};

    public final boolean dark;
    /** Dark with LineageOS's black theme: black behind and on panels, neutral grey keys. */
    public final boolean black;
    /** Behind everything. */
    public final int base;
    /** Panels and grouped lists. */
    public final int surface;
    /** A key at rest, and the incoming chat bubble. */
    public final int key;
    public final int text;
    public final int textDim;
    public final int textFaint;
    public final int line;
    /** Accent for text, icons and dots. */
    public final int accent;
    /** Accent as a fill (focused key, main action, own chat bubble), and the ink that sits on it. */
    public final int accentFill;
    public final int onAccent;
    /**
     * The thin line round what the accent fills, 0 in nearly every colour: black would be lost on
     * the dark panels, and white on the light ones. {@link #rim} draws it.
     */
    public final int edge;
    /** The accent for a line of its own, such as a frame: the fill, or where that would be lost the words' colour. */
    public final int accentLine;
    /** A quiet accent container (current choice, counters) and its text. */
    public final int tonal;
    public final int tonalText;
    /** One of the grains the widgets count with, empty; those that are full are {@link #accentLine}. */
    public final int grain;
    /** A full grain that stands among others the colour of the words: the accent, unless the two look alike. */
    public final int spent;
    /** The full grain that is now, among those that are past: the accent a step nearer to the words. */
    public final int bright;
    /** The same for words. */
    public final int brightWords;
    public final int danger;
    public final int dangerTonal;
    public final int scrim;

    /** The light of a menu on what deletes; white reads on it, on any theme. */
    public static final int DANGER_FILL = 0xFFC62F24;

    private Look(boolean dark, boolean black) {
        this(dark, black, fill);
    }

    private Look(boolean dark, boolean black, int fill) {
        this.dark = dark;
        this.black = dark && black;
        accentFill = fill;
        onAccent = Accent.ink(accentFill);
        if (this.black) {
            // The same values as the shade of the bb2droid ROM with the black theme
            // (blackshade/ of its Android 11 device tree).
            base = 0xFF000000;
            surface = 0xFF000000;
            key = 0xFF1A1A1A;
            text = 0xFFEEEEEE;
            textDim = 0xFFA0A0A0;
            textFaint = 0xFF707070;
            line = 0x24FFFFFF;
            danger = 0xFFFF6B5E;
            dangerTonal = 0xFF3B1C1E;
            scrim = 0xCC000000;
        } else if (dark) {
            base = 0xFF080A10;
            surface = 0xFF141822;
            key = 0xFF232939;
            text = 0xFFEEF1F7;
            textDim = 0xFF9AA3B5;
            textFaint = 0xFF687083;
            line = 0x16FFFFFF;
            danger = 0xFFFF6B5E;
            dangerTonal = 0xFF3B1C1E;
            scrim = 0xB8000000;
        } else {
            base = 0xFFF1F3F7;
            surface = 0xFFFFFFFF;
            key = 0xFFE4E8F0;
            text = 0xFF10131A;
            textDim = 0xFF566074;
            textFaint = 0xFF8A93A5;
            line = 0x17000000;
            danger = 0xFFC62F24;
            dangerTonal = 0xFFFBE2DF;
            scrim = 0x80000000;
        }
        // On the panels of the dark theme, a little lighter than black ones: read on both.
        accent = Accent.words(accentFill, dark, dark ? 0xFF141822 : surface);
        boolean lost = Accent.lost(accentFill, surface) || Accent.lost(accentFill, base);
        edge = lost ? Ui.withAlpha(text, 0.42f) : 0;
        accentLine = lost ? accent : accentFill;
        grain = this.black ? 0xFF2C2C2C : dark ? 0xFF2C3447 : 0xFFD5DBE6;
        boolean alike = Math.abs(Color.red(accentLine) - Color.red(text)) < 64
                && Math.abs(Color.green(accentLine) - Color.green(text)) < 64
                && Math.abs(Color.blue(accentLine) - Color.blue(text)) < 64;
        spent = alike ? Ui.blend(text, grain, 0.55f) : accentLine;
        int step = Ui.blend(accentLine, dark ? 0xFFFFFFFF : 0xFF000000, dark ? 0.38f : 0.22f);
        // White and black have no step that way: they take it the other.
        if (Accent.contrast(step, accentLine) < 1.2) step = Ui.blend(accentLine, dark ? 0xFF000000 : 0xFFFFFFFF, 0.35f);
        bright = step;
        brightWords = Accent.words(step, dark, dark ? 0xFF141822 : surface);
        tonal = quiet(accentFill, lost);
        tonalText = Accent.onGround(accentFill, dark, tonal);
    }

    /** The same look with another accent: for where one is tried. */
    Look with(int fill) {
        return new Look(dark, black, fill);
    }

    /** The quiet accent container for an accent, {@code lost} on the panels or not. */
    int quiet(int fill, boolean lost) {
        int grey = !lost ? 0 : black ? 0xFF2E2E2E : dark ? 0xFF2F3546 : 0xFFD3D8E2;
        return Accent.ground(fill, dark, black ? 0xFF0A0A0A : base, grey);
    }

    /**
     * Draws the line round a shape that the accent has just filled, where the colour alone would
     * be lost; nothing otherwise. The paint is left as it was.
     *
     * @param amount 0 to 1, how much of the accent there is: for a light that comes and goes
     */
    public void rim(Canvas c, RectF r, float radius, Paint p, float amount) {
        if (edge != 0 && amount > 0f) rim(c, r.left, r.top, r.right, r.bottom, radius, p, edge, amount);
    }

    /** The same round a circle. */
    public void rim(Canvas c, float x, float y, float radius, Paint p) {
        if (edge != 0) rim(c, x - radius, y - radius, x + radius, y + radius, radius, p, edge, 1f);
    }

    public static Look get(Context c) {
        readAccent(c);
        int mode = Prefs.get(c).getInt(Prefs.HUB_THEME, 0);
        if (mode == 1) return of(false, false);
        if (mode == 2) return of(true, blackTheme(c));
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        boolean dark = night == Configuration.UI_MODE_NIGHT_YES;
        return of(dark, dark && blackTheme(c));
    }

    private static volatile Look last;

    /**
     * The look with the accent there is now: the same one as the last time while nothing has
     * changed. It is asked for at every frame of some movements, and its colours take a while to
     * work out.
     */
    private static Look of(boolean dark, boolean black) {
        Look l = last;
        if (l == null || l.dark != dark || l.black != black || l.accentFill != fill) last = l = new Look(dark, black);
        return l;
    }

    /** LineageOS keeps its settings in a provider of its own; elsewhere there is none. */
    private static final Uri LINEAGE_SETTINGS = Uri.parse("content://lineagesettings");
    private static final String BLACK_THEME = "berry_black_theme";
    /** The last value read, null until read or after the setting changed. */
    private static volatile Boolean sBlackTheme;
    private static boolean sWatching;

    /**
     * Whether LineageOS's black theme is on (LineageSettings.System.BERRY_BLACK_THEME), read with
     * the provider's own get call, which any app may make. False on systems without it. Turning it
     * on or off also switches an overlay of the framework, so the activities start again and read
     * the new value.
     */
    static boolean blackTheme(Context c) {
        Boolean cached = sBlackTheme;
        if (cached != null) return cached;
        boolean on = false;
        try {
            Bundle b = c.getContentResolver().call(LINEAGE_SETTINGS, "GET_system", BLACK_THEME, null);
            on = b != null && "1".equals(b.getString("value"));
            watch(c.getApplicationContext());
        } catch (RuntimeException e) {
            // no LineageOS settings provider (another system), or it refused the call
        }
        sBlackTheme = on;
        return on;
    }

    private static synchronized void watch(Context app) {
        if (sWatching) return;
        sWatching = true;
        app.getContentResolver().registerContentObserver(
                Uri.parse("content://lineagesettings/system/" + BLACK_THEME), false,
                new ContentObserver(new Handler(Looper.getMainLooper())) {
                    @Override
                    public void onChange(boolean selfChange) {
                        sBlackTheme = null;
                    }
                });
    }

    /** A floating panel: wide corners and a hairline that separates it from what is behind. */
    public GradientDrawable sheet() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(surface);
        d.setCornerRadius(Ui.uf(R_PANEL));
        d.setStroke(Math.max(1, Ui.u(1.5f)), line);
        return d;
    }

    /**
     * The light behind a row of a group while it is pressed, has the focus or is chosen: the
     * quiet accent, with the corners of a key, {@link #LIT_INSET} inside the group.
     */
    public android.graphics.drawable.Drawable litRow() {
        return lit(Ui.u(LIT_INSET), Ui.u(4));
    }

    /** The same light for a key that is words alone: it takes the whole of the key. */
    public android.graphics.drawable.Drawable litKey() {
        return lit(0, 0);
    }

    private android.graphics.drawable.Drawable lit(int side, int above) {
        android.graphics.drawable.StateListDrawable d = new android.graphics.drawable.StateListDrawable();
        android.graphics.drawable.Drawable on =
                new android.graphics.drawable.InsetDrawable(keycap(tonal, R_KEY), side, above, side, above);
        d.addState(new int[] {android.R.attr.state_pressed}, on);
        d.addState(new int[] {android.R.attr.state_focused}, on);
        d.addState(new int[] {android.R.attr.state_selected}, on);
        d.addState(new int[] {}, new android.graphics.drawable.ColorDrawable(0x00000000));
        // Lit and dark again in the time every touch takes: the same as the keys (Motion).
        d.setEnterFadeDuration(Motion.TOUCH);
        d.setExitFadeDuration(Motion.TOUCH);
        return d;
    }

    /** The mark of where one writes, its handles and what is picked out, in a colour of the user's. */
    public void mark(EditText e) {
        mark(e, accent);
    }

    /** The same where it is written on the home, which is dark in every theme. */
    public static void markOnHome(EditText e) {
        mark(e, Accent.words(fill, true, Ui.BG));
    }

    private static void mark(EditText e, int accent) {
        // Android's own drawings, in the blue of the theme (res/values/styles.xml).
        if (fill == Accent.BLUE) return;
        e.setHighlightColor(Ui.withAlpha(fill, 0.4f));
        e.setTextCursorDrawable(tinted(e.getTextCursorDrawable(), accent));
        e.setTextSelectHandle(tinted(e.getTextSelectHandle(), accent));
        e.setTextSelectHandleLeft(tinted(e.getTextSelectHandleLeft(), accent));
        e.setTextSelectHandleRight(tinted(e.getTextSelectHandleRight(), accent));
    }

    private static Drawable tinted(Drawable d, int accent) {
        if (d == null) return new ColorDrawable(accent);
        d = d.mutate();
        d.setTint(accent);
        return d;
    }

    public GradientDrawable keycap(int color, float radiusUnits) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(Ui.uf(radiusUnits));
        return d;
    }

    /** A steady colour for a person or app, taken from its name: the disc behind an initial. */
    public int avatar(String seed) {
        int h = seed == null ? 0 : seed.hashCode();
        float[] hues = {196f, 168f, 228f, 262f, 32f, 338f};
        float hue = hues[Math.abs(h % hues.length)];
        return Color.HSVToColor(new float[] {hue, dark ? 0.50f : 0.42f, dark ? 0.56f : 0.78f});
    }
}
