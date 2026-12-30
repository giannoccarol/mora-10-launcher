/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;

/**
 * The status bar strip, the navigation bar strip and the room left by the on-screen keyboard.
 *
 * Up to Android 14 the window keeps clear of the system bars, takes their colours from
 * {@link android.view.Window#setStatusBarColor} and shrinks for the keyboard. Android 15 and later
 * lay out an app that targets them under the bars, ignore those colours and leave the keyboard to
 * the app. There the screen is wrapped in a {@link Frame} that keeps its content clear of bars and
 * keyboard and paints the strips itself, so the layout and the look are the same on every version.
 *
 * A home that hides its status bar ({@link #hidesStatus}) is wrapped in a Frame on every version,
 * and that Frame leaves no room for the status bar at all. The bar comes back whenever something
 * else is in front (an app that is opening, a system dialog, the swipe from the top edge): the
 * home must not move each time, so the bar passes over it.
 */
public final class Bars {
    private Bars() {}

    /** True where the system draws the window under the bars whatever the app asks. */
    public static boolean edgeToEdge(Context c) {
        return Build.VERSION.SDK_INT >= 35 && c.getApplicationInfo().targetSdkVersion >= 35;
    }

    /** What to give to setContentView: the view itself, or the view inside a {@link Frame}. */
    public static View wrap(Activity a, View content) {
        boolean hide = hidesStatus(a);
        return edgeToEdge(a) || hide ? framed(a, content, hide) : content;
    }

    /**
     * The same for a page that something slides over another app in: it always paints its strips
     * itself, and they end at the edge of what has slid in, with the shadow that this casts.
     */
    static View over(Activity a, View content) {
        Frame f = framed(a, content, hidesStatus(a));
        f.over();
        return f;
    }

    private static Frame framed(Activity a, View content, boolean hide) {
        Window w = a.getWindow();
        w.setNavigationBarContrastEnforced(false);
        w.setStatusBarContrastEnforced(false);
        // Before Android 15 the window is told to leave bars and keyboard to the Frame.
        if (!edgeToEdge(a)) w.setDecorFitsSystemWindows(false);
        Frame f = new Frame(a, hide);
        f.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        if (hide) hideStatus(w);
        return f;
    }

    private static Frame frame(Activity a) {
        View content = a.findViewById(android.R.id.content);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0
                && ((ViewGroup) content).getChildAt(0) instanceof Frame) {
            return (Frame) ((ViewGroup) content).getChildAt(0);
        }
        return null;
    }

    /** Colours both strips, and sets dark bar icons when they sit on something light. */
    public static void set(Activity a, int color, boolean lightBars) {
        set(a, color, color, color, 0f, lightBars, false);
    }

    /**
     * Paints the strips that the window has made for itself, without its knowing.
     *
     * @return false if one of them is not of a plain colour, so that only the window can paint it
     */
    private static boolean paint(View decor, int color) {
        if (!(decor instanceof ViewGroup)) return false;
        ViewGroup all = (ViewGroup) decor;
        boolean plain = true;
        for (int i = all.getChildCount() - 1; i >= 0; i--) {
            View v = all.getChildAt(i);
            if (v.getId() != android.R.id.statusBarBackground && v.getId() != android.R.id.navigationBarBackground) continue;
            if (!(v.getBackground() instanceof ColorDrawable)) plain = false;
            else if (((ColorDrawable) v.getBackground()).getColor() != color) v.setBackgroundColor(color);
        }
        return plain;
    }

    /**
     * The same for a screen that something slides over from the left, as the Hub does over the
     * home. Where a {@link Frame} paints the strips, the one at the bottom keeps the colour of
     * each side up to the edge between them. The one under the status bar is a mix of the two
     * wherever it is painted: the clock and the signs of the status bar stand on both sides and
     * can only be all light or all dark, so they need one ground they can be read on.
     *
     * @param mixed the mix, for the strip under the status bar and where the system paints both
     * @param color the colour of what is slid over, to the right of the edge
     * @param over the colour of what slides in, to the left of the edge
     * @param edge where the edge is, in pixels from the left; 0 when nothing has come in
     * @param moving it is on its way, and this is asked for at every frame of it
     */
    public static void set(Activity a, int mixed, int color, int over, float edge, boolean lightBars, boolean moving) {
        Frame f = frame(a);
        Window win = a.getWindow();
        View decor = win.getDecorView();
        // Where a Frame paints the strips the window's own stay clear, or the tint would count twice.
        int strip = f != null ? 0 : mixed;
        if (f != null) f.setStrips(mixed, color, over, edge);
        boolean painted = f != null || paint(decor, strip);
        // The window goes through its insets and all its strips for every colour it is told, which is
        // most of what a frame of the Hub's way would cost: on the way only its strips are painted,
        // once it has made them (it does for a colour that can be seen), and it is told at the end.
        if (!moving || !painted || win.getStatusBarColor() >>> 24 == 0) {
            if (win.getStatusBarColor() != strip) win.setStatusBarColor(strip);
            if (win.getNavigationBarColor() != strip) win.setNavigationBarColor(strip);
        }
        if (edgeToEdge(a)) {
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            WindowInsetsController ic = decor.getWindowInsetsController();
            if (ic != null) ic.setSystemBarsAppearance(lightBars ? mask : 0, mask);
        } else {
            decor.setSystemUiVisibility(lightBars
                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        }
    }

    private static int navigation = -1;

    /**
     * True where the system is moved with gestures, not with keys: the phone says so in a
     * setting of the system's own, 2 for gestures.
     */
    public static boolean gestureNavigation(Context c) {
        try {
            // Looked up by name once: it is asked for at every frame of the Hub's way.
            if (navigation < 0) {
                navigation = c.getResources().getIdentifier("config_navBarInteractionMode", "integer", "android");
            }
            return navigation != 0 && c.getResources().getInteger(navigation) == 2;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** True for the home screen, the Hub over an app, and what they open over themselves, while its status bar is turned off. */
    public static boolean hidesStatus(Context c) {
        return c instanceof HubHost && Prefs.bool(c, Prefs.HIDE_STATUS_BAR, false);
    }

    /**
     * Hides the status bar while this window is in front. A swipe from the top edge shows it for a
     * moment. The window then reaches under a camera cutout, so that the wallpaper and not a black
     * band fills that strip; what it shows keeps clear of it.
     */
    public static void hideStatus(Window w) {
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        w.setAttributes(lp);
        WindowInsetsController ic = w.getDecorView().getWindowInsetsController();
        if (ic == null) return;
        ic.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        ic.hide(WindowInsets.Type.statusBars());
    }

    /** Keeps its child clear of the bars and the keyboard, and paints the strips it leaves. */
    public static final class Frame extends FrameLayout {
        private final Paint paint = new Paint();
        private int mixed;
        private int over;
        private float edge;
        private boolean ends;

        Frame(Context c, boolean underStatus) {
            super(c);
            setWillNotDraw(false);
            paint.setColor(0);
            // Under a hidden status bar its room is not kept, shown or not: see the class comment.
            final int bars = (underStatus ? WindowInsets.Type.systemBars() & ~WindowInsets.Type.statusBars()
                    : WindowInsets.Type.systemBars()) | WindowInsets.Type.displayCutout();
            setOnApplyWindowInsetsListener((v, in) -> {
                Insets edge = in.getInsets(bars);
                Insets ime = in.getInsets(WindowInsets.Type.ime());
                v.setPadding(edge.left, edge.top, edge.right, Math.max(edge.bottom, ime.bottom));
                return WindowInsets.CONSUMED;
            });
        }

        void over() {
            ends = true;
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            if (ends && edge < getWidth()) Shade.edge(c, edge, getHeight());
        }

        void setStrips(int mixed, int color, int over, float edge) {
            if (paint.getColor() == color && this.mixed == mixed && this.over == over && this.edge == edge) return;
            paint.setColor(color);
            this.mixed = mixed;
            this.over = over;
            this.edge = edge;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            int l = getPaddingLeft();
            int t = getPaddingTop();
            int r = getPaddingRight();
            int b = getPaddingBottom();
            int color = paint.getColor();
            if (t > 0 && mixed != 0 && !ends) {
                paint.setColor(mixed);
                c.drawRect(0, 0, w, t, paint);
            }
            // What has slid in from the left takes its own colour as far as its edge.
            float x = Math.max(0f, Math.min(w, edge));
            if (x > 0f && over != 0) {
                paint.setColor(over);
                if (b > 0) c.drawRect(0, h - b, x, h, paint);
                if (l > 0) c.drawRect(0, t, Math.min(l, x), h - b, paint);
                if (ends && t > 0) c.drawRect(0, 0, x, t, paint);
                if (ends && r > 0 && x > w - r) c.drawRect(w - r, t, x, h - b, paint);
            }
            paint.setColor(color);
            if (color == 0) return;
            if (b > 0 && x < w) c.drawRect(x, h - b, w, h, paint);
            if (l > x) c.drawRect(x, t, l, h - b, paint);
            if (r > 0 && x < w) c.drawRect(Math.max(x, w - r), t, w, h - b, paint);
        }
    }
}
