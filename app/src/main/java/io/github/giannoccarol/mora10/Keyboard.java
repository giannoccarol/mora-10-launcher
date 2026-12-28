/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Insets;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the home, and lets its lower edge stand on the on-screen keyboard while that moves.
 *
 * The window makes room for the keyboard in one step, and only then does the keyboard slide in
 * over a few frames. Left at that, a field at the bottom is gone until the keyboard has passed,
 * and the lower half of the home with it. Here the child keeps the height it had and gives way
 * as the keyboard comes up, so that field and keyboard move as one piece.
 */
public final class Keyboard extends FrameLayout {
    /** With the keyboard announced and nothing heard of it for this long, it is not coming. */
    private static final int LOST_MS = 500;

    /** How far the child reaches under the room the window leaves it: 0 at rest. */
    private final Motion.Slide lag = new Motion.Slide(this::reach);
    private final Runnable lost = this::settle;
    private final List<ViewGroup> unclipped = new ArrayList<>();
    private boolean measuring;
    /** The system has said that the keyboard is about to move, and tells where it is. */
    private boolean told;
    private int lastWidth;
    private int lastHeight;
    private int lastKeyboard;

    public Keyboard(Context c, View child) {
        super(c);
        setClipChildren(false);
        addView(child, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void reach(float value) {
        clipParents(value == 0f);
        // While it is being measured the new height is taken at once.
        if (!measuring) requestLayout();
    }

    private void settle() {
        told = false;
        if (lag.get() != 0f) lag.to(0f, Motion.OPEN, 0f, null);
    }

    /** What reaches under the window's room is seen only if nothing above cuts it off there. */
    private void clipParents(boolean clip) {
        if (clip) {
            for (ViewGroup g : unclipped) {
                g.setClipChildren(true);
                g.setClipToPadding(true);
            }
            unclipped.clear();
        } else if (unclipped.isEmpty()) {
            for (ViewParent p = getParent(); p instanceof ViewGroup; p = p.getParent()) {
                ViewGroup g = (ViewGroup) p;
                if (!g.getClipChildren()) continue;
                g.setClipChildren(false);
                g.setClipToPadding(false);
                unclipped.add(g);
            }
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        WindowInsets in = getRootWindowInsets();
        int keyboard = in == null ? 0 : in.getInsets(WindowInsets.Type.ime()).bottom;
        if (height != lastHeight || width != lastWidth) {
            measuring = true;
            if (lastHeight != 0 && width == lastWidth && keyboard != lastKeyboard && Motion.on()) {
                lag.hold(lag.get() + lastHeight - height);
                if (told) {
                    removeCallbacks(lost);
                    postDelayed(lost, LOST_MS);
                } else {
                    lag.to(0f, keyboard > lastKeyboard ? Motion.OPEN : Motion.CLOSE, 0f, null);
                }
            } else if (lag.get() != 0f) {
                // Turned round, or the bars have changed: there is nothing to follow.
                lag.hold(0f);
            }
            measuring = false;
            lastWidth = width;
            lastHeight = height;
        }
        lastKeyboard = keyboard;
        setMeasuredDimension(width, height);
        measureChildren(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(0, height + Math.round(lag.get())), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        View child = getChildAt(0);
        child.layout(0, 0, child.getMeasuredWidth(), child.getMeasuredHeight());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // On the window's own view: where the window keeps clear of the bars by itself, as it does
        // before Android 15, no view inside it is told.
        getRootView().setWindowInsetsAnimationCallback(
                new WindowInsetsAnimation.Callback(WindowInsetsAnimation.Callback.DISPATCH_MODE_STOP) {
            @Override
            public void onPrepare(WindowInsetsAnimation animation) {
                if (keyboard(animation)) told = true;
            }

            @Override
            public WindowInsets onProgress(WindowInsets in, List<WindowInsetsAnimation> running) {
                boolean moving = false;
                for (WindowInsetsAnimation a : running) moving |= keyboard(a);
                if (moving && told && Motion.on()) follow(in);
                return in;
            }

            @Override
            public void onEnd(WindowInsetsAnimation animation) {
                if (!keyboard(animation)) return;
                removeCallbacks(lost);
                settle();
            }
        });
    }

    @Override
    protected void onDetachedFromWindow() {
        getRootView().setWindowInsetsAnimationCallback(null);
        removeCallbacks(lost);
        super.onDetachedFromWindow();
    }

    private static boolean keyboard(WindowInsetsAnimation a) {
        return (a.getTypeMask() & WindowInsets.Type.ime()) != 0;
    }

    private void follow(WindowInsets in) {
        removeCallbacks(lost);
        postDelayed(lost, LOST_MS);
        Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        int edge = getRootView().getHeight() - Math.max(bars.bottom, in.getInsets(WindowInsets.Type.ime()).bottom);
        int[] at = new int[2];
        getLocationInWindow(at);
        lag.hold(edge - at[1] - getHeight());
    }
}
