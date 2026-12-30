/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.setup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import io.github.giannoccarol.mora10.FingerSpeed;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeRoot;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.Collections;

/**
 * The picture of the step about the peek from other apps: some app on a small screen, with the
 * line at its left edge. A finger pulls it in as it does the real one (EdgePeek): the counts first,
 * the Hub behind them, and pushed back it leaves the app that was there.
 */
final class PeekDemo extends SmallScreen {
    /** The strip of the counts, in units. */
    private static final int STRIP = 66;
    /** How far down the edge the line is. */
    private static final float AT = 0.6f;
    private static final int[] MARKS = {0xFFFFD23F, 0xFFFF6FA5, 0xFF4FD1A1, 0xFFFF8A3D};
    private static final String[] COUNTS = {"4", "1", "6", "2"};

    private final FingerSpeed finger = new FingerSpeed();
    private final int slop;
    private final Path view = new Path();
    private final Rect edge = new Rect();
    /** The strip and the Hub, in from the left by so many pixels. */
    private final Motion.Slide slide = new Motion.Slide(in -> invalidate());
    private boolean open;
    private float downX;
    private float downY;
    private float from;
    private boolean dragging;
    private boolean armed;

    PeekDemo(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        caption.setText(R.string.setup_peek_here);
        caption.setTextColor(INK);
        addView(caption);
    }

    /** All the way: the strip and the whole of the Hub. */
    private float way() {
        return screen.width() + Ui.uf(STRIP);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        layoutCaption(Math.round(screen.bottom - Ui.uf(20)));
        // The small screen is close to the edge of the real one, where Android takes a finger for "back".
        int at = Math.round(screen.top + screen.height() * AT);
        edge.set(0, at - Ui.u(90), Math.round(screen.left) + Ui.u(80), at + Ui.u(90));
        setSystemGestureExclusionRects(Collections.singletonList(edge));
        if (changed && !dragging) slide.hold(open ? way() : 0f);
    }

    @Override
    protected void onDetachedFromWindow() {
        slide.stop();
        super.onDetachedFromWindow();
    }

    // ---- the finger ----------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        finger.add(e);
        float dx = e.getX() - downX;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                // With nothing in, only the edge answers; the rest of the card can be scrolled.
                boolean near = downX > screen.left - Ui.u(24) && downX < screen.left + Ui.u(80);
                if (!near && slide.get() == 0f) {
                    finger.clear();
                    return false;
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                slide.stop();
                from = slide.get();
                dragging = false;
                armed = open;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(e.getY() - downY)) {
                    dragging = true;
                    float past = Math.copySign(slop, dx);
                    downX += past;
                    dx -= past;
                    Haptics.tick(this);
                    caption.animate().alpha(0f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE).start();
                }
                if (dragging) {
                    slide.hold(Math.max(0f, Math.min(way(), from + dx)));
                    boolean far = HomeRoot.opens(0f, open, slide.get(), way(), slop);
                    if (far != armed) {
                        armed = far;
                        Haptics.threshold(this, far);
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                float v = finger.x(e);
                boolean let = dragging && e.getActionMasked() == MotionEvent.ACTION_UP;
                settle(let ? HomeRoot.opens(v, open, slide.get(), way(), slop) : open, let ? v : 0f);
                dragging = false;
                finger.clear();
                return true;
            default:
                return true;
        }
    }

    private void settle(boolean in, float speed) {
        boolean closed = open && !in;
        open = in;
        if (closed) done();
        slide.to(in ? way() : 0f, in ? Motion.OPEN : Motion.CLOSE, speed, () -> {
            caption.setText(open ? R.string.setup_peek_back : tried ? R.string.setup_peek_done : R.string.setup_peek_here);
            caption.setTextColor(open ? 0xFFFFFFFF : INK);
            caption.animate().alpha(1f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE).start();
        });
    }

    // ---- the small screen ----------------------------------------------------------------

    @Override
    protected void onDraw(Canvas c) {
        if (screen.width() <= 0 || screen.height() <= 0) return;
        ground(c, PAPER);
        float r = Ui.uf(34);
        path.rewind();
        path.addRoundRect(screen, r, r, Path.Direction.CW);
        c.save();
        c.clipPath(path);
        float foot = caption.getTop() - Ui.uf(14);
        drawApp(c, foot);
        float in = slide.get();
        if (in == 0f) {
            float y = screen.top + screen.height() * AT;
            if (!tried) rings(c, screen.left + Ui.uf(12), y, Ui.uf(34), Ui.uf(60), INK);
            float h = Math.min(Ui.uf(66), screen.height() * 0.2f);
            card(c, screen.left + Ui.uf(8), y - h / 2f, screen.left + Ui.uf(17), y + h / 2f, Ui.uf(4.5f), 0xFFFFFFFF, 1f);
        } else {
            drawHub(c, screen.left + Motion.px(in), foot);
        }
        c.restore();
        outline(c);
    }

    /** An app like any other: its bar, a picture and some writing, as far as they fit. */
    private void drawApp(Canvas c, float foot) {
        float bar = Math.min(Ui.uf(62), screen.height() * 0.2f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFF8A3D);
        c.drawRect(screen.left, screen.top, screen.right, screen.top + bar, paint);
        paint.setColor(INK);
        c.drawRect(screen.left, screen.top + bar - Ui.uf(1.5f), screen.right, screen.top + bar + Ui.uf(1.5f), paint);
        float line = Ui.uf(8);
        float left = screen.left + Ui.uf(40);
        float right = screen.right - Ui.uf(28);
        float cy = screen.top + bar / 2f;
        c.drawRoundRect(left, cy - line / 2f, left + (right - left) * 0.4f, cy + line / 2f, line / 2f, line / 2f, paint);
        c.drawCircle(right - Ui.uf(8), cy, Ui.uf(9), paint);

        float y = screen.top + bar + Ui.uf(20);
        float tall = Math.min((right - left) * 0.5f, (foot - y) * 0.55f);
        if (tall > Ui.uf(44)) {
            drawView(c, left, y, right, y + tall);
            y += tall + Ui.uf(22);
        }
        // Some writing, two more pictures side by side where there is room for them, and writing again.
        float step = Ui.uf(44);
        float gap = Ui.uf(16);
        float small = Ui.uf(92);
        int before = foot - y > 3 * step + small ? 2 : 9;
        for (int i = 0; y + step * 0.6f < foot; i++) {
            if (i == before) {
                float half = (right - left - gap) / 2f;
                card(c, left, y, left + half, y + small, Ui.uf(14), 0xFFFFD23F, 1f);
                card(c, left + half + gap, y, right, y + small, Ui.uf(14), 0xFFFF6FA5, 1f);
                y += small + Ui.uf(20);
                continue;
            }
            twoLines(c, left, right, y + step * 0.3f, line, i % 2 == 0 ? 0.94f : 0.82f, i % 2 == 0 ? 0.7f : 0.5f, 0.55f);
            y += step;
        }
    }

    /** The picture in the app: a sun over a hill. */
    private void drawView(Canvas c, float l, float t, float r, float b) {
        float corner = Ui.uf(14);
        float tall = b - t;
        card(c, l, t, r, b, corner, 0xFFBFEAFF, 1f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFD23F);
        c.drawCircle(r - tall * 0.42f, t + tall * 0.38f, tall * 0.16f, paint);
        view.rewind();
        view.addRoundRect(l, t, r, b, corner, corner, Path.Direction.CW);
        c.save();
        c.clipPath(view);
        paint.setColor(0xFF4FD1A1);
        c.drawCircle(l + (r - l) * 0.36f, b + tall * 0.5f, tall * 0.95f, paint);
        c.restore();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.uf(3));
        paint.setColor(INK);
        c.drawRoundRect(l, t, r, b, corner, corner, paint);
    }

    /** The Hub with the strip of the counts before it, one piece, up to this edge. */
    private void drawHub(Canvas c, float edge, float foot) {
        float strip = Ui.uf(STRIP);
        float right = edge - strip;
        float left = right - screen.width();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(HOME);
        c.drawRect(left, screen.top, edge, screen.bottom, paint);
        paint.setColor(INK);
        c.drawRect(edge - Ui.uf(2), screen.top, edge + Ui.uf(2), screen.bottom, paint);

        // The accounts that have something new, each with its count.
        float step = Math.min(Ui.uf(84), screen.height() / 3.4f);
        int marks = Math.max(1, Math.min(MARKS.length, (int) ((screen.height() - Ui.uf(24)) / step)));
        float s = Ui.uf(34);
        paint.setTypeface(Ui.semibold);
        paint.setTextSize(Ui.uf(22));
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < marks; i++) {
            float cx = edge - strip / 2f - Ui.uf(1);
            float cy = screen.centerY() + (i - (marks - 1) / 2f) * step;
            card(c, cx - s / 2f, cy - s * 0.8f, cx + s / 2f, cy + s * 0.2f, s * 0.28f, MARKS[i], 1f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            c.drawText(COUNTS[i], cx, cy + s * 0.2f + Ui.uf(23), paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);

        // The Hub: its title and the last messages, a face and two lines each.
        float l = left + Ui.uf(24);
        float r = right - Ui.uf(24);
        float bar = Math.min(Ui.uf(70), screen.height() * 0.24f);
        paint.setTypeface(Ui.light);
        paint.setTextSize(bar * 0.52f);
        c.drawText(getContext().getString(R.string.hub_title), l, screen.top + bar * 0.72f, paint);
        float t = screen.top + bar;
        float row = Ui.uf(62);
        int rows = Math.max(1, (int) ((foot - t) / row));
        row = Math.min(Ui.uf(76), (foot - t) / rows);
        card(c, l, t, r, t + rows * row, Ui.uf(16), PAPER, 1f);
        float face = Ui.uf(17);
        for (int i = 0; i < rows; i++) {
            float cy = t + (i + 0.5f) * row;
            float fx = l + Ui.uf(18) + face;
            card(c, fx - face, cy - face, fx + face, cy + face, face, MARKS[(i + 1) % MARKS.length], 1f);
            twoLines(c, fx + face + Ui.uf(16), r - Ui.uf(20), cy, Ui.uf(8), i % 2 == 0 ? 0.46f : 0.6f,
                    i % 2 == 0 ? 0.86f : 0.7f, 1f);
        }
    }
}
