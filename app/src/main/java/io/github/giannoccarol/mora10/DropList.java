/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.animation.AnimationUtils;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * The rows of a menu, with one light for all of them: a drop of the accent colour that runs under
 * the finger from row to row, and goes to the row that the trackpad or the arrows are on. Between
 * two rows it stretches, its front edge ahead of the one behind, and on a row it takes the shape
 * of a lit key. It goes to its place and never past it.
 *
 * <p>The list has all the touches of its rows: a finger may come down on one, slide, and take the
 * one it is on as it leaves. The rows draw themselves at rest; what they say in the light they
 * draw on the drop, through {@link Row}.
 */
public class DropList extends LinearLayout {
    /** A row the drop can stand on: a view of this list, with a click listener. */
    public interface Row {
        /**
         * Draws what the row says as it is in the light: its words and its icon, no ground.
         *
         * @param width how wide the row is to be drawn: a little less than it is, as it is shown larger
         * @param fill the colour it is drawn on
         * @param ink the colour that reads on it
         */
        void drawLit(Canvas c, int width, int fill, int ink);

        /** What it does deletes something: the drop turns red on it. */
        boolean danger();
    }

    /** How quickly the edge ahead and the one behind come up to the finger, in milliseconds. */
    private static final float AHEAD = 24f;
    private static final float BEHIND = 78f;
    /** How much larger the drop shows what is under it. */
    private static final float LENS = 1.035f;
    /** Where that grows from: the middle of a row's icon. */
    private static final float LENS_X = 51f;
    /** So close to the top or the bottom of a menu that scrolls, a sliding finger scrolls it. */
    private static final int EDGE = 54;
    /** How fast at the most, in units a second. */
    private static final float SCROLL = 630f;
    /** How far beside the menu a finger may stray and still be on it. */
    private static final int STRAY = 21;

    private final Look look;
    /** Between the edge of a row and the drop, above and below, as the row lights its key. */
    private final float margin;
    private final int slop;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path shape = new Path();
    /** What scrolls the list under the finger, when it is longer than the screen. */
    private ScrollView scroller;
    /** What the finger may wander over without leaving the menu; the list alone when not set. */
    private View ground = this;

    // The drop: how much of it is there, where its edges are, and how red it is.
    private float there;
    private float top;
    private float bottom;
    private float red;
    private int on = -1;
    private long drawn;

    // The finger, in the list as it stands on the screen, the scrolling left out.
    private boolean live;
    private float fingerY;
    private float downX;
    private float downY;
    private boolean slid;
    /** The touch is over for the list, though the finger is still down. */
    private boolean spent = true;
    /** The finger was down before the menu came in, and has not set off yet. */
    private boolean waiting;
    /** The row that was taken: the drop stays on it while the menu leaves. */
    private View taken;
    private final Runnable untake = () -> {
        taken = null;
        invalidate();
    };
    private final Runnable longPress = this::heldStill;

    /** @param margin between the edge of a row and the drop, above and below, in units */
    public DropList(Context c, Look look, float margin) {
        super(c);
        this.look = look;
        this.margin = Ui.uf(margin);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setOrientation(VERTICAL);
    }

    /** The menu is longer than the screen: a finger that slides to its ends scrolls it. */
    void scrolledBy(ScrollView s) {
        scroller = s;
    }

    /** The finger is on the menu as long as it is on this, which holds the list. */
    void ground(View v) {
        ground = v;
    }

    // ---- the finger ------------------------------------------------------------------------

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        float y = e.getY() - scrolled();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                begin(x, y);
                View under = rowAt(e.getY());
                live = under != null;
                if (under != null && under.isLongClickable()) {
                    postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                follow(x, y);
                return true;
            case MotionEvent.ACTION_UP:
                follow(x, y);
                leave();
                return true;
            case MotionEvent.ACTION_CANCEL:
                letGo();
                return true;
            default:
                return true;
        }
    }

    private void begin(float x, float y) {
        spent = taken != null;
        waiting = false;
        slid = false;
        downX = x;
        downY = y;
        fingerY = y;
    }

    /**
     * The menu has come in under a finger that is still down from holding something. The drop
     * waits for it to set off: a finger that leaves before that leaves the menu open.
     */
    void await(float x, float y) {
        begin(x, y);
        waiting = true;
        live = false;
    }

    /** The finger has moved. */
    void follow(float x, float y) {
        if (spent) return;
        if (!slid) {
            if (Math.hypot(x - downX, y - downY) <= slop) return;
            slid = true;
            waiting = false;
            removeCallbacks(longPress);
        }
        // Up or down is the drop's: the menu can no longer be pushed away to the side. A list that
        // is scrolled by the finger itself leaves that to who scrolls it.
        if (scroller != null && Math.abs(y - downY) > slop) {
            scroller.requestDisallowInterceptTouchEvent(true);
        }
        fingerY = y;
        boolean in = over(x, y);
        if (in != live) live = in;
        invalidate();
    }

    /** The finger has left: the row it was on is taken. */
    void leave() {
        removeCallbacks(longPress);
        if (spent || waiting || !live) {
            letGo();
            return;
        }
        View row = rowOf(aim(fingerY + scrolled()));
        letGo();
        if (row != null) take(row);
    }

    /** The finger is not the list's any more. */
    void letGo() {
        removeCallbacks(longPress);
        spent = true;
        waiting = false;
        live = false;
        invalidate();
    }

    private void take(View row) {
        // The menu may be on its way out already: one touch, one action.
        if (taken != null) return;
        taken = row;
        postDelayed(untake, Motion.CLOSE);
        row.performClick();
    }

    private void heldStill() {
        View row = spent || slid ? null : rowOf(aim(fingerY + scrolled()));
        if (row != null && row.performLongClick()) letGo();
    }

    /** What a row says has changed: a finger that is on it came down on something else. */
    public void changed(View row) {
        if (row == taken) {
            removeCallbacks(untake);
            untake.run();
        }
        if (live && row == rowOf(on)) letGo();
    }

    private int scrolled() {
        return scroller == null ? 0 : scroller.getScrollY();
    }

    /** Whether a place of the list, as it stands on the screen, is on the menu or close beside it. */
    private boolean over(float x, float y) {
        int dx = 0;
        int dy = scrolled();
        for (View v = this; v != ground; ) {
            dx += v.getLeft();
            dy += v.getTop() - (v.getParent() == scroller ? scroller.getScrollY() : 0);
            ViewParent p = v.getParent();
            if (!(p instanceof View)) break;
            v = (View) p;
        }
        int near = Ui.u(STRAY);
        return x + dx > -near && x + dx < ground.getWidth() + near && y + dy > -near / 2f && y + dy < ground.getHeight() + near;
    }

    // ---- the rows --------------------------------------------------------------------------

    private View rowAt(float y) {
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v instanceof Row && y >= v.getTop() && y < v.getBottom()) return v;
        }
        return null;
    }

    private View rowOf(int index) {
        View v = index < 0 ? null : getChildAt(index);
        return v instanceof Row ? v : null;
    }

    private static float middle(View v) {
        return (v.getTop() + v.getBottom()) / 2f;
    }

    // Where the drop wants to be: see aim().
    private float wantTop;
    private float wantBottom;
    private float wantRed;

    /**
     * Works out where the drop belongs for a finger at this height of the list. It is drawn to the
     * middle of a row and passes quickly between two, where it is taller than on either.
     *
     * @return the row it is on, or the one it is nearer to, as a child of the list; -1 without rows
     */
    private int aim(float y) {
        int above = -1;
        int below = -1;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (!(v instanceof Row)) continue;
            if (middle(v) <= y) above = i;
            else {
                below = i;
                break;
            }
        }
        if (above < 0 && below < 0) return -1;
        if (above < 0 || below < 0) {
            // Past the first or the last: it gives a little that way.
            int end = above < 0 ? below : above;
            View v = getChildAt(end);
            float give = Math.max(-Ui.uf(6), Math.min(Ui.uf(6), (y - middle(v)) * 0.08f));
            want(middle(v) + give, v.getHeight() / 2f - margin, ((Row) v).danger() ? 1f : 0f);
            return end;
        }
        View a = getChildAt(above);
        View b = getChildAt(below);
        float p = (y - middle(a)) / (middle(b) - middle(a));
        float q = p < 0.5f ? 0.5f * (float) Math.pow(2f * p, 1.8f) : 1f - 0.5f * (float) Math.pow(2f * (1f - p), 1.8f);
        float between = 1f - Math.abs(2f * q - 1f);
        want(middle(a) + (middle(b) - middle(a)) * q, (a.getHeight() / 2f - margin) * (1f + 0.3f * between),
                (((Row) a).danger() ? 1f - q : 0f) + (((Row) b).danger() ? q : 0f));
        return p < 0.5f ? above : below;
    }

    private void want(float middle, float half, float danger) {
        wantTop = middle - half;
        wantBottom = middle + half;
        wantRed = danger;
    }

    // ---- the drop --------------------------------------------------------------------------

    /** Brings the drop on by the time since it was last drawn; true while it has still to move. */
    private boolean step() {
        long now = AnimationUtils.currentAnimationTimeMillis();
        float dt = drawn == 0 ? 16f : Math.min(100f, now - drawn);
        drawn = now;
        float scale = Motion.on() ? Motion.scale() : 0f;
        dt = scale > 0f ? dt / scale : Float.MAX_VALUE;

        boolean moving = false;
        View row = taken != null ? taken : live || isInTouchMode() ? null : getFocusedChild();
        if (row != null && row.getParent() == this) {
            on = aim(middle(row));
        } else if (live) {
            moving = scroll(Math.min(dt, 100f));
            on = aim(fingerY + scrolled());
        } else {
            on = -1;
        }
        boolean lit = on >= 0;
        if (lit) {
            if (there == 0f) {
                top = wantTop;
                bottom = wantBottom;
                red = wantRed;
            } else {
                boolean down = wantTop + wantBottom > top + bottom;
                top = near(top, wantTop, dt, down ? BEHIND : AHEAD);
                bottom = near(bottom, wantBottom, dt, down ? AHEAD : BEHIND);
                red = Math.abs(wantRed - red) < 0.01f ? wantRed : red + (wantRed - red) * (1f - (float) Math.exp(-dt / 40f));
            }
            moving |= top != wantTop || bottom != wantBottom || red != wantRed;
        }
        float to = lit ? 1f : 0f;
        if (there != to) {
            float by = dt / Motion.TOUCH;
            there = lit ? Math.min(1f, there + by) : Math.max(0f, there - by);
            moving |= there != to;
        }
        return moving;
    }

    /** Closer to where it belongs, and there once less than half a pixel is left. */
    private static float near(float at, float to, float dt, float tau) {
        float next = at + (to - at) * (1f - (float) Math.exp(-dt / tau));
        return Math.abs(to - next) < 0.5f ? to : next;
    }

    private boolean scroll(float dt) {
        if (scroller == null || !slid) return false;
        float y = fingerY + getTop();
        float edge = Ui.uf(EDGE);
        float push = y < edge ? (y - edge) / edge : Math.max(0f, (y - scroller.getHeight() + edge) / edge);
        push = Math.max(-1f, Math.min(1f, push));
        if (push == 0f || !scroller.canScrollVertically(push < 0f ? -1 : 1)) return false;
        int by = Math.round(push * Ui.uf(SCROLL) * dt / 1000f);
        scroller.scrollBy(0, by == 0 ? (push < 0f ? -1 : 1) : by);
        return true;
    }

    private int stood = -1;
    private final Runnable tick = () -> Haptics.tick(this);

    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        boolean moving = step();
        // Felt from one row to the next under a finger that slides, not as it comes down on the first.
        if (live && slid && on >= 0 && stood >= 0 && on != stood) post(tick);
        stood = live ? on : -1;
        if (there > 0f) drawDrop(c);
        if (moving) postInvalidateOnAnimation();
        else drawn = 0;
    }

    private void drawDrop(Canvas c) {
        float in = Motion.CURVE.getInterpolation(there);
        float middle = (top + bottom) / 2f;
        // The further it is stretched, the narrower and the rounder.
        View row = rowOf(on);
        float still = (row != null ? row.getHeight() : Ui.uf(76)) - 2f * margin;
        float stretch = Math.max(0f, (bottom - top) / still - 1f);
        float grown = 0.8f + 0.2f * in;
        float half = (getWidth() / 2f - Ui.uf(Look.LIT_INSET) - Math.min(Ui.uf(22), Ui.uf(16) * stretch)) * grown;
        float tall = (bottom - top) / 2f * grown;
        rect.set(getWidth() / 2f - half, middle - tall, getWidth() / 2f + half, middle + tall);
        float radius = Math.min(tall, Ui.uf(Look.R_KEY) + Ui.uf(Look.R_SMALL) * Math.min(1f, stretch * 1.75f));

        float clear = Math.min(1f, in * 1.4f);
        int fill = Ui.blend(look.accentFill, Look.DANGER_FILL, red);
        int ink = Ui.blend(look.onAccent, 0xFFFFFFFF, red);
        Shade.plate(c, rect.left, rect.top + Ui.uf(5), rect.right, rect.bottom + Ui.uf(5), Ui.uf(Look.R_KEY), Ui.uf(12),
                Ui.withAlpha(0xFF000000, 0.34f * clear));
        int saved = clear < 1f
                ? c.saveLayerAlpha(rect.left, rect.top, rect.right, rect.bottom, Math.round(255 * clear)) : c.save();
        // A light along its upper edge and a shade along the lower one, as a drop has.
        float line = Math.max(1f, Ui.uf(1.5f));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.blend(fill, 0xFFFFFFFF, 0.42f));
        c.drawRoundRect(rect.left, rect.top, rect.right, rect.bottom - line, radius, radius, paint);
        paint.setColor(Ui.blend(fill, 0xFF000000, 0.26f));
        c.drawRoundRect(rect.left, rect.top + line, rect.right, rect.bottom, radius, radius, paint);
        paint.setColor(fill);
        c.drawRoundRect(rect.left, rect.top + line, rect.right, rect.bottom - line, radius, radius, paint);
        if (red < 0.5f) look.rim(c, rect, radius, paint, 1f - red);

        shape.rewind();
        shape.addRoundRect(rect, radius, radius, Path.Direction.CW);
        c.clipPath(shape);
        c.scale(LENS, LENS, Ui.uf(LENS_X), middle);
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (!(v instanceof Row) || v.getBottom() < rect.top || v.getTop() > rect.bottom) continue;
            int at = c.save();
            c.translate(v.getLeft(), v.getTop());
            // Shown larger from its icon on, it ends where it ends at rest.
            ((Row) v).drawLit(c, Math.round(Ui.uf(LENS_X) + (v.getWidth() - Ui.uf(LENS_X)) / LENS), fill, ink);
            c.restoreToCount(at);
        }
        c.restoreToCount(saved);
    }

    // ---- when it has to move ---------------------------------------------------------------

    @Override
    public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        invalidate();
    }

    @Override
    public void clearChildFocus(View child) {
        super.clearChildFocus(child);
        invalidate();
    }

    @Override
    public void onViewRemoved(View child) {
        super.onViewRemoved(child);
        if (child == taken) taken = null;
        // The rows are laid out again: the drop is of none of them.
        if (!spent) letGo();
        there = 0f;
        on = -1;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(untake);
        letGo();
        taken = null;
        there = 0f;
        on = -1;
        drawn = 0;
    }
}
