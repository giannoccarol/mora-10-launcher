/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Picture;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.hardware.display.DisplayManager;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;

import io.github.giannoccarol.mora10.hub.Accounts;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.List;

/**
 * The peek from inside any app. A short line at the left edge of the screen is pulled in: the
 * strip of unread counts comes first and the Hub behind it, as on the home, and letting go sends
 * them back or opens the Hub. The app underneath stays where it is: it is not the launcher's to move.
 *
 * <p>Off until the user turns it on, and then only with Android's "display over other apps", which
 * the user gives. There are two windows: the line, which is all that takes touches away from the
 * app, and what is pulled in, which is there only while it moves.
 */
public final class EdgePeek {
    /** Of the line and of the part of the edge that answers a finger, in units. */
    private static final int LINE_W = 5;
    private static final int LINE_H = 64;
    private static final int EDGE_W = 26;
    private static final int EDGE_H = 190;
    /** How far down the screen the middle of it is: where a thumb gets to. */
    private static final float AT = 0.6f;
    /** As on the home ({@link HomeRoot}): how far in opens the Hub, and the speed that decides alone. */
    private static final float OPEN_AT = Pager.TURN_AT;
    private static final float FAST = 500f;
    /** The home has this long to come up under the picture of the Hub before that leaves anyway. */
    private static final int WAIT_MS = 2000;

    private static boolean homeInFront;
    /** The home as it was last seen: the Hub to pull in is its. */
    private static WeakReference<HomeActivity> home;
    private static EdgePeek shown;

    public static boolean allowed(Context c) {
        return Settings.canDrawOverlays(c);
    }

    /** It is turned on, and Android lets it. */
    public static boolean on(Context c) {
        return Prefs.bool(c, Prefs.EDGE_PEEK, false) && allowed(c);
    }

    /** Puts the line there or takes it away, as the settings say now. Main thread. */
    public static void follow() {
        boolean wanted = !homeInFront && on(App.get());
        if (wanted && shown == null) {
            EdgePeek p = new EdgePeek(App.get());
            if (p.show()) shown = p;
        } else if (!wanted && shown != null && !shown.busy()) {
            shown.remove();
            shown = null;
        }
    }

    /** The home has its own way to the Hub: no line over it. */
    static void home(HomeActivity activity, boolean inFront) {
        home = new WeakReference<>(activity);
        homeInFront = inFront;
        follow();
    }

    /** The home has been on the screen with the Hub open for a while: what was pulled in over the app is not needed any more. */
    static void arrived() {
        if (shown != null) shown.uncover();
    }

    private final WindowManager windows;
    private final Edge edge;
    private final WindowManager.LayoutParams edgeAt;
    private final int slop;
    private Pulled pulled;
    private final Motion.Slide slide = new Motion.Slide(this::place);
    private boolean opening;
    private final Runnable late = this::uncover;

    private EdgePeek(Context app) {
        Display d = app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        Context c = app.createDisplayContext(d)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        windows = c.getSystemService(WindowManager.class);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        edge = new Edge(c);
        edgeAt = window(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        edgeAt.width = Ui.u(EDGE_W);
        edgeAt.height = Ui.u(EDGE_H);
        putEdge();
    }

    private static WindowManager.LayoutParams window(int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.LEFT | Gravity.TOP;
        p.setFitInsetsTypes(0);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setTitle("Mora 10 peek");
        return p;
    }

    private void putEdge() {
        int high = windows.getMaximumWindowMetrics().getBounds().height();
        edgeAt.y = Math.round(high * AT) - edgeAt.height / 2;
    }

    private boolean show() {
        try {
            windows.addView(edge, edgeAt);
            return true;
        } catch (RuntimeException e) {
            // The permission was taken back just now.
            return false;
        }
    }

    private void remove() {
        drop();
        take(edge);
    }

    private void take(View v) {
        try {
            windows.removeViewImmediate(v);
        } catch (RuntimeException e) {
            // Android took it away itself, with the permission.
        }
    }

    /** Something is on its way over the app: the line stays until that has gone. */
    private boolean busy() {
        return pulled != null;
    }

    // ---- what is pulled in -------------------------------------------------------------------

    private void pull() {
        drop();
        pulled = new Pulled(edge.getContext(), windows.getMaximumWindowMetrics().getBounds().width());
        WindowManager.LayoutParams p = window(0);
        p.width = WindowManager.LayoutParams.MATCH_PARENT;
        p.height = WindowManager.LayoutParams.MATCH_PARENT;
        try {
            windows.addView(pulled, p);
        } catch (RuntimeException e) {
            pulled = null;
        }
    }

    /** All the way: the strip and the whole of the Hub. */
    private float way() {
        return (pulled == null ? 0 : pulled.wide) + Ui.uf(PeekStrip.WIDTH);
    }

    private void place(float far) {
        if (pulled != null) pulled.at(far);
    }

    private void letGo(boolean open, float speed) {
        if (pulled == null) return;
        if (!open) {
            slide.to(0f, Motion.CLOSE, speed, this::gone);
            return;
        }
        opening = true;
        // The home comes up when this has arrived: starting it takes the time of a few frames.
        slide.to(way(), Motion.OPEN, speed, () -> {
            Context c = App.get();
            try {
                c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .setClass(c, HomeActivity.class).putExtra(HomeActivity.HUB, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
                App.MAIN.postDelayed(late, WAIT_MS);
            } catch (RuntimeException e) {
                opening = false;
                slide.to(0f, Motion.CLOSE, 0f, this::gone);
            }
        });
    }

    /** The Hub itself is under its picture: this one clears, and what is touched meanwhile is the Hub. */
    private void uncover() {
        if (!opening || pulled == null || slide.running()) return;
        opening = false;
        App.MAIN.removeCallbacks(late);
        try {
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) pulled.getLayoutParams();
            p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            windows.updateViewLayout(pulled, p);
        } catch (RuntimeException e) {
            // Gone already.
        }
        pulled.animate().alpha(0f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE)
                .withEndAction(this::gone).start();
    }

    private void gone() {
        drop();
        edge.invalidate();
        follow();
    }

    private void drop() {
        slide.stop();
        opening = false;
        App.MAIN.removeCallbacks(late);
        if (pulled != null) take(pulled);
        pulled = null;
    }

    /** The line, and the bit of the edge around it that answers a finger. */
    private final class Edge extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final FingerSpeed finger = new FingerSpeed();
        private final Rect all = new Rect();
        private float downX;
        private float downY;
        private boolean pulling;
        private boolean armed;
        /** Nothing is over an app that has the whole screen: a film, a game. */
        private boolean away;

        Edge(Context c) {
            super(c);
            setContentDescription(App.get().getString(R.string.hub_title));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            // The edge is where Android takes a finger for "back": not on this bit of it.
            all.set(0, 0, r - l, b - t);
            setSystemGestureExclusionRects(Collections.singletonList(all));
        }

        @Override
        protected void onConfigurationChanged(Configuration now) {
            putEdge();
            renew();
        }

        @Override
        public WindowInsets onApplyWindowInsets(WindowInsets insets) {
            boolean full = !insets.isVisible(WindowInsets.Type.statusBars());
            if (full != away) {
                away = full;
                if (full) edgeAt.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                else edgeAt.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                post(this::renew);
                invalidate();
            }
            return insets;
        }

        private void renew() {
            try {
                if (isAttachedToWindow()) windows.updateViewLayout(this, edgeAt);
            } catch (RuntimeException e) {
                // Gone in the meantime.
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            if (away || pulling || opening || slide.running()) return;
            float w = Ui.uf(LINE_W);
            float h = Ui.uf(LINE_H);
            float x = Ui.uf(5);
            float y = (getHeight() - h) / 2f;
            // White inside dark: it is seen on any app.
            float rim = Ui.uf(1.5f);
            paint.setColor(0x66000000);
            c.drawRoundRect(x - rim, y - rim, x + w + rim, y + h + rim, w / 2f + rim, w / 2f + rim, paint);
            paint.setColor(0xD9FFFFFF);
            c.drawRoundRect(x, y, x + w, y + h, w / 2f, w / 2f, paint);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (opening) return true;
            finger.add(e);
            float dx = e.getRawX() - downX;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = e.getRawY();
                    armed = false;
                    // Its window takes a moment: it is there when the finger sets off.
                    pull();
                    slide.hold(0f);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!pulling && dx > slop && dx > Math.abs(e.getRawY() - downY)) {
                        pulling = true;
                        downX += slop;
                        dx -= slop;
                        Haptics.tick(this);
                        invalidate();
                    }
                    if (pulling) {
                        slide.hold(Math.max(0f, Math.min(way(), dx)));
                        boolean far = slide.get() + slop > way() * OPEN_AT;
                        if (far != armed) {
                            armed = far;
                            Haptics.threshold(this, far);
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (pulling) {
                        float v = finger.x(e);
                        boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
                        letGo(up && (Math.abs(v) > Ui.u(FAST) ? v > 0 : armed), v);
                    } else {
                        gone();
                    }
                    pulling = false;
                    finger.clear();
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }
    }

    /**
     * The Hub and its strip, side by side as on the home, moved in as one piece. The Hub is a
     * picture of the home's own, so that nothing changes when the home itself is under it.
     */
    private final class Pulled extends ViewGroup {
        private final View piece;
        private final int wide;

        Pulled(Context c, int wide) {
            super(c);
            this.wide = wide;
            piece = new Piece(c, wide);
            addView(piece);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }

        void at(float far) {
            piece.setTranslationX(Motion.px(far - wide - Ui.uf(PeekStrip.WIDTH)));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            piece.layout(0, 0, wide + Ui.u(PeekStrip.WIDTH) + Ui.u(Piece.SHADE), b - t);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            // It takes the touches or Android would draw it half transparent. Nothing holds it
            // there but the finger on the line or its own movement: without either it goes.
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && !opening && !slide.running() && !edge.pulling) {
                post(EdgePeek.this::gone);
            }
            return true;
        }
    }

    private static final class Piece extends View {
        static final int SHADE = 22;
        private final Look look = Look.get(App.get());
        private final List<Accounts.Account> peek = Accounts.fresh(App.get(), App.get().hub());
        private final int wide;
        private final int[] at = new int[2];
        private final Picture hub;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Piece(Context c, int wide) {
            super(c);
            this.wide = wide;
            HomeActivity h = home == null ? null : home.get();
            hub = h == null ? null : h.pictureOfHub(wide, at);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = Ui.uf(PeekStrip.WIDTH);
            float right = wide + w;
            paint.setColor(look.base);
            c.drawRect(0, 0, right, getHeight(), paint);
            if (hub != null) {
                c.save();
                c.translate(at[0], at[1]);
                c.drawPicture(hub);
                c.restore();
            }
            paint.setShader(new LinearGradient(right, 0, right + Ui.uf(SHADE), 0, 0x59000000, 0, Shader.TileMode.CLAMP));
            c.drawRect(right, 0, right + Ui.uf(SHADE), getHeight(), paint);
            paint.setShader(null);
            float cx = right - w / 2f;
            if (!peek.isEmpty()) {
                new PeekStrip().draw(c, peek, cx, getHeight(), look.text, false);
                return;
            }
            // Nothing new anywhere: that is worth a look too.
            float s = Ui.uf(40);
            paint.setColor(look.textDim);
            Glyph.draw(c, Glyph.CHECK, cx - s / 2f, (getHeight() - s) / 2f, s, paint, 1.8f, new Path());
        }
    }
}
