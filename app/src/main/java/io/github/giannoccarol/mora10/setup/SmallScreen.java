/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.setup;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Picture;
import io.github.giannoccarol.mora10.Ui;

/**
 * The picture of a step of the guide that can be tried with a finger: a small phone screen drawn
 * like the guide's other pictures (tools/setup_art.py), a line of words near its foot, and rings
 * that spread from the place to touch until it has been tried once.
 */
abstract class SmallScreen extends ViewGroup {
    static final int INK = Picture.INK;
    static final int PAPER = 0xFFFFF8EA;
    static final int HOME = 0xFF4F5BD5;

    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final RectF screen = new RectF();
    final TextView caption;
    final ValueAnimator pulse = ValueAnimator.ofFloat(0f, 1f);
    /** What the step shows has been done once: nothing points at it any more. */
    boolean tried;
    private int minHeight;

    SmallScreen(Context c) {
        super(c);
        setWillNotDraw(false);
        setClipChildren(false);
        caption = Ui.line(c, 22, 0xFFFFFFFF, Ui.semibold);
        caption.setGravity(Gravity.CENTER);
        pulse.setDuration(1700);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setInterpolator(new LinearInterpolator());
        pulse.addUpdateListener(a -> invalidate());
    }

    /** As tall as it is given, and at least this much where its page has to scroll. */
    SmallScreen minHeight(float units) {
        minHeight = Ui.u(units);
        return this;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!tried && Motion.on()) pulse.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        pulse.cancel();
        super.onDetachedFromWindow();
    }

    void done() {
        tried = true;
        pulse.cancel();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = getDefaultSize(0, widthSpec);
        int h = minHeight > 0 ? resolveSize(minHeight, heightSpec) : getDefaultSize(0, heightSpec);
        setMeasuredDimension(w, h);
        // In the middle of the room there is, and never larger than a phone held far away.
        float pad = Ui.uf(8);
        float shadow = Ui.uf(7);
        float sw = Math.max(0f, Math.min(w - 2 * pad - shadow, Ui.uf(540)));
        float sh = Math.max(0f, Math.min(h - 2 * pad - shadow, Ui.uf(640)));
        float left = (w - sw - shadow) / 2f;
        float top = (h - sh - shadow) / 2f;
        screen.set(left, top, left + sw, top + sh);
        caption.measure(MeasureSpec.makeMeasureSpec(Math.max(0, Math.round(screen.width()) - Ui.u(28)),
                MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
    }

    /** The words, in the middle of the screen's width and with this as their lower edge. */
    void layoutCaption(int bottom) {
        int w = caption.getMeasuredWidth();
        int left = Math.round(screen.centerX() - w / 2f);
        caption.layout(left, bottom - caption.getMeasuredHeight(), left + w, bottom);
    }

    /** The screen itself: a hard shadow and a flat colour. */
    void ground(Canvas c, int color) {
        float r = Ui.uf(34);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INK);
        c.drawRoundRect(screen.left + Ui.uf(6), screen.top + Ui.uf(7), screen.right + Ui.uf(6),
                screen.bottom + Ui.uf(7), r, r, paint);
        paint.setColor(color);
        c.drawRoundRect(screen, r, r, paint);
    }

    /** The one thick outline, over everything that is on the screen. */
    void outline(Canvas c) {
        float r = Ui.uf(34);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.uf(4));
        paint.setColor(INK);
        c.drawRoundRect(screen, r, r, paint);
    }

    /** A flat shape with its outline, in the given part of its ink. */
    void card(Canvas c, float l, float t, float r, float b, float corner, int color, float ink) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.withAlpha(color, ink));
        c.drawRoundRect(l, t, r, b, corner, corner, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.uf(3));
        paint.setColor(Ui.withAlpha(INK, ink));
        c.drawRoundRect(l, t, r, b, corner, corner, paint);
    }

    /** Two lines of writing between two edges, each a part of the room there is, the second one fainter. */
    void twoLines(Canvas c, float from, float to, float cy, float line, float first, float second, float ink) {
        if (to - from < line * 2f) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.withAlpha(INK, ink));
        c.drawRoundRect(from, cy - line * 1.6f, from + (to - from) * first, cy - line * 0.6f, line / 2f, line / 2f, paint);
        paint.setColor(Ui.withAlpha(INK, 0.5f * ink));
        c.drawRoundRect(from, cy + line * 0.6f, from + (to - from) * second, cy + line * 1.6f, line / 2f, line / 2f, paint);
    }

    /** Rings that spread from a place until the step has been tried: where the finger goes. */
    void rings(Canvas c, float cx, float cy, float from, float reach, int color) {
        float t = pulse.isRunning() ? pulse.getAnimatedFraction() : 0.35f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.uf(3));
        int rings = pulse.isRunning() ? 2 : 1;
        for (int i = 0; i < rings; i++) {
            float at = (t + i * 0.5f) % 1f;
            paint.setColor(Ui.withAlpha(color, 0.6f * (1f - at)));
            c.drawCircle(cx, cy, from + reach * at, paint);
        }
    }
}
