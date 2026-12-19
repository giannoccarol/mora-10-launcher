/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.SystemClock;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.apps.AppInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * The apps the user chose to hand a search to: an assistant, a dictionary, a shop. Each has a line
 * among the results, next to the web search, and its name typed first sends the words straight
 * there ("gemini how tall is everest"). The words reach an app the way the app itself says it
 * takes them: as a web search, as a search of its own, as text shared with it, or as text picked
 * out for it. The launcher only starts the app with the words; what the app does with them, on
 * the network or not, is the app's.
 */
public final class AppSearch {
    private AppSearch() {}

    /** The ways an app can take words, the most fitting first. */
    private static final String[] WAYS = {Intent.ACTION_WEB_SEARCH, Intent.ACTION_SEARCH, Intent.ACTION_SEND,
            Intent.ACTION_PROCESS_TEXT};

    /** How long the way into an app is remembered: an update of the app may change it. */
    private static final long KEEP = 30000;

    /** For each app asked about: the way in and the activity that takes it, or nothing; and when it was asked. */
    private static final HashMap<String, String[]> known = new HashMap<>();
    private static final HashMap<String, Long> knownAt = new HashMap<>();

    private static Intent ask(String way, String words) {
        Intent i = new Intent(way);
        if (Intent.ACTION_SEND.equals(way)) {
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, words);
        } else if (Intent.ACTION_PROCESS_TEXT.equals(way)) {
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_PROCESS_TEXT, words);
            i.putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true);
        } else {
            i.putExtra(SearchManager.QUERY, words);
        }
        return i;
    }

    /** Only what another app may start, without a permission the launcher does not have. */
    private static boolean open(Context c, ResolveInfo ri) {
        ActivityInfo ai = ri.activityInfo;
        return ai != null && ai.exported && (ai.permission == null
                || c.checkSelfPermission(ai.permission) == PackageManager.PERMISSION_GRANTED);
    }

    /** The way into an app and the activity that takes it, or null when it takes no words. */
    private static String[] wayInto(Context c, String pkg) {
        long now = SystemClock.elapsedRealtime();
        synchronized (known) {
            Long at = knownAt.get(pkg);
            if (at != null && now - at < KEEP) return known.get(pkg);
        }
        String[] found = null;
        PackageManager pm = c.getPackageManager();
        for (String way : WAYS) {
            List<ResolveInfo> takers;
            try {
                takers = pm.queryIntentActivities(ask(way, "").setPackage(pkg), 0);
            } catch (RuntimeException e) {
                continue;
            }
            for (ResolveInfo ri : takers) {
                if (!open(c, ri)) continue;
                found = new String[] {way, ri.activityInfo.name};
                break;
            }
            if (found != null) break;
        }
        synchronized (known) {
            known.put(pkg, found);
            knownAt.put(pkg, now);
        }
        return found;
    }

    /** What starts an app with these words, or null when the app is gone or takes none. */
    static Intent intent(Context c, String pkg, String words) {
        String[] way = wayInto(c, pkg);
        if (way == null) return null;
        // Asked a second time, an app must get the new words and not just come back to the front as
        // it was: that is what a plain start does when the app's task began with the same request.
        return ask(way[0], words).setComponent(new ComponentName(pkg, way[1]))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }

    /** The apps chosen, in the order they are listed. */
    static List<String> chosen(Context c) {
        ArrayList<String> out = new ArrayList<>();
        for (String line : Prefs.get(c).getString(Prefs.SEARCH_APPS, "").split("\n")) {
            if (!line.trim().isEmpty()) out.add(line.trim());
        }
        return out;
    }

    public static int count(Context c) {
        return chosen(c).size();
    }

    /** A line for each app chosen: before the web search when the user wants them first, else after it. */
    static void find(Context c, String words, List<SearchEngine.Result> out) {
        boolean first = Prefs.bool(c, Prefs.SEARCH_APPS_FIRST, false);
        int n = 0;
        for (String pkg : chosen(c)) {
            SearchEngine.Result r = line(c, pkg, words);
            if (r == null) continue;
            r.type = SearchEngine.WEB;
            r.score = (first ? WebSource.SCORE + 40 : WebSource.SCORE - 1) - n++;
            out.add(r);
        }
    }

    /** The result for an app's name and the words after it, or null when the first word names none of them. */
    static SearchEngine.Result named(Context c, String word, String rest) {
        String best = null;
        for (String pkg : chosen(c)) {
            AppInfo a = App.get().apps().forPackage(pkg);
            if (a == null) continue;
            // The whole name wins over one word of a longer name ("google" and "google translate").
            if (a.folded.replace(" ", "").equals(word)) {
                best = pkg;
                break;
            }
            if (best != null || word.length() < 3) continue;
            for (String part : a.folded.split("\\s+")) if (part.equals(word)) best = pkg;
        }
        if (best == null) return null;
        SearchEngine.Result r = line(c, best, rest);
        if (r == null) return null;
        r.type = SearchEngine.ACTION;
        r.score = 200;
        return r;
    }

    private static SearchEngine.Result line(Context c, String pkg, String words) {
        AppInfo a = App.get().apps().forPackage(pkg);
        Intent i = a == null ? null : intent(c, pkg, words);
        if (i == null) return null;
        SearchEngine.Result r = new SearchEngine.Result();
        r.title = a.label + ": " + words;
        r.icon = a.icon;
        r.glyph = Glyph.SEARCH;
        r.intent = i;
        return r;
    }

    /** A line of the help, when an app is chosen: its name and a question to try. */
    static void help(Context c, List<SearchEngine.Result> out) {
        for (String pkg : chosen(c)) {
            AppInfo a = App.get().apps().forPackage(pkg);
            if (a == null || wayInto(c, pkg) == null) continue;
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.HELP;
            r.title = a.folded.split("\\s+")[0] + " " + c.getString(R.string.help_inapp_words);
            r.subtitle = c.getString(R.string.help_inapp);
            r.glyph = Glyph.SEARCH;
            r.fill = r.title;
            out.add(r);
            return;
        }
    }

    /** The apps on the phone that take words in one of the ways, as the home lists them. */
    private static List<AppInfo> able(Context c) {
        HashSet<String> takers = new HashSet<>();
        PackageManager pm = c.getPackageManager();
        for (String way : WAYS) {
            try {
                for (ResolveInfo ri : pm.queryIntentActivities(ask(way, ""), 0)) {
                    if (open(c, ri)) takers.add(ri.activityInfo.packageName);
                }
            } catch (RuntimeException ignored) {
                // The package manager would not say: the other ways are still asked.
            }
        }
        ArrayList<AppInfo> out = new ArrayList<>();
        HashSet<String> listed = new HashSet<>();
        for (AppInfo a : App.get().apps().all()) {
            // The user's own copy of an app only: one in the work profile cannot be started from here.
            if (a.shortcut != null || a.work || a.pkg.equals(c.getPackageName())) continue;
            if (takers.contains(a.pkg) && listed.add(a.pkg)) out.add(a);
        }
        return out;
    }

    /** Chooses the apps, and whether their lines stand before the web search. */
    public static void choose(final Activity a, final Runnable changed) {
        final List<String> picked = chosen(a);
        final boolean[] first = {Prefs.bool(a, Prefs.SEARCH_APPS_FIRST, false)};
        Sheet s = new Sheet(a, a.getString(R.string.set_search_apps));
        s.note(a.getString(R.string.set_search_apps_note));
        s.toggle(null, a.getString(R.string.set_search_apps_first), first[0], on -> first[0] = on);
        s.section(a.getString(R.string.set_search_apps_which));
        List<AppInfo> able = able(a);
        // An app chosen before and gone since leaves the list when the panel closes.
        final HashSet<String> there = new HashSet<>();
        for (final AppInfo app : able) {
            there.add(app.pkg);
            s.toggle(app.icon, app.label, picked.contains(app.pkg), on -> {
                picked.remove(app.pkg);
                if (on) picked.add(app.pkg);
            });
        }
        s.key(a.getString(R.string.done), true, false, null);
        s.onClosed(() -> {
            picked.retainAll(there);
            Prefs.put(a, Prefs.SEARCH_APPS, TextUtils.join("\n", picked));
            Prefs.put(a, Prefs.SEARCH_APPS_FIRST, first[0]);
            if (changed != null) changed.run();
        });
        s.show();
    }
}
