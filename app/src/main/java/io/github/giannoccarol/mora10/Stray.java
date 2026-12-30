/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import java.util.function.Predicate;

/**
 * Tells a finger that presses something from one that only set off from there. Android takes any
 * touch that ends where it began for a press, however far it went meanwhile, and on something large
 * that is a swipe: too short to turn the page, or too slanted, it opened the app it was made on.
 * The finger that has gone further than a touch trembles lets go of what it was on, for good.
 */
public final class Stray {
    private final int slop;
    private float x;
    private float y;
    private boolean gone;

    public Stray(Context c) {
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    /**
     * Every event of the touch goes through here first.
     *
     * @param press what the view does with a touch: it is told that this one is over
     * @return true once the finger has set off: the event is no longer the view's
     */
    public boolean gone(MotionEvent e, Predicate<MotionEvent> press) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            x = e.getRawX();
            y = e.getRawY();
            gone = false;
        } else if (!gone && (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)
                && (Math.abs(e.getRawX() - x) > slop || Math.abs(e.getRawY() - y) > slop)) {
            gone = true;
            MotionEvent over = MotionEvent.obtain(e);
            over.setAction(MotionEvent.ACTION_CANCEL);
            press.test(over);
            over.recycle();
        }
        return gone;
    }
}
