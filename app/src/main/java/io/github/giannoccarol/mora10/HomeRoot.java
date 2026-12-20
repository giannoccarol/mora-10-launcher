/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import io.github.giannoccarol.mora10.hub.Accounts;

import java.util.ArrayList;
import java.util.List;

/**
 * The launcher's root view. It owns the gestures that span the whole screen: dragging the Hub in
 * from the left (with the "peek" strip of unread counts while the finger is still down), the
 * swipe down for the system panel, and the icon being moved in edit mode.
 */
public final class HomeRoot extends FrameLayout {
    private static final int NONE = 0;
    private static final int HUB = 1;
    private static final int CONSUMED = 2;

    private final HomeActivity home;
    private final int slop;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private VelocityTracker velocity;
    private List<Accounts.Account> peek = new ArrayList<>();
    /** True from a drag that started with the Hub closed until the Hub has come to rest. */
    private boolean peeking;
    private Look peekLook;
    /** Width of the strip of the peek. */
    private final float peekWidth = Ui.uf(92);
    private int mode = NONE;
    private float downX;
    private float downY;
    private float startProgress;

    // The double touch: where and when the last short touch on an empty place ended, and
    // whether the touch now on the screen is one, and comes soon enough after it.
    private final int doubleSlop;
    private float tapX;
    private float tapY;
    private boolean tapEmpty;
    private boolean tapMoved;
    private boolean tapSecond;
    private long lastTapUp;
    private float lastTapX;
    private float lastTapY;

    public HomeRoot(Context context) {
        super(context);
        home = (HomeActivity) context;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        doubleSlop = ViewConfiguration.get(context).getScaledDoubleTapSlop();
        setWillNotDraw(false);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        // On phones with gesture navigation the system takes swipes from the screen edges for
        // "back". Keep a band of the left edge for the Hub (the system allows 200 dp per edge).
        int h = bottom - top;
        int band = Math.round(196 * getResources().getDisplayMetrics().density);
        int from = Math.max(0, (h - band) / 2);
        setSystemGestureExclusionRects(java.util.Collections.singletonList(
                new android.graphics.Rect(0, from, Ui.u(40), Math.min(h, from + band))));
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        watchTaps(e);
        return super.dispatchTouchEvent(e);
    }

    /**
     * Looks for two short touches, one soon after the other, on the same empty place of a page.
     * It only watches: the touches go on to whatever they are for, and an empty place does
     * nothing with a short one.
     */
    private void watchTaps(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tapX = e.getRawX();
                tapY = e.getRawY();
                tapMoved = false;
                tapEmpty = home.emptyAt(tapX, tapY);
                tapSecond = tapEmpty && lastTapUp != 0
                        && e.getEventTime() - lastTapUp <= ViewConfiguration.getDoubleTapTimeout()
                        && Math.hypot(tapX - lastTapX, tapY - lastTapY) <= doubleSlop;
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(e.getRawX() - tapX, e.getRawY() - tapY) > slop) tapMoved = true;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                tapMoved = true;
                break;
            case MotionEvent.ACTION_UP: {
                boolean tap = tapEmpty && !tapMoved
                        && e.getEventTime() - e.getDownTime() < ViewConfiguration.getLongPressTimeout();
                if (tap && tapSecond) {
                    lastTapUp = 0;
                    if (home.hasGesture(Prefs.GESTURE_DOUBLE)) home.onGesture(Prefs.GESTURE_DOUBLE);
                } else {
                    lastTapUp = tap ? e.getEventTime() : 0;
                    lastTapX = tapX;
                    lastTapY = tapY;
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                lastTapUp = 0;
                break;
            default:
                break;
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (home.drag().active()) {
            if (action == MotionEvent.ACTION_UP) {
                home.drag().drop();
                return false;
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                home.drag().cancel();
                return false;
            }
            return true;
        }
        if (home.overlayOpen()) return false;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                mode = NONE;
                startProgress = home.hubProgress();
                track(e);
                // A touch while the Hub is half way takes hold of it.
                if (startProgress > 0f && startProgress < 1f) {
                    home.cancelHubAnimation();
                    mode = HUB;
                    return true;
                }
                break;
            case MotionEvent.ACTION_MOVE: {
                track(e);
                if (mode != NONE) return true;
                return detect(e);
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                release();
                mode = NONE;
                break;
            default:
                break;
        }
        return false;
    }

    /** Decides whether the movement so far is one of the root's own gestures. */
    private boolean detect(MotionEvent e) {
        // Two fingers are a pinch on what lies under them (the Hub's list), never a swipe of the root.
        if (e.getPointerCount() > 1) return false;
        {
            {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                boolean horizontal = Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.3f;
                if (!home.hubOpen()) {
                    boolean fromEdge = downX < Ui.u(30);
                    if (horizontal && dx > 0 && (fromEdge || home.pagerAtFirstPage())) {
                        mode = HUB;
                        peek = home.peekAccounts();
                        peeking = true;
                        peekLook = Look.get(getContext());
                        downX = e.getX();
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    // Up or down, where the page has nothing of its own to scroll that way, and
                    // the settings give the swipe something to do. Down starts in the upper part
                    // of the screen, as a pull of the status bar would; up starts on a page, not
                    // on the keys of the dock.
                    if (Math.abs(dy) > slop * 2f && Math.abs(dy) > Math.abs(dx) * 1.6f && !home.editMode()) {
                        String which = dy > 0 ? Prefs.GESTURE_DOWN : Prefs.GESTURE_UP;
                        boolean placed = dy < 0 ? downY < home.pagesBottom() : downY < getHeight() * 0.55f;
                        if (placed && !home.currentPageCanScroll(dy > 0 ? -1 : 1) && home.hasGesture(which)) {
                            mode = CONSUMED;
                            home.onGesture(which);
                            return true;
                        }
                    }
                } else if (horizontal && home.hubListShowing()) {
                    if (dx < 0) {
                        // On a row of the list the drag is the row's: it shows its actions.
                        if (home.hubRowSwipeAt(downX, downY)) return false;
                        mode = HUB;
                        downX = e.getX();
                        return true;
                    }
                    mode = CONSUMED;
                    home.onHubSwipeRight();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (home.drag().active()) {
            if (action == MotionEvent.ACTION_MOVE) home.drag().move(e.getX(), e.getY());
            else if (action == MotionEvent.ACTION_UP) home.drag().drop();
            else if (action == MotionEvent.ACTION_CANCEL) home.drag().cancel();
            return true;
        }
        track(e);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                // Nothing under the finger took the touch: the root follows it alone.
                if (mode == NONE) {
                    downX = e.getX();
                    downY = e.getY();
                    startProgress = home.hubProgress();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mode == NONE && !home.overlayOpen()) detect(e);
                if (mode == HUB) {
                    float p = startProgress + (e.getX() - downX) / Math.max(1, getWidth());
                    home.setHubProgress(Math.max(0f, Math.min(1f, p)));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mode == HUB) {
                    float v = 0;
                    if (velocity != null) {
                        velocity.computeCurrentVelocity(1000);
                        v = velocity.getXVelocity();
                    }
                    float p = home.hubProgress();
                    boolean open;
                    if (action == MotionEvent.ACTION_CANCEL) open = startProgress > 0.5f;
                    else if (Math.abs(v) > Ui.u(500)) open = v > 0;
                    else open = p > (startProgress > 0.5f ? 0.72f : 0.28f);
                    home.settleHub(open, false);
                }
                release();
                mode = NONE;
                return true;
            default:
                return true;
        }
    }

    private void track(MotionEvent e) {
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
    }

    private void release() {
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        drawPeek(canvas);
        home.drag().draw(canvas, this);
        for (int i = 0; i < flights.size(); i++) flights.get(i).draw(canvas);
    }

    /**
     * Sends a picture across the screen, over everything: an icon on its way from the page to
     * the frame its app opens in. Both rectangles are in screen coordinates.
     *
     * @param fade true when nothing waits for it where it lands, so it clears as it arrives
     */
    public void fly(Bitmap sprite, Rect from, Rect to, boolean fade, int millis) {
        send(sprite, from, to, fade, millis);
    }

    /**
     * Leaves a picture of something where it was, clearing away: the page of icons that an app
     * is opened from, so that it is not simply cut off the screen.
     */
    public void leave(Bitmap picture, Rect at, int millis) {
        send(picture, at, at, true, millis);
    }

    private void send(Bitmap sprite, Rect from, Rect to, boolean fade, int millis) {
        if (sprite == null || !Motion.on()) return;
        int[] at = new int[2];
        getLocationOnScreen(at);
        final Flight f = new Flight(sprite, from, to, fade, at[0], at[1]);
        flights.add(f);
        f.run.setDuration(millis);
        f.run.setInterpolator(f.still ? Motion.IN : Motion.MOVE_CURVE);
        f.run.addUpdateListener(a -> invalidate());
        f.run.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                flights.remove(f);
                invalidate();
            }
        });
        f.run.start();
    }

    private final java.util.ArrayList<Flight> flights = new java.util.ArrayList<>();

    private final class Flight {
        final Bitmap sprite;
        final RectF from = new RectF();
        final RectF to = new RectF();
        final boolean fade;
        final boolean still;
        final android.animation.ValueAnimator run = android.animation.ValueAnimator.ofFloat(0f, 1f);

        Flight(Bitmap sprite, Rect from, Rect to, boolean fade, int dx, int dy) {
            this.sprite = sprite;
            this.from.set(from);
            this.to.set(to);
            this.from.offset(-dx, -dy);
            this.to.offset(-dx, -dy);
            this.fade = fade;
            this.still = from.equals(to);
        }

        void draw(Canvas c) {
            float t = (float) run.getAnimatedValue();
            if (still) {
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha(Math.round(255 * (1f - t)));
                paint.setFilterBitmap(true);
                c.drawBitmap(sprite, null, from, paint);
                paint.setAlpha(255);
                return;
            }
            // A low arc instead of a straight line: it leaves upwards and comes down on its place.
            float lift = (float) Math.sin(t * Math.PI) * Ui.uf(26);
            rect.set(from.left + (to.left - from.left) * t, from.top + (to.top - from.top) * t - lift,
                    from.right + (to.right - from.right) * t, from.bottom + (to.bottom - from.bottom) * t - lift);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(fade ? Math.round(255 * (1f - t * t * t)) : 255);
            paint.setFilterBitmap(true);
            c.drawBitmap(sprite, null, rect, paint);
            paint.setAlpha(255);
        }
    }

    /**
     * While the Hub is dragged in, a strip of its own colour runs ahead of its edge and shows
     * which accounts have something new: the BB10 "peek". It comes out from under the edge as
     * the drag begins and goes back under it as the Hub opens further, so nothing is ever seen
     * through it.
     *
     * @return how far the strip reaches past the Hub's edge now, in pixels
     */
    public float peekLead() {
        float p = home.hubProgress();
        if (p <= 0f || p >= 1f) {
            if (mode != HUB) peeking = false;
            return 0f;
        }
        if (!peeking || peek.isEmpty()) return 0f;
        float a = p < 0.10f ? p / 0.10f : p <= 0.30f ? 1f : Math.max(0f, 1f - (p - 0.30f) / 0.25f);
        return peekWidth * a * a * (3f - 2f * a);
    }

    private void drawPeek(Canvas c) {
        float lead = peekLead();
        if (lead <= 0f || peekLook == null) return;
        float edge = home.hubProgress() * getWidth();
        float right = edge + lead;
        c.save();
        // The Hub lies over what of the strip is still behind its edge.
        c.clipRect(edge, 0, right, getHeight());
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(peekLook.base);
        c.drawRect(edge, 0, right, getHeight(), paint);
        float step = Ui.uf(104);
        int n = Math.min(peek.size(), Math.max(1, (int) (getHeight() / step)));
        float top = (getHeight() - n * step) / 2f;
        float cx = right - peekWidth / 2f;
        float s = Ui.uf(46);
        for (int i = 0; i < n; i++) {
            Accounts.Account a = peek.get(i);
            float cy = top + i * step + step / 2f;
            if (a.icon != null) {
                rect.set(cx - s / 2, cy - s / 2 - Ui.uf(10), cx + s / 2, cy + s / 2 - Ui.uf(10));
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(a.icon, null, rect, paint);
            } else if (a.glyph != null) {
                paint.setColor(peekLook.textDim);
                Glyph.draw(c, a.glyph, cx - s / 2, cy - s / 2 - Ui.uf(10), s, paint, 1.8f, scratch);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(peekLook.accent);
            paint.setTypeface(Ui.semibold);
            paint.setTextSize(Ui.uf(23));
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(a.unread), cx, cy + s / 2 + Ui.uf(16), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        c.restore();
    }
}
