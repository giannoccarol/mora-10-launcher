/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.DisplayMetrics;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The list of installed, launchable apps with their icons, and of the shortcuts that apps asked
 * the home to keep ({@link PinActivity}). Loaded off the main thread.
 *
 * The system remembers which shortcuts this home has pinned and tells nobody else, so the list
 * of them is asked of the system each time and nothing about them is saved here. It only answers
 * the home app: while the launcher is not the home app it has no shortcuts to show.
 */
public final class AppModel {
    public interface Listener {
        void onAppsChanged();

        /** Something that is being installed or updated went further ({@link #progress}). */
        default void onInstallProgress() {}
    }

    private final Context context;
    private final LauncherApps launcherApps;
    private final ArrayList<Listener> listeners = new ArrayList<>();
    private volatile List<AppInfo> apps = Collections.emptyList();
    private volatile HashMap<String, AppInfo> byKey = new HashMap<>();
    private volatile HashMap<String, AppInfo> byPkg = new HashMap<>();
    private volatile HashMap<String, AppInfo> byOwner = new HashMap<>();
    /** The serial numbers of the profiles beside the launcher's own. */
    private volatile Set<Long> workSerials = Collections.emptySet();
    /** The system's number for each such profile, which is how a task says whose it is. */
    private volatile HashMap<Integer, Long> serialById = new HashMap<>();
    private final UserManager users;
    private volatile boolean loaded;
    /** Packages whose shortcuts changed since the last reading: their pictures are made again. */
    private final Set<String> staleShortcuts = Collections.synchronizedSet(new HashSet<String>());
    /** Packages that were installed or updated since the last reading: their icons are made again. */
    private final Set<String> staleIcons = Collections.synchronizedSet(new HashSet<String>());
    /** The style the icons were last drawn in ({@link IconStyle#signature}); null before the first time. */
    private volatile String drawnIn;
    /**
     * What the last reading found, for the next one to take the icons from. Not {@link #byKey}: that
     * is set a moment later, on the main thread, and a second reading that came in between would
     * take the icons of before the first one.
     */
    private HashMap<String, AppInfo> lastRead = new HashMap<>();
    private final Installs installs;

    public AppModel(Context context) {
        this.context = context;
        users = (UserManager) context.getSystemService(Context.USER_SERVICE);
        launcherApps = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        installs = new Installs(context, this, new Installs.Watcher() {
            @Override
            public void onArrivals() {
                if (loaded) for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();
            }

            @Override
            public void onProgress() {
                for (Listener l : new ArrayList<>(listeners)) l.onInstallProgress();
            }
        });
        // A work profile that comes, goes, or is paused and turned on again changes the list.
        IntentFilter profiles = new IntentFilter();
        profiles.addAction(Intent.ACTION_MANAGED_PROFILE_ADDED);
        profiles.addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED);
        profiles.addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE);
        profiles.addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);
        profiles.addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED);
        try {
            context.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent intent) {
                    reload();
                }
            }, profiles);
        } catch (RuntimeException e) {
            // The list is still read again when a package changes.
        }
        launcherApps.registerCallback(new LauncherApps.Callback() {
            @Override
            public void onPackageRemoved(String packageName, UserHandle user) {
                reload();
            }

            @Override
            public void onPackageAdded(String packageName, UserHandle user) {
                staleIcons.add(packageName);
                reload();
            }

            @Override
            public void onPackageChanged(String packageName, UserHandle user) {
                staleIcons.add(packageName);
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

            @Override
            public void onShortcutsChanged(String packageName, List<ShortcutInfo> shortcuts, UserHandle user) {
                // Apps change their own shortcuts all the time: only the ones kept on the home matter.
                boolean ours = false;
                for (ShortcutInfo s : shortcuts) if (s.isPinned()) ours = true;
                for (AppInfo a : apps) if (a.shortcut != null && a.pkg.equals(packageName)) ours = true;
                if (!ours) return;
                staleShortcuts.add(packageName);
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

    /** The same, and the apps that are being installed: what has a place on the home. */
    public List<AppInfo> onHome() {
        List<AppInfo> arriving = installs.arrivals();
        if (arriving.isEmpty()) return apps;
        ArrayList<AppInfo> all = new ArrayList<>(apps);
        all.addAll(arriving);
        return all;
    }

    public AppInfo get(String key) {
        AppInfo a = byKey.get(key);
        return a != null || key == null ? a : installs.entry(key);
    }

    /** How far the installing or updating of an app has come, 0 to 1; -1 when nothing is under way. */
    public float progress(AppInfo app) {
        return app == null || app.shortcut != null ? -1f : installs.progress(app.owner);
    }

    /** What the installer of an app that is on its way has to show, or null. */
    public Intent installDetails(AppInfo app) {
        return installs.details(app.owner);
    }

    /** Draws the icons again if they are to look otherwise now: another style, other colours, another day. */
    public void checkStyle() {
        String drawn = drawnIn;
        if (drawn != null && !drawn.equals(IconStyle.signature(context) + IconPicks.signature(context))) reload();
    }

    /** The main launcher entry of a package in the launcher's own profile, or null when it has none. */
    public AppInfo forPackage(String pkg) {
        return byPkg.get(pkg);
    }

    /** The main launcher entry of a package in a profile ({@link AppInfo#owner}), or null. */
    public AppInfo forOwner(String owner) {
        return owner == null ? null : byOwner.get(owner);
    }

    /** The serial numbers of the profiles beside the launcher's own: a work profile, when there is one. */
    public Set<Long> workSerials() {
        return workSerials;
    }

    /** What a package is known by when it belongs to the profile with this serial number. */
    public String ownerOf(String pkg, long serial) {
        return AppInfo.owner(pkg, serial, workSerials.contains(serial));
    }

    /**
     * What a package is known by when it belongs to the profile the system numbers so (the user
     * id of a task): the package alone for the launcher's own profile or one that is not known.
     */
    public String ownerById(String pkg, int userId) {
        Long serial = serialById.get(userId);
        return serial == null ? pkg : AppInfo.owner(pkg, serial, true);
    }

    /**
     * Asks the system to turn a paused work profile on again. Android lets the home app do it.
     *
     * @return false when it could not even be asked
     */
    public boolean resume(AppInfo app) {
        try {
            return users.requestQuietModeEnabled(false, app.user);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public LauncherApps launcherApps() {
        return launcherApps;
    }

    /** The app a shortcut came from, or null when that app has no icon of its own. */
    public AppInfo hostOf(AppInfo shortcut) {
        return byOwner.get(shortcut.owner);
    }

    /**
     * Takes a shortcut off the home. The system keeps, for each app, the list of its shortcuts
     * that this home has pinned: it is given that list again without this one.
     */
    public void unpin(AppInfo shortcut) {
        ArrayList<String> rest = new ArrayList<>();
        for (AppInfo a : apps) {
            if (a != shortcut && a.shortcut != null && a.pkg.equals(shortcut.pkg) && a.serial == shortcut.serial) {
                rest.add(a.shortcut);
            }
        }
        try {
            launcherApps.pinShortcuts(shortcut.pkg, rest, shortcut.user);
        } catch (RuntimeException e) {
            // Not the home app any more: the system has already let go of them.
        }
        staleShortcuts.add(shortcut.pkg);
        reload();
    }

    public void reload() {
        App.IO.execute(() -> {
            final ArrayList<AppInfo> list = new ArrayList<>();
            final HashMap<String, AppInfo> keys = new HashMap<>();
            final HashMap<String, AppInfo> pkgs = new HashMap<>();
            final HashMap<String, AppInfo> owners = new HashMap<>();
            final HashSet<Long> work = new HashSet<>();
            final HashMap<Integer, Long> ids = new HashMap<>();
            int size = iconSize();
            // The launcher's own profile first, then the ones beside it: a work profile.
            UserHandle me = Process.myUserHandle();
            ArrayList<UserHandle> profiles = new ArrayList<>();
            profiles.add(me);
            try {
                for (UserHandle u : launcherApps.getProfiles()) if (!u.equals(me)) profiles.add(u);
            } catch (RuntimeException e) {
                // Its own apps are enough to be a home screen.
            }
            HashMap<String, AppInfo> old = lastRead;
            final IconStyle style = IconStyle.now(context);
            final String drawing = style.signature() + IconPicks.signature(context);
            boolean restyled = !drawing.equals(drawnIn);
            final IconPicks.Reading picks = new IconPicks.Reading(context);
            HashSet<String> renewed;
            synchronized (staleIcons) {
                renewed = new HashSet<>(staleIcons);
                staleIcons.clear();
            }
            for (UserHandle user : profiles) {
                boolean other = !user.equals(me);
                long serial = users.getSerialNumberForUser(user);
                boolean paused = false;
                if (other) {
                    work.add(serial);
                    // A user handle's hash is the system's number for the user: no other way to it from here.
                    ids.put(user.hashCode(), serial);
                    try {
                        paused = users.isQuietModeEnabled(user);
                    } catch (RuntimeException e) {
                        // Taken as running.
                    }
                }
                List<LauncherActivityInfo> infos;
                try {
                    infos = launcherApps.getActivityList(null, user);
                } catch (RuntimeException e) {
                    infos = Collections.emptyList();
                }
                for (LauncherActivityInfo info : infos) {
                    ComponentName cn = info.getComponentName();
                    if (cn.getPackageName().equals(context.getPackageName())) continue;
                    boolean system = (info.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    AppInfo app = new AppInfo(cn, String.valueOf(info.getLabel()), system, user, serial, other);
                    app.paused = paused;
                    app.drawnFrom = picks.source(app.key);
                    AppInfo previous = old.get(app.key);
                    if (previous != null && previous.icon != null && previous.icon.getWidth() == size
                            && previous.label.equals(app.label) && previous.paused == paused
                            && Objects.equals(previous.drawnFrom, app.drawnFrom)
                            && !restyled && !renewed.contains(app.pkg)) {
                        app.icon = previous.icon;
                        app.tint = previous.tint;
                    } else {
                        Drawable picture;
                        try {
                            picture = info.getIcon(DisplayMetrics.DENSITY_XXHIGH);
                            app.icon = render(picture, size);
                        } catch (RuntimeException e) {
                            picture = context.getPackageManager().getDefaultActivityIcon();
                            app.icon = render(picture, size);
                        }
                        // The app's colour is its own whatever its icon is made to look like.
                        app.tint = tintOf(app.icon);
                        Bitmap picked = app.drawnFrom == null ? null
                                : picks.draw(app.key, cn, picture, app.icon, size);
                        app.icon = picked != null ? picked : style.of(cn, picture, app.icon, size);
                        if (other) app.icon = marked(app.icon, paused);
                    }
                    list.add(app);
                    keys.put(app.key, app);
                    if (!other && !pkgs.containsKey(app.pkg)) pkgs.put(app.pkg, app);
                    if (!owners.containsKey(app.owner)) owners.put(app.owner, app);
                }
            }
            HashSet<String> stale;
            synchronized (staleShortcuts) {
                stale = new HashSet<>(staleShortcuts);
                staleShortcuts.clear();
            }
            for (UserHandle user : profiles) {
                boolean other = !user.equals(me);
                long serial = users.getSerialNumberForUser(user);
                List<ShortcutInfo> pinned;
                try {
                    if (!launcherApps.hasShortcutHostPermission()) break;
                    LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
                    q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                    pinned = launcherApps.getShortcuts(q, user);
                } catch (RuntimeException e) {
                    // The system did not answer this time: what was there stays where it is.
                    for (AppInfo was : old.values()) {
                        if (was.shortcut != null && was.serial == serial && !keys.containsKey(was.key)) {
                            list.add(was);
                            keys.put(was.key, was);
                        }
                    }
                    continue;
                }
                if (pinned == null) continue;
                for (ShortcutInfo info : pinned) {
                    // One that its app has withdrawn opens nothing any more.
                    if (!info.isEnabled() || keys.containsKey(AppInfo.shortcutKey(info.getPackage(), info.getId(), serial, other))) {
                        continue;
                    }
                    CharSequence name = info.getShortLabel();
                    if (name == null || name.length() == 0) name = info.getLongLabel();
                    AppInfo host = owners.get(AppInfo.owner(info.getPackage(), serial, other));
                    if (name == null || name.length() == 0) name = host != null ? host.label : info.getId();
                    AppInfo app = new AppInfo(info.getPackage(), info.getId(), info.getActivity(), String.valueOf(name),
                            user, serial, other);
                    app.paused = host != null && host.paused;
                    app.drawnFrom = picks.source(app.key);
                    AppInfo previous = old.get(app.key);
                    if (previous != null && previous.icon != null && previous.icon.getWidth() == size
                            && previous.label.equals(app.label) && previous.paused == app.paused
                            && Objects.equals(previous.drawnFrom, app.drawnFrom)
                            && !restyled && !stale.contains(app.pkg)) {
                        app.icon = previous.icon;
                    } else {
                        Bitmap picture = null;
                        Drawable d = null;
                        try {
                            d = launcherApps.getShortcutIconDrawable(info, DisplayMetrics.DENSITY_XXHIGH);
                            if (d != null) picture = render(d, size);
                        } catch (RuntimeException e) {
                            // Its app's own icon will do.
                        }
                        app.icon = picture == null ? (host != null ? host.icon : render(
                                context.getPackageManager().getDefaultActivityIcon(), size))
                                : host != null ? from(picture, host.icon) : picture;
                        // One that was chosen for it needs no mark of where it came from.
                        Bitmap picked = app.drawnFrom == null || picture == null && !IconPicks.elsewhere(app.drawnFrom)
                                ? null : picks.draw(app.key, app.component, d, picture, size);
                        if (picked != null) app.icon = picked;
                    }
                    if (host != null) app.tint = host.tint;
                    list.add(app);
                    keys.put(app.key, app);
                }
            }
            Collections.sort(list, (a, b) -> {
                int byName = a.folded.compareTo(b.folded);
                // Of two apps with one name, the user's own comes before the one of work.
                return byName != 0 ? byName : Boolean.compare(a.work, b.work);
            });
            lastRead = keys;
            drawnIn = drawing;
            App.MAIN.post(() -> {
                apps = list;
                byKey = keys;
                byPkg = pkgs;
                byOwner = owners;
                workSerials = work;
                serialById = ids;
                loaded = true;
                installs.refresh();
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

    /**
     * The icon of an app of a work profile: the same icon with a small case at its corner, so the
     * two copies of an app can be told apart; grey and faint while the profile is paused.
     */
    private static Bitmap marked(Bitmap icon, boolean paused) {
        int size = icon.getWidth();
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (paused) {
            ColorMatrix grey = new ColorMatrix();
            grey.setSaturation(0f);
            p.setColorFilter(new ColorMatrixColorFilter(grey));
            p.setAlpha(120);
        }
        c.drawBitmap(icon, 0, 0, p);
        p.setColorFilter(null);
        p.setAlpha(255);
        float r = size * 0.19f;
        float cx = size - r;
        float cy = size - r;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, cy, r, p);
        p.setColor(paused ? 0xFF7A8290 : WORK);
        c.drawCircle(cx, cy, r * 0.86f, p);
        p.setColor(0xFFFFFFFF);
        float g = r * 1.25f;
        Glyph.draw(c, Glyph.WORK, cx - g / 2f, cy - g / 2f, g, p, 2.2f, new Path());
        return out;
    }

    /**
     * The picture of a shortcut with the icon of the app it came from, small, at its corner: a
     * page saved from a browser is told from an app, and from the same page of another browser.
     */
    private static Bitmap from(Bitmap picture, Bitmap host) {
        int size = picture.getWidth();
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(picture, 0, 0, p);
        float side = size * 0.38f;
        float edge = size * 0.025f;
        RectF at = new RectF(size - side, size - side, size, size);
        // A rim of the home's dark, so the small icon keeps its outline on any picture.
        p.setColor(0x66000000);
        c.drawRoundRect(new RectF(at.left - edge, at.top - edge, at.right, at.bottom), side * 0.22f, side * 0.22f, p);
        p.setColor(0xFFFFFFFF);
        c.drawBitmap(host, null, at, p);
        return out;
    }

    /** The blue of the work mark. */
    public static final int WORK = 0xFF1A73E8;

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
