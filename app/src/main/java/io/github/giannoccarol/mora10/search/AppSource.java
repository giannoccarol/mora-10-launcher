/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The apps that can be opened, by name. */
final class AppSource extends Source {
    @Override
    int kind() {
        return SearchEngine.APP;
    }

    @Override
    void find(Context c, Query q, List<SearchEngine.Result> out) {
        boolean showHidden = Prefs.bool(c, Prefs.SEARCH_HIDDEN, true);
        Set<String> hidden = Prefs.get(c).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>());
        for (AppInfo a : App.get().apps().all()) {
            if (!showHidden && hidden.contains(a.key)) continue;
            int score = Match.score(a.folded, q);
            if (score == 0) continue;
            out.add(of(c, a, score, q));
        }
    }

    static SearchEngine.Result of(Context c, AppInfo a, int score, Query q) {
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.APP;
        r.title = a.label;
        r.icon = a.icon;
        r.app = a;
        r.score = score;
        r.key = "app:" + a.key;
        if (q != null && a.folded.length() == a.label.length()) {
            r.markAt = Match.at(a.folded, q);
            r.markLen = q.folded.length();
        }
        if (a.shortcut != null) {
            // The line under it says which app it opens in.
            AppInfo host = App.get().apps().hostOf(a);
            r.subtitle = host != null ? c.getString(R.string.shortcut_of, host.label) : c.getString(R.string.shortcut_plain);
            return r;
        }
        if (a.work) {
            // The same name as the user's own copy: the line under it says which one this is.
            r.subtitle = c.getString(a.paused ? R.string.work_paused_short : R.string.work_profile);
            return r;
        }
        r.more(Glyph.INFO, c.getString(R.string.menu_app_info),
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.pkg, null)));
        if (!a.system) {
            r.more(Glyph.TRASH, c.getString(R.string.menu_uninstall),
                    new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", a.pkg, null)));
        }
        return r;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_app_ex, R.string.help_app, Glyph.FRAMES));
    }
}
