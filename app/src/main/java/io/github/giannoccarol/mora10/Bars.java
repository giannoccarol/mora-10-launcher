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
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;

/**
 * The status bar strip, the navigation bar strip and the room left by the on-screen keyboard.
 *
 * Up to Android 14 the window keeps clear of the system bars, takes their colours from
 * {@link android.view.Window#setStatusBarColor} and shrinks for the keyboard. Android 15 and later
 * lay out an app that targets them under the bars, ignore those colours and leave the keyboard to
 * the app. There the screen is wrapped in a {@link Frame} that keeps its content clear of bars and
 * keyboard and paints the strips itself, so the layout and the look are the same on every version.
 */
public final class Bars {
    private Bars() {}

    /** True where the system draws the window under the bars whatever the app asks. */
    public static boolean edgeToEdge(Context c) {
        return Build.VERSION.SDK_INT >= 35 && c.getApplicationInfo().targetSdkVersion >= 35;
    }

    /** What to give to setContentView: the view itself, or the view inside a {@link Frame}. */
    public static View wrap(Activity a, View content) {
        if (!edgeToEdge(a)) return content;
        a.getWindow().setNavigationBarContrastEnforced(false);
        a.getWindow().setStatusBarContrastEnforced(false);
        Frame f = new Frame(a);
        f.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return f;
    }

    /** Colours both strips, and sets dark bar icons when they sit on something light. */
    public static void set(Activity a, int color, boolean lightBars) {
        a.getWindow().setStatusBarColor(color);
        a.getWindow().setNavigationBarColor(color);
        View decor = a.getWindow().getDecorView();
        if (edgeToEdge(a)) {
            View content = a.findViewById(android.R.id.content);
            if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0
                    && ((ViewGroup) content).getChildAt(0) instanceof Frame) {
                ((Frame) ((ViewGroup) content).getChildAt(0)).setStripColor(color);
            }
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            WindowInsetsController ic = decor.getWindowInsetsController();
            if (ic != null) ic.setSystemBarsAppearance(lightBars ? mask : 0, mask);
        } else {
            decor.setSystemUiVisibility(lightBars
                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        }
    }

    /** Keeps its child clear of the bars and the keyboard, and paints the strips it leaves. */
    public static final class Frame extends FrameLayout {
        private final Paint paint = new Paint();

        Frame(Context c) {
            super(c);
            setWillNotDraw(false);
            paint.setColor(0);
            setOnApplyWindowInsetsListener((v, in) -> {
                Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = in.getInsets(WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
                return WindowInsets.CONSUMED;
            });
        }

        void setStripColor(int color) {
            if (paint.getColor() == color) return;
            paint.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (paint.getColor() == 0) return;
            int w = getWidth();
            int h = getHeight();
            int l = getPaddingLeft();
            int t = getPaddingTop();
            int r = getPaddingRight();
            int b = getPaddingBottom();
            if (t > 0) c.drawRect(0, 0, w, t, paint);
            if (b > 0) c.drawRect(0, h - b, w, h, paint);
            if (l > 0) c.drawRect(0, t, l, h - b, paint);
            if (r > 0) c.drawRect(w - r, t, w, h - b, paint);
        }
    }
}
