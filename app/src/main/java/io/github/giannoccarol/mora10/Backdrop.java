/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Activity;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Build;
import android.os.Parcel;
import android.view.View;
import android.view.ViewGroup;

/**
 * What lies under the home while Android keeps the wallpaper out of sight.
 *
 * <p>From Android 16 the wallpaper takes part in the animation that brings the home back when Home
 * is pressed in an app. The system starts it from nothing, as it does with everything that comes in,
 * and then animates only the two windows: the wallpaper is there at the end, all at once, and until
 * then the home stands on black. (Transitions.setupStartState and DefaultTransitionHandler, in the
 * Shell.) An app cannot show the wallpaper sooner, nor read it. The home draws for that time what it
 * knows: its own rings, when they are the wallpaper, else the mean of the wallpaper's colours, which
 * any app may ask for. When the system says the animation is over it clears away over the real one.
 *
 * <p>The gesture made on the bar of the system does not need it: there the wallpaper is shown from the
 * start. It is told from the rest by what the system puts in the Home intent for the launcher.
 */
final class Backdrop {
    /** What Android's own gesture leaves in the intent, so that a launcher can take part in it. */
    private static final String GESTURE = "gesture_nav_contract_v1";
    /** For a phone that never says the animation is over. */
    private static final long AT_MOST_MS = 900;
    /** How much larger than the screen the system draws a wallpaper, about its middle. */
    private static final float ZOOM = 1.1f;
    /** WallpaperColors.HINT_SUPPORTS_DARK_THEME, which the SDK of Android 11 does not have. */
    private static final int DARK = 1 << 1;

    private final Activity home;
    private final Runnable clear = this::clear;
    private Ground ground;
    /** The wallpaper is the launcher's own. */
    private volatile boolean rings;
    /** The wallpaper taken all together as one colour; 0 while it is not known. */
    private volatile int mean;

    Backdrop(Activity home) {
        this.home = home;
        look();
    }

    private static boolean needed() {
        return Build.VERSION.SDK_INT >= 36;
    }

    /** Asks what the wallpaper is, away from the main thread, so that it is known when it is needed. */
    private void look() {
        if (!needed()) return;
        final Context c = home.getApplicationContext();
        App.IO.execute(() -> {
            try {
                WallpaperManager m = WallpaperManager.getInstance(c);
                int own = Prefs.get(c).getInt(Prefs.RINGS, -1);
                rings = own >= 0 && m.getWallpaperId(WallpaperManager.FLAG_SYSTEM) == own;
                WallpaperColors w = m.getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                mean = w != null ? mean(w) : 0;
            } catch (RuntimeException e) {
                // Not told: the home comes back as Android brings it.
            }
        });
    }

    /**
     * The mean of the colours the system counted in the wallpaper, each for the room it takes. The
     * main colour is no good for this: it is the one a theme is made from, and over a black picture
     * with thin blue lines it is the blue. The counts have no method of their own, but they are in
     * what a WallpaperColors writes of itself: how many main colours and which, how many colours and
     * each with its count, the hints.
     */
    private static int mean(WallpaperColors w) {
        int main = w.getPrimaryColor().toArgb();
        Parcel p = Parcel.obtain();
        try {
            w.writeToParcel(p, 0);
            p.setDataPosition(0);
            int n = p.readInt();
            if (n < 1 || n > 4096 || p.readInt() != main) return 0;
            for (int i = 1; i < n; i++) p.readInt();
            n = p.readInt();
            // Written by a maker in a way of its own: better nothing than a colour out of place.
            if (n < 1 || n > 4096 || p.dataAvail() != (n * 2 + 1) * 4) return 0;
            long red = 0;
            long green = 0;
            long blue = 0;
            long all = 0;
            for (int i = 0; i < n; i++) {
                int c = p.readInt();
                int count = p.readInt();
                if (count <= 0) continue;
                red += (long) Color.red(c) * count;
                green += (long) Color.green(c) * count;
                blue += (long) Color.blue(c) * count;
                all += count;
            }
            if (all > 0) return Color.rgb((int) (red / all), (int) (green / all), (int) (blue / all));
            // A live wallpaper tells its colours without counting them, and whether it is dark.
            return (p.readInt() & DARK) != 0 ? Ui.blend(main, Color.BLACK, 0.85f) | 0xFF000000 : main | 0xFF000000;
        } finally {
            p.recycle();
        }
    }

    /** Home was pressed in an app: called before the home draws again. */
    void comeBack(Intent intent) {
        if (!needed() || !Motion.on() || !rings && mean == 0 || intent.hasExtra(GESTURE)) return;
        if (ground == null) {
            ground = new Ground(home);
            ((ViewGroup) home.getWindow().getDecorView()).addView(ground, 0, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        ground.animate().cancel();
        ground.setAlpha(1f);
        ground.setVisibility(View.VISIBLE);
        ground.invalidate();
        App.MAIN.removeCallbacks(clear);
        App.MAIN.postDelayed(clear, AT_MOST_MS);
    }

    /** The wallpaper is back. */
    void clear() {
        App.MAIN.removeCallbacks(clear);
        if (ground == null || ground.getVisibility() != View.VISIBLE) return;
        ground.animate().alpha(0f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE)
                .withEndAction(() -> ground.setVisibility(View.GONE)).start();
    }

    /** The home is out of sight: the wallpaper may be another when it comes back. */
    void drop() {
        look();
        App.MAIN.removeCallbacks(clear);
        if (ground == null) return;
        ground.animate().cancel();
        ground.setVisibility(View.GONE);
    }

    private final class Ground extends View {
        Ground(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            if (rings) {
                // As the system lays it: a square as large as the longer side, its middle on the screen's.
                int side = Math.max(w, h);
                c.save();
                c.translate(w / 2f, h / 2f);
                c.scale(ZOOM, ZOOM);
                c.translate(-side / 2f, -side / 2f);
                Wallpapers.drawRings(c, side, side);
                c.restore();
                return;
            }
            c.drawColor(mean);
        }
    }
}
