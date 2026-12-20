/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Shows where the user is: a mark for the Hub, one for Active Frames, one for the page of the most
 * used apps when there is one, then the pages of apps and, last, a mark for the page of widgets
 * when there is one. The current page of apps is a disc with its number; the others are dots.
 *
 * <p>The marks are alive: they swell while pages move, and a finger laid on them works as a lens.
 * What is under the finger grows and rises above it, its neighbours make room, and sliding along
 * the row turns the pages. A finger that stays put instead gathers the marks into a search field,
 * which is how a phone without a keyboard starts a search.
 */
public final class PageIndicator extends View {
    public interface Listener {
        /** -1 is the Hub, 0 is Active Frames, 1 and up are the pages after it. */
        void onIndicatorTap(int position);

        /** A finger sliding along the indicator is now over this page: 0 is Active Frames. */
        void onIndicatorScrub(int position);

        /**
         * A finger was held on the indicator and the marks have turned into a search field.
         *
         * @param field where that field is on the screen
         */
        void onIndicatorHold(Rect field);
    }

    /** Radius of a resting dot, of the current page's disc and of the mark under the finger. */
    private static final float DOT = 6f;
    private static final float DISC = 15f;
    private static final float LENS = 22f;
    /** How far the mark under the finger rises. */
    private static final float RISE = 46f;
    /** How long after the last movement of the pages the marks stay swollen. */
    private static final long AWAKE_MS = 240;
    /** Half the height of the search field the marks turn into: the search screen's own bar. */
    private static final float FIELD = 38f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final int slop;
    private final Runnable relax = this::invalidate;
    private final Runnable hold = this::onHold;
    private final int holdMs = ViewConfiguration.getLongPressTimeout();
    private final RectF pill = new RectF();
    private final String hint;
    private int pages = 1;
    /** The last page is the page of widgets, with a mark of its own. */
    private boolean widgets;
    /** The page after Active Frames is the page of the most used apps, with a mark of its own. */
    private boolean frequent;
    private float position;
    private int unread;
    private Listener listener;

    /** 0 to 1: the pages are moving. */
    private float wake;
    /** 0 to 1: a finger is on the marks. */
    private float zoom;
    /** The slot under the finger, between two slots while it slides. */
    private float finger;
    private boolean touching;
    private boolean scrubbing;
    private float downX;
    private int scrubSlot;
    private long movedAt;
    private long frameAt;
    /** The marks have been gathered into a search field, and stay so until the search is closed. */
    private boolean searching;
    private boolean holdSent;
    /** 0 to 1: how far the marks have become the search field. */
    private float gather;
    private boolean calm;
    /** Where the field grows from: the mark that was under the finger, and how high it stood. */
    private float pillX;
    private float pillRise;
    /** The search bar is closing by itself: see {@link #hideField()}. */
    private boolean fieldHidden;

    public PageIndicator(Context context) {
        super(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        hint = context.getString(R.string.search_hint);
    }

    /**
     * Turns the marks into the search field without a finger on them, for a search started from
     * the keyboard or a menu: the field grows out of the current page's mark.
     *
     * @return where the field comes to rest on the screen
     */
    public Rect startSearch() {
        return startSearch(false);
    }

    /**
     * @param calm true for a search that a swipe or a key opens: the marks take their time to
     *     gather, as an animation that is watched. Typing wants the field at once.
     */
    public Rect startSearch(boolean calm) {
        removeCallbacks(hold);
        this.calm = calm;
        if (!searching) {
            pillX = startX() + Math.max(0f, Math.min(pages, position + 1f)) * step();
            pillRise = 0f;
            touching = false;
            scrubbing = false;
            searching = true;
            fieldHidden = false;
        }
        // Whoever asked opens the search screen: no call back.
        holdSent = true;
        invalidate();
        return fieldOnScreen();
    }

    private Rect fieldOnScreen() {
        int[] at = new int[2];
        getLocationOnScreen(at);
        fieldBounds(1f);
        return new Rect(Math.round(pill.left) + at[0], Math.round(pill.top) + at[1],
                Math.round(pill.right) + at[0], Math.round(pill.bottom) + at[1]);
    }

    /** The search is over: the marks come back. */
    public void endSearch() {
        if (searching) {
            searching = false;
            holdSent = false;
            invalidate();
        }
    }

    /**
     * The search bar is closing into a ball of its own, which will drop onto the marks: this
     * field is no longer drawn, and the marks stay gathered until {@link #endSearch()}.
     */
    public void hideField() {
        fieldHidden = true;
        invalidate();
    }

    /**
     * Where the marks are gathered while the search is open, on the screen: the place the search
     * field grew out of, and where the ball it closes into lands. As large as the current page's
     * mark.
     */
    public Rect markOnScreen() {
        int[] at = new int[2];
        getLocationOnScreen(at);
        float r = Ui.uf(DISC);
        float cx = at[0] + pillX;
        float cy = at[1] + getHeight() / 2f;
        return new Rect(Math.round(cx - r), Math.round(cy - r), Math.round(cx + r), Math.round(cy + r));
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setWidgets(boolean on) {
        if (widgets == on) return;
        widgets = on;
        invalidate();
    }

    public void setFrequent(boolean on) {
        if (frequent == on) return;
        frequent = on;
        invalidate();
    }

    /** @param pageCount number of pager pages, Active Frames included */
    public void setPages(int pageCount) {
        if (pages != pageCount) {
            pages = Math.max(1, pageCount);
            invalidate();
        }
    }

    /** @param pos fractional pager position; negative values lead to the Hub */
    public void setPosition(float pos) {
        boolean between = Math.abs(pos - Math.round(pos)) > 0.004f;
        if (between && Math.abs(pos - position) > 0.0005f) movedAt = SystemClock.uptimeMillis();
        position = pos;
        invalidate();
    }

    public void setUnread(int count) {
        if (unread != count) {
            unread = count;
            invalidate();
        }
    }

    private float step() {
        float want = Ui.uf(50);
        float max = getWidth() / (float) (pages + 1);
        return Math.min(want, max);
    }

    private float startX() {
        return (getWidth() - step() * pages) / 2f;
    }

    /** Moves a value towards its target; the time constant says how fast. */
    private static float approach(float value, float target, float dt, float seconds) {
        float next = value + (target - value) * (1f - (float) Math.exp(-dt / seconds));
        return Math.abs(target - next) < 0.004f ? target : next;
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = frameAt == 0 ? 0.016f : Math.min(0.05f, (now - frameAt) / 1000f);
        // The clock of these marks runs as the system's animations do: slower, faster, or not at all.
        float scale = Motion.scale();
        dt = scale <= 0.01f ? 10f : dt / scale;
        boolean moving = now - movedAt < AWAKE_MS;
        float wakeTarget = moving || touching ? 1f : 0f;
        float zoomTarget = touching ? 1f : 0f;
        wake = approach(wake, wakeTarget, dt, wakeTarget > wake ? 0.06f : 0.17f);
        zoom = approach(zoom, zoomTarget, dt, zoomTarget > zoom ? 0.05f : 0.11f);
        float gatherTarget = searching ? 1f : 0f;
        gather = approach(gather, gatherTarget, dt, searching ? (calm ? 0.115f : 0.07f) : fieldHidden ? 0.085f : 0.10f);

        float step = step();
        float x0 = startX();
        // Under the finger the row opens up, as far as there is room at its two ends.
        float spread = zoom * Math.min(0.62f * step, Math.max(0f, x0 - Ui.uf(10)));
        int nearest = Math.max(0, Math.min(pages, Math.round(finger)));
        paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xA0000000);
        // Slots: 0 = Hub, 1 = Active Frames, then the most used apps when they have a page, the
        // app pages, then the widgets. The one under the finger goes last, over its neighbours.
        for (int slot = 0; slot <= pages; slot++) {
            if (zoom > 0f && slot == nearest) continue;
            drawSlot(c, slot, x0, step, spread);
        }
        if (zoom > 0f) drawSlot(c, nearest, x0, step, spread);
        if (gather <= 0f) fieldHidden = false;
        if (gather > 0f && !fieldHidden) drawField(c);
        paint.clearShadowLayer();
        if (searching && !holdSent && gather > 0.8f) {
            holdSent = true;
            // The search screen puts its own bar where this field comes to rest.
            final Rect on = fieldOnScreen();
            post(() -> {
                if (searching && listener != null) listener.onIndicatorHold(on);
            });
        }

        removeCallbacks(relax);
        if (wake != wakeTarget || zoom != zoomTarget || gather != gatherTarget) {
            frameAt = now;
            postInvalidateOnAnimation();
        } else {
            frameAt = 0;
            // Nothing redraws a row that has come to rest; this lets it shrink back.
            if (moving) postDelayed(relax, AWAKE_MS - (now - movedAt) + 16);
        }
    }

    private void drawSlot(Canvas c, int slot, float x0, float step, float spread) {
        float d = slot - finger;
        // 1 under the finger, about a half on the slots next to it, nothing two slots away.
        float lens = zoom * (float) Math.exp(-(d * d) / 1.5f);
        float cx = x0 + slot * step + spread * (float) Math.tanh(d / 1.1f);
        // The mark under the finger rises clear of the fingertip, above this view if need be.
        float cy = getHeight() / 2f - Ui.uf(RISE) * lens;
        float on = Math.max(0f, 1f - Math.abs((position + 1f) - slot));
        // Gathered into the search field, the marks run to where it grows from and fade.
        cx += (pillX - cx) * gather;
        float fade = (1f - gather) * (1f - gather);
        if (fade < 0.01f) return;
        float swell = (1f + 0.22f * wake) * (1f - 0.4f * gather);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.withAlpha(0xFFFFFFFF, (0.78f + 0.22f * Math.max(on, lens)) * fade));
        if (slot == 0) {
            float s = (Ui.uf(24) + Ui.uf(8) * on) * swell + Ui.uf(20) * lens;
            Glyph.draw(c, Glyph.MAIL_SOLID, cx - s / 2, cy - s / 2, s, paint, 0f, scratch);
            if (unread > 0) {
                paint.clearShadowLayer();
                paint.setColor(Ui.withAlpha(Look.ACCENT_FILL, fade));
                c.drawCircle(cx + s / 2, cy - s / 2 + Ui.uf(3), Ui.uf(6) * (1f + 0.5f * lens), paint);
                paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xA0000000);
            }
        } else if (slot == 1) {
            float s = (Ui.uf(24) + Ui.uf(12) * on) * swell + Ui.uf(18) * lens;
            Glyph.draw(c, Glyph.HOME, cx - s / 2, cy - s / 2, s, paint, 0f, scratch);
        } else if (frequent && slot == 2) {
            float s = (Ui.uf(22) + Ui.uf(12) * on) * swell + Ui.uf(18) * lens;
            Glyph.draw(c, Glyph.STAR_SOLID, cx - s / 2, cy - s / 2, s, paint, 0f, scratch);
        } else if (widgets && slot == pages) {
            float s = (Ui.uf(20) + Ui.uf(12) * on) * swell + Ui.uf(18) * lens;
            Glyph.draw(c, Glyph.WIDGETS, cx - s / 2, cy - s / 2, s, paint, 0f, scratch);
        } else {
            float rest = (Ui.uf(DOT) + Ui.uf(DISC - DOT) * on) * swell;
            float r = rest + Math.max(0f, Ui.uf(LENS) - rest) * lens;
            c.drawCircle(cx, cy, r, paint);
            // The number appears as soon as the disc has room for it.
            float ink = Math.max(0f, Math.min(1f, (r - Ui.uf(11.5f)) / Ui.uf(3.5f)));
            if (ink > 0f) {
                float size = r * 1.4f;
                paint.clearShadowLayer();
                paint.setColor(Ui.withAlpha(0xFF101010, ink * fade));
                paint.setTypeface(Ui.semibold);
                paint.setTextSize(size);
                paint.setTextAlign(Paint.Align.CENTER);
                // The pages of all the apps are numbered from 1, wherever they begin.
                c.drawText(String.valueOf(slot - (frequent ? 2 : 1)), cx, cy + size * 0.357f, paint);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xA0000000);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float raw = (e.getX() - startX()) / step();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // Only a touch on the row itself takes hold of it.
                if (raw < -0.8f || raw > pages + 0.8f) return true;
                touching = true;
                scrubbing = false;
                downX = e.getX();
                finger = clamp(raw);
                scrubSlot = Math.round(finger);
                // From here on the touch is the indicator's: no page drag, no Hub.
                getParent().requestDisallowInterceptTouchEvent(true);
                removeCallbacks(hold);
                if (!searching) postDelayed(hold, holdMs);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!touching) return true;
                finger = clamp(raw);
                if (!scrubbing && Math.abs(e.getX() - downX) > slop) {
                    scrubbing = true;
                    removeCallbacks(hold);
                }
                if (scrubbing) {
                    int slot = Math.round(finger);
                    if (slot != scrubSlot) {
                        scrubSlot = slot;
                        Haptics.tickFast(this);
                        // The Hub is not shown while sliding by: it opens when the finger lifts there.
                        if (slot >= 1 && listener != null) listener.onIndicatorScrub(slot - 1);
                    }
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (touching && listener != null) {
                    int slot = Math.round(clamp(raw));
                    if (!scrubbing) listener.onIndicatorTap(slot - 1);
                    else if (slot == 0) listener.onIndicatorTap(-1);
                }
                release();
                return true;
            case MotionEvent.ACTION_CANCEL:
                release();
                return true;
            default:
                return true;
        }
    }

    private float clamp(float slot) {
        return Math.max(0f, Math.min(pages, slot));
    }

    /** The finger has stayed where it came down: the marks become a search field. */
    private void onHold() {
        if (!touching || scrubbing || listener == null) return;
        Haptics.hold(this);
        pillX = startX() + finger * step();
        pillRise = Ui.uf(RISE) * zoom;
        touching = false;
        searching = true;
        fieldHidden = false;
        holdSent = false;
        invalidate();
    }

    /** Sets {@link #pill} to the field's outline when it is the given part of the way open. */
    private void fieldBounds(float open) {
        float e = open * open * (3f - 2f * open);
        float halfW = Ui.uf(LENS) + (getWidth() / 2f - Ui.uf(4) - Ui.uf(LENS)) * e;
        float halfH = Ui.uf(LENS) + (Math.min(Ui.uf(FIELD), getHeight() / 2f) - Ui.uf(LENS)) * e;
        float cx = pillX + (getWidth() / 2f - pillX) * e;
        float cy = getHeight() / 2f - pillRise * (1f - e);
        pill.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
    }

    /** The search field growing out of the mark that was under the finger. */
    private void drawField(Canvas c) {
        Look look = Look.get(getContext());
        float e = gather * gather * (3f - 2f * gather);
        fieldBounds(gather);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(mix(0xFFFFFFFF, look.key, e));
        c.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, paint);
        if (e < 0.25f) return;
        paint.clearShadowLayer();
        float ink = (e - 0.25f) / 0.75f;
        float s = Ui.uf(34);
        float gx = pill.left + Ui.uf(26) * e;
        c.save();
        // The words are those of the search bar that takes this field's place: what does not fit
        // yet shows as the bar widens.
        c.clipRect(pill.left, pill.top, pill.right - Ui.uf(22), pill.bottom);
        paint.setColor(Ui.withAlpha(look.textDim, ink));
        Glyph.draw(c, Glyph.SEARCH, gx, pill.centerY() - s / 2, s, paint, 0f, scratch);
        paint.setColor(Ui.withAlpha(look.textFaint, ink));
        paint.setTypeface(Ui.regular);
        paint.setTextSize(Ui.uf(30));
        c.drawText(hint, gx + s + Ui.uf(14), pill.centerY() + Ui.uf(10.5f), paint);
        c.restore();
        paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xA0000000);
    }

    private static int mix(int from, int to, float t) {
        int a = Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t);
        int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t);
        int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t);
        int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t);
        return Color.argb(a, r, g, b);
    }

    private void release() {
        removeCallbacks(hold);
        if (touching) movedAt = SystemClock.uptimeMillis();
        touching = false;
        scrubbing = false;
        invalidate();
    }
}
