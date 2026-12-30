/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.frames.FrameSlots;
import io.github.giannoccarol.mora10.frames.FrameView;

/**
 * Active Frames as the settings have them now. Every measure is the page's own ({@link FrameSlots},
 * {@link FrameView}), made as much smaller as the phone is: what is cut off below is what the page
 * is scrolled for.
 */
final class FramesPreview extends PhonePreview {
    /** Of the colours, those a frame is given, one after the other. */
    private static final int[] TINTS = {0, 1, 3, 4, 6, 2, 7, 5, 0};
    /** The frame that has something new. */
    private static final int NEWS = 1;
    private final Look look;
    private final Rect slot = new Rect();
    private final Path tile = new Path();
    private FrameSlots slots;
    /** The size of an icon, without and with words under it, and the ground: from the one before to the one chosen. */
    private final float[] from = new float[3];
    private final float[] to = new float[3];

    FramesPreview(Context c) {
        super(c);
        look = Look.get(c);
    }

    /** Reads the settings again. */
    void update() {
        boolean first = slots == null;
        for (int i = 0; i < to.length; i++) from[i] = at(i);
        slots = new FrameSlots(getContext(), Ui.screenW, FrameSlots.page());
        slots.slot(0, 1, slot);
        int body = slot.height() - FrameView.footer();
        to[0] = FrameView.artSize(body, false);
        to[1] = FrameView.artSize(body, FrameView.roomForText(body));
        to[2] = FrameView.solid(getContext());
        if (first) System.arraycopy(to, 0, from, 0, to.length);
        else changed();
        invalidate();
    }

    private float at(int i) {
        return from[i] + (to[i] - from[i]) * moved();
    }

    @Override
    void drawScreen(Canvas c) {
        if (slots == null) return;
        // Something for the frames to be seen through against: the rings of the launcher's wallpaper.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, sw * 0.012f));
        for (int i = 1; i < 14; i++) {
            paint.setColor(i % 4 == 0 ? Look.dot() : 0x66FFFFFF);
            c.drawCircle(sl + sw * 1.05f, st + sh * 1.02f, sw * 0.13f * i, paint);
        }
        paint.setStyle(Paint.Style.FILL);

        float k = Math.min(sw / Ui.screenW, sh / Ui.screenH);
        float page = FrameSlots.page() * k;
        float dock = Ui.u(108) * k;
        // What is neither page nor bottom row is the status bar, and the bar of the gestures.
        float rest = Math.max(0f, sh - page - dock);
        float top = st + rest * 0.6f;
        c.save();
        c.clipRect(sl, st, sl + sw, top + page);
        // With two in a row one line more than fits: where there is room for some of it, it shows.
        int count = slots.cols * (slots.rows + (slots.cols == 2 ? 1 : 0));
        for (int i = 0; i < count; i++) {
            slots.slot(i, count, slot);
            frame(c, i, sl + slot.left * k, top + slot.top * k, slot.width() * k, slot.height() * k, k);
        }
        c.restore();
        drawDock(c, dock + rest * 0.4f);
    }

    private void frame(Canvas c, int i, float x, float y, float w, float h, float k) {
        float solid = at(2);
        float foot = FrameView.footer() * k;
        float body = h - foot;
        float r = Ui.uf(Look.R_KEY) * k;
        int colour = COLOURS[TINTS[i % TINTS.length]];
        rect.set(x, y, x + w, y + h);
        tile.rewind();
        tile.addRoundRect(rect, r, r, Path.Direction.CW);
        c.save();
        c.clipPath(tile);
        paint.setColor(Ui.withAlpha(Ui.blend(colour, 0xFF10131A, 0.55f), solid));
        c.drawRect(x, y, x + w, y + body, paint);
        paint.setColor(Ui.withAlpha(look.surface, FrameView.solidStrip(solid)));
        c.drawRect(x, y + body, x + w, y + h, paint);
        c.restore();

        int real = Math.round(body / k);
        boolean words = i == NEWS && FrameView.roomForText(real);
        float side = at(words ? 1 : 0) * k;
        float up = y + FrameView.artTop(real, Math.round(side / k), words ? 2 : 0) * k;
        square(c, colour, x + (w - side) / 2f, up, side);
        if (words) {
            float line = up + side + Ui.uf(19) * k;
            bar(c, 0xFFFFFFFF, x + w * 0.3f, line, w * 0.4f, Ui.uf(12) * k);
            bar(c, 0xB3FFFFFF, x + w * 0.2f, line + Ui.uf(27) * k, w * 0.6f, Ui.uf(10) * k);
        }

        // The strip: the icon, the name and the cross.
        float small = foot * 0.7f;
        square(c, colour, x + foot * 0.2f, y + body + foot * 0.15f, small);
        bar(c, look.text, x + foot * 1.15f, y + body + foot * 0.36f, w * 0.34f, foot * 0.28f);
        paint.setColor(look.textDim);
        Glyph.draw(c, Glyph.CLOSE, x + w - foot * 0.85f, y + body + foot * 0.22f, foot * 0.56f, paint, 2.4f, scratch);
        paint.setStyle(Paint.Style.FILL);
        if (i == NEWS) {
            float dot = Ui.uf(18) * k;
            paint.setColor(Look.count());
            c.drawCircle(x + w - dot - Ui.uf(8) * k, y + dot + Ui.uf(8) * k, dot, paint);
        }
    }

    private void square(Canvas c, int colour, float x, float y, float side) {
        paint.setColor(colour);
        rect.set(x, y, x + side, y + side);
        c.drawRoundRect(rect, side * 0.28f, side * 0.28f, paint);
    }

    private void bar(Canvas c, int colour, float x, float y, float w, float h) {
        paint.setColor(colour);
        rect.set(x, y, x + w, y + h);
        c.drawRoundRect(rect, h / 2f, h / 2f, paint);
    }
}
