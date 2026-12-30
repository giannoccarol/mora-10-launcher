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
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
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
    /** How far in the Hub has to be for letting go to open it, as a part of the width: as any page. */
    private static final float OPEN_AT = Pager.TURN_AT;
    /**
     * In the peek the Hub, once it is that far in, is given up only at half of that: a finger that
     * trembles at the one mark does not have it opening and closing.
     */
    private static final float SHUT_AT = OPEN_AT / 2f;
    /** Faster than this the finger decides by its way alone, slower than the second it has none. */
    private static final float FAST = 500f;
    private static final float SLOW = 80f;

    private final HomeActivity home;
    private final int slop;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private final FingerSpeed finger = new FingerSpeed();
    /** When the finger last moved, and how long without a move means that it left from rest. */
    private List<Accounts.Account> peek = new ArrayList<>();
    private Look peekLook;
    /** How far from the left edge a finger may come down to draw the Hub in from any page. */
    private static final int EDGE = 30;
    /** Width of the strip of the peek. */
    private final float peekWidth = Ui.uf(92);
    /** How much of the strip a drag of the Hub has brought in, in pixels, and how much it may. */
    private float strip;
    private float room;
    private int mode = NONE;
    /** More than one finger has been down in this touch: it is no swipe. */
    private boolean fingers;
    /**
     * How far a finger goes up or down, and how many times further than to the side, before that is
     * surely what it does. The first two millimetres are not enough: that is where a thumb that
     * turns a page sets off, and it leans anywhere.
     */
    private final float sure = Ui.uf(48);
    private static final float STEEP = 2f;
    private float downX;
    private float downY;
    /** How far in the Hub and its strip were as the finger took hold of them, in pixels. */
    private float startReach;

    // The swipe up that is held. Until the finger rests or bends it may still be a swipe.
    /** How long the finger lies still, after going up, before it is holding and no longer swiping. */
    private static final int REST_MS = 150;
    /** How far the home rises under a finger that goes on rising, at the most. */
    private final float give = Ui.uf(34);
    /** The travel of the finger at which the home has given half of that. */
    private final float reach = Ui.uf(160);
    /** How far the home has risen, 0 to 1: it follows the finger, and goes back after it. */
    private float lift;
    /** How much of the strip a hold has brought in, 0 to 1, whatever the Hub then does. */
    private float shown;
    /** The finger of a swipe up has rested or bent: letting go no longer runs the swipe's action. */
    private boolean holding;
    /** The finger has bent to the right, and the Hub follows it. */
    private boolean bent;
    /** The Hub is far enough in for letting go to open it. */
    private boolean far;
    private boolean resting;
    private float riseY;
    private float cornerX;
    private float cornerY;
    private float bendX;
    private float restX;
    private float restY;
    private float aside;
    private final Paint behind = new Paint();
    private int tint;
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

    /** The colour laid over the wallpaper, see-through, or 0 for none. */
    void setTint(int color) {
        if (tint == color) return;
        tint = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // It is the first thing drawn here, on nothing: put down as it is, not mixed with what is
        // under it, it is what the surface is wiped with instead of one more coat all over it.
        if (tint != 0) canvas.drawColor(tint, BlendMode.SRC);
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
        watchMisses(e);
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) guided = null;
        // As the finger leaves nothing can come in under it any more.
        touching = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        boolean taken = guide(e) || super.dispatchTouchEvent(e);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) home.awaitHub(false);
        return taken;
    }

    /** A finger is down. */
    private boolean touching;
    /** The menu that came in under it, which has the rest of its way. */
    private SideMenu guided;
    private boolean guideNew;

    /** A menu has come in: if a finger is still down, from holding something, it goes on there. */
    void menuCame(SideMenu menu) {
        guided = touching ? menu : null;
        guideNew = true;
    }

    private boolean guide(MotionEvent e) {
        if (guided == null) return false;
        if (guideNew) {
            // What was held has done its part, and lets go.
            MotionEvent over = MotionEvent.obtain(e);
            over.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(over);
            over.recycle();
        }
        guided.guide(e);
        guideNew = false;
        if (!touching) guided = null;
        return true;
    }

    /** How long a swipe has to be for it to have been meant as one, when nothing took it. */
    private static final float MEANT = 80f;
    private boolean missable;
    private float missX;
    private float missY;

    /**
     * Looks for the swipes that nothing took: up from the keys at the bottom, which have those
     * touches for themselves, or as much to the side as up or down. It only watches, and is asked
     * before the touch is handed on: what took the gesture still has it as the finger leaves.
     */
    private void watchMisses(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            missX = e.getX();
            missY = e.getY();
            missable = quiet() && home.hubProgress() == 0f;
            home.hints().dismiss();
        } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
            missable = false;
        } else if (action == MotionEvent.ACTION_UP && missable && mode == NONE && quiet()) {
            float dx = Math.abs(e.getX() - missX);
            float dy = Math.abs(e.getY() - missY);
            boolean up = e.getY() < missY;
            if (Math.hypot(dx, dy) < Ui.u(MEANT)) return;
            if (missY >= home.pagesBottom()) {
                if (up && dy > dx * 1.2f && home.hasGesture(Prefs.GESTURE_UP)) home.hints().missed(Hints.HIGHER);
            } else if (Math.max(dx, dy) < Math.min(dx, dy) * 1.35f && !home.currentPageCanScroll(up ? 1 : -1)) {
                home.hints().missed(Hints.STRAIGHTER);
            }
        }
    }

    /** Nothing has the touches of the home but the home. */
    private boolean quiet() {
        return !home.overlayOpen() && !home.editMode() && !home.drag().active() && home.pager().settled();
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
                fingers = false;
                startReach = hubReach();
                finger.add(e);
                // A touch while the Hub is half way takes hold of it.
                if (home.hubMoving() || (home.hubProgress() > 0f && home.hubProgress() < 1f)) {
                    home.cancelHubAnimation();
                    mode = HUB;
                    return true;
                }
                if (downX < Ui.u(EDGE) && !home.hubOpen() && quiet()) home.awaitHub(true);
                break;
            case MotionEvent.ACTION_MOVE: {
                finger.add(e);
                if (mode != NONE) return true;
                return detect(e);
            }
            case MotionEvent.ACTION_UP: {
                boolean late = mode == NONE && !fingers && leaning(e);
                finger.clear();
                mode = NONE;
                // Taken from what lies under the finger, which must not press anything with it.
                if (late) return true;
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                fingers = true;
                break;
            case MotionEvent.ACTION_CANCEL:
                finger.clear();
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
                    boolean fromEdge = downX < Ui.u(EDGE);
                    if (horizontal && dx > 0 && (fromEdge || home.pagerAtFirstPage())) {
                        mode = HUB;
                        peek = home.peekAccounts();
                        peekLook = Look.get(getContext());
                        takeStrip();
                        if (!peek.isEmpty()) room = peekWidth;
                        startReach = hubReach();
                        downX = e.getX();
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    // Up or down, once the finger has gone far enough and straight enough to be
                    // sure of it: a thumb that turns a page moves in an arc, and may well set off
                    // more down than to the side. Anything less sure is left open: the pager can
                    // still take it, and what it has not taken is looked at again as the finger
                    // leaves (leaning). Down does at once what the settings say. Up waits for the
                    // finger: let go, it is the swipe of the settings; held, it is the peek.
                    if (Math.abs(dy) > sure && Math.abs(dy) > Math.abs(dx) * STEEP && upDownIsOurs(dy < 0)) {
                        if (dy < 0) {
                            beginRise(e);
                            return true;
                        }
                        if (home.hasGesture(Prefs.GESTURE_DOWN)) {
                            mode = CONSUMED;
                            swiped(Prefs.GESTURE_DOWN);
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

    /**
     * The page in front has nothing of its own to scroll that way, and the finger came down on it:
     * anywhere on a page, not on the keys of the dock.
     */
    private boolean upDownIsOurs(boolean up) {
        return !home.editMode() && downY < home.pagesBottom() && !home.currentPageCanScroll(up ? 1 : -1);
    }

    /** Felt as it is taken, and done. */
    private void swiped(String gesture) {
        Haptics.threshold(this, true);
        home.onGesture(gesture);
    }

    /**
     * The finger leaves, and nothing has taken what it did: a swipe up or down that leaned too far
     * to be sure of on its way, or was too short, is taken now. What leans as far to the side as
     * the pager asks of a turn of the page is none.
     */
    private boolean leaning(MotionEvent e) {
        if (home.hubOpen() || home.overlayOpen() || !home.pager().settled()) return false;
        float dx = e.getX() - downX;
        float dy = e.getY() - downY;
        if (Math.abs(dy) <= slop * 2f || Math.abs(dy) <= Math.abs(dx) * 1.2f || !upDownIsOurs(dy < 0)) return false;
        // Up, a finger that took its time was on its way to the peek, not a swipe.
        if (dy < 0 && e.getEventTime() - e.getDownTime() > ViewConfiguration.getLongPressTimeout()) return false;
        String gesture = dy < 0 ? Prefs.GESTURE_UP : Prefs.GESTURE_DOWN;
        if (!home.hasGesture(gesture)) return false;
        swiped(gesture);
        return true;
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
        finger.add(e);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                // Nothing under the finger took the touch: the root follows it alone.
                if (mode == NONE) {
                    downX = e.getX();
                    downY = e.getY();
                    startReach = hubReach();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mode == NONE && !home.overlayOpen()) detect(e);
                if (mode == HUB) {
                    followHub(e);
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
                    if (action == MotionEvent.ACTION_UP) followHub(e);
                    float v = finger.x(e);
                    boolean wasOpen = startReach > hubWay() / 2f;
                    boolean open;
                    if (action == MotionEvent.ACTION_CANCEL) open = wasOpen;
                    else if (Math.abs(v) > Ui.u(FAST)) open = v > 0;
                    // On its way back as it left, the finger has thought better of it.
                    else if (Math.abs(v) > Ui.u(SLOW) && v > 0 == wasOpen) open = wasOpen;
                    // The little the finger did before the Hub set off counts too.
                    else open = hubReach() + (wasOpen ? -slop : slop) > hubWay() * (wasOpen ? 1f - OPEN_AT : OPEN_AT);
                    home.settleHub(open, false, v);
                } else if (mode == RISE) {
                    endRise(e, action == MotionEvent.ACTION_UP);
                }
                finger.clear();
                mode = NONE;
                // A Hub that was let go where it already rests does not move again.
                hubMoved();
                return true;
            default:
                return true;
        }
    }

    /** The Hub, its strip and the home are where the finger has them. */
    private void followHub(MotionEvent e) {
        placeHub(Math.max(0f, Math.min(hubWay(), startReach + e.getX() - downX)));
    }

    /** The menu from the right is this far in, 0 to 1: what is behind it steps aside to the left. */
    void stepAside(float in) {
        if (in == aside) return;
        aside = in;
        home.holdPages();
        invalidate();
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        if (aside == 0f || child instanceof SideMenu) return super.drawChild(canvas, child, drawingTime);
        // By whole pixels, as everything that slides here (Motion.px).
        float x = Motion.px(aside * SideMenu.ASIDE * getWidth());
        int saved = canvas.save();
        canvas.translate(-x, 0f);
        boolean more = super.drawChild(canvas, child, drawingTime);
        // What covers the whole screen (the Hub, the veil of a folder) goes on under the menu.
        android.graphics.drawable.Drawable ground = child.getBackground();
        if (ground instanceof android.graphics.drawable.ColorDrawable && child.getTranslationX() == 0f) {
            behind.setColor(((android.graphics.drawable.ColorDrawable) ground).getColor());
            canvas.drawRect(getWidth(), 0f, getWidth() + x, getHeight(), behind);
        }
        canvas.restoreToCount(saved);
        return more;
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
     * @param landed run once it is there
     */
    public void fly(Bitmap sprite, Rect from, Rect to, boolean fade, int millis, Runnable landed) {
        send(sprite, null, from, to, fade, millis, landed);
    }

    /** The same for a picture that turns into another on its way: a mark into the icon of its app. */
    void fly(Bitmap sprite, Bitmap becomes, Rect from, Rect to, boolean fade, int millis, Runnable landed) {
        send(sprite, becomes, from, to, fade, millis, landed);
    }

    /**
     * Leaves a picture of something where it was, clearing away: the page of icons that an app
     * is opened from, so that it is not simply cut off the screen.
     */
    public void leave(Bitmap picture, Rect at, int millis) {
        send(picture, null, at, at, true, millis, null);
    }

    private void send(Bitmap sprite, Bitmap becomes, Rect from, Rect to, boolean fade, int millis, Runnable landed) {
        if (sprite == null || !Motion.on()) {
            if (landed != null) landed.run();
            return;
        }
        int[] at = new int[2];
        getLocationOnScreen(at);
        final Flight f = new Flight(sprite, becomes, from, to, fade, at[0], at[1]);
        flights.add(f);
        f.run.setDuration(millis);
        f.run.setInterpolator(Motion.CURVE);
        f.run.addUpdateListener(a -> invalidate());
        f.run.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                flights.remove(f);
                if (landed != null) landed.run();
                invalidate();
            }
        });
        f.run.start();
    }

    private final java.util.ArrayList<Flight> flights = new java.util.ArrayList<>();

    private final class Flight {
        final Bitmap sprite;
        final Bitmap becomes;
        final RectF from = new RectF();
        final RectF to = new RectF();
        final boolean fade;
        final boolean still;
        final android.animation.ValueAnimator run = android.animation.ValueAnimator.ofFloat(0f, 1f);

        Flight(Bitmap sprite, Bitmap becomes, Rect from, Rect to, boolean fade, int dx, int dy) {
            this.sprite = sprite;
            this.becomes = becomes;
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
            rect.set(from.left + (to.left - from.left) * t, from.top + (to.top - from.top) * t,
                    from.right + (to.right - from.right) * t, from.bottom + (to.bottom - from.bottom) * t);
            paint.setColor(0xFFFFFFFF);
            float whole = fade ? 1f - t * t * t : 1f;
            paint.setFilterBitmap(true);
            // The icon is there before it lands; the mark goes as it comes.
            float turned = becomes == null ? 0f : Math.min(1f, t * 1.25f);
            if (turned > 0f) {
                paint.setAlpha(Math.round(255 * whole * turned));
                c.drawBitmap(becomes, null, rect, paint);
            }
            if (turned < 1f) {
                paint.setAlpha(Math.round(255 * whole * (1f - turned)));
                c.drawBitmap(sprite, null, rect, paint);
            }
            paint.setAlpha(255);
        }
    }

    // ---- the swipe up that is held ---------------------------------------------------------

    /**
     * A swipe up has begun on a page. It is not yet known what it is: a finger that goes up and
     * leaves is the swipe of the settings, and its action runs as it leaves; a finger that goes
     * up and rests, or bends to the right, is the BB10 peek. Until then the home rises a little
     * with the finger, and goes back if it was a swipe.
     */
    private void beginRise(MotionEvent e) {
        mode = RISE;
        holding = false;
        bent = false;
        far = false;
        // A home still on its way back from the last time goes on from where it is.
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
            boolean now = p > (far ? SHUT_AT : OPEN_AT);
            if (now != far) {
                far = now;
                Haptics.threshold(this, now);
            }
            home.setHubProgress(p);
        } else {
            // With animations off the home does not move with the finger: it only makes room.
            float gone = Math.max(0f, riseY - y);
            lift = Motion.on() ? gone / (gone + reach) : 0f;
            place();
            // From the first move, so that the strip does not have to wait for it as it comes in.
            home.holdPages();
        }
    }

    private void bend(float x) {
        if (!holding) hold();
        bent = true;
        bendX = x;
    }

    /**
     * The finger has rested after going up, or has bent: this is the peek. The strip of unread
     * counts comes in at the left with the home attached to it: the two move as one.
     */
    private void hold() {
        holding = true;
        // The finger has rested and the swipe has become the peek: a light tick says so.
        Haptics.tick(this);
        removeCallbacks(rested);
        removeCallbacks(held);
        cornerX = restX;
        if (back != null) back.cancel();
        // A strip that was on its way out comes back from where it is, as it is.
        if (lead() <= 0f) {
            peek = home.peekAccounts();
            peekLook = Look.get(getContext());
        }
        if (arrive != null) arrive.cancel();
        if (!Motion.on()) {
            shown = 1f;
            moved();
            return;
        }
        final ValueAnimator a = ValueAnimator.ofFloat(shown, 1f);
        a.setDuration(Motion.OPEN);
        a.setInterpolator(Motion.CURVE);
        a.addUpdateListener(x -> {
            shown = (float) x.getAnimatedValue();
            moved();
        });
        arrive = a;
        a.start();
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
            float v = finger.x(e);
            boolean open = lifted && (Math.abs(v) > Ui.u(FAST) ? v > 0 : far);
            // From here on the strip is the Hub's: they go in, or out, with the home as one.
            takeStrip();
            letGo(open ? Motion.OPEN : Motion.CLOSE);
            home.settleHub(open, false, v);
            return;
        }
        // Never rested, never bent, and still above where it set out: the swipe of the settings.
        boolean swipe = lifted && !holding && downY - e.getY() >= slop * 2f;
        letGo(Motion.CLOSE);
        if (swipe && home.hasGesture(Prefs.GESTURE_UP)) swiped(Prefs.GESTURE_UP);
    }

    /** Everything the held swipe moved goes back to its place, as one thing let go. */
    private void letGo(int millis) {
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
        a.setDuration(millis);
        a.setInterpolator(Motion.CURVE);
        a.addUpdateListener(x -> {
            float left = (float) x.getAnimatedValue();
            shown = shown0 * left;
            // A finger that has come back meanwhile has the home again.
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
                    moved();
                } else {
                    atRest();
                }
            }
        });
        back = a;
        a.start();
    }

    /** The menu, the strip of the peek or a swipe up is carrying the home along. */
    boolean carrying() {
        return aside > 0f && aside < 1f || shown > 0f || lift > 0f;
    }

    /** Nothing of the held swipe is left: the home is as it was. */
    private void atRest() {
        if (arrive != null) arrive.cancel();
        if (back != null) back.cancel();
        arrive = null;
        back = null;
        shown = 0f;
        lift = 0f;
        holding = false;
        moved();
    }

    /** The strip or the home of a held swipe has moved: the home and the drawing follow. */
    private void moved() {
        place();
        home.holdPages();
        invalidate();
    }

    /**
     * Puts the home where the Hub, the strip and a held swipe have it. The three stand side by
     * side and move as one: the home's left edge is always on the strip's right one, at its own
     * size, and what does not fit goes off the screen. The strip has no ground of its own: what
     * is under it is the wallpaper, never an icon.
     */
    private void place() {
        float p = home.hubProgress();
        View all = home.content();
        all.setTranslationX(Motion.px(p * Math.max(1, getWidth()) + lead()));
        // Level with the Hub as that comes in beside it.
        all.setTranslationY(Motion.px(-give * lift * (1f - p)));
    }

    /** The Hub has moved, under a finger or by itself: what a held swipe brought goes with it. */
    void hubMoved() {
        float p = home.hubProgress();
        if (mode != RISE && back == null && (shown > 0f || lift > 0f)) {
            // Open, the Hub covers it all: nothing is seen coming to rest. Closed again without
            // the finger of the swipe (the Hub was caught on its way in), it goes back.
            if (p >= 1f) atRest();
            else if (p <= 0f && mode != HUB) letGo(Motion.CLOSE);
        }
        place();
    }

    // ---- the Hub, its strip and the home, side by side ---------------------------------------

    /** How far to the right the Hub and its strip have pushed the home, in pixels. */
    float hubReach() {
        return home.hubProgress() * Math.max(1, getWidth()) + lead();
    }

    /** How far that is with the Hub open. */
    float hubWay() {
        return Math.max(1, getWidth()) + room;
    }

    /** Pushes the home this far to the right: the strip comes in first, and the Hub behind it. */
    void placeHub(float far) {
        strip = Math.min(far, room);
        home.setHubProgress(Math.max(0f, Math.min(1f, (far - strip) / Math.max(1, getWidth()))));
    }

    /** The Hub has come to rest, open or closed: its strip is not wanted any more. */
    void hubRests() {
        strip = 0f;
        room = 0f;
        place();
        invalidate();
    }

    /** What a hold has brought in of the strip goes on with the Hub, from where it is. */
    void takeStrip() {
        float out = lead();
        if (arrive != null) arrive.cancel();
        shown = 0f;
        strip = out;
        room = Math.max(room, out);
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
     * How much of the strip is in, in pixels. It shows which accounts have something new: the BB10
     * "peek". It stands between the Hub and the home, attached to both: dragged in from the edge
     * it comes first and the Hub after it, and a swipe up that is held brings it in alone. It has
     * no ground: its marks stand on the wallpaper, white with a shadow as the names of the icons are.
     */
    private float lead() {
        if (peek.isEmpty() || home.hubProgress() >= 1f) return 0f;
        return Math.max(strip, peekWidth * shown);
    }

    /** How many marks the strip has room for. */
    private int marks() {
        return Math.min(peek.size(), Math.max(1, (int) (getHeight() / Ui.uf(104))));
    }

    private void drawPeek(Canvas c) {
        float lead = lead();
        if (lead <= 0f || peekLook == null) return;
        float edge = Motion.px(home.hubProgress() * getWidth());
        float right = Motion.px(home.hubProgress() * getWidth() + lead);
        c.save();
        c.clipRect(edge, 0, right, getHeight());
        paint.setStyle(Paint.Style.FILL);
        // On the wallpaper, as the page marks and the names of the icons: white, with a shadow.
        final int dark = 0xB0000000;
        float step = Ui.uf(104);
        int n = marks();
        float top = (getHeight() - n * step) / 2f;
        float s = Ui.uf(46);
        for (int i = 0; i < n; i++) {
            Accounts.Account a = peek.get(i);
            float cx = right - peekWidth / 2f;
            float cy = top + i * step + step / 2f;
            if (a.icon != null) {
                rect.set(cx - s / 2, cy - s / 2 - Ui.uf(10), cx + s / 2, cy + s / 2 - Ui.uf(10));
                Shade.picture(c, a.icon, rect.left, rect.top + Ui.uf(1), s, Ui.uf(4), dark);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(a.icon, null, rect, paint);
            } else if (a.glyph != null) {
                Shade.glyph(c, a.glyph, cx - s / 2, cy - s / 2 - Ui.uf(9), s, 1.8f, Ui.uf(4), dark);
                paint.setColor(0xFFFFFFFF);
                Glyph.draw(c, a.glyph, cx - s / 2, cy - s / 2 - Ui.uf(10), s, paint, 1.8f, scratch);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            paint.setTypeface(Ui.semibold);
            paint.setTextSize(Ui.uf(23));
            paint.setTextAlign(Paint.Align.CENTER);
            String count = String.valueOf(a.unread);
            Shade.word(c, count, cx, cy + s / 2 + Ui.uf(17), paint, Ui.uf(4), dark);
            c.drawText(count, cx, cy + s / 2 + Ui.uf(16), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        c.restore();
    }
}
