/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import io.github.giannoccarol.mora10.hub.Accounts;

import java.util.List;

/**
 * The marks of the BB10 peek: the accounts that have something new, one above the other, each with
 * its count under it. The home draws them on the wallpaper beside itself ({@link HomeRoot}), and
 * {@link EdgePeek} over another app.
 */
final class PeekStrip {
    /** How wide the strip is, and how much of its height a mark takes, in units. */
    static final int WIDTH = 92;
    private static final int STEP = 104;
    /** On the wallpaper, as the page marks and the names of the icons: white, with a shadow. */
    private static final int DARK = 0xB0000000;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();

    /**
     * Draws as many marks as there is room for.
     *
     * @param cx the middle of the strip
     * @param ink of the glyphs and the counts
     * @param shaded they stand on the wallpaper, and need a shadow to be seen
     */
    void draw(Canvas c, List<Accounts.Account> peek, float cx, float height, int ink, boolean shaded) {
        paint.setStyle(Paint.Style.FILL);
        float step = Ui.uf(STEP);
        int n = Math.min(peek.size(), Math.max(1, (int) (height / step)));
        float top = (height - n * step) / 2f;
        float s = Ui.uf(46);
        for (int i = 0; i < n; i++) {
            Accounts.Account a = peek.get(i);
            float cy = top + i * step + step / 2f;
            if (a.icon != null) {
                rect.set(cx - s / 2, cy - s / 2 - Ui.uf(10), cx + s / 2, cy + s / 2 - Ui.uf(10));
                if (shaded) Shade.picture(c, a.icon, rect.left, rect.top + Ui.uf(1), s, Ui.uf(4), DARK);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(a.icon, null, rect, paint);
            } else if (a.glyph != null) {
                if (shaded) Shade.glyph(c, a.glyph, cx - s / 2, cy - s / 2 - Ui.uf(9), s, 1.8f, Ui.uf(4), DARK);
                paint.setColor(ink);
                Glyph.draw(c, a.glyph, cx - s / 2, cy - s / 2 - Ui.uf(10), s, paint, 1.8f, scratch);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ink);
            paint.setTypeface(Ui.semibold);
            paint.setTextSize(Ui.uf(23));
            paint.setTextAlign(Paint.Align.CENTER);
            String count = String.valueOf(a.unread);
            if (shaded) Shade.word(c, count, cx, cy + s / 2 + Ui.uf(17), paint, Ui.uf(4), DARK);
            c.drawText(count, cx, cy + s / 2 + Ui.uf(16), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }
}
