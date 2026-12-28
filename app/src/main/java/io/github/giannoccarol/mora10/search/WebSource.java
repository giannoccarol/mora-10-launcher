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
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The last line: what was typed, handed to a web search. Which one is the user's choice: the
 * phone's own (whatever app answers a web search) or one of a few by name. A keyword in front
 * sends the words somewhere in particular ("w rome" to Wikipedia, "yt" to YouTube), and the user
 * can add keywords. The launcher itself never goes on the network: it opens the address. The apps
 * chosen to take a search ({@link AppSearch}) have their lines here too.
 */
final class WebSource extends Source {
    /** Name and address, with %s where the words go. The first is the phone's own search. */
    static final String[][] ENGINES = {
            {"", ""},
            {"DuckDuckGo", "https://duckduckgo.com/?q=%s"},
            {"Google", "https://www.google.com/search?q=%s"},
            {"Bing", "https://www.bing.com/search?q=%s"},
            {"Brave", "https://search.brave.com/search?q=%s"},
            {"Startpage", "https://www.startpage.com/do/search?q=%s"},
            {"Ecosia", "https://www.ecosia.org/search?q=%s"},
    };

    /** What the web search counts for among the lines of its card: the apps chosen stand around it. */
    static final int SCORE = 50;

    /** A keyword: the word, what it is called, the address. */
    static final class Keyword {
        String word;
        String name;
        String url;
        boolean own;
    }

    @Override
    int kind() {
        return SearchEngine.WEB;
    }

    @Override
    void find(Context c, Query q, List<SearchEngine.Result> out) {
        out.add(of(c, q.text));
        AppSearch.find(c, q.text, out);
    }

    static SearchEngine.Result of(Context c, String words) {
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.WEB;
        r.title = c.getString(R.string.act_web, words);
        r.glyph = Glyph.GLOBE;
        int engine = Prefs.get(c).getInt(Prefs.SEARCH_ENGINE, 0);
        Intent i = null;
        if (engine > 0 && engine < ENGINES.length) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse(ENGINES[engine][1].replace("%s", Uri.encode(words))));
            r.subtitle = ENGINES[engine][0];
        } else {
            i = new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, words);
            if (i.resolveActivity(c.getPackageManager()) == null) {
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(ENGINES[1][1].replace("%s", Uri.encode(words))));
            }
        }
        r.intent = i;
        r.score = SCORE;
        return r;
    }

    /** The keywords that come with the launcher, then the user's own. */
    static List<Keyword> keywords(Context c) {
        ArrayList<Keyword> out = new ArrayList<>();
        String lang = Locale.getDefault().getLanguage();
        if (lang.isEmpty()) lang = "en";
        String[][] built = {
                {"w", "Wikipedia", "https://" + lang + ".wikipedia.org/wiki/Special:Search?search=%s"},
                {"yt", "YouTube", "https://www.youtube.com/results?search_query=%s"},
                {"maps", "Maps", "geo:0,0?q=%s"},
                {"play", "Play Store", "market://search?q=%s"},
                {"gh", "GitHub", "https://github.com/search?q=%s"},
                {"osm", "OpenStreetMap", "https://www.openstreetmap.org/search?query=%s"},
        };
        for (String[] b : built) {
            Keyword k = new Keyword();
            k.word = b[0];
            k.name = b[1];
            k.url = b[2];
            out.add(k);
        }
        String own = Prefs.get(c).getString(Prefs.SEARCH_KEYWORDS, "");
        for (String line : own.split("\n")) {
            String[] parts = line.trim().split("\\s+", 2);
            if (parts.length < 2 || !parts[1].contains("%s")) continue;
            Keyword k = new Keyword();
            k.word = parts[0].toLowerCase(Locale.ROOT);
            k.url = parts[1];
            Uri u = Uri.parse(parts[1].replace("%s", ""));
            k.name = u.getHost() == null ? k.word : u.getHost().replaceFirst("^www\\.", "");
            k.own = true;
            // A word of the user's own takes the place of one that came with the launcher.
            for (int i = out.size() - 1; i >= 0; i--) if (out.get(i).word.equals(k.word)) out.remove(i);
            out.add(k);
        }
        return out;
    }

    /** Whether the user made this word a keyword. */
    static boolean own(Context c, String word) {
        for (Keyword k : keywords(c)) if (k.own && k.word.equals(word)) return true;
        return false;
    }

    /** The result for a keyword and the words after it, or null when the first word is not a keyword. */
    static SearchEngine.Result keyword(Context c, String word, String rest) {
        for (Keyword k : keywords(c)) {
            if (!k.word.equals(word)) continue;
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.ACTION;
            r.title = k.name + ": " + rest;
            r.glyph = Glyph.GLOBE;
            r.intent = new Intent(Intent.ACTION_VIEW, Uri.parse(k.url.replace("%s", Uri.encode(rest))));
            r.score = 200;
            return r;
        }
        return null;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_web_ex, R.string.help_web, Glyph.GLOBE));
        out.add(helpLine(c, R.string.help_keyword_ex, R.string.help_keyword, Glyph.GLOBE));
        AppSearch.help(c, out);
    }
}
