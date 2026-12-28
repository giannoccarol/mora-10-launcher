/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * What is being installed or updated right now, as the system tells the home app: how far each
 * package has come, and an entry for an app that is not there yet. A session its installer has
 * left lying is not shown, only one that is at work. Nothing here is saved, but the place such an
 * entry has on the home is, and the app takes it when it arrives ({@link Layout#reconcile}).
 * Main thread only.
 */
final class Installs {
    interface Watcher {
        /** An app that was not there is on its way, or will not come after all. */
        void onArrivals();

        /** Something went further. */
        void onProgress();
    }

    /** How long an entry waits for an app that was installed: one without an icon never comes. */
    private static final long WAIT = 12_000;

    private static final class One {
        String owner;
        float progress;
        boolean active;
        /** Installed: the list of apps is about to have it. */
        boolean done;
        /** The entry of an app that is not installed yet; null for an update. */
        AppInfo entry;
        /** Opens what the installer has to say about it. */
        Intent details;
    }

    private final Context context;
    private final AppModel model;
    private final Watcher watcher;
    /** By session. */
    private final HashMap<Integer, One> all = new HashMap<>();
    private boolean watching;

    Installs(Context context, AppModel model, Watcher watcher) {
        this.context = context;
        this.model = model;
        this.watcher = watcher;
    }

    /** The list of apps was read: asks to be told, once, and looks at what is under way. */
    void refresh() {
        if (!watching) {
            try {
                model.launcherApps().registerPackageInstallerSessionCallback(App.MAIN::post, new Told());
                watching = true;
            } catch (RuntimeException e) {
                // Not for this app to know: icons appear once their app is there.
                return;
            }
        }
        ArrayList<Integer> over = new ArrayList<>();
        for (HashMap.Entry<Integer, One> e : all.entrySet()) {
            // Arrived: the app has the place now.
            if (e.getValue().done && model.forOwner(e.getValue().owner) != null) over.add(e.getKey());
        }
        for (Integer id : over) all.remove(id);
        for (PackageInstaller.SessionInfo s : sessions()) if (s.isActive()) take(s);
    }

    private final class Told extends PackageInstaller.SessionCallback {
        @Override
        public void onCreated(int id) {
            look(id);
        }

        @Override
        public void onBadgingChanged(int id) {
            // The name and the picture often come a moment after the session.
            look(id);
        }

        @Override
        public void onActiveChanged(int id, boolean active) {
            One one = all.get(id);
            if (one == null) {
                if (active) look(id);
                return;
            }
            one.active = active;
            watcher.onProgress();
        }

        @Override
        public void onProgressChanged(int id, float progress) {
            One one = all.get(id);
            if (one == null) {
                look(id);
                return;
            }
            one.progress = progress;
            watcher.onProgress();
        }

        @Override
        public void onFinished(final int id, boolean success) {
            One one = all.get(id);
            if (one == null) return;
            if (success && one.entry != null && model.forOwner(one.owner) == null) {
                one.done = true;
                App.MAIN.postDelayed(() -> {
                    if (all.remove(id) != null) watcher.onArrivals();
                }, WAIT);
            } else {
                all.remove(id);
                if (one.entry != null) watcher.onArrivals();
            }
            watcher.onProgress();
        }
    }

    private List<PackageInstaller.SessionInfo> sessions() {
        try {
            List<PackageInstaller.SessionInfo> list = model.launcherApps().getAllPackageInstallerSessions();
            return list == null ? new ArrayList<>() : list;
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    private void look(int id) {
        // Until the apps are known there is no telling a new one from an update.
        if (!model.isLoaded()) return;
        for (PackageInstaller.SessionInfo s : sessions()) if (s.getSessionId() == id) take(s);
    }

    private void take(PackageInstaller.SessionInfo s) {
        String pkg = s.getAppPackageName();
        if (TextUtils.isEmpty(pkg) || pkg.equals(context.getPackageName())) return;
        One one = all.get(s.getSessionId());
        if (one == null && !s.isActive()) return;
        UserHandle user = s.getUser();
        boolean work = !Process.myUserHandle().equals(user);
        long serial = ((UserManager) context.getSystemService(Context.USER_SERVICE)).getSerialNumberForUser(user);
        boolean fresh = one == null;
        if (fresh) one = new One();
        one.owner = AppInfo.owner(pkg, serial, work);
        one.progress = s.getProgress();
        one.active = s.isActive();
        boolean changed = false;
        if (one.entry == null && !one.done && model.forOwner(one.owner) == null) {
            // Not there yet. Without a name there is nothing to show: a part of the system, or an
            // installer that will say it in a moment. What the phone's maker or an administrator
            // puts in is not something the user is waiting for.
            CharSequence name = s.getAppLabel();
            int why = s.getInstallReason();
            if (TextUtils.isEmpty(name) || why == PackageManager.INSTALL_REASON_POLICY
                    || why == PackageManager.INSTALL_REASON_DEVICE_SETUP) {
                return;
            }
            one.entry = new AppInfo(pkg, name.toString(), user, serial, work);
            one.entry.icon = picture(s);
            changed = true;
        } else if (one.entry != null && s.getAppIcon() != null) {
            one.entry.icon = picture(s);
            changed = true;
        }
        if (one.details == null) one.details = s.createDetailsIntent();
        if (fresh) all.put(s.getSessionId(), one);
        if (changed) watcher.onArrivals();
        watcher.onProgress();
    }

    private Bitmap picture(PackageInstaller.SessionInfo s) {
        Bitmap given = s.getAppIcon();
        Drawable d = given != null ? new BitmapDrawable(context.getResources(), given)
                : context.getPackageManager().getDefaultActivityIcon();
        return AppModel.render(d, AppModel.iconSize());
    }

    /** The apps that are not there yet. */
    List<AppInfo> arrivals() {
        ArrayList<AppInfo> out = new ArrayList<>();
        for (One one : all.values()) {
            if (one.entry == null || model.forOwner(one.owner) != null) continue;
            boolean twice = false;
            for (AppInfo a : out) twice |= a.key.equals(one.entry.key);
            if (!twice) out.add(one.entry);
        }
        return out;
    }

    AppInfo entry(String key) {
        if (all.isEmpty() || !key.startsWith(AppInfo.ARRIVING)) return null;
        for (One one : all.values()) if (one.entry != null && one.entry.key.equals(key)) return one.entry;
        return null;
    }

    /** How far the installing or updating of a package has come, 0 to 1; -1 when nothing is under way. */
    float progress(String owner) {
        float most = -1f;
        for (One one : all.values()) {
            if (!one.owner.equals(owner)) continue;
            boolean there = model.forOwner(owner) != null;
            // An update that waits its turn is nothing to look at; an app that is not there is.
            if (there && (one.done || !one.active)) continue;
            most = Math.max(most, one.done ? 1f : Math.max(0f, Math.min(1f, one.progress)));
        }
        return most;
    }

    /** What the installer shows about an app that is on its way, or null. */
    Intent details(String owner) {
        for (One one : all.values()) if (one.owner.equals(owner) && one.details != null) return one.details;
        return null;
    }
}
