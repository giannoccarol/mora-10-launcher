/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.apps.AppInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which apps write to the Hub: every app with a switch, those that have written to it first.
 * Reached from the Hub's settings and from the Hub's own menu.
 */
public final class HubApps {
    private HubApps() {}

    public static void show(final Context c, final HubStore store, final Runnable changed) {
        final Set<String> before = new HashSet<>(store.hiddenPackages());
        final Set<String> off = new HashSet<>(before);

        // What has written so far. An app removed since then has no icon and only its package for a name.
        HashSet<String> wrote = new HashSet<>(before);
        for (HubItem it : store.items()) wrote.add(it.pkg);
        for (Diag.Entry e : Diag.all(c)) if (Accounts.icon(c, e.pkg) != null) wrote.add(e.pkg);
        List<String> first = new ArrayList<>(wrote);
        Collections.sort(first, (a, b) -> Accounts.label(c, a).compareToIgnoreCase(Accounts.label(c, b)));

        // The rest of what is installed: an app can be turned off before it says anything.
        List<String> others = new ArrayList<>();
        HashSet<String> listed = new HashSet<>(wrote);
        listed.add(c.getPackageName());
        for (AppInfo a : App.get().apps().all()) {
            if (a.shortcut == null && listed.add(a.pkg)) others.add(a.pkg);
        }

        Sheet s = new Sheet(c, c.getString(R.string.hub_apps));
        s.note(c.getString(R.string.hub_apps_note));
        if (!first.isEmpty() && !others.isEmpty()) s.section(c.getString(R.string.hub_apps_wrote));
        for (String pkg : first) add(c, s, pkg, off);
        if (!first.isEmpty() && !others.isEmpty()) s.section(c.getString(R.string.hub_apps_others));
        for (String pkg : others) add(c, s, pkg, off);
        s.key(c.getString(R.string.hub_done), true, false, null);
        // Only as the panel goes: turning an app off drops what it wrote, and a switch touched by
        // mistake and put back must cost nothing.
        final Runnable apply = () -> {
            HashSet<String> all = new HashSet<>(before);
            all.addAll(off);
            for (String pkg : all) {
                if (before.contains(pkg) != off.contains(pkg)) store.setHidden(pkg, off.contains(pkg));
            }
            before.clear();
            before.addAll(off);
        };
        s.onClosed(() -> {
            apply.run();
            if (changed != null) changed.run();
        });
        s.show();
        // Left with the Home key, the panel stays open behind and is never closed.
        s.getWindow().getDecorView().getViewTreeObserver().addOnWindowFocusChangeListener(focused -> {
            if (!focused) apply.run();
        });
    }

    private static void add(Context c, Sheet s, final String pkg, final Set<String> off) {
        s.toggle(Accounts.icon(c, pkg), Accounts.label(c, pkg), !off.contains(pkg), on -> {
            if (on) off.remove(pkg);
            else off.add(pkg);
        });
    }
}
