/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
 * the row turns the pages. A finger that stays put instead starts a search, which is how a phone
 * without a keyboard does it: the marks clear, and the search bar rises over them.
 */
public final class PageIndicator extends View {
    public interface Listener {
        /** -1 is the Hub, 0 is Active Frames, 1 and up are the pages after it. */
        void onIndicatorTap(int position);

        /** A finger sliding along the indicator is now over this page: 0 is Active Frames. */
        void onIndicatorScrub(int position);

        /** A finger was held on the indicator: the search is wanted. */
        void onIndicatorHold();
    }

    /** Radius of a resting dot, of the current page's disc and of the mark under the finger. */
    private static final float DOT = 6f;
    private static final float DISC = 15f;
    private static final float LENS = 22f;
    /** How far the mark under the finger rises. */
    private static final float RISE = 46f;
    /** How long after the last movement of the pages the marks stay swollen. */
    private static final long AWAKE_MS = 240;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final int slop;
    private final Runnable relax = this::relax;
    private final Runnable hold = this::onHold;
    private final int holdMs = ViewConfiguration.getLongPressTimeout();
    private int pages = 1;
    /** The last page is the page of widgets, with a mark of its own. */
    private boolean widgets;
    /** The page after Active Frames is the page of the most used apps, with a mark of its own. */
    private boolean frequent;
    private float position;
    private int unread;
    private Listener listener;

    /** The pages are moving: the marks swell a little. */
    private final Motion.Level wake = Motion.Level.state(this);
    /** A finger is on the marks: those under it grow and rise. */
    private final Motion.Level zoom = Motion.Level.state(this);
    /** The search is open: the marks have cleared for its bar. */
    private final Motion.Level away = Motion.Level.state(this);
    /** The slot under the finger, between two slots while it slides. */
    private float finger;
    /** Nothing here is changing size. */
    private boolean still;
    private boolean touching;
    private boolean scrubbing;
    private float downX;
    private int scrubSlot;

    public PageIndicator(Context context) {
        super(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    /** The search comes in, and its bar takes this place: the marks clear. */
    public void startSearch() {
        removeCallbacks(hold);
        if (touching) release();
        away.set(true);
    }

    /** The search is over: the marks come back. */
    public void endSearch() {
        away.set(false);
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
        if (between && Math.abs(pos - position) > 0.0005f) {
            wake.set(true);
            removeCallbacks(relax);
            postDelayed(relax, AWAKE_MS);
        }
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

    /** The pages have come to rest: the marks shrink back, unless a finger is on them. */
    private void relax() {
        if (!touching) wake.set(false);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (away.get() >= 1f) return;
        float zoom = this.zoom.get();
        float step = step();
        float x0 = startX();
        // Under the finger the row opens up, as far as there is room at its two ends.
        float spread = zoom * Math.min(0.62f * step, Math.max(0f, x0 - Ui.uf(10)));
        int nearest = Math.max(0, Math.min(pages, Math.round(finger)));
        still = zoom == 0f && wake.get() == 0f && Math.abs(position - Math.round(position)) < 0.004f;
        // Slots: 0 = Hub, 1 = Active Frames, then the most used apps when they have a page, the
        // app pages, then the widgets. The one under the finger goes last, over its neighbours.
        for (int slot = 0; slot <= pages; slot++) {
            if (zoom > 0f && slot == nearest) continue;
            drawSlot(c, slot, x0, step, spread);
        }
        if (zoom > 0f) drawSlot(c, nearest, x0, step, spread);
    }

    private void drawSlot(Canvas c, int slot, float x0, float step, float spread) {
        float zoom = this.zoom.get();
        float d = slot - finger;
        // 1 under the finger, about a half on the slots next to it, nothing two slots away.
        float lens = zoom * (float) Math.exp(-(d * d) / 1.5f);
        float cx = x0 + slot * step + spread * (float) Math.tanh(d / 1.1f);
        // The mark under the finger rises clear of the fingertip, above this view if need be.
        float cy = getHeight() / 2f - Ui.uf(RISE) * lens;
        float on = Math.max(0f, 1f - Math.abs((position + 1f) - slot));
        float fade = 1f - away.get();
        float swell = 1f + 0.22f * wake.get();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.withAlpha(0xFFFFFFFF, (0.78f + 0.22f * Math.max(on, lens)) * fade));
        if (slot == 0) {
            float s = (Ui.uf(24) + Ui.uf(8) * on) * swell + Ui.uf(20) * lens;
            mark(c, Glyph.MAIL_SOLID, cx, cy, s, fade);
            if (unread > 0) {
                paint.setColor(Ui.withAlpha(Look.ACCENT_FILL, fade));
                c.drawCircle(cx + s / 2, cy - s / 2 + Ui.uf(3), Ui.uf(6) * (1f + 0.5f * lens), paint);
            }
        } else if (slot == 1) {
            float s = (Ui.uf(24) + Ui.uf(12) * on) * swell + Ui.uf(18) * lens;
            mark(c, Glyph.HOME, cx, cy, s, fade);
        } else if (frequent && slot == 2) {
            float s = (Ui.uf(22) + Ui.uf(12) * on) * swell + Ui.uf(18) * lens;
            mark(c, Glyph.STAR_SOLID, cx, cy, s, fade);
        } else if (widgets && slot == pages) {
            float s = (Ui.uf(20) + Ui.uf(12) * on) * swell + Ui.uf(18) * lens;
            mark(c, Glyph.WIDGETS, cx, cy, s, fade);
        } else {
            float rest = (Ui.uf(DOT) + Ui.uf(DISC - DOT) * on) * swell;
            float r = rest + Math.max(0f, Ui.uf(LENS) - rest) * lens;
            shade(c, Shade.DISC, cx, cy, 2 * r, fade);
            c.drawCircle(cx, cy, r, paint);
            // The number appears as soon as the disc has room for it.
            float ink = Math.max(0f, Math.min(1f, (r - Ui.uf(11.5f)) / Ui.uf(3.5f)));
            if (ink > 0f) {
                float size = still ? r * 1.4f : Math.round(r * 1.4f);
                paint.setColor(Ui.withAlpha(0xFF101010, ink * fade));
                paint.setTypeface(Ui.semibold);
                paint.setTextSize(size);
                paint.setTextAlign(Paint.Align.CENTER);
                // The pages of all the apps are numbered from 1, wherever they begin.
                c.drawText(String.valueOf(slot - (frequent ? 2 : 1)), cx, cy + size * 0.357f, paint);
                paint.setTextAlign(Paint.Align.LEFT);
            }
        }
    }

    private void mark(Canvas c, String glyph, float cx, float cy, float side, float fade) {
        shade(c, glyph, cx, cy, side, fade);
        // An outline of another size at every frame would be filled in again each time.
        if (still) Glyph.draw(c, glyph, cx - side / 2, cy - side / 2, side, paint, 0f, scratch);
        else Shade.glyph(c, glyph, cx - side / 2, cy - side / 2, side, 0f, 0f, paint.getColor());
    }

    /** The soft shadow under a mark, which stands on the wallpaper. */
    private static void shade(Canvas c, String glyph, float cx, float cy, float side, float fade) {
        Shade.glyph(c, glyph, cx - side / 2, cy - side / 2 + Ui.uf(1), side, 0f, Ui.uf(4),
                Ui.withAlpha(0xFF000000, 0xA0 / 255f * fade));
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
                wake.set(true);
                zoom.set(true);
                downX = e.getX();
                finger = clamp(raw);
                scrubSlot = Math.round(finger);
                // From here on the touch is the indicator's: no page drag, no Hub.
                getParent().requestDisallowInterceptTouchEvent(true);
                removeCallbacks(hold);
                postDelayed(hold, holdMs);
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

    /** The finger has stayed where it came down: a search is wanted. */
    private void onHold() {
        if (!touching || scrubbing || listener == null) return;
        Haptics.hold(this);
        release();
        listener.onIndicatorHold();
    }

    private void release() {
        removeCallbacks(hold);
        touching = false;
        scrubbing = false;
        zoom.set(false);
        removeCallbacks(relax);
        postDelayed(relax, AWAKE_MS);
    }
}
