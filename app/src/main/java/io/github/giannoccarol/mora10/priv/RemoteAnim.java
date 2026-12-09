/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.priv;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.Log;
import android.view.IRemoteAnimationFinishedCallback;
import android.view.IRemoteAnimationRunner;
import android.view.RemoteAnimationAdapter;
import android.view.RemoteAnimationDefinition;
import android.view.RemoteAnimationTarget;
import android.view.SurfaceControl;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;

import io.github.giannoccarol.mora10.App;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

/**
 * Privileged window animations: an app shrinks into its Active Frame when the user goes home, and
 * grows out of a frame or an icon when it is opened.
 *
 * The launcher moves the other app's window surface itself, which the system only allows to a
 * holder of CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS (a platform-signed priv-app). This class is
 * never loaded without that permission; the unprivileged build path uses plain ActivityOptions.
 */
public final class RemoteAnim {
    private RemoteAnim() {}

    private static final String TAG = "MoraAnim";
    private static final int MODE_OPENING = 0;
    private static final int MODE_CLOSING = 1;
    /** Layer offset that lifts the moving window above everything else in the transition. */
    private static final int Z_BOOST = 800570000;
    private static final long HOME_MS = 420;
    private static final long LAUNCH_MS = 380;

    /** The launcher side of the "go home" animation. */
    public interface HomeTarget {
        /**
         * Called on the main thread when an app is about to shrink.
         *
         * @return where its frame sits on screen, or null to let the window simply fade
         */
        Rect prepareHome(int taskId);

        void homeFinished(int taskId);
    }

    /** Height of the status bar, cut from a window while it is frame-sized. */
    private static volatile int topInset;

    public static void setTopInset(int px) {
        topInset = Math.max(0, px);
    }

    private static Method setMatrix;
    private static Method setWindowCrop;
    private static Field fMode;
    private static Field fTaskId;
    private static Field fLeash;
    private static Field fBounds;
    private static Field fOrder;
    private static boolean reflected;

    private static synchronized boolean reflect() {
        if (reflected) return setMatrix != null;
        reflected = true;
        try {
            Class<?> tx = SurfaceControl.Transaction.class;
            setMatrix = tx.getMethod("setMatrix", SurfaceControl.class, Matrix.class, float[].class);
            setWindowCrop = tx.getMethod("setWindowCrop", SurfaceControl.class, Rect.class);
            Class<?> t = RemoteAnimationTarget.class;
            fMode = t.getField("mode");
            fTaskId = t.getField("taskId");
            fLeash = t.getField("leash");
            fOrder = t.getField("prefixOrderIndex");
            try {
                fBounds = t.getField("screenSpaceBounds");
            } catch (NoSuchFieldException e) {
                fBounds = t.getField("sourceContainerBounds");
            }
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "Remote animations unavailable: " + e);
            setMatrix = null;
            return false;
        }
    }

    /** Asks the system to let this activity animate every return to the home screen. */
    public static boolean registerHome(Activity activity, HomeTarget target) {
        if (!reflect()) return false;
        try {
            int transit = 13; // WindowManager.TRANSIT_WALLPAPER_OPEN
            try {
                transit = WindowManager.class.getField("TRANSIT_WALLPAPER_OPEN").getInt(null);
            } catch (Throwable ignored) {
                // Keep the Android 11 value.
            }
            RemoteAnimationDefinition def = new RemoteAnimationDefinition();
            def.addRemoteAnimation(transit, 1 /* ACTIVITY_TYPE_STANDARD */,
                    new RemoteAnimationAdapter(new Runner(target, null), HOME_MS, 0));
            Activity.class.getMethod("registerRemoteAnimations", RemoteAnimationDefinition.class)
                    .invoke(activity, def);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "registerRemoteAnimations failed: " + t);
            return false;
        }
    }

    /** Launch options that make the new window grow out of the given screen rectangle. */
    public static Bundle launchOptions(Rect from) {
        if (!reflect()) return null;
        try {
            RemoteAnimationAdapter adapter =
                    new RemoteAnimationAdapter(new Runner(null, new Rect(from)), LAUNCH_MS, 0);
            ActivityOptions o = (ActivityOptions) ActivityOptions.class
                    .getMethod("makeRemoteAnimation", RemoteAnimationAdapter.class).invoke(null, adapter);
            return o.toBundle();
        } catch (Throwable t) {
            Log.w(TAG, "makeRemoteAnimation failed: " + t);
            return null;
        }
    }

    private static final class Target {
        int mode;
        int taskId;
        int order;
        SurfaceControl leash;
        Rect bounds;
    }

    private static ArrayList<Target> read(RemoteAnimationTarget[] apps) {
        ArrayList<Target> out = new ArrayList<>();
        if (apps == null) return out;
        for (RemoteAnimationTarget a : apps) {
            try {
                Target t = new Target();
                t.mode = fMode.getInt(a);
                t.taskId = fTaskId.getInt(a);
                t.order = fOrder.getInt(a);
                t.leash = (SurfaceControl) fLeash.get(a);
                t.bounds = new Rect((Rect) fBounds.get(a));
                if (t.leash != null && t.leash.isValid()) out.add(t);
            } catch (Throwable e) {
                Log.w(TAG, "Unreadable animation target: " + e);
            }
        }
        return out;
    }

    /**
     * Places a window between a small rectangle (p = 0) and its full bounds (p = 1). The window is
     * cropped from the bottom so that it keeps the rectangle's proportions while it is small.
     */
    private static void place(SurfaceControl.Transaction tx, Target t, Rect small, float p, Matrix m, float[] v,
            Rect crop) throws Exception {
        Rect full = t.bounds;
        float fw = Math.max(1, full.width());
        float fh = Math.max(1, full.height());
        float left = small.left + (full.left - small.left) * p;
        float top = small.top + (full.top - small.top) * p;
        float width = small.width() + (fw - small.width()) * p;
        float scale = width / fw;
        // A full-screen window carries the status bar strip; a frame shows the app from below it.
        float strip = full.top == 0 ? topInset * (1f - p) : 0f;
        float smallCrop = Math.min(fh - (full.top == 0 ? topInset : 0), fw * small.height() / Math.max(1f, small.width()));
        float cropH = smallCrop + (fh - smallCrop) * p;
        m.setScale(scale, scale);
        m.postTranslate(left, top - strip * scale);
        crop.set(0, Math.round(strip), Math.round(fw), Math.round(strip + cropH));
        setMatrix.invoke(tx, t.leash, m, v);
        setWindowCrop.invoke(tx, t.leash, crop);
    }

    private static final class Runner extends IRemoteAnimationRunner.Stub {
        private final HomeTarget home;
        private final Rect launchFrom;
        private ValueAnimator running;

        Runner(HomeTarget home, Rect launchFrom) {
            this.home = home;
            this.launchFrom = launchFrom;
        }

        @Override
        public void onAnimationStart(RemoteAnimationTarget[] apps, RemoteAnimationTarget[] wallpapers,
                final IRemoteAnimationFinishedCallback finished) {
            final ArrayList<Target> targets = read(apps);
            final boolean toHome = home != null;
            final int moving = toHome ? MODE_CLOSING : MODE_OPENING;
            if (!toHome) {
                // First frame right here on the binder thread, so the new window never flashes
                // at full size before it starts growing.
                try {
                    SurfaceControl.Transaction tx = new SurfaceControl.Transaction();
                    Matrix m = new Matrix();
                    for (Target t : targets) {
                        if (t.mode == moving) {
                            place(tx, t, launchFrom, 0f, m, new float[9], new Rect());
                            tx.setAlpha(t.leash, 0f);
                            tx.setLayer(t.leash, Z_BOOST + t.order);
                        }
                    }
                    tx.apply();
                } catch (Throwable e) {
                    Log.w(TAG, "first frame failed: " + e);
                }
            }
            App.MAIN.post(() -> start(targets, toHome, moving, finished));
        }

        private void start(final ArrayList<Target> targets, final boolean toHome, final int moving,
                final IRemoteAnimationFinishedCallback finished) {
            int taskId = -1;
            for (Target t : targets) {
                if (t.mode == moving) {
                    taskId = t.taskId;
                    break;
                }
            }
            final int movingTask = taskId;
            Rect rect = toHome ? home.prepareHome(taskId) : launchFrom;
            if (rect == null || rect.isEmpty()) {
                finish(finished);
                if (toHome) home.homeFinished(movingTask);
                return;
            }
            final Rect small = new Rect(rect);
            final Matrix m = new Matrix();
            final float[] v = new float[9];
            final Rect crop = new Rect();
            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(toHome ? HOME_MS : LAUNCH_MS);
            va.setInterpolator(new PathInterpolator(0.4f, 0f, 0.2f, 1f));
            va.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                float p = toHome ? 1f - f : f;
                try {
                    SurfaceControl.Transaction tx = new SurfaceControl.Transaction();
                    for (Target t : targets) {
                        if (!t.leash.isValid()) continue;
                        if (t.mode == moving) {
                            place(tx, t, small, p, m, v, crop);
                            tx.setAlpha(t.leash, toHome ? 1f : Math.min(1f, f * 6f));
                            tx.setLayer(t.leash, Z_BOOST + t.order);
                        } else {
                            tx.setAlpha(t.leash, 1f);
                        }
                    }
                    tx.apply();
                } catch (Throwable e) {
                    Log.w(TAG, "frame failed: " + e);
                }
            });
            va.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    running = null;
                    finish(finished);
                    if (toHome) home.homeFinished(movingTask);
                }
            });
            running = va;
            va.start();
        }

        private void finish(IRemoteAnimationFinishedCallback finished) {
            try {
                finished.onAnimationFinished();
            } catch (Throwable e) {
                Log.w(TAG, "finish failed: " + e);
            }
        }

        @Override
        public void onAnimationCancelled() {
            App.MAIN.post(() -> {
                if (running != null) running.cancel();
            });
        }
    }
}
