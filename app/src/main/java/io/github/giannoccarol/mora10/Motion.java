/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * How things move in the launcher, in one place, so that a panel, a key and an icon all move like
 * parts of the same thing.
 *
 * The rules: a thing moves as one solid piece, all of it together, and comes to rest without going
 * past its place. There are three times and one curve ({@link #CURVE}) for everything: what
 * opens, arrives or changes place takes {@link #OPEN}, what leaves {@link #CLOSE}, what answers a
 * touch {@link #TOUCH}. What a finger lets go of goes on from the finger's own speed
 * ({@link #from}), in the same time. The system's animation scale applies to all of it, "remove
 * animations" included.
 */
public final class Motion {
    private Motion() {}

    /** Opening, arriving, changing place. */
    public static final int OPEN = 300;
    /** Leaving. */
    public static final int CLOSE = 220;
    /** Answering a touch: a press, a light, a mark, a word that clears. */
    public static final int TOUCH = 160;

    /** Sets off softly, does most of its way early and slows down to its place. The keyboard of Android moves on it too. */
    public static final Interpolator CURVE = new PathInterpolator(0.2f, 0f, 0f, 1f);

    /**
     * The curve of a thing that a finger has let go: it sets off at the speed the finger had and
     * slows down to its place, never past it. A finger that was still, or going the other way,
     * leaves it to {@link #CURVE}.
     *
     * @param speed of the finger, in pixels a second
     * @param left what there is still to go, in pixels, with the sign of the same direction
     * @param millis how long the thing takes
     */
    public static Interpolator from(float speed, float left, int millis) {
        float first = left == 0f ? 0f : speed / left * millis / 1000f;
        if (first <= 0f) return CURVE;
        // Faster than this it would have to go past its place and come back.
        final float v = Math.min(3f, first);
        return t -> t * t * (3f - 2f * t) + v * t * (1f - t) * (1f - t);
    }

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
     * A place on the screen, in whole pixels. A panel that stops between two pixels has all its
     * outlines and letters made again for the graphics card, at every frame of its way.
     */
    public static float px(float at) {
        return Math.round(at);
    }

    /**
     * While it is held, a view is drawn once into a picture of its own and the graphics card only
     * moves that, or makes it fainter as a whole. Without it all that the view holds is drawn again
     * at every frame, and twice over when it is see-through. To be let go when the movement ends:
     * the picture takes as much memory as the view has pixels.
     */
    public static void hold(View v, boolean on) {
        int want = on ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE;
        if (v.getLayerType() != want) v.setLayerType(want, null);
    }

    /** Makes an ordinary view give under the finger: it shrinks a little while it is pressed. */
    public static void pressable(View v, float pressedScale) {
        StateListAnimator a = new StateListAnimator();
        a.addState(new int[] {android.R.attr.state_pressed}, scaled(v, pressedScale));
        a.addState(new int[] {}, scaled(v, 1f));
        v.setStateListAnimator(a);
    }

    private static ObjectAnimator scaled(View v, float to) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, to), PropertyValuesHolder.ofFloat(View.SCALE_Y, to));
        a.setDuration(TOUCH);
        a.setInterpolator(CURVE);
        return a;
    }

    /**
     * Brings a view to its place from where it was put, clearing, as one picture (see hold). Not
     * with the animator's own withLayer(): that has the picture made at once, and waits for it.
     */
    public static void arrive(final View v) {
        hold(v, true);
        v.animate().alpha(1f).translationY(0f).setStartDelay(0).setDuration(OPEN).setInterpolator(CURVE)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator a) {
                        // Also when it is cut short.
                        hold(v, false);
                        v.animate().setListener(null);
                    }
                }).start();
    }

    /** A view that arrives: it rises a little into place and clears, with all it holds. */
    public static void rise(View v) {
        if (!on()) return;
        v.setAlpha(0f);
        v.setTranslationY(Ui.uf(26));
        arrive(v);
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

    /** A small thing that has just changed: it grows into its size again. */
    public static void pop(View v) {
        if (!on()) return;
        v.animate().cancel();
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(TOUCH).setInterpolator(CURVE).start();
    }

    /**
     * The one number a whole movement hangs on: how far a panel is in, 0 to 1, or how many pixels
     * the pages have gone. All that moves with it (its place, the veil, what steps aside behind
     * it) is set from this number, so that it moves as one piece, and a finger takes it over and
     * lets it go by the same number.
     */
    public static final class Slide {
        /** Puts everything where it belongs with the number at this value. */
        public interface Place {
            void at(float value);
        }

        private final Place place;
        private float at;
        private ValueAnimator anim;
        private long clock;
        private float rate;

        public Slide(Place place) {
            this.place = place;
        }

        public float get() {
            return at;
        }

        public boolean running() {
            return anim != null;
        }

        /** How fast it is moving by itself, in its own units a second; 0 at rest. */
        public float speed() {
            return anim == null ? 0f : rate;
        }

        public void stop() {
            ValueAnimator a = anim;
            anim = null;
            if (a != null) a.cancel();
        }

        /** There at once: where a movement starts from, or where the finger holds it. */
        public void hold(float value) {
            stop();
            at = value;
            place.at(value);
        }

        /**
         * On to the end of a movement.
         *
         * @param speed it sets off at, in its own units a second: the finger's that let it go, or
         *     its own when it is sent somewhere else on its way
         * @param then runs once it is there, unless something took hold of it before
         */
        public void to(float end, int millis, float speed, final Runnable then) {
            stop();
            final ValueAnimator a = ValueAnimator.ofFloat(at, end);
            a.setDuration(millis);
            a.setInterpolator(from(speed, end - at, millis));
            clock = 0;
            rate = 0f;
            a.addUpdateListener(x -> {
                float value = (float) x.getAnimatedValue();
                long t = x.getCurrentPlayTime();
                if (t > clock) {
                    rate = (value - at) * 1000f / (t - clock);
                    clock = t;
                }
                at = value;
                place.at(value);
            });
            a.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (anim != a) return;
                    anim = null;
                    if (then != null) then.run();
                }
            });
            anim = a;
            a.start();
        }

        /** For a panel: all the way in. */
        public void open() {
            to(1f, OPEN, speed(), null);
        }

        /** For a panel: all the way out. */
        public void close(Runnable then) {
            to(0f, CLOSE, speed(), then);
        }

        /**
         * For a panel that the finger lets go.
         *
         * @param speed of the finger in pixels a second, positive towards the end the panel goes to
         * @param travel the whole way of the panel, in pixels
         */
        public void letGo(boolean open, float speed, float travel, Runnable then) {
            if (open) to(1f, OPEN, speed / travel, then);
            else to(0f, CLOSE, -speed / travel, then);
        }
    }

    /**
     * A number that follows a state instead of jumping with it: how far a key is pressed, how
     * much a row is lit. The view that owns it reads {@link #get()} when it draws.
     */
    public static final class Level {
        private final View view;
        /** Seen whole even when it is let go before that: a quick tap sinks, then comes back. */
        private final boolean patient;
        private float value;
        private float target;
        private ValueAnimator anim;
        private boolean owed;

        /** For a press, and for the light of a key: a quick tap is still seen. */
        public static Level press(View v) {
            return new Level(v, true);
        }

        /** For a thing that is or is not: one that has the focus, a mark, a count. */
        public static Level state(View v) {
            return new Level(v, false);
        }

        private Level(View v, boolean patient) {
            view = v;
            this.patient = patient;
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
            a.setDuration(TOUCH);
            a.setInterpolator(CURVE);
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
