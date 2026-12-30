/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/**
 * The root view of a screen that menus come into from the right ({@link SideMenu}): what is behind
 * the menu steps aside for it, and the finger that held something to have it goes on along it.
 */
public class MenuRoot extends FrameLayout {
    /** A finger is down. */
    private boolean touching;
    /** The menu that came in under it, which has the rest of its way. */
    private SideMenu guided;
    private boolean guideNew;
    /** How far in the menu is, 0 to 1. */
    float aside;
    private final Paint behind = new Paint();

    MenuRoot(Context context) {
        super(context);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) guided = null;
        // As the finger leaves nothing can come in under it any more.
        touching = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        return guide(e) || super.dispatchTouchEvent(e);
    }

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

    /** The menu from the right is this far in, 0 to 1: what is behind it steps aside to the left. */
    void stepAside(float in) {
        if (in == aside) return;
        aside = in;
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
        Drawable ground = child.getBackground();
        if (ground instanceof ColorDrawable && child.getTranslationX() == 0f) {
            behind.setColor(((ColorDrawable) ground).getColor());
            canvas.drawRect(getWidth(), 0f, getWidth() + x, getHeight(), behind);
        }
        canvas.restoreToCount(saved);
        return more;
    }
}
