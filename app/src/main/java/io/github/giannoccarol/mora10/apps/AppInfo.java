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
 */
public final class AppInfo {
    public final ComponentName component;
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
    /** A dark colour taken from the icon, used behind Active Frames that have no screenshot. */
    public int tint = 0xFF202020;

    AppInfo(ComponentName component, String label, boolean system, UserHandle user, long serial, boolean work) {
        this.component = component;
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
    }

    /** The name of a package in a profile: the package alone for the launcher's own profile. */
    public static String owner(String pkg, long serial, boolean work) {
        return work ? pkg + "#" + serial : pkg;
    }

    public static String fold(String s) {
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) b.append(Character.toLowerCase(c));
        }
        return b.toString().trim();
    }
}
