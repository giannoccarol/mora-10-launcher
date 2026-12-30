/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.content.Context;
import android.graphics.Rect;

import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.Ui;

/**
 * Where the frames stand on a page of that size, with what the settings say of them. The page
 * itself asks here, and so does the small phone of the settings: what it shows is what comes.
 *
 * <p>The frames are laid out as BB10 did. Two in a row: four fill a page and the rest is reached by
 * scrolling, as on its phones. Three in a row: everything stays on one page of two rows, as on
 * its wide square one; a seventh and an eighth frame are made room for by halving the height
 * of the last places, so that eight frames are four whole ones and four half ones.
 * Two in a row are as large as BB10's, up to a quarter higher than they are wide, where two
 * rows of them fit. On a square screen they do not: there the frames are lower, so that two
 * rows are whole. The settings have BB10's size there too, where the second row goes on below
 * the edge, and two whole rows on any screen.
 * With three rows chosen (Prefs.FRAME_ROWS) the page holds a third row of smaller frames: six
 * with two in a row, nine with three, and with three in a row the halving starts after nine.
 */
public final class FrameSlots {
    /** Height of a frame for its width where the screen is tall: BB10's 604 for 492. */
    private static final float UPRIGHT = 604f / 492f;

    /** How high the page of the frames was when it was last laid out, and on which screen. */
    private static int seen;
    private static int seenW;
    private static int seenH;

    public final int cols;
    public final int rows;
    private final int width;
    private final int page;
    private final int tileW;
    private final int tileH;

    /**
     * @param width of the page, in pixels
     * @param page its height
     */
    public FrameSlots(Context c, int width, int page) {
        this.width = width;
        this.page = page;
        cols = Prefs.frameCols(c);
        rows = Prefs.frameRows(c);
        tileW = (width - 2 * side() - (cols - 1) * gap()) / cols;
        tileH = tileH(cols == 2 && Prefs.frameFull(c));
    }

    /** The page has been laid out this high. With a keyboard up it is lower: that does not count. */
    static void seen(int height) {
        boolean same = seenW == Ui.screenW && seenH == Ui.screenH;
        seen = same ? Math.max(seen, height) : height;
        seenW = Ui.screenW;
        seenH = Ui.screenH;
    }

    /** The height of the page on this screen: as it was seen, or about what it will be. */
    public static int page() {
        boolean same = seen > 0 && seenW == Ui.screenW && seenH == Ui.screenH;
        return same ? seen : Ui.screenH - Ui.u(150);
    }

    int gap() {
        return Ui.u(cols == 3 ? 12 : 18);
    }

    private int side() {
        if (cols == 3) return Ui.u(Ui.widthUnits() < 620 ? 12 : 18);
        return Ui.widthUnits() < 620 ? Ui.u(18) : Ui.u(41);
    }

    private static int top() {
        return Ui.u(10);
    }

    int tileW() {
        return tileW;
    }

    private int tileH(boolean full) {
        if (full) {
            int two = (page - 2 * top() - gap()) / 2;
            int high = Math.max(tileW, Math.min(two, Math.round(tileW * UPRIGHT)));
            // On a page lower than one of them (a phone on its side) it is as high as the page.
            return Math.min(high, Math.max(Ui.u(120), page - 2 * top()));
        }
        // Two rows fill the page, or three when chosen. With two in a row the tiles stay close
        // to the shape of the square device's; with three they are upright, as on the wide one.
        int h = Math.max(Ui.u(rows == 3 ? 96 : 120), (page - 2 * top() - (rows - 1) * gap()) / rows);
        return Math.min(h, Math.round(tileW * (cols == 3 ? 1.35f : 0.83f)));
    }

    /** How high so many frames are together, with what is left free above and below them. */
    int height(int count) {
        int lines = cols == 3 ? Math.min(rows, (count + cols - 1) / cols) : (count + 1) / 2;
        return lines == 0 ? 0 : 2 * top() + lines * tileH + (lines - 1) * gap();
    }

    /** Where frame {@code index} of {@code count} stands. */
    public void slot(int index, int count, Rect out) {
        int place = index;
        int half = 0;
        if (cols == 3) {
            int places = cols * rows;
            // So many of the last places hold two frames, one above the other.
            int split = Math.max(0, Math.min(count, places * 2) - places);
            int whole = places - split;
            if (index >= whole + split) {
                place = index - split;
                half = 2;
            } else if (index >= whole) {
                half = 1;
            }
            place = Math.min(place, places - 1);
        }
        int left = side() + place % cols * (tileW + gap());
        int top = top() + place / cols * (tileH + gap());
        if (half == 0) {
            out.set(left, top, left + tileW, top + tileH);
        } else {
            int hh = (tileH - gap()) / 2;
            if (half == 1) out.set(left, top, left + tileW, top + hh);
            else out.set(left, top + tileH - hh, left + tileW, top + tileH);
        }
    }
}
