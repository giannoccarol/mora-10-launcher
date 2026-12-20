/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.view.MotionEvent;
import android.widget.ScrollView;

/**
 * What scrolls on a page of the home: the frames, the widgets.
 *
 * A ScrollView that a touch falls on directly, between its things, takes any drag up or down as
 * its own after a few pixels, also when all it holds is in view and nothing can move. The swipes
 * of the home ({@link HomeRoot}) are then never seen from an empty place of the page. This one
 * leaves such a touch alone while it has nothing to scroll: the touch goes on to the pager, and
 * the home can still take it.
 */
public final class PageScroll extends ScrollView {
    public PageScroll(Context context) {
        super(context);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && getScrollY() == 0 && !canScrollVertically(1)) {
            return false;
        }
        return super.onTouchEvent(e);
    }
}
