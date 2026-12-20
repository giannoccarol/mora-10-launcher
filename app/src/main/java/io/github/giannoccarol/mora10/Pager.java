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
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.view.animation.Interpolator;
import android.widget.Scroller;

import java.util.ArrayList;

/** Horizontal pages that snap, written on the framework alone (no support library). */
public final class Pager extends ViewGroup {
    public interface Listener {
        /** Fractional page position while scrolling. */
        void onPagerScroll(float position);

        void onPageSelected(int page);
    }

    private static final Interpolator EASE = t -> {
        t -= 1f;
        return t * t * t * t * t + 1f;
    };

    private final Scroller scroller;
    private final int slop;
    private final int minFling;
    private VelocityTracker velocity;
    private Listener listener;
    private int current;
    private long wheelAt;
    private boolean dragging;
    private boolean laidOut;
    private float downX;
    private float downY;
    private float lastX;

    public Pager(Context context) {
        super(context);
        scroller = new Scroller(context, EASE);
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
        return !dragging && scroller.isFinished();
    }

    public View currentView() {
        return getChildAt(current);
    }

    public void setCurrent(int page, boolean animate) {
        setCurrent(page, animate, 380);
    }

    public void setCurrent(int page, boolean animate, int millis) {
        page = Math.max(0, Math.min(getChildCount() - 1, page));
        boolean changed = page != current;
        current = page;
        int target = page * getWidth();
        if (!laidOut || !animate) {
            scroller.abortAnimation();
            scrollTo(target, 0);
            if (listener != null) listener.onPagerScroll(page);
        } else {
            int dx = target - getScrollX();
            scroller.startScroll(getScrollX(), 0, dx, 0, millis);
            postInvalidateOnAnimation();
        }
        if (changed && listener != null) listener.onPageSelected(page);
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
            scroller.abortAnimation();
            scrollTo(current * w, 0);
            if (listener != null) listener.onPagerScroll(current);
        }
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            if (listener != null && getWidth() > 0) listener.onPagerScroll(getScrollX() / (float) getWidth());
            postInvalidateOnAnimation();
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX();
                downY = e.getY();
                dragging = !scroller.isFinished();
                if (dragging) scroller.abortAnimation();
                track(e);
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                track(e);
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
                release();
                break;
            default:
                break;
        }
        return dragging;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        track(e);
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
                    if (listener != null && getWidth() > 0) listener.onPagerScroll(getScrollX() / (float) getWidth());
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                float v = 0;
                if (velocity != null) {
                    velocity.computeCurrentVelocity(1000);
                    v = velocity.getXVelocity();
                }
                if (dragging) settle(v);
                dragging = false;
                release();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                if (dragging) settle(0);
                dragging = false;
                release();
                return true;
            default:
                return true;
        }
    }

    private void settle(float velocityX) {
        int w = Math.max(1, getWidth());
        float pos = getScrollX() / (float) w;
        int target;
        if (velocityX < -minFling) target = (int) Math.floor(pos) + 1;
        else if (velocityX > minFling) target = (int) Math.floor(pos);
        else target = Math.round(pos);
        // One page per gesture.
        target = Math.max(current - 1, Math.min(current + 1, target));
        target = Math.max(0, Math.min(getChildCount() - 1, target));
        // The further there is still to go, the longer it takes: a page let go near its place
        // settles at once, one thrown from the far side crosses the screen.
        float left = Math.abs(target - pos);
        setCurrent(target, true, Math.round(220 + 200 * Math.min(1f, left)));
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
}
