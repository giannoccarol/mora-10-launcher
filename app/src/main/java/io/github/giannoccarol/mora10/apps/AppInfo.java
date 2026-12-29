/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.os.UserHandle;

/**
 * One launchable activity. An app of a work profile is another entry than the same app of the
 * user's own profile: it has its own place on the home, its own frame and its own unread count.
 *
 * Or one shortcut that an app asked the home to keep: a page saved from a browser, a web app.
 * It has a place on the home like an app, and opens inside the app it came from.
 */
public final class AppInfo {
    /** The activity; for a shortcut, the activity of its app that it goes with. */
    public final ComponentName component;
    /** For a shortcut, its id in the app that made it; null for an app. */
    public final String shortcut;
    /** Stable identifier used in the saved layout. */
    public final String key;
    public final String pkg;
    /** The profile the app is in: the launcher's own, or a work profile beside it. */
    public final UserHandle user;
    /** That profile's serial number, which is what the Hub records with a notification. */
    public final long serial;
    /** True for an app of another profile than the launcher's own. */
    public final boolean work;
    /** The package in its profile: what tells the two copies of an app apart outside the layout. */
    public final String owner;
    /** Its profile is paused: the app is shown, and asks to turn the profile on before it opens. */
    public boolean paused;
    public final String label;
    /** Lower-case label without accents, for sorting and search. */
    public final String folded;
    public final boolean system;
    public Bitmap icon;
    /** What its icon was drawn from when one was chosen for it alone ({@link IconPicks}), else null. */
    String drawnFrom;
    /** Not there yet: it is being installed, and keeps the place it will have. */
    public final boolean arriving;
    /** A dark colour taken from the icon, used behind Active Frames that have no screenshot. */
    public int tint = 0xFF202020;

    AppInfo(ComponentName component, String label, boolean system, UserHandle user, long serial, boolean work) {
        this.component = component;
        this.shortcut = null;
        this.pkg = component.getPackageName();
        this.user = user;
        this.serial = serial;
        this.work = work;
        // The launcher's own profile keeps the names it always had, so nothing saved changes.
        this.key = work ? component.flattenToShortString() + "#" + serial : component.flattenToShortString();
        this.owner = owner(pkg, serial, work);
        this.label = label;
        this.folded = fold(label);
        this.system = system;
        this.arriving = false;
    }

    /** An app that is being installed: see {@link Installs}. */
    AppInfo(String pkg, String label, UserHandle user, long serial, boolean work) {
        this.component = new ComponentName(pkg, "");
        this.shortcut = null;
        this.pkg = pkg;
        this.user = user;
        this.serial = serial;
        this.work = work;
        this.owner = owner(pkg, serial, work);
        this.key = ARRIVING + owner;
        this.label = label;
        this.folded = fold(label);
        this.system = true;
        this.arriving = true;
    }

    /** What the key of an app that is being installed begins with, before its {@link #owner}. */
    static final String ARRIVING = "install:";

    /** A shortcut kept on the home: see the class comment. */
    AppInfo(String pkg, String id, ComponentName activity, String label, UserHandle user, long serial, boolean work) {
        this.component = activity != null ? activity : new ComponentName(pkg, "");
        this.shortcut = id;
        this.pkg = pkg;
        this.user = user;
        this.serial = serial;
        this.work = work;
        this.key = shortcutKey(pkg, id, serial, work);
        this.owner = owner(pkg, serial, work);
        this.label = label;
        this.folded = fold(label);
        this.system = false;
        this.arriving = false;
    }

    /** The name a shortcut has in the saved layout. */
    static String shortcutKey(String pkg, String id, long serial, boolean work) {
        return "shortcut:" + pkg + "/" + id + (work ? "#" + serial : "");
    }

    /** The name of a package in a profile: the package alone for the launcher's own profile. */
    public static String owner(String pkg, long serial, boolean work) {
        return work ? pkg + "#" + serial : pkg;
    }

    public static String fold(String s) {
        return io.github.giannoccarol.mora10.search.Letters.fold(s);
    }
}
