/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The places inside an app that it offers from its icon ("New incognito tab", a conversation),
 * for the icon's menu. The system tells them to the home app only.
 */
public final class AppShortcuts {
    private AppShortcuts() {}

    /** More than these would push the icon's own actions out of the menu. */
    public static final int MOST = 4;

    /** Those of one app in the order Android asks for: the fixed ones first, then the ones that change. */
    public static List<ShortcutInfo> of(AppModel model, AppInfo app) {
        ArrayList<ShortcutInfo> out = new ArrayList<>();
        if (app.shortcut != null || app.paused || app.arriving) return out;
        try {
            LauncherApps la = model.launcherApps();
            if (!la.hasShortcutHostPermission()) return out;
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setPackage(app.pkg);
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                    | LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC);
            List<ShortcutInfo> found = la.getShortcuts(q, app.user);
            if (found == null) return out;
            for (ShortcutInfo s : found) {
                if (!s.isEnabled() || TextUtils.isEmpty(label(s))) continue;
                // An app with two icons keeps the shortcuts of each to itself.
                if (s.getActivity() != null && !s.getActivity().equals(app.component)) continue;
                out.add(s);
            }
        } catch (RuntimeException e) {
            // Not the home app, or the profile is locked: the menu is the icon's own.
            return out;
        }
        Collections.sort(out, (a, b) -> {
            if (a.isDeclaredInManifest() != b.isDeclaredInManifest()) return a.isDeclaredInManifest() ? -1 : 1;
            return Integer.compare(a.getRank(), b.getRank());
        });
        while (out.size() > MOST) out.remove(out.size() - 1);
        return out;
    }

    public static CharSequence label(ShortcutInfo s) {
        CharSequence name = s.getShortLabel();
        return TextUtils.isEmpty(name) ? s.getLongLabel() : name;
    }

    public static Bitmap icon(AppModel model, ShortcutInfo s, int size) {
        try {
            Drawable d = model.launcherApps().getShortcutIconDrawable(s, DisplayMetrics.DENSITY_XXHIGH);
            return d == null ? null : AppModel.render(d, size);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
