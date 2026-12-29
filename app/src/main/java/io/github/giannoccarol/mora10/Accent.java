/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.graphics.Color;

/**
 * The one accent of the launcher, made out of the colour the user chose ({@link Prefs#ACCENT}): the
 * colour itself for what is filled, the ink that is read on it, and the shades of it for words and
 * quiet grounds, which have to be read on a light panel and on a dark one.
 *
 * <p>Out of the box it is the blue of the berry's leaves, a little deeper. The other shades were
 * chosen for that blue and are worked out the same way for any other; a colour that would be too
 * pale or too dark for words goes on being changed until they can be read. Any colour may be
 * chosen, from white to black ({@link Berry}): one that would be lost on the panels, as black is on
 * dark ones, gets a thin line round what it fills, and its quiet grounds are grey.
 */
public final class Accent {
    public static final int BLUE = 0xFF0092CC;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;
    private static final int INK = 0xFF10131A;

    private Accent() {}

    /**
     * What is written or drawn on the colour. White, also on the blue where it is no more than
     * clear enough; dark on a colour as pale as a yellow.
     */
    static int ink(int fill) {
        return contrast(WHITE, fill) >= 2.9 ? WHITE : INK;
    }

    /** For words, icons and dots on a panel. */
    static int words(int fill, boolean dark, int panel) {
        return clear(Ui.blend(fill, dark ? WHITE : BLACK, 0.1542f), dark, panel, dark ? 5.5 : 4.5);
    }

    /** Whether a shape of this colour can hardly be told from what is behind it. */
    static boolean lost(int fill, int behind) {
        return contrast(fill, behind) < 1.5;
    }

    /**
     * A quiet ground, on a panel.
     *
     * @param grey what it is instead, with a little of the words' colour, when the accent is as
     *     dark or as light as the panels themselves; 0 when it is not
     */
    static int ground(int fill, boolean dark, int behind, int grey) {
        if (grey != 0) return Ui.blend(grey, words(fill, dark, behind), 0.08f);
        return dark ? Ui.blend(behind, fill, 0.25f) : Ui.blend(WHITE, fill, 0.18f);
    }

    /** What is written on that ground. */
    static int onGround(int fill, boolean dark, int ground) {
        return clear(Ui.blend(fill, dark ? WHITE : BLACK, 0.45f), dark, ground, 6);
    }

    private static int clear(int colour, boolean dark, int on, double enough) {
        for (int i = 0; i < 40 && contrast(colour, on) < enough; i++) {
            colour = Ui.blend(colour, dark ? WHITE : BLACK, 0.06f);
        }
        return colour;
    }

    static double contrast(int a, int b) {
        double x = Color.luminance(a) + 0.05;
        double y = Color.luminance(b) + 0.05;
        return x > y ? x / y : y / x;
    }
}
