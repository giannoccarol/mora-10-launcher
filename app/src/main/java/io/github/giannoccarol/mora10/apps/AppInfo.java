/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.ComponentName;
import android.graphics.Bitmap;

/** One launchable activity. */
public final class AppInfo {
    public final ComponentName component;
    /** Stable identifier used in the saved layout. */
    public final String key;
    public final String pkg;
    public final String label;
    /** Lower-case label without accents, for sorting and search. */
    public final String folded;
    public final boolean system;
    public Bitmap icon;
    /** A dark colour taken from the icon, used behind Active Frames that have no screenshot. */
    public int tint = 0xFF202020;

    AppInfo(ComponentName component, String label, boolean system) {
        this.component = component;
        this.key = component.flattenToShortString();
        this.pkg = component.getPackageName();
        this.label = label;
        this.folded = fold(label);
        this.system = system;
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
