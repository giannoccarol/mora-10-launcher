/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.view.MotionEvent;
import android.view.VelocityTracker;

/**
 * How fast a finger was going as it left. One that lay still before it left has no speed: the
 * system's tracker goes on giving the speed of the last move, however long ago that was, and a
 * page held in place and let go would fly off.
 */
public final class FingerSpeed {
    private static final int STILL_MS = 100;

    private VelocityTracker tracker;
    private long movedAt;

    /** Every event of the touch goes through here. */
    public void add(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) clear();
        if (tracker == null) tracker = VelocityTracker.obtain();
        tracker.addMovement(e);
        if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) movedAt = e.getEventTime();
    }

    /** To the right as of this event, in pixels a second. */
    public float x(MotionEvent now) {
        return measure(now) ? tracker.getXVelocity() : 0f;
    }

    /** Down as of this event, in pixels a second. */
    public float y(MotionEvent now) {
        return measure(now) ? tracker.getYVelocity() : 0f;
    }

    private boolean measure(MotionEvent now) {
        if (tracker == null || now.getEventTime() - movedAt > STILL_MS) return false;
        tracker.computeCurrentVelocity(1000);
        return true;
    }

    /** The touch is over. */
    public void clear() {
        if (tracker != null) tracker.recycle();
        tracker = null;
    }
}
