/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Ui;

/**
 * The outline around the widget that is being arranged, with a round handle on each edge that
 * can be pulled, as on Android's own home: the right or the left one makes the widget half the
 * page wide or all of it, the bottom one gives it more rows or fewer. It lies over the card and
 * a little past it; a touch that is not on a handle goes through to what is under it.
 */
final class WidgetFrame extends View {
    interface Host {
        void resizeStarted(int handle, float rawX, float rawY);

        void resizeTo(int handle, float rawX, float rawY);

        void resizeEnded();
    }

    static final int LEFT = 1;
    static final int RIGHT = 2;
    static final int BOTTOM = 4;
    /** How far the frame reaches past the card on every side: room for a handle and the finger on it. */
    static final int OUT = 30;
    /** The outline runs this far outside the card's own edge. */
    private static final float GAP = 2;
    private static final float DOT = 10;
    private static final float REACH = 40;

    private final Look look;
    private final Host host;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private int handles;
    private int active;

    WidgetFrame(Context c, Look look, Host host) {
        super(c);
        this.look = look;
        this.host = host;
        setFocusable(false);
    }

    /** Which edges can be pulled: a mask of LEFT, RIGHT and BOTTOM. */
    void setHandles(int mask) {
        if (handles == mask) return;
        handles = mask;
        invalidate();
    }

    private float cx(int handle) {
        float edge = Ui.uf(OUT - GAP);
        return handle == LEFT ? edge : handle == RIGHT ? getWidth() - edge : getWidth() / 2f;
    }

    private float cy(int handle) {
        return handle == BOTTOM ? getHeight() - Ui.uf(OUT - GAP) : getHeight() / 2f;
    }

    /** The handle a point of the frame falls on, or 0. */
    int handleAt(float x, float y) {
        float reach = Ui.uf(REACH);
        int best = 0;
        float near = reach * reach;
        for (int h = LEFT; h <= BOTTOM; h <<= 1) {
            if ((handles & h) == 0) continue;
            float dx = x - cx(h);
            float dy = y - cy(h);
            float d = dx * dx + dy * dy;
            if (d <= near) {
                near = d;
                best = h;
            }
        }
        return best;
    }

    @Override
    protected void onDraw(Canvas c) {
        float edge = Ui.uf(OUT - GAP);
        box.set(edge, edge, getWidth() - edge, getHeight() - edge);
        float r = Ui.uf(Look.R_PANEL + GAP);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.uf(3));
        paint.setColor(look.accentFill);
        c.drawRoundRect(box, r, r, paint);
        paint.setStyle(Paint.Style.FILL);
        for (int h = LEFT; h <= BOTTOM; h <<= 1) {
            if ((handles & h) == 0) continue;
            float dot = Ui.uf(h == active ? DOT + 4 : DOT);
            // A ring of the page's own ground keeps the handle apart from what the widget shows.
            paint.setColor(look.surface);
            c.drawCircle(cx(h), cy(h), dot + Ui.uf(2.5f), paint);
            paint.setColor(look.accentFill);
            c.drawCircle(cx(h), cy(h), dot, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                active = handleAt(e.getX(), e.getY());
                if (active == 0) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                host.resizeStarted(active, e.getRawX(), e.getRawY());
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (active != 0) host.resizeTo(active, e.getRawX(), e.getRawY());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (active != 0) {
                    active = 0;
                    host.resizeEnded();
                    invalidate();
                }
                return true;
            default:
                return true;
        }
    }
}
