/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.ScrollView;

/**
 * What scrolls on a page of the home: the frames, the widgets.
 *
 * A ScrollView that a touch falls on directly, between its things, takes any drag up or down as
 * its own after a few pixels, also when all it holds is in view and nothing can move. The swipes
 * of the home ({@link HomeRoot}) are then never seen from an empty place of the page. This one
 * leaves such a touch alone while it has nothing to scroll: the touch goes on to the pager, and
 * the home can still take it. When it does scroll and stands at its top, it leaves a pull down
 * alone in the same way, so the swipe down of the home works there as on any other page.
 */
public final class PageScroll extends ScrollView {
    private final int slop;
    private float downY;
    private boolean following;

    public PageScroll(Context context) {
        super(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    // A list that scrolls takes a drag down too while it stands at its top, where nothing can
    // follow it, and the swipe down of the home was never seen on such a page. That drag is left
    // alone: not followed, and not kept from the home either.

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (pulledAtTop(e)) return false;
        return super.onInterceptTouchEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && getScrollY() == 0 && !canScrollVertically(1)) {
            downY = e.getY();
            return false;
        }
        if (pulledAtTop(e)) return true;
        return super.onTouchEvent(e);
    }

    /** True for the moves of a finger that pulls down while the list is at its top. */
    private boolean pulledAtTop(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getY();
                following = false;
                return false;
            case MotionEvent.ACTION_MOVE: {
                if (following) return false;
                float dy = e.getY() - downY;
                if (dy > 0f && !canScrollVertically(-1)) return true;
                // Gone the other way far enough, it is the list's own drag from here on.
                if (Math.abs(dy) > slop) following = true;
                return false;
            }
            default:
                return false;
        }
    }
}
