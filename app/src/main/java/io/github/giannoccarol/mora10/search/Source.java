/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;

import java.util.List;

/**
 * One place the search looks in: the apps, the contacts, the Hub, what can be done by typing it.
 * A source adds what it finds, each result with a score that says how well it answers, and says
 * in a line or two what it is for, which the search shows when asked with "?".
 */
abstract class Source {
    /** The kind of its results, which is also the scope they belong to. */
    abstract int kind();

    /** True for a source that reads a database or another app: it answers after the quick ones. */
    boolean slow() {
        return false;
    }

    /** Whether the source has anything to say in this scope. */
    boolean in(int scope) {
        return scope == SearchEngine.ALL || scope == kind();
    }

    /** Worker thread. */
    abstract void find(Context c, Query q, List<SearchEngine.Result> out);

    /** Lines for the help: an example to type as the title, what it does under it. */
    void help(Context c, List<SearchEngine.Result> out) {}

    static SearchEngine.Result helpLine(Context c, int example, int what, String glyph) {
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.HELP;
        r.title = c.getString(example);
        r.subtitle = c.getString(what);
        r.glyph = glyph;
        r.fill = r.title;
        return r;
    }
}
