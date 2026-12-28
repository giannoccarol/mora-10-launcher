/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * A line of advice after a gesture that did not come off, as BB10 had: go farther, go straighter,
 * start higher up. One miss says nothing. The second of a kind within a few seconds brings the
 * line, just above the page marks, until the next touch or for a moment; after it has been read a
 * few times it never comes back.
 */
final class Hints {
    /** A page was let go before it had been carried far enough. */
    static final int FARTHER = 0;
    /** A swipe went as much to the side as up or down, and was neither. */
    static final int STRAIGHTER = 1;
    /** A swipe up began on the keys at the bottom, which take the touches there. */
    static final int HIGHER = 2;

    private static final int[] WORDS = {R.string.hint_farther, R.string.hint_straighter, R.string.hint_higher};
    /** Two misses this close together are the same try made twice. */
    private static final long TOGETHER_MS = 12000;
    private static final int TIMES = 3;
    private static final long STAY_MS = 3200;

    private final HomeActivity home;
    private final long[] missedAt = new long[WORDS.length];
    private TextView line;
    private final Runnable leave = this::dismiss;

    Hints(HomeActivity home) {
        this.home = home;
    }

    void missed(int what) {
        long now = SystemClock.uptimeMillis();
        boolean again = missedAt[what] != 0 && now - missedAt[what] < TOGETHER_MS;
        missedAt[what] = now;
        if (!again || !Prefs.bool(home, Prefs.HINTS, true)) return;
        missedAt[what] = 0;
        String key = Prefs.HINTS_SHOWN + what;
        int times = Prefs.get(home).getInt(key, 0);
        if (times >= TIMES) return;
        Prefs.put(home, key, times + 1);
        show(home.getString(WORDS[what]));
    }

    /** The gesture came off: the misses before it were not for want of knowing it. */
    void right(int what) {
        missedAt[what] = 0;
    }

    private void show(String words) {
        dismiss();
        final HomeRoot root = home.root();
        Look look = Look.get(home);
        TextView t = new TextView(home);
        t.setText(words);
        t.setTypeface(Ui.regular);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.uf(23));
        t.setTextColor(look.text);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.u(22), Ui.u(12), Ui.u(22), Ui.u(12));
        t.setMaxWidth(root.getWidth() - 2 * Ui.u(24));
        GradientDrawable ground = new GradientDrawable();
        ground.setColor(look.surface);
        ground.setCornerRadius(Ui.uf(Look.R_KEY));
        ground.setStroke(Math.max(1, Ui.u(1)), look.line);
        t.setBackground(ground);
        t.setElevation(Ui.uf(8));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = root.getHeight() - home.pagesBottom() + Ui.u(8);
        root.addView(t, p);
        line = t;
        if (Motion.on()) {
            t.setAlpha(0f);
            t.animate().alpha(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
        }
        App.MAIN.postDelayed(leave, STAY_MS);
    }

    /** The line goes: it has been there long enough, or the user is doing something else. */
    void dismiss() {
        App.MAIN.removeCallbacks(leave);
        final TextView t = line;
        if (t == null) return;
        line = null;
        final ViewGroup in = (ViewGroup) t.getParent();
        if (in == null) return;
        if (!Motion.on()) {
            in.removeView(t);
            return;
        }
        t.animate().alpha(0f).setDuration(Motion.CLOSE).setInterpolator(Motion.CURVE)
                .withEndAction(() -> in.removeView(t)).start();
    }
}
