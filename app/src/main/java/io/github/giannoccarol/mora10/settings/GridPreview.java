/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Picture;
import io.github.giannoccarol.mora10.Ui;

/**
 * A small phone that shows what the home will look like with the grid being chosen: so many
 * columns and rows of icons of that size, with or without their names. It is drawn in the hand of
 * the launcher's pictures (ink outline, hard shadow) and in the shape of the real screen.
 */
final class GridPreview extends View {
    private static final int[] COLOURS = {0xFF4F5BD5, 0xFFFF8A3D, 0xFF19B8F0, 0xFF4FD1A1, 0xFFFF4D6D, 0xFFFFD23F,
            0xFF9B8CFF, 0xFFFF6FA5, 0xFFFFFFFF};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private final ValueAnimator pulse = ValueAnimator.ofFloat(0f, 1f);
    private int cols;
    private int rows;
    private int percent;
    private boolean names;

    GridPreview(Context c) {
        super(c);
        pulse.setDuration(Motion.SETTLE);
        pulse.setInterpolator(Motion.SPRING);
        pulse.addUpdateListener(a -> invalidate());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void set(int cols, int rows, int percent, boolean names) {
        boolean changed = this.cols != 0 && (cols != this.cols || rows != this.rows || percent != this.percent);
        this.cols = cols;
        this.rows = rows;
        this.percent = percent;
        this.names = names;
        if (changed) pulse.start();
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        pulse.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (cols <= 0 || rows <= 0) return;
        float w = getWidth();
        float h = getHeight();
        float shadow = Ui.uf(6);
        float stroke = Ui.uf(3.6f);
        // The phone takes the shape of the real screen, as large as fits.
        float aspect = Math.max(0.45f, Math.min(1.1f, Ui.screenW / (float) Math.max(1, Ui.screenH)));
        float ph = h - shadow - stroke;
        float pw = ph * aspect;
        if (pw > w - shadow - stroke) {
            pw = w - shadow - stroke;
            ph = pw / aspect;
        }
        float left = (w - pw - shadow) / 2f + stroke / 2f;
        float top = (h - ph - shadow) / 2f + stroke / 2f;
        float r = Math.min(pw, ph) * 0.1f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Picture.INK);
        rect.set(left + shadow, top + shadow, left + pw + shadow, top + ph + shadow);
        c.drawRoundRect(rect, r, r, paint);
        rect.set(left, top, left + pw, top + ph);
        paint.setColor(0xFFFFF8EA);
        c.drawRoundRect(rect, r, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(Picture.INK);
        c.drawRoundRect(rect, r, r, paint);

        // The screen inside its bezel.
        float bezel = Math.min(pw, ph) * 0.055f;
        float sl = left + bezel;
        float st = top + bezel;
        float sw = pw - 2 * bezel;
        float sh = ph - 2 * bezel;
        float sr = r * 0.62f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF1B2130);
        rect.set(sl, st, sl + sw, st + sh);
        c.drawRoundRect(rect, sr, sr, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke * 0.8f);
        paint.setColor(Picture.INK);
        c.drawRoundRect(rect, sr, sr, paint);
        paint.setStyle(Paint.Style.FILL);

        // The bottom row: a shortcut in each corner, the page marks between them.
        float dock = sh * 0.13f;
        float dy = st + sh - dock * 0.62f;
        float g = dock * 0.62f;
        paint.setColor(0xFFFFFFFF);
        Glyph.draw(c, Glyph.PHONE, sl + sw * 0.07f, dy - g / 2f, g, paint, 2.6f, scratch);
        Glyph.draw(c, Glyph.CAMERA, sl + sw * 0.93f - g, dy - g / 2f, g, paint, 2.6f, scratch);
        paint.setStyle(Paint.Style.FILL);
        float dot = dock * 0.09f;
        paint.setColor(0xFF8E97AC);
        c.drawCircle(sl + sw / 2f - dot * 5f, dy, dot, paint);
        c.drawCircle(sl + sw / 2f + dot * 5f, dy, dot, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(sl + sw / 2f, dy, dot * 1.6f, paint);

        // The icons.
        float pad = sw * 0.05f;
        float gw = sw - 2 * pad;
        float gh = sh - dock - pad * 1.4f;
        float cw = gw / cols;
        float ch = gh / rows;
        float room = Math.min(cw, ch * (names ? 0.74f : 0.9f));
        float side = Math.min(room * 0.96f, room * 0.64f * percent / 100f);
        float p = pulse.isRunning() ? (float) pulse.getAnimatedValue() : 1f;
        side *= 0.82f + 0.18f * p;
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < cols; i++) {
                int n = j * cols + i;
                // The last page of a phone is rarely full: the last row stops half way.
                if (j == rows - 1 && rows > 1 && i > cols / 2) continue;
                float cx = sl + pad + cw * (i + 0.5f);
                float cy = st + pad * 0.9f + ch * (j + 0.5f) - (names ? ch * 0.08f : 0f);
                paint.setColor(COLOURS[(n * 4 + j) % COLOURS.length]);
                rect.set(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f);
                c.drawRoundRect(rect, side * 0.28f, side * 0.28f, paint);
                if (names) {
                    paint.setColor(0x99FFFFFF);
                    float lw = Math.min(cw * 0.56f, side * 0.9f);
                    float ly = cy + side / 2f + Math.max(Ui.uf(3), ch * 0.09f);
                    float lh = Math.max(Ui.uf(2), ch * 0.045f);
                    rect.set(cx - lw / 2f, ly, cx + lw / 2f, ly + lh);
                    c.drawRoundRect(rect, lh / 2f, lh / 2f, paint);
                }
            }
        }
    }
}
