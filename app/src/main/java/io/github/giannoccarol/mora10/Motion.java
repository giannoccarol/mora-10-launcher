/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * How things move in the launcher, in one place, so that a panel, a key and an icon all move like
 * parts of the same thing.
 *
 * The rules: what arrives starts fast and lands softly ({@link #OUT}); what leaves is quicker
 * than it came and gathers speed ({@link #IN}); what changes place eases at both ends
 * ({@link #MOVE}); what is let go or lands under the finger settles like a spring
 * ({@link #SPRING}, {@link #BOUNCE}). Nothing the user is waiting for takes longer than
 * {@link #ENTER}. The system's animation scale applies to all of it, "remove animations" included.
 */
public final class Motion {
    private Motion() {}

    /** A press sinking in. */
    public static final int TAP = 90;
    /** Small things: a fade, a tint, a mark. */
    public static final int QUICK = 150;
    /** Leaving. */
    public static final int EXIT = 190;
    /** Changing place, and coming back after a press. */
    public static final int MOVE = 260;
    /** Arriving. */
    public static final int ENTER = 300;
    /** A spring coming to rest. */
    public static final int SETTLE = 420;
    /** One thing after another in a list: the wait between two of them. */
    public static final int STEP = 28;

    public static final Interpolator OUT = new PathInterpolator(0.16f, 1f, 0.3f, 1f);
    public static final Interpolator IN = new PathInterpolator(0.4f, 0f, 0.9f, 0.45f);
    public static final Interpolator MOVE_CURVE = new PathInterpolator(0.3f, 0f, 0.1f, 1f);
    /** Goes a few hundredths past the end and comes back: for things let go. */
    public static final Interpolator SPRING = t -> t >= 1f ? 1f
            : 1f - (float) (Math.exp(-7.5f * t) * Math.cos(7f * t));
    /** Goes clearly past the end and comes back: for small things that pop in. */
    public static final Interpolator BOUNCE = t -> t >= 1f ? 1f
            : 1f - (float) (Math.exp(-6f * t) * Math.cos(10f * t));

    /** True unless the user turned animations off in the system. */
    public static boolean on() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    private static float scale = 1f;
    private static long scaleAt;

    /**
     * How much longer or shorter the user has made the system's animations (1 as it comes, 0 for
     * none). Android applies it to its own animators; what is drawn frame by frame against the
     * clock (the page marks) has to ask, or it runs at its own speed whatever the phone is set to.
     */
    public static float scale() {
        long now = android.os.SystemClock.uptimeMillis();
        if (scaleAt == 0 || now - scaleAt > 1000) {
            scaleAt = now;
            try {
                scale = android.provider.Settings.Global.getFloat(App.get().getContentResolver(),
                        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            } catch (RuntimeException e) {
                scale = 1f;
            }
        }
        return scale;
    }

    /**
     * Makes an ordinary view give under the finger: it shrinks a little when pressed and springs
     * back when let go.
     */
    public static void pressable(View v, float pressedScale) {
        StateListAnimator a = new StateListAnimator();
        ObjectAnimator down = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, pressedScale),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, pressedScale));
        down.setDuration(TAP);
        down.setInterpolator(OUT);
        a.addState(new int[] {android.R.attr.state_pressed}, down);
        ObjectAnimator up = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f));
        up.setDuration(SETTLE);
        up.setInterpolator(SPRING);
        a.addState(new int[] {}, up);
        v.setStateListAnimator(a);
    }

    /** A view that arrives: it rises a little into place and clears, after {@code delay} ms. */
    public static void rise(View v, long delay) {
        if (!on()) return;
        v.setAlpha(0f);
        v.setTranslationY(Ui.uf(26));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(ENTER).setInterpolator(OUT)
                .withEndAction(() -> v.animate().setStartDelay(0)).start();
    }

    /** The children of a column arriving one after another, the first at once. */
    public static void riseAll(ViewGroup column) {
        for (int i = 0; i < column.getChildCount(); i++) rise(column.getChildAt(i), (long) STEP * Math.min(i, 9));
    }

    /**
     * Runs once, after the next layout and before it is drawn: the moment to move things from
     * where they were to where they now are, without a frame in between showing them jump.
     */
    public static void beforeDraw(final View v, final Runnable r) {
        v.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                if (v.getViewTreeObserver().isAlive()) v.getViewTreeObserver().removeOnPreDrawListener(this);
                r.run();
                return true;
            }
        });
        v.invalidate();
    }

    /** A small thing that has just changed: it swells and settles. */
    public static void pop(View v) {
        if (!on()) return;
        v.animate().cancel();
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(SETTLE).setInterpolator(BOUNCE).start();
    }

    /**
     * A number that follows a state instead of jumping with it: how far a key is pressed, how
     * much a row is lit. The view that owns it reads {@link #get()} when it draws.
     */
    public static final class Level {
        private final View view;
        private final int inMillis;
        private final int outMillis;
        private final Interpolator inCurve;
        private final Interpolator outCurve;
        private final boolean patient;
        private float value;
        private float target;
        private ValueAnimator anim;
        private boolean owed;

        /** For a press: sinks in at once, springs back. */
        public static Level press(View v) {
            return new Level(v, TAP, OUT, SETTLE, SPRING);
        }

        /** For a light: on at once, fades away. */
        public static Level glow(View v) {
            return new Level(v, TAP, OUT, MOVE, OUT);
        }

        /** For a thing that stands out while it has the focus: it swells with a spring, and eases back. */
        public static Level lift(View v) {
            return new Level(v, SETTLE, SPRING, MOVE, OUT);
        }

        /** For a small thing that appears: it pops in past its size and settles; it leaves quickly. */
        public static Level pop(View v) {
            return new Level(v, SETTLE, BOUNCE, QUICK, IN);
        }

        private Level(View v, int inMillis, Interpolator inCurve, int outMillis, Interpolator outCurve) {
            view = v;
            this.inMillis = inMillis;
            this.inCurve = inCurve;
            this.outMillis = outMillis;
            this.outCurve = outCurve;
            // A thing that pops in is seen whole even when it is told to go at once.
            this.patient = inMillis <= TAP;
        }

        public float get() {
            return value;
        }

        /** Sets the state at once, without moving: for a view that is being set up. */
        public void jump(boolean on) {
            if (anim != null) anim.cancel();
            anim = null;
            owed = false;
            target = value = on ? 1f : 0f;
            view.invalidate();
        }

        public void set(boolean on) {
            float to = on ? 1f : 0f;
            if (to == target) return;
            target = to;
            if (!view.isAttachedToWindow() || !Motion.on()) {
                jump(on);
                return;
            }
            if (patient && !on && anim != null && anim.isRunning() && value < 0.99f) {
                // Let go before the press was seen (a quick tap): finish sinking, then come back.
                owed = true;
                return;
            }
            run(to);
        }

        private void run(final float to) {
            if (anim != null) anim.cancel();
            owed = false;
            final ValueAnimator a = ValueAnimator.ofFloat(value, to);
            a.setDuration(to > 0.5f ? inMillis : outMillis);
            a.setInterpolator(to > 0.5f ? inCurve : outCurve);
            a.addUpdateListener(x -> {
                value = (float) x.getAnimatedValue();
                view.invalidate();
            });
            a.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (anim == a && owed) run(target);
                }
            });
            anim = a;
            a.start();
        }
    }
}
