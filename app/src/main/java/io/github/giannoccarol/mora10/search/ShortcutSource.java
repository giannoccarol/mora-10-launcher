/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.os.Process;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.AppModel;

import java.util.ArrayList;
import java.util.List;

/**
 * The shortcuts apps publish: the places inside an app that its icon offers when held ("New
 * incognito tab"), and the conversations of messaging apps. Found by their own name and by the
 * app's with it ("chrome incognito"). Only the home app may read and start them.
 */
final class ShortcutSource extends Source {
    private static final class Entry {
        ShortcutInfo info;
        String label;
        String app;
        String folded;
    }

    private static ArrayList<Entry> cache;
    private static long cachedAt;

    @Override
    int kind() {
        return SearchEngine.APP;
    }

    @Override
    boolean slow() {
        return true;
    }

    @Override
    void find(final Context c, Query q, List<SearchEngine.Result> out) {
        if (q.folded.length() < 2 || !Prefs.bool(c, Prefs.SEARCH_SHORTCUTS, true)) return;
        final LauncherApps la = (LauncherApps) c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        if (la == null || !la.hasShortcutHostPermission()) return;
        int n = 0;
        for (final Entry e : all(c, la)) {
            int score = Math.max(Match.score(AppInfo.fold(e.label), q), Match.score(e.folded, q) - 6);
            if (score <= 0) continue;
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.APP;
            r.title = e.label;
            r.subtitle = e.app;
            // An app by its own name comes before a place inside another.
            r.score = score - 8;
            r.key = "shortcut:" + e.info.getPackage() + "/" + e.info.getId();
            try {
                r.icon = AppModel.render(la.getShortcutIconDrawable(e.info, 0), AppModel.iconSize());
            } catch (RuntimeException ignored) {
                // The app's own icon stands in.
            }
            if (r.icon == null) {
                AppInfo a = App.get().apps().forPackage(e.info.getPackage());
                r.icon = a == null ? null : a.icon;
            }
            if (r.icon == null) r.glyph = Glyph.OPEN;
            r.run = () -> {
                try {
                    if (c instanceof HomeActivity) ((HomeActivity) c).noteExternalLaunch(e.info.getPackage());
                    la.startShortcut(e.info, null, null);
                } catch (RuntimeException ignored) {
                    // The shortcut went away between the search and the touch.
                }
            };
            out.add(r);
            if (++n >= 6) break;
        }
    }

    /** Every shortcut of every app, read once a minute at most. */
    private static synchronized ArrayList<Entry> all(Context c, LauncherApps la) {
        long now = System.currentTimeMillis();
        if (cache != null && now - cachedAt < 60000) return cache;
        ArrayList<Entry> list = new ArrayList<>();
        try {
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                    | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED | LauncherApps.ShortcutQuery.FLAG_MATCH_CACHED);
            List<ShortcutInfo> found = la.getShortcuts(q, Process.myUserHandle());
            if (found != null) {
                for (ShortcutInfo info : found) {
                    // One that is kept on the home is found with the apps (AppSource).
                    if (!info.isEnabled() || info.isPinned()) continue;
                    CharSequence label = !TextUtils.isEmpty(info.getLongLabel()) ? info.getLongLabel() : info.getShortLabel();
                    if (TextUtils.isEmpty(label)) continue;
                    Entry e = new Entry();
                    e.info = info;
                    e.label = label.toString();
                    AppInfo a = App.get().apps().forPackage(info.getPackage());
                    e.app = a == null ? info.getPackage() : a.label;
                    e.folded = AppInfo.fold(e.app + " " + e.label);
                    list.add(e);
                }
            }
        } catch (RuntimeException ignored) {
            // Not the home app any more.
        }
        cache = list;
        cachedAt = now;
        return list;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_shortcut_ex, R.string.help_shortcut, Glyph.OPEN));
    }
}
