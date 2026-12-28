/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;

import java.util.ArrayList;

/** Horizontal pages that snap, written on the framework alone (no support library). */
public final class Pager extends ViewGroup {
    public interface Listener {
        /** Fractional page position while scrolling. */
        void onPagerScroll(float position);

        void onPageSelected(int page);

        /** A slow drag was let go before it had carried the page far enough: nothing was turned. */
        void onPageKept();
    }

    /** The pages on their way, in pixels scrolled. */
    private final Motion.Slide turn = new Motion.Slide(x -> {
        scrollTo(Math.round(x), 0);
        tell();
    });
    private final int slop;
    private final int minFling;
    /**
     * How far a page has to be dragged for letting go to turn it, as a part of the width: a
     * sixth, as on BB10. The Hub, which is the page before the first, opens at the same.
     */
    static final float TURN_AT = 1f / 6f;
    private final FingerSpeed finger = new FingerSpeed();
    private Listener listener;
    private int current;
    private long wheelAt;
    private boolean dragging;
    private boolean laidOut;
    private boolean lively;
    private float downX;
    private float downY;
    private float lastX;
    /** Where the pages were as the finger took hold of them, in pages. */
    private float heldAt;

    public Pager(Context context) {
        super(context);
        ViewConfiguration vc = ViewConfiguration.get(context);
        slop = vc.getScaledPagingTouchSlop();
        minFling = vc.getScaledMinimumFlingVelocity() * 4;
        setFocusable(false);
        // Not focusable, so Android would leave it out of what accessibility services see, and
        // with it the pages they can turn.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public int current() {
        return current;
    }

    public boolean settled() {
        return !dragging && !turn.running();
    }

    public View currentView() {
        return getChildAt(current);
    }

    public void setCurrent(int page, boolean animate) {
        // Sent to another page on its way to one, it goes on from the speed it has.
        turnTo(page, animate, turn.speed());
    }

    /** @param speed the pages set off at, in pixels a second, positive towards the last page */
    private void turnTo(int page, boolean animate, float speed) {
        page = Math.max(0, Math.min(getChildCount() - 1, page));
        boolean changed = page != current;
        current = page;
        int target = page * getWidth();
        if (!laidOut || !animate) {
            turn.stop();
            scrollTo(target, 0);
            if (listener != null) listener.onPagerScroll(page);
        } else {
            turn.hold(getScrollX());
            turn.to(target, Motion.OPEN, speed, null);
        }
        if (changed && listener != null) listener.onPageSelected(page);
    }

    private void tell() {
        if (listener != null && getWidth() > 0) listener.onPagerScroll(getScrollX() / (float) getWidth());
    }

    // Pages turned by what scrolls for the user, as a finger turns them: TalkBack, and keyboards
    // that work as a touchpad (the "scroll assistant" of the Titan phones). It is told it is a
    // horizontal list of pages, which ones there are and which one is on screen.

    @Override
    public CharSequence getAccessibilityClassName() {
        return android.widget.HorizontalScrollView.class.getName();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        int n = getChildCount();
        info.setScrollable(n > 1);
        if (current > 0) {
            info.addAction(AccessibilityAction.ACTION_SCROLL_BACKWARD);
            info.addAction(AccessibilityAction.ACTION_SCROLL_LEFT);
        }
        if (current < n - 1) {
            info.addAction(AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityAction.ACTION_SCROLL_RIGHT);
        }
    }

    @Override
    public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
        super.onInitializeAccessibilityEvent(event);
        event.setScrollable(getChildCount() > 1);
        event.setItemCount(getChildCount());
        event.setFromIndex(current);
        event.setToIndex(current);
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        int step = 0;
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                || action == AccessibilityAction.ACTION_SCROLL_RIGHT.getId()) {
            step = 1;
        } else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                || action == AccessibilityAction.ACTION_SCROLL_LEFT.getId()) {
            step = -1;
        }
        if (step != 0) {
            int target = current + step;
            if (target < 0 || target >= getChildCount() || !settled()) return false;
            setCurrent(target, true);
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }

    // The wheel of a mouse, and two fingers on a touchpad that moves an arrow: sideways they turn
    // the pages, and so does up and down on a page that has nothing to scroll (one that scrolls
    // took the wheel before it came here, and at its end the wheel does not leave the page).
    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        if ((e.getSource() & InputDevice.SOURCE_CLASS_POINTER) != 0 && e.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            float h = e.getAxisValue(MotionEvent.AXIS_HSCROLL);
            float v = e.getAxisValue(MotionEvent.AXIS_VSCROLL);
            View page = currentView();
            boolean scrolls = page != null && (page.canScrollVertically(1) || page.canScrollVertically(-1));
            int step = h > 0 ? 1 : h < 0 ? -1 : scrolls ? 0 : v < 0 ? 1 : v > 0 ? -1 : 0;
            if (step != 0) {
                int target = current + step;
                // One page for a turn of the wheel, however many notches it reports.
                if (target >= 0 && target < getChildCount() && settled() && e.getEventTime() - wheelAt > 300) {
                    wheelAt = e.getEventTime();
                    setCurrent(target, true);
                }
                return true;
            }
        }
        return super.onGenericMotionEvent(e);
    }

    // Only the page on screen takes part in focus: the trackpad never lands on a page that is
    // scrolled out of view.
    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        View page = getChildAt(current);
        return page != null && page.requestFocus(direction, previouslyFocusedRect);
    }

    @Override
    public void addFocusables(ArrayList<View> views, int direction, int focusableMode) {
        View page = getChildAt(current);
        if (page != null) page.addFocusables(views, direction, focusableMode);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(w, h);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).layout(i * w, 0, i * w + w, h);
        if (current >= getChildCount()) current = Math.max(0, getChildCount() - 1);
        if (!laidOut || changed) {
            laidOut = true;
            turn.stop();
            scrollTo(current * w, 0);
            if (listener != null) listener.onPagerScroll(current);
        }
    }

    /** What is on the pages moves by itself (icons being arranged): it has to be drawn at every frame anyway. */
    public void setLively(boolean on) {
        lively = on;
        holdPages();
    }

    @Override
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        holdPages();
    }

    /** Between two pages each of them goes by as one picture. */
    private void holdPages() {
        int w = getWidth();
        int x = getScrollX();
        boolean between = !lively && w > 0 && x % w != 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            Motion.hold(v, between && Math.abs(v.getLeft() - x) < w);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX();
                downY = e.getY();
                dragging = turn.running();
                turn.stop();
                heldAt = getScrollX() / (float) Math.max(1, getWidth());
                finger.add(e);
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                finger.add(e);
                if (!dragging && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                    dragging = true;
                    lastX = e.getX();
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) settle(0);
                dragging = false;
                finger.clear();
                break;
            default:
                break;
        }
        return dragging;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        finger.add(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (!dragging) {
                    float dx = e.getX() - downX;
                    float dy = e.getY() - downY;
                    if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                        dragging = true;
                        lastX = e.getX();
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
                if (dragging) {
                    float delta = lastX - e.getX();
                    lastX = e.getX();
                    int max = (getChildCount() - 1) * getWidth();
                    float next = getScrollX() + delta;
                    // Past the last page the content resists instead of stopping dead.
                    if (next > max) next = getScrollX() + delta * 0.35f;
                    if (next < 0) next = 0;
                    scrollTo(Math.round(next), 0);
                    tell();
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (dragging) settle(finger.x(e));
                dragging = false;
                finger.clear();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                if (dragging) settle(0);
                dragging = false;
                finger.clear();
                return true;
            default:
                return true;
        }
    }

    /**
     * The finger has left. A quick one turns the page its way. A slow one turns it once it has
     * carried it a sixth of the width, unless it was on its way back as it left: then nothing is
     * turned. Less than that, and the pages go where they were or, caught on their way, where
     * they were going.
     */
    private void settle(float velocityX) {
        int w = Math.max(1, getWidth());
        float pos = getScrollX() / (float) w;
        // Counted from where the finger came down: the page only sets off a little after it.
        float moved = (downX - lastX) / Math.max(1, getWidth());
        boolean back = Math.abs(velocityX) > minFling / 4f && velocityX * moved > 0f;
        int target;
        if (velocityX < -minFling) target = (int) Math.floor(pos) + 1;
        else if (velocityX > minFling) target = (int) Math.floor(pos);
        else if (back || Math.abs(moved) < TURN_AT) target = current;
        else target = (int) (moved > 0f ? Math.ceil(pos) : Math.floor(pos));
        // One page per gesture.
        target = Math.max(current - 1, Math.min(current + 1, target));
        target = Math.max(0, Math.min(getChildCount() - 1, target));
        if (target == current && !back && heldAt == current && Math.abs(moved) > TURN_AT / 4f
                && current + (moved > 0f ? 1 : -1) < getChildCount() && listener != null) {
            listener.onPageKept();
        }
        turnTo(target, true, -velocityX);
    }

    /** How small the page in front gets when its mark is touched while it is there. */
    private static final float BEAT = 0.9f;

    /** The page in front gives a little and comes back: it was asked for, and is already here. */
    public void beat() {
        final View v = currentView();
        if (v == null || !Motion.on() || !settled()) return;
        v.animate().cancel();
        v.setPivotX(v.getWidth() / 2f);
        v.setPivotY(v.getHeight() / 2f);
        v.animate().scaleX(BEAT).scaleY(BEAT).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(Motion.TOUCH)
                        .setInterpolator(Motion.CURVE).start()).start();
    }

    /** No page is left half way through a beat, whatever stopped it. */
    void still() {
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getScaleX() == 1f && v.getScaleY() == 1f) continue;
            v.animate().cancel();
            v.setScaleX(1f);
            v.setScaleY(1f);
        }
    }
}
