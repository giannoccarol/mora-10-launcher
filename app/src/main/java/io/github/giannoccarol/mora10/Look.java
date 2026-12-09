/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

/**
 * The look of everything that opens over the home: menus, the Hub, conversations, search.
 *
 * It grows out of the launcher's icon. Panels float clear of the screen edges with wide corners;
 * things one can press are shaped like the keys of the berry; one accent, the blue of its leaves,
 * marks what is new or primary. Light or dark follows the system unless the user fixed one.
 */
public final class Look {
    public final boolean dark;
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

    private Look(boolean dark) {
        this.dark = dark;
        accentFill = 0xFF19B8F0;
        onAccent = 0xFF04121A;
        if (dark) {
            base = 0xFF080A10;
            surface = 0xFF141822;
            key = 0xFF232939;
            text = 0xFFEEF1F7;
            textDim = 0xFF9AA3B5;
            textFaint = 0xFF687083;
            line = 0x16FFFFFF;
            accent = 0xFF2BC2F5;
            tonal = 0xFF10384C;
            tonalText = 0xFF7FDCFB;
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
            accent = 0xFF0A7DBB;
            tonal = 0xFFD6F0FC;
            tonalText = 0xFF075E8E;
            danger = 0xFFC62F24;
            dangerTonal = 0xFFFBE2DF;
            scrim = 0x80000000;
        }
    }

    public static Look get(Context c) {
        int mode = Prefs.get(c).getInt(Prefs.HUB_THEME, 0);
        if (mode == 1) return new Look(false);
        if (mode == 2) return new Look(true);
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return new Look(night == Configuration.UI_MODE_NIGHT_YES);
    }

    /** A floating panel: wide corners and a hairline that separates it from what is behind. */
    public GradientDrawable sheet() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(surface);
        d.setCornerRadius(Ui.uf(30));
        d.setStroke(Math.max(1, Ui.u(1.5f)), line);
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
