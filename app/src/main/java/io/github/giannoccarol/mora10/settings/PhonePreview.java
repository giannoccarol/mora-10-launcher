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
 * A small phone that shows what the home will look like with what is being chosen. It is drawn in
 * the hand of the launcher's pictures (ink outline, hard shadow) and in the shape of the real
 * screen; what is on that screen is drawn by {@link GridPreview} and {@link FramesPreview}.
 */
abstract class PhonePreview extends View {
    static final int[] COLOURS = {0xFF4F5BD5, 0xFFFF8A3D, 0xFF19B8F0, 0xFF4FD1A1, 0xFFFF4D6D, 0xFFFFD23F,
            0xFF9B8CFF, 0xFFFF6FA5, 0xFFFFFFFF};
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path scratch = new Path();
    final RectF rect = new RectF();
    private final Path screen = new Path();
    private final ValueAnimator pulse = ValueAnimator.ofFloat(0f, 1f);
    /** The screen inside the bezel, and how round it is. */
    float sl;
    float st;
    float sw;
    float sh;
    private float sr;

    PhonePreview(Context c) {
        super(c);
        pulse.setDuration(Motion.TOUCH);
        pulse.setInterpolator(Motion.CURVE);
        pulse.addUpdateListener(a -> invalidate());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Something else was chosen: what is on the screen moves to it. */
    final void changed() {
        pulse.start();
    }

    /** How far that move is, 0 to 1. */
    final float moved() {
        return pulse.isRunning() ? (float) pulse.getAnimatedValue() : 1f;
    }

    @Override
    protected void onDetachedFromWindow() {
        pulse.cancel();
        super.onDetachedFromWindow();
    }

    /** What is on the screen, which is where the fields say. */
    abstract void drawScreen(Canvas c);

    @Override
    protected void onDraw(Canvas c) {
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
        sl = left + bezel;
        st = top + bezel;
        sw = pw - 2 * bezel;
        sh = ph - 2 * bezel;
        sr = r * 0.62f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF1B2130);
        rect.set(sl, st, sl + sw, st + sh);
        c.drawRoundRect(rect, sr, sr, paint);
        c.save();
        screen.rewind();
        screen.addRoundRect(rect, sr, sr, Path.Direction.CW);
        c.clipPath(screen);
        drawScreen(c);
        c.restore();
        rect.set(sl, st, sl + sw, st + sh);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke * 0.8f);
        paint.setColor(Picture.INK);
        c.drawRoundRect(rect, sr, sr, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** The bottom row, so high: a shortcut in each corner, the page marks between them. */
    final void drawDock(Canvas c, float dock) {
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
    }
}
