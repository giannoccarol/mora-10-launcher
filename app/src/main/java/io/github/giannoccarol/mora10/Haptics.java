/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

/**
 * What the launcher lets the hand feel, as a small vocabulary used the same way everywhere.
 *
 * It is kept for moments that mean something: a thing picked up or set down, a step among
 * several values, a switch turned, a gesture reaching the point where letting go does it, a thing
 * done or refused. An ordinary tap on a row or a key that only opens something is left silent:
 * what appears on screen is its answer.
 *
 * Everything goes through {@link View#performHapticFeedback}, which needs no permission and
 * follows the user's "touch feedback" setting. The finer effects exist since Android 14; before
 * that the nearest older one is played.
 */
public final class Haptics {
    private Haptics() {}

    // Added in Android 14 (API 34). The ROM is built against Android 11, where these names do not
    // exist, so they are written out.
    private static final int TOGGLE_ON = 21;
    private static final int TOGGLE_OFF = 22;
    private static final int THRESHOLD_ACTIVATE = 23;
    private static final int THRESHOLD_DEACTIVATE = 24;
    private static final int DRAG_START = 25;
    private static final int SEGMENT_TICK = 26;
    private static final int SEGMENT_FREQUENT_TICK = 27;
    private static final boolean FINE = Build.VERSION.SDK_INT >= 34;

    private static void play(View v, int effect) {
        if (v != null) v.performHapticFeedback(effect);
    }

    /** A key going down: the lightest there is. For keys that are a keyboard, and for play. */
    public static void tap(View v) {
        play(v, HapticFeedbackConstants.KEYBOARD_TAP);
    }

    /** One step among several: a value on a row of keys, an icon moving over by one place. */
    public static void tick(View v) {
        play(v, FINE ? SEGMENT_TICK : HapticFeedbackConstants.CLOCK_TICK);
    }

    /** Steps that come quickly one after the other: the pages under the lens. */
    public static void tickFast(View v) {
        play(v, FINE ? SEGMENT_FREQUENT_TICK : HapticFeedbackConstants.CLOCK_TICK);
    }

    /** A long press taking effect: a menu opens, a mode begins. */
    public static void hold(View v) {
        play(v, HapticFeedbackConstants.LONG_PRESS);
    }

    /** Something lifted off the page to be carried. */
    public static void lift(View v) {
        play(v, FINE ? DRAG_START : HapticFeedbackConstants.LONG_PRESS);
    }

    /** Something set down where it now belongs. */
    public static void drop(View v) {
        play(v, HapticFeedbackConstants.GESTURE_END);
    }

    /**
     * A gesture reaching the point where letting go does it ({@code armed}), or coming back from
     * there: a panel pushed far enough to leave, an icon held over another long enough to join it.
     */
    public static void threshold(View v, boolean armed) {
        if (FINE) play(v, armed ? THRESHOLD_ACTIVATE : THRESHOLD_DEACTIVATE);
        else play(v, armed ? HapticFeedbackConstants.CONTEXT_CLICK : HapticFeedbackConstants.CLOCK_TICK);
    }

    /** A switch turned. */
    public static void toggle(View v, boolean on) {
        if (FINE) play(v, on ? TOGGLE_ON : TOGGLE_OFF);
        else play(v, on ? HapticFeedbackConstants.CONTEXT_CLICK : HapticFeedbackConstants.CLOCK_TICK);
    }

    /** Done, and it went well: a reply sent, an access given, a folder made. */
    public static void done(View v) {
        play(v, HapticFeedbackConstants.CONFIRM);
    }

    /** It could not be done. */
    public static void refuse(View v) {
        play(v, HapticFeedbackConstants.REJECT);
    }
}
