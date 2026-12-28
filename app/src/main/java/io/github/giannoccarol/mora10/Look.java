/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * The look of everything that opens over the home: menus, the Hub, conversations, search.
 *
 * It grows out of the launcher's icon. Panels float clear of the screen edges with wide corners;
 * things one can press are shaped like the keys of the berry; one accent, a blue a little deeper
 * than that of its leaves, with white on it, marks what is new or primary: on the home too, where
 * it is the colour of the counts on icons and frames. Light or dark follows the system unless the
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
    public static final int ACCENT_FILL = 0xFF0092CC;
    public static final int ON_ACCENT = 0xFFFFFFFF;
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
    /** A quiet accent container (current choice, counters) and its text. */
    public final int tonal;
    public final int tonalText;
    public final int danger;
    public final int dangerTonal;
    public final int scrim;

    private Look(boolean dark, boolean black) {
        this.dark = dark;
        this.black = dark && black;
        accentFill = ACCENT_FILL;
        onAccent = ON_ACCENT;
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
            accent = 0xFF27A3D4;
            tonal = 0xFF082C3B;
            tonalText = 0xFF73C3E3;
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
            accent = 0xFF27A3D4;
            tonal = 0xFF062C3F;
            tonalText = 0xFF73C3E3;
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
            accent = 0xFF007BAD;
            tonal = 0xFFD1EBF6;
            tonalText = 0xFF005070;
            danger = 0xFFC62F24;
            dangerTonal = 0xFFFBE2DF;
            scrim = 0x80000000;
        }
    }

    public static Look get(Context c) {
        int mode = Prefs.get(c).getInt(Prefs.HUB_THEME, 0);
        if (mode == 1) return new Look(false, false);
        if (mode == 2) return new Look(true, blackTheme(c));
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        boolean dark = night == Configuration.UI_MODE_NIGHT_YES;
        return new Look(dark, dark && blackTheme(c));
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
