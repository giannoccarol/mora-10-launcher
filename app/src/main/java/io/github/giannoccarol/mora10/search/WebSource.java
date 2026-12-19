/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;

import java.util.List;

/** The last line: what was typed, handed to the web search. */
final class WebSource extends Source {
    @Override
    int kind() {
        return SearchEngine.WEB;
    }

    @Override
    void find(Context c, Query q, List<SearchEngine.Result> out) {
        out.add(of(c, q.text));
    }

    static SearchEngine.Result of(Context c, String words) {
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.WEB;
        r.title = c.getString(R.string.act_web, words);
        r.glyph = Glyph.GLOBE;
        Intent i = new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, words);
        if (i.resolveActivity(c.getPackageManager()) == null) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(words)));
        }
        r.intent = i;
        r.score = 1;
        return r;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_web_ex, R.string.help_web, Glyph.GLOBE));
    }
}
