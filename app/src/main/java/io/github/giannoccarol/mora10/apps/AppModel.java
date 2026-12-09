/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.os.UserHandle;
import android.util.DisplayMetrics;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/** The list of installed, launchable apps with their icons. Loaded off the main thread. */
public final class AppModel {
    public interface Listener {
        void onAppsChanged();
    }

    private final Context context;
    private final LauncherApps launcherApps;
    private final ArrayList<Listener> listeners = new ArrayList<>();
    private volatile List<AppInfo> apps = Collections.emptyList();
    private volatile HashMap<String, AppInfo> byKey = new HashMap<>();
    private volatile HashMap<String, AppInfo> byPkg = new HashMap<>();
    private boolean loaded;

    public AppModel(Context context) {
        this.context = context;
        launcherApps = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        launcherApps.registerCallback(new LauncherApps.Callback() {
            @Override
            public void onPackageRemoved(String packageName, UserHandle user) {
                reload();
            }

            @Override
            public void onPackageAdded(String packageName, UserHandle user) {
                reload();
            }

            @Override
            public void onPackageChanged(String packageName, UserHandle user) {
                reload();
            }

            @Override
            public void onPackagesAvailable(String[] packageNames, UserHandle user, boolean replacing) {
                reload();
            }

            @Override
            public void onPackagesUnavailable(String[] packageNames, UserHandle user, boolean replacing) {
                reload();
            }
        }, App.MAIN);
        reload();
    }

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public boolean isLoaded() {
        return loaded;
    }

    /** All launchable apps, sorted by name. */
    public List<AppInfo> all() {
        return apps;
    }

    public AppInfo get(String key) {
        return byKey.get(key);
    }

    /** The main launcher entry of a package, or null when it has none. */
    public AppInfo forPackage(String pkg) {
        return byPkg.get(pkg);
    }

    public LauncherApps launcherApps() {
        return launcherApps;
    }

    public void reload() {
        App.IO.execute(() -> {
            final ArrayList<AppInfo> list = new ArrayList<>();
            final HashMap<String, AppInfo> keys = new HashMap<>();
            final HashMap<String, AppInfo> pkgs = new HashMap<>();
            int size = iconSize();
            List<LauncherActivityInfo> infos;
            try {
                infos = launcherApps.getActivityList(null, Process.myUserHandle());
            } catch (RuntimeException e) {
                infos = Collections.emptyList();
            }
            HashMap<String, AppInfo> old = byKey;
            for (LauncherActivityInfo info : infos) {
                ComponentName cn = info.getComponentName();
                if (cn.getPackageName().equals(context.getPackageName())) continue;
                boolean system = (info.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                AppInfo app = new AppInfo(cn, String.valueOf(info.getLabel()), system);
                AppInfo previous = old.get(app.key);
                if (previous != null && previous.icon != null && previous.icon.getWidth() == size
                        && previous.label.equals(app.label)) {
                    app.icon = previous.icon;
                    app.tint = previous.tint;
                } else {
                    try {
                        app.icon = render(info.getIcon(DisplayMetrics.DENSITY_XXHIGH), size);
                    } catch (RuntimeException e) {
                        app.icon = render(context.getPackageManager().getDefaultActivityIcon(), size);
                    }
                    app.tint = tintOf(app.icon);
                }
                list.add(app);
                keys.put(app.key, app);
                if (!pkgs.containsKey(app.pkg)) pkgs.put(app.pkg, app);
            }
            Collections.sort(list, (a, b) -> a.folded.compareTo(b.folded));
            App.MAIN.post(() -> {
                apps = list;
                byKey = keys;
                byPkg = pkgs;
                loaded = true;
                for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();
            });
        });
    }

    /** Side of the rendered icon bitmaps: enough for the size chosen in the settings. */
    public static int iconSize() {
        int percent = Prefs.iconPercent(App.get());
        return Ui.u(Math.max(104, Math.round(92 * percent / 100f) + 4));
    }

    /**
     * Draws an app icon on the launcher's own shape: a square with slightly rounded corners.
     * Adaptive icons are composed here instead of using the system mask, so every icon gets the
     * same flat outline.
     */
    public static Bitmap render(Drawable d, int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            Path clip = new Path();
            float r = size * 0.17f;
            clip.addRoundRect(new RectF(0, 0, size, size), r, r, Path.Direction.CW);
            c.clipPath(clip);
            int layer = Math.round(size * 1.5f);
            int off = (size - layer) / 2;
            Drawable bg = a.getBackground();
            Drawable fg = a.getForeground();
            if (bg != null) {
                bg.setBounds(off, off, off + layer, off + layer);
                bg.draw(c);
            } else {
                c.drawColor(Color.WHITE);
            }
            if (fg != null) {
                fg.setBounds(off, off, off + layer, off + layer);
                fg.draw(c);
            }
        } else if (d != null) {
            d.setBounds(0, 0, size, size);
            d.draw(c);
        }
        return bmp;
    }

    static int tintOf(Bitmap icon) {
        Bitmap small = Bitmap.createScaledBitmap(icon, 12, 12, true);
        long r = 0;
        long g = 0;
        long b = 0;
        long weight = 0;
        float[] hsv = new float[3];
        for (int y = 0; y < 12; y++) {
            for (int x = 0; x < 12; x++) {
                int p = small.getPixel(x, y);
                int alpha = p >>> 24;
                if (alpha < 128) continue;
                Color.colorToHSV(p, hsv);
                // Coloured pixels count more than greys, so the tile takes the icon's main hue.
                long w = 1 + Math.round(hsv[1] * 6);
                r += ((p >> 16) & 0xFF) * w;
                g += ((p >> 8) & 0xFF) * w;
                b += (p & 0xFF) * w;
                weight += w;
            }
        }
        small.recycle();
        if (weight == 0) return 0xFF202020;
        Color.colorToHSV(Color.rgb((int) (r / weight), (int) (g / weight), (int) (b / weight)), hsv);
        hsv[1] = Math.min(hsv[1], 0.65f);
        hsv[2] = 0.30f;
        return Color.HSVToColor(hsv);
    }
}
