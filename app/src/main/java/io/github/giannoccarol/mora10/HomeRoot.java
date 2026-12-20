/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import io.github.giannoccarol.mora10.hub.Accounts;

import java.util.ArrayList;
import java.util.List;

/**
 * The launcher's root view. It owns the gestures that span the whole screen: dragging the Hub in
 * from the left (with the "peek" strip of unread counts while the finger is still down), the
 * swipe up that is held to peek at those counts and bent to the right to draw the Hub in, the
 * swipe down for the system panel, and the icon being moved in edit mode.
 */
public final class HomeRoot extends FrameLayout {
    private static final int NONE = 0;
    private static final int HUB = 1;
    private static final int CONSUMED = 2;
    /** A swipe up whose finger is still down: see {@link #beginRise}. */
    private static final int RISE = 3;
    /** How far in the Hub has to be for letting go to open it, as a part of the width. */
    private static final float OPEN_AT = 0.28f;

    private final HomeActivity home;
    private final int slop;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private VelocityTracker velocity;
    /** When the finger last moved, and how long without a move means that it left from rest. */
    private long movedAt;
    private static final int STILL_MS = 100;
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

    // The swipe up that is held. Until the finger rests or bends it may still be a swipe.
    /** How long the finger lies still, after going up, before it is holding and no longer swiping. */
    private static final int REST_MS = 150;
    /** How much smaller the page gets under a finger that goes on rising, at the most. */
    private static final float GIVE = 0.22f;
    /** The travel of the finger at which the page has given half of that. */
    private final float reach = Ui.uf(160);
    /** Under this much of itself a strip that is leaving has left: a pixel or two of it. */
    private static final float GONE = 0.02f;
    /** The page that steps back under the finger, from the swipe up until all is back in place. */
    private View page;
    /** How far the page has stepped back, 0 to 1: it follows the finger, and springs back after it. */
    private float lift;
    /** How much of the strip a hold has brought in, 0 to 1, whatever the Hub then does. */
    private float shown;
    /** Milliseconds since the hold began, on the clock of the animations: what arrives is timed by it. */
    private float since;
    /** The finger of a swipe up has rested or bent: letting go no longer runs the swipe's action. */
    private boolean holding;
    /** The finger has bent to the right, and the Hub follows it. */
    private boolean bent;
    /** The Hub is far enough in for letting go to open it. */
    private boolean far;
    /** The marks of the strip come in one after the other (a hold), not all on it (a drag from the edge). */
    private boolean staggered;
    private boolean resting;
    private float riseY;
    private float cornerX;
    private float cornerY;
    private float bendX;
    private float restX;
    private float restY;
    private ValueAnimator arrive;
    private ValueAnimator back;
    private final Runnable held = () -> {
        if (resting && mode == RISE) hold();
    };
    private final Runnable rested = () -> {
        // The touches that wait for this frame are handed out first: a finger that has moved
        // on meanwhile has not rested.
        resting = true;
        postOnAnimation(held);
    };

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
                        staggered = false;
                        peekLook = Look.get(getContext());
                        downX = e.getX();
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    // Up or down, where the page has nothing of its own to scroll that way, from
                    // anywhere on a page (not on the keys of the dock). A thumb seldom goes
                    // straight: what leans as far to the side as the pager asks of a turn of the
                    // page is the pager's, the rest is up or down. Down does at once what the
                    // settings say. Up waits for the finger: let go, it is the swipe of the
                    // settings; held, it is the peek.
                    if (Math.abs(dy) > slop * 2f && Math.abs(dy) > Math.abs(dx) * 1.2f && !home.editMode()) {
                        boolean up = dy < 0;
                        if (downY < home.pagesBottom() && !home.currentPageCanScroll(up ? 1 : -1)) {
                            if (up) {
                                beginRise(e);
                                return true;
                            }
                            if (home.hasGesture(Prefs.GESTURE_DOWN)) {
                                mode = CONSUMED;
                                Haptics.threshold(this, true);
                                home.onGesture(Prefs.GESTURE_DOWN);
                                return true;
                            }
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
                } else if (mode == RISE) {
                    rise(e);
                }
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                // A second finger ends the held swipe: everything goes back.
                if (mode == RISE) {
                    endRise(e, false);
                    mode = CONSUMED;
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mode == HUB) {
                    float v = speed(e);
                    float p = home.hubProgress();
                    boolean open;
                    if (action == MotionEvent.ACTION_CANCEL) open = startProgress > 0.5f;
                    else if (Math.abs(v) > Ui.u(500)) open = v > 0;
                    else open = p > (startProgress > 0.5f ? 1f - OPEN_AT : OPEN_AT);
                    home.settleHub(open, false);
                } else if (mode == RISE) {
                    endRise(e, action == MotionEvent.ACTION_UP);
                }
                release();
                mode = NONE;
                // A Hub that was let go where it already rests does not move again.
                hubMoved();
                return true;
            default:
                return true;
        }
    }

    private void track(MotionEvent e) {
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
        if (e.getActionMasked() != MotionEvent.ACTION_UP && e.getActionMasked() != MotionEvent.ACTION_CANCEL) {
            movedAt = e.getEventTime();
        }
    }

    /**
     * How fast the finger was going to the right as it left, in pixels a second. A finger that
     * lay still before it left has no speed: the tracker would go on giving the speed of its
     * last move, however long ago that was.
     */
    private float speed(MotionEvent e) {
        if (velocity == null || e.getEventTime() - movedAt > STILL_MS) return 0f;
        velocity.computeCurrentVelocity(1000);
        return velocity.getXVelocity();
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

    // ---- the swipe up that is held ---------------------------------------------------------

    /**
     * A swipe up has begun on a page. It is not yet known what it is: a finger that goes up and
     * leaves is the swipe of the settings, and its action runs as it leaves; a finger that goes
     * up and rests, or bends to the right, is the BB10 peek. Until then the page under it steps
     * back as far as the finger has gone, and springs back if it was a swipe.
     */
    private void beginRise(MotionEvent e) {
        mode = RISE;
        holding = false;
        bent = false;
        far = false;
        // A page still on its way back from the last time goes on from where it is.
        float gone = lift > 0f && lift < 1f ? reach * lift / (1f - lift) : 0f;
        riseY = e.getY() + gone;
        cornerX = restX = e.getX();
        cornerY = restY = e.getY();
        awaitRest();
        getParent().requestDisallowInterceptTouchEvent(true);
    }

    private void awaitRest() {
        removeCallbacks(rested);
        removeCallbacks(held);
        resting = false;
        if (!holding) postDelayed(rested, REST_MS);
    }

    /** The finger of a swipe up has moved. */
    private void rise(MotionEvent e) {
        float x = e.getX();
        float y = e.getY();
        // The page in front is asked for now, not when the swipe began: the pager has been told
        // meanwhile that the touch is not its own, and has chosen the page it settles on.
        if (page == null) page = home.pager().currentView();
        if (!holding && Math.hypot(x - restX, y - restY) > slop / 2f) {
            restX = x;
            restY = y;
            awaitRest();
        }
        if (!bent) {
            float dx = x - cornerX;
            float dy = y - cornerY;
            if (holding) {
                // From where it rests any move to the right draws the Hub in.
                if (dx < 0f) cornerX = x;
                else if (dx > slop) bend(x);
            } else if (dx <= 0f || Math.abs(dy) >= dx) {
                // Still going up, or straying to the left: the corner it may turn at goes with it.
                cornerX = x;
                cornerY = y;
            } else if (dx > slop * 3f && dx > Math.abs(dy) * 1.3f) {
                // It has turned to the right without resting first.
                bend(x);
            }
        }
        if (bent) {
            // Back to the left the Hub goes away under the finger, and comes again from there.
            if (x < bendX) bendX = x;
            float p = Math.min(1f, (x - bendX) / Math.max(1, getWidth()));
            boolean now = p > OPEN_AT;
            if (now != far) {
                far = now;
                Haptics.threshold(this, now);
            }
            home.setHubProgress(p);
        } else {
            // With animations off the page does not move with the finger: it only makes room.
            float gone = Math.max(0f, riseY - y);
            lift = Motion.on() ? gone / (gone + reach) : 0f;
            place();
        }
    }

    private void bend(float x) {
        if (!holding) hold();
        bent = true;
        bendX = x;
    }

    /**
     * The finger has rested after going up, or has bent: this is the peek. The strip of unread
     * counts comes in at the left, its marks one after the other, and the home makes room for it.
     */
    private void hold() {
        holding = true;
        // The finger has rested and the swipe has become the peek: a light tick says so.
        Haptics.tick(this);
        removeCallbacks(rested);
        removeCallbacks(held);
        cornerX = restX;
        if (page == null) page = home.pager().currentView();
        if (back != null) back.cancel();
        // A strip that was on its way out comes back from where it is, as it is. One that is
        // not there, or that has all but left, is asked of the Hub and comes in from the start.
        boolean there = shown >= GONE;
        if (!there) {
            peek = home.peekAccounts();
            peekLook = Look.get(getContext());
            since = 0f;
        }
        peeking = true;
        staggered = true;
        final float total = Motion.ENTER + Motion.STEP * marks();
        if (!Motion.on()) {
            shown = 1f;
            since = total;
            moved();
            return;
        }
        // Not there, it is brought in by the clock alone.
        final float from = there ? shown : 1f;
        final float start = since;
        shown = from;
        if (arrive != null) arrive.cancel();
        final ValueAnimator a = ValueAnimator.ofFloat(0f, Math.max(total - start, Motion.ENTER));
        a.setDuration((long) Math.max(total - start, Motion.ENTER));
        // A clock, not a movement: each thing that arrives takes its own curve from it.
        a.setInterpolator(null);
        a.addUpdateListener(x -> {
            float t = (float) x.getAnimatedValue();
            since = Math.min(total, start + t);
            shown = from + (1f - from) * Motion.OUT.getInterpolation(Math.min(1f, t / Motion.ENTER));
            moved();
        });
        arrive = a;
        a.start();
    }

    /** How far something that set out so many milliseconds after the hold has come, 0 to 1. */
    private float arrived(float after) {
        float t = (since - after) / Motion.ENTER;
        return t <= 0f ? 0f : t >= 1f ? 1f : Motion.OUT.getInterpolation(t);
    }

    /**
     * The finger of a swipe up has left.
     *
     * @param lifted false when the touch was taken away instead (a second finger, the system)
     */
    private void endRise(MotionEvent e, boolean lifted) {
        removeCallbacks(rested);
        removeCallbacks(held);
        resting = false;
        mode = NONE;
        float p = home.hubProgress();
        if (bent && p > 0f) {
            float v = speed(e);
            boolean open = lifted && (Math.abs(v) > Ui.u(500) ? v > 0 : p > OPEN_AT);
            // Opening, the strip slips under the Hub and all comes to rest behind it: hubMoved().
            if (!open) letGo();
            home.settleHub(open, false);
            hubMoved();
            return;
        }
        // Never rested, never bent, and still above where it set out: the swipe of the settings.
        boolean swipe = lifted && !holding && downY - e.getY() >= slop * 2f;
        letGo();
        if (swipe && home.hasGesture(Prefs.GESTURE_UP)) {
            // Felt as it is taken, like the swipe down.
            Haptics.threshold(this, true);
            home.onGesture(Prefs.GESTURE_UP);
        }
    }

    /** Everything the held swipe moved goes back to its place, as one thing let go. */
    private void letGo() {
        holding = false;
        bent = false;
        far = false;
        if (arrive != null) arrive.cancel();
        if (back != null) back.cancel();
        final float shown0 = shown;
        final float lift0 = lift;
        if (!Motion.on() || (shown0 <= 0f && lift0 == 0f)) {
            atRest();
            return;
        }
        final ValueAnimator a = ValueAnimator.ofFloat(1f, 0f);
        a.setDuration(Motion.SETTLE);
        a.setInterpolator(Motion.SPRING);
        a.addUpdateListener(x -> {
            float left = (float) x.getAnimatedValue();
            shown = Math.max(0f, shown0 * left);
            // A finger that has come back meanwhile has the page again.
            if (mode != RISE) lift = lift0 * left;
            moved();
        });
        a.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (back == a) back = null;
                if (cancelled) return;
                if (mode == RISE) {
                    shown = 0f;
                    since = 0f;
                    moved();
                } else {
                    atRest();
                }
            }
        });
        back = a;
        a.start();
    }

    /** Nothing of the held swipe is left: the home is as it was. */
    private void atRest() {
        if (arrive != null) arrive.cancel();
        if (back != null) back.cancel();
        arrive = null;
        back = null;
        shown = 0f;
        since = 0f;
        lift = 0f;
        holding = false;
        if (page != null) {
            page.setScaleX(1f);
            page.setScaleY(1f);
            page = null;
            View all = home.content();
            all.setScaleX(1f);
            all.setScaleY(1f);
            all.setTranslationX(home.hubProgress() * Math.max(1, getWidth()));
        }
        invalidate();
        home.onPeekMoved();
    }

    /** The strip or the page of a held swipe has moved: the home, the bars and the drawing follow. */
    private void moved() {
        place();
        invalidate();
        home.onPeekMoved();
    }

    /**
     * Puts the home where the strip and a held swipe have it. The whole of it, pages and dock,
     * makes room for the strip, whether a hold brought it in or the Hub dragged from the edge
     * pushes it ahead: it grows smaller and moves aside by just as much, so that its left edge
     * stays on the strip's and nothing of it lies under the strip. The strip has no ground of
     * its own: what is under it is the wallpaper, never an icon. In the home, the page gives as
     * far as the finger of a held swipe has gone up.
     */
    private void place() {
        float w = Math.max(1, getWidth());
        float lead = lead(true);
        float fit = 1f - lead / w;
        View all = home.content();
        all.setScaleX(fit);
        all.setScaleY(fit);
        all.setTranslationX(home.hubProgress() * w + lead / 2f);
        if (page == null) return;
        float give = 1f - GIVE * lift;
        page.setScaleX(give);
        page.setScaleY(give);
    }

    /** The Hub has moved, under a finger or by itself: what a held swipe brought goes with it. */
    void hubMoved() {
        float p = home.hubProgress();
        if (mode != RISE && back == null && (shown > 0f || page != null)) {
            // Open, the Hub covers it all: nothing is seen coming to rest. Closed again without
            // the finger of the swipe (the Hub was caught on its way in), it goes back.
            if (p >= 1f) atRest();
            else if (p <= 0f && mode != HUB) letGo();
        }
        place();
    }

    /** The home is no longer in view: whatever a held swipe had moved is put back at once. */
    void dropPeek() {
        removeCallbacks(rested);
        removeCallbacks(held);
        if (mode == RISE) mode = CONSUMED;
        atRest();
    }

    // ---- the strip of the peek -------------------------------------------------------------

    /**
     * A strip that shows which accounts have something new: the BB10 "peek". It runs ahead of
     * the Hub's edge. While the Hub is dragged in it comes out from under that edge as the drag
     * begins, and goes back under it as the Hub opens further. A swipe up that is held brings
     * the same strip in alone, at the left of the screen, before the Hub moves at all. It has no
     * ground: its marks stand on the wallpaper, white with a shadow as the names of the icons
     * are, and the home makes room for it (place()), so nothing of the home shows through it.
     *
     * @return how far the strip reaches past the Hub's edge now, in pixels
     */
    public float peekLead() {
        return lead(true);
    }

    /**
     * @param dragged false to leave out what the drag of the Hub alone has brought out: what is
     *     left is what a hold brought in, which is what the home makes room for
     */
    private float lead(boolean dragged) {
        float p = home.hubProgress();
        if ((p <= 0f || p >= 1f) && shown <= 0f) {
            if (mode != HUB && mode != RISE) peeking = false;
            return 0f;
        }
        if (!peeking || peek.isEmpty() || p >= 1f) return 0f;
        // Out by the hold or by the drag, whichever has brought it further; back in by the drag alone.
        float out = shown * arrived(0f);
        if (dragged) out = Math.max(out, smooth(Math.min(1f, p / 0.10f)));
        float in = p <= 0.30f ? 1f : smooth(Math.max(0f, 1f - (p - 0.30f) / 0.25f));
        return peekWidth * Math.min(out, in);
    }

    private static float smooth(float a) {
        return a * a * (3f - 2f * a);
    }

    /** How many marks the strip has room for. */
    private int marks() {
        return Math.min(peek.size(), Math.max(1, (int) (getHeight() / Ui.uf(104))));
    }

    private void drawPeek(Canvas c) {
        float lead = peekLead();
        if (lead <= 0f || peekLook == null) return;
        float edge = home.hubProgress() * getWidth();
        float right = edge + lead;
        // The Hub lies over what of the strip is still behind its edge: the marks come out from
        // under it.
        c.save();
        c.clipRect(edge, 0, right, getHeight());
        paint.setStyle(Paint.Style.FILL);
        // On the wallpaper, as the page marks and the names of the icons: white, with a shadow.
        paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xB0000000);
        float step = Ui.uf(104);
        int n = marks();
        float top = (getHeight() - n * step) / 2f;
        float s = Ui.uf(46);
        for (int i = 0; i < n; i++) {
            // Dragged in with the Hub the marks ride on the strip. After a hold they follow it
            // in from the left, one after the other, and leave on it.
            float in = staggered ? arrived(Motion.STEP * (i + 1)) : 1f;
            if (in <= 0f) continue;
            Accounts.Account a = peek.get(i);
            float cx = right - peekWidth / 2f - Ui.uf(34) * (1f - in);
            float cy = top + i * step + step / 2f;
            if (a.icon != null) {
                rect.set(cx - s / 2, cy - s / 2 - Ui.uf(10), cx + s / 2, cy + s / 2 - Ui.uf(10));
                paint.setColor(Ui.withAlpha(0xFFFFFFFF, in));
                c.drawBitmap(a.icon, null, rect, paint);
            } else if (a.glyph != null) {
                paint.setColor(Ui.withAlpha(0xFFFFFFFF, in));
                Glyph.draw(c, a.glyph, cx - s / 2, cy - s / 2 - Ui.uf(10), s, paint, 1.8f, scratch);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.withAlpha(0xFFFFFFFF, in));
            paint.setTypeface(Ui.semibold);
            paint.setTextSize(Ui.uf(23));
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(a.unread), cx, cy + s / 2 + Ui.uf(16), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        paint.clearShadowLayer();
        c.restore();
    }
}
