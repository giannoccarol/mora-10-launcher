/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.setup;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.PageIndicator;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.Calendar;

/**
 * The picture of a step of the guide that shows something of the home itself: a small home
 * screen drawn like the guide's other pictures, with the launcher's real page indicator at its
 * foot. A tap or a slide along the marks turns the small pages, as on the home.
 *
 * <p>There are two of them. {@link #SEARCH}, for a phone without a keyboard: a finger held on the
 * marks gathers them into the search field, as it does on the home; here the field shows for a
 * moment and goes back, to be tried again. {@link #WIDGETS}: the last page is the page of
 * widgets, with its own mark, and the small home starts on it.
 */
final class HomeDemo extends SmallScreen implements PageIndicator.Listener {
    static final int SEARCH = 0;
    static final int WIDGETS = 1;

    /** The icons of the small home, in the colours of the guide's pictures. */
    private static final int[] TILES = {0xFFFFD23F, 0xFFFF6FA5, 0xFF4FD1A1, 0xFF19B8F0, 0xFFFF8A3D, PAPER,
            0xFFBFEAFF, 0xFFFF4D6D, 0xFF9B8CFF, 0xFFFFD23F, 0xFF4FD1A1, 0xFFFF6FA5};
    /** Pages of the small home: Active Frames, a page of apps, and one more of apps or of widgets. */
    private static final int PAGES = 3;
    /** How long the search field stays before it goes back to being the marks. */
    private static final long SHOWN_MS = 2400;

    private final TextPaint hint = new TextPaint();
    private final RectF box = new RectF();
    private final RectF arc = new RectF();
    private final PageIndicator indicator;
    private final Runnable close;
    /** The search bar of the small home, on its way up from under its edge. */
    private final Motion.Slide bar = new Motion.Slide(in -> invalidate());
    private final int mode;
    /** The pages of the small home on their way. */
    private final Motion.Slide turn = new Motion.Slide(this::placePage);
    private float page;
    /** A finger is on the marks. */
    private boolean touching;

    HomeDemo(Context c, int mode) {
        super(c);
        this.mode = mode;
        page = mode == WIDGETS ? PAGES - 1 : 1;
        indicator = new PageIndicator(c);
        indicator.setPages(PAGES);
        indicator.setWidgets(mode == WIDGETS);
        indicator.setPosition(page);
        indicator.setUnread(1);
        indicator.setListener(this);
        addView(indicator);
        caption.setText(mode == WIDGETS ? R.string.setup_widgets_here : R.string.setup_search_here);
        addView(caption);
        close = () -> {
            indicator.endSearch();
            bar.close(null);
        };
    }

    @Override
    protected void onDetachedFromWindow() {
        turn.stop();
        bar.stop();
        removeCallbacks(close);
        super.onDetachedFromWindow();
    }

    // ---- the real marks ------------------------------------------------------------------

    @Override
    public void onIndicatorTap(int position) {
        // The Hub's mark opens nothing here.
        if (position >= 0) turnTo(position);
    }

    @Override
    public void onIndicatorScrub(int position) {
        turnTo(position);
    }

    @Override
    public void onIndicatorHold() {
        if (mode == SEARCH) {
            done();
            caption.setText(R.string.setup_search_done);
        }
        caption.animate().alpha(1f).setDuration(Motion.TOUCH).start();
        indicator.startSearch();
        bar.open();
        removeCallbacks(close);
        postDelayed(close, SHOWN_MS);
        invalidate();
    }

    private void turnTo(int to) {
        to = Math.max(0, Math.min(PAGES - 1, to));
        if (mode == WIDGETS && !tried) {
            // The pages have been turned: the marks have been understood.
            done();
        }
        float speed = turn.speed();
        turn.hold(page);
        turn.to(to, Motion.OPEN, speed, null);
    }

    private void placePage(float at) {
        page = at;
        indicator.setPosition(at);
        invalidate();
    }

    // The marks take the touch themselves; this only sees it go by, to clear the words out of the
    // way of the mark that rises under the finger.
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        boolean handled = super.dispatchTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = e.getY() >= indicator.getTop() && e.getX() >= indicator.getLeft()
                        && e.getX() <= indicator.getRight();
                if (touching) caption.animate().alpha(0f).setDuration(Motion.TOUCH).start();
                invalidate();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                caption.animate().alpha(1f).setDuration(Motion.TOUCH).start();
                invalidate();
                break;
            default:
                break;
        }
        return handled;
    }

    // ---- size and place ------------------------------------------------------------------

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        indicator.measure(MeasureSpec.makeMeasureSpec(Math.max(0, Math.round(screen.width()) - Ui.u(20)),
                MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Ui.u(96), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int iw = indicator.getMeasuredWidth();
        int ih = indicator.getMeasuredHeight();
        int il = Math.round(screen.centerX() - iw / 2f);
        int ib = Math.round(screen.bottom - Ui.uf(8));
        indicator.layout(il, ib - ih, il + iw, ib);
        layoutCaption(ib - ih + Ui.u(6));
    }

    // ---- the small home ------------------------------------------------------------------

    @Override
    protected void onDraw(Canvas c) {
        if (screen.width() <= 0 || screen.height() <= 0) return;
        ground(c, HOME);
        // What is above the words: the pages, side by side, moving as the real ones do.
        float top = screen.top + Ui.uf(24);
        float room = caption.getTop() - Ui.uf(12) - top;
        float side = Ui.uf(26);
        if (room > Ui.uf(40)) {
            c.save();
            c.clipRect(screen);
            for (int p = 0; p < PAGES; p++) {
                if (Math.abs(page - p) >= 1f) continue;
                // The search dims them while it is up.
                float ink = 1f - 0.72f * bar.get();
                box.set(screen.left + side, top, screen.right - side, top + room);
                box.offset((p - page) * screen.width(), 0f);
                if (p == 0) drawFrames(c, ink);
                else if (mode == WIDGETS && p == PAGES - 1) drawWidgets(c, ink);
                else drawTiles(c, ink, p >= 2 ? 5 : 0);
            }
            c.restore();
        }
        if (!tried && !touching) drawRings(c);
        outline(c);
    }

    // Over the marks, which are a view of their own: the search bar, up from under the edge.
    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (bar.get() <= 0f || screen.width() <= 0f) return;
        float tall = Ui.uf(64);
        float gap = Ui.uf(16);
        float b = screen.bottom - gap + (tall + 2f * gap) * (1f - bar.get());
        c.save();
        c.clipRect(screen.left, screen.top, screen.right, screen.bottom - Ui.uf(2));
        card(c, screen.left + gap, b - tall, screen.right - gap, b, tall / 2f, PAPER, 1f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INK);
        float s = Ui.uf(30);
        float x = screen.left + gap + Ui.uf(22);
        Glyph.draw(c, Glyph.SEARCH, x, b - (tall + s) / 2f, s, paint, 0f, path);
        paint.setTypeface(Ui.regular);
        paint.setTextSize(Ui.uf(26));
        paint.setTextAlign(Paint.Align.LEFT);
        float from = x + s + Ui.uf(14);
        hint.setTextSize(paint.getTextSize());
        hint.setTypeface(paint.getTypeface());
        CharSequence words = TextUtils.ellipsize(getContext().getString(R.string.search_hint), hint,
                Math.max(0f, screen.right - gap - Ui.uf(22) - from), TextUtils.TruncateAt.END);
        c.drawText(words, 0, words.length(), from, b - tall / 2f + Ui.uf(9), paint);
        c.restore();
    }

    /** A page of apps: as many rows of icons as fit in {@link #box}. */
    private void drawTiles(Canvas c, float ink, int shift) {
        int cols = 4;
        float gap = Ui.uf(16);
        float tile = Math.min(Ui.uf(64), (box.width() - (cols - 1) * gap) / cols);
        int rows = Math.max(0, Math.min(4, (int) Math.floor((box.height() + gap) / (tile + gap))));
        if (rows == 0 || tile <= 0) return;
        float x0 = box.centerX() - (cols * tile + (cols - 1) * gap) / 2f;
        float y0 = box.top + (box.height() - (rows * tile + (rows - 1) * gap)) / 2f;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                float x = x0 + col * (tile + gap);
                float y = y0 + row * (tile + gap);
                card(c, x, y, x + tile, y + tile, tile * 0.28f, TILES[(row * cols + col + shift) % TILES.length], ink);
            }
        }
    }

    /** Active Frames: the open apps as small windows, two to a row. */
    private void drawFrames(Canvas c, float ink) {
        float gap = Ui.uf(16);
        float w = Math.min(Ui.uf(150), (box.width() - gap) / 2f);
        float h = Math.min(w * 0.78f, (box.height() - gap) / 2f);
        int rows = box.height() >= 2 * h + gap ? 2 : 1;
        if (h < Ui.uf(30)) return;
        float x0 = box.centerX() - w - gap / 2f;
        float y0 = box.top + (box.height() - (rows * h + (rows - 1) * gap)) / 2f;
        int[] bars = {0xFF19B8F0, 0xFFFF8A3D, 0xFF4FD1A1, 0xFFFF6FA5};
        for (int i = 0; i < rows * 2; i++) {
            float x = x0 + (i % 2) * (w + gap);
            float y = y0 + (i / 2) * (h + gap);
            card(c, x, y, x + w, y + h, Ui.uf(12), PAPER, ink);
            // The window's title bar, in a colour of its own.
            c.save();
            c.clipRect(x, y, x + w, y + h * 0.3f);
            card(c, x, y, x + w, y + h, Ui.uf(12), bars[i], ink);
            c.restore();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(3));
            paint.setColor(Ui.withAlpha(INK, ink));
            c.drawLine(x, y + h * 0.3f, x + w, y + h * 0.3f, paint);
        }
    }

    /** The page of widgets: a clock, two small ones side by side, and a list, as far as they fit. */
    private void drawWidgets(Canvas c, float ink) {
        float w = Math.min(box.width(), Ui.uf(380));
        float left = box.centerX() - w / 2f;
        // A row is as tall as the width allows; what is drawn in a card is sized from the row.
        float widest = Math.min(Ui.uf(86), w * 0.235f);
        float gap = widest * 0.16f;
        // Three rows when there is room for them; else the clock and the two small ones; else the clock.
        int rows = 3;
        float unit = Math.min(widest, (box.height() - 2 * gap) / 3.3f);
        if (unit < widest * 0.7f) {
            rows = 2;
            unit = Math.min(widest, (box.height() - gap) / 2f);
        }
        if (unit < widest * 0.7f) {
            rows = 1;
            unit = Math.min(widest, box.height());
        }
        float corner = unit * 0.21f;
        float line = unit * 0.07f;
        float pad = unit * 0.22f;
        float total = rows == 3 ? unit * 3.3f + 2 * gap : rows * unit + (rows - 1) * gap;
        float y = box.top + (box.height() - total) / 2f;

        // The clock: the time it is, large, and a line for the day under it.
        card(c, left, y, left + w, y + unit, corner, PAPER, ink);
        Calendar now = Calendar.getInstance();
        String time = String.format(java.util.Locale.ROOT, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.withAlpha(INK, ink));
        paint.setTypeface(Ui.light);
        paint.setTextSize(unit * 0.56f);
        paint.setTextAlign(Paint.Align.LEFT);
        c.drawText(time, left + pad, y + unit * 0.62f, paint);
        paint.setColor(Ui.withAlpha(INK, 0.45f * ink));
        c.drawRoundRect(left + pad, y + unit * 0.76f, left + pad + w * 0.34f, y + unit * 0.76f + line, line / 2f,
                line / 2f, paint);
        if (rows == 1) return;

        // Two small ones: a ring that is three quarters full, and a player.
        y += unit + gap;
        float half = (w - gap) / 2f;
        float cy = y + unit / 2f;
        card(c, left, y, left + half, y + unit, corner, 0xFFFFD23F, ink);
        float ring = unit * 0.27f;
        float rx = left + pad + ring;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line * 1.15f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(Ui.withAlpha(INK, 0.22f * ink));
        c.drawCircle(rx, cy, ring, paint);
        paint.setColor(Ui.withAlpha(INK, ink));
        arc.set(rx - ring, cy - ring, rx + ring, cy + ring);
        c.drawArc(arc, -90f, 270f, false, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
        twoLines(c, rx + ring + pad * 0.8f, left + half - pad * 0.7f, cy, line, 1f, 0.66f, ink);

        float mx = left + half + gap;
        card(c, mx, y, mx + half, y + unit, corner, 0xFFFF6FA5, ink);
        float play = unit * 0.2f;
        float px = mx + pad;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.withAlpha(INK, ink));
        path.rewind();
        path.moveTo(px, cy - play);
        path.lineTo(px + play * 1.6f, cy);
        path.lineTo(px, cy + play);
        path.close();
        c.drawPath(path, paint);
        twoLines(c, px + play * 1.6f + pad * 0.8f, mx + half - pad * 0.7f, cy, line, 1f, 0.66f, ink);
        if (rows == 2) return;

        // A list: the Hub's last messages, a face and two lines each.
        y += unit + gap;
        float tall = unit * 1.3f;
        card(c, left, y, left + w, y + tall, corner, 0xFF4FD1A1, ink);
        int[] faces = {0xFFFF8A3D, 0xFF9B8CFF};
        for (int i = 0; i < 2; i++) {
            float fy = y + tall * (0.29f + 0.42f * i);
            float face = tall * 0.13f;
            float fx = left + pad + face;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.withAlpha(faces[i], ink));
            c.drawCircle(fx, fy, face, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(3));
            paint.setColor(Ui.withAlpha(INK, ink));
            c.drawCircle(fx, fy, face, paint);
            twoLines(c, fx + face + pad * 0.7f, left + w - pad, fy, line, i == 0 ? 0.42f : 0.52f, i == 0 ? 0.8f : 0.66f,
                    ink);
        }
    }

    /**
     * Rings that spread from the marks until the step has been tried once: where the finger goes.
     * For the search they are around the whole row; for the widgets, around the last mark.
     */
    private void drawRings(Canvas c) {
        float cx = (indicator.getLeft() + indicator.getRight()) / 2f;
        float cy = (indicator.getTop() + indicator.getBottom()) / 2f;
        float from = Ui.uf(30);
        float reach = Ui.uf(64);
        if (mode == WIDGETS) {
            // The marks are a step apart and the row is centred: the last one is a page and a half to the right.
            float step = Math.min(Ui.uf(50), indicator.getWidth() / (float) (PAGES + 1));
            cx += step * PAGES / 2f;
            from = Ui.uf(20);
            reach = Ui.uf(34);
        }
        c.save();
        c.clipRect(screen);
        rings(c, cx, cy, from, reach, 0xFFFFFFFF);
        c.restore();
    }
}
