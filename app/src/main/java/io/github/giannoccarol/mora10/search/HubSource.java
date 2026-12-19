/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.hub.Accounts;
import io.github.giannoccarol.mora10.hub.HubItem;
import io.github.giannoccarol.mora10.hub.HubStore;

import java.util.ArrayList;
import java.util.List;

/** The Hub: its rows and every message it keeps. An entry found by a message shows that message's line. */
final class HubSource extends Source {
    @Override
    int kind() {
        return SearchEngine.HUB;
    }

    @Override
    boolean slow() {
        return true;
    }

    @Override
    void find(Context c, Query q, List<SearchEngine.Result> out) {
        if (q.folded.length() < 2) return;
        HubStore store = App.get().hub();
        ArrayList<HubItem> rows = new ArrayList<>(store.items());
        int n = 0;
        for (HubStore.Found f : store.searchNow(q.folded, rows)) {
            HubItem it = f.item;
            if (it.later > 0) continue;
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.HUB;
            r.title = TextUtils.isEmpty(it.title) ? Accounts.label(c, it.pkg) : it.title;
            r.subtitle = f.line == null ? it.text : f.line;
            r.icon = Accounts.icon(c, it.pkg);
            r.hubItem = it;
            r.hubTime = f.time;
            // A name that answers is worth more than a word somewhere in a message.
            int name = Match.score(AppInfo.fold(r.title), q);
            r.score = name > 0 ? name - 4 : Match.INSIDE - 12;
            r.key = "hub:" + it.pkg + "|" + it.title;
            out.add(r);
            if (++n >= 8) break;
        }
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_hub_ex, R.string.help_hub, Glyph.HUB));
    }
}
