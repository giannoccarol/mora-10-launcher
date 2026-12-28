/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Lets a panel be pushed back where it came from: the finger drags it, and letting go far enough
 * (or with a flick) sends it away. Used by the side menu, the Hub's account list and an open
 * conversation, so nothing on screen can only be left with the Back key.
 */
public final class SwipeAway {
    public interface Panel {
        /** How far the panel has been dragged, in pixels along the dismiss direction (never negative). */
        void onDrag(float distance);

        /** The panel's size along that direction. */
        float extent();

        /**
         * The finger was lifted: leave (true) or go back into place (false).
         *
         * @param speed of the finger, in pixels a second along the way the panel now goes
         */
        void onRelease(boolean dismiss, float speed);
    }

    public static final int TO_RIGHT = 1;
    public static final int TO_LEFT = -1;

    private final Panel panel;
    private final int direction;
    private final int slop;
    private final int minFling;
    private VelocityTracker velocity;
    private boolean dragging;
    private float downX;
    private float downY;
    private float startX;
    private float distance;
    private boolean armed;
    private View feel;

    public SwipeAway(Context c, int direction, Panel panel) {
        this.direction = direction;
        this.panel = panel;
        ViewConfiguration vc = ViewConfiguration.get(c);
        slop = vc.getScaledTouchSlop();
        minFling = vc.getScaledMinimumFlingVelocity() * 6;
    }

    /** The view through which the hand is told that the panel has gone far enough to leave. */
    public SwipeAway feel(View v) {
        feel = v;
        return this;
    }

    public boolean dragging() {
        return dragging;
    }

    /** Call from onInterceptTouchEvent; true once the gesture belongs to the panel. */
    public boolean intercept(MotionEvent e) {
        track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                begin(e);
                break;
            case MotionEvent.ACTION_MOVE:
                detect(e);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                // Not ours after all (a child handled it).
                if (!dragging) recycle();
                break;
            default:
                break;
        }
        return dragging;
    }

    /** Call from onTouchEvent; true when the event was used for dragging. */
    public boolean touch(MotionEvent e) {
        track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                begin(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                detect(e);
                if (!dragging) return false;
                distance = Math.max(0f, (e.getX() - startX) * direction);
                boolean far = distance > panel.extent() * 0.33f;
                if (far != armed) {
                    armed = far;
                    Haptics.threshold(feel, far);
                }
                panel.onDrag(distance);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (!dragging) {
                    recycle();
                    return false;
                }
                float v = 0;
                if (velocity != null) {
                    velocity.computeCurrentVelocity(1000);
                    v = velocity.getXVelocity() * direction;
                }
                boolean dismiss = e.getActionMasked() == MotionEvent.ACTION_UP
                        && (v > minFling || (distance > panel.extent() * 0.33f && v > -minFling));
                dragging = false;
                recycle();
                panel.onRelease(dismiss, dismiss ? v : -v);
                return true;
            }
            default:
                return dragging;
        }
    }

    private void begin(MotionEvent e) {
        dragging = false;
        armed = false;
        distance = 0;
        downX = e.getX();
        downY = e.getY();
    }

    private void detect(MotionEvent e) {
        if (dragging) return;
        float dx = (e.getX() - downX) * direction;
        float dy = Math.abs(e.getY() - downY);
        if (dx > slop && dx > dy * 1.2f) {
            dragging = true;
            startX = e.getX();
        }
    }

    private void track(MotionEvent e) {
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
    }

    private void recycle() {
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
    }
}
