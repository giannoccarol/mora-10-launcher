/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.priv.Priv;
import io.github.giannoccarol.mora10.search.History;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the first page of apps holds when it is the page of the most used ones: the apps opened
 * most from the launcher, the ones the user pinned there, and none of those taken off it.
 *
 * <p>An app gains a point each time it is opened from the home, the search, Active Frames or the
 * Hub. A point is worth half as much {@link #HALF} openings later: what is opened these days
 * counts for more than what was opened long ago. Openings are counted, not days, so a phone
 * whose date jumps, or one left in a drawer for a month, keeps its habits.
 *
 * <p>The page does not shuffle: an app takes the place before another only when it is clearly
 * ahead of it, a pinned one keeps the place it was given, and a new one comes in where the one
 * it replaces was not. All of it stays in the launcher's private storage.
 */
public final class Frequent {
    private Frequent() {}

    /** Openings after which a point is worth half. */
    private static final double HALF = 200;
    private static final double GROW = Math.pow(2, 1 / HALF);
    /** What an app must still be worth, in openings made now, to be on the page. */
    private static final double MIN = 0.12;

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("frequent", Context.MODE_PRIVATE);
    }

    public static boolean on(Context c) {
        return Prefs.frequentPage(c);
    }

    private static double weight(SharedPreferences sp) {
        double w = Double.longBitsToDouble(sp.getLong("w", Double.doubleToRawLongBits(1d)));
        return w > 0 && !Double.isInfinite(w) && !Double.isNaN(w) ? w : 1d;
    }

    private static double score(SharedPreferences sp, String key) {
        return Double.longBitsToDouble(sp.getLong("s:" + key, 0L));
    }

    /** An app was opened. Nothing is counted while the page is off. */
    public static void used(Context c, String key) {
        if (key == null || !on(c)) return;
        SharedPreferences sp = sp(c);
        double w = weight(sp);
        double mine = score(sp, key) + w;
        SharedPreferences.Editor e = sp.edit();
        w *= GROW;
        if (w > 1e9) {
            // The numbers are brought back down together: what they are to one another stays.
            for (Map.Entry<String, ?> en : sp.getAll().entrySet()) {
                if (!en.getKey().startsWith("s:") || !(en.getValue() instanceof Long)) continue;
                e.putLong(en.getKey(), Double.doubleToRawLongBits(Double.longBitsToDouble((Long) en.getValue()) / w));
            }
            mine /= w;
            w = 1d;
        }
        e.putLong("s:" + key, Double.doubleToRawLongBits(mine));
        e.putLong("w", Double.doubleToRawLongBits(w));
        e.apply();
    }

    // ---- pinned and taken off ------------------------------------------------------------

    /** The pinned apps and the place each was given, in the order of the places. */
    public static LinkedHashMap<String, Integer> pins(Context c) {
        return pins(sp(c));
    }

    private static LinkedHashMap<String, Integer> pins(SharedPreferences sp) {
        final HashMap<String, Integer> at = new HashMap<>();
        ArrayList<String> keys = new ArrayList<>();
        for (String line : sp.getString("pins", "").split("\n")) {
            int tab = line.indexOf('\t');
            if (tab <= 0 || tab == line.length() - 1) continue;
            try {
                String key = line.substring(tab + 1);
                if (at.put(key, Integer.parseInt(line.substring(0, tab))) == null) keys.add(key);
            } catch (NumberFormatException e) {
                // A line that says nothing.
            }
        }
        // Two with one place stay in the order they were written in.
        Collections.sort(keys, (a, b) -> Integer.compare(at.get(a), at.get(b)));
        LinkedHashMap<String, Integer> out = new LinkedHashMap<>();
        for (String k : keys) out.put(k, at.get(k));
        return out;
    }

    private static void savePins(SharedPreferences.Editor e, Map<String, Integer> pins) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> p : pins.entrySet()) {
            if (b.length() > 0) b.append('\n');
            b.append(p.getValue()).append('\t').append(p.getKey());
        }
        e.putString("pins", b.toString());
    }

    public static boolean pinned(Context c, String key) {
        return pins(c).containsKey(key);
    }

    /** The apps taken off the page: they do not come back by being used. */
    public static Set<String> removed(Context c) {
        return new HashSet<>(sp(c).getStringSet("never", new HashSet<String>()));
    }

    /**
     * Pins an app at a place of the page, counted from 0. One that had been taken off comes back.
     *
     * @return false when the page is already full of pinned apps
     */
    public static boolean pin(Context c, String key, int index, int capacity) {
        SharedPreferences sp = sp(c);
        LinkedHashMap<String, Integer> pins = pins(sp);
        if (!pins.containsKey(key) && pins.size() >= capacity) return false;
        pins.put(key, Math.max(0, index));
        HashSet<String> never = new HashSet<>(sp.getStringSet("never", new HashSet<String>()));
        never.remove(key);
        SharedPreferences.Editor e = sp.edit().putStringSet("never", never);
        savePins(e, pins);
        e.apply();
        return true;
    }

    /** The app is left to its use again: it stays while it is among the most used. */
    public static void unpin(Context c, String key) {
        SharedPreferences sp = sp(c);
        LinkedHashMap<String, Integer> pins = pins(sp);
        if (pins.remove(key) == null) return;
        SharedPreferences.Editor e = sp.edit();
        savePins(e, pins);
        e.apply();
    }

    /** Takes an app off the page for good, pinned or not. */
    public static void remove(Context c, String key) {
        SharedPreferences sp = sp(c);
        LinkedHashMap<String, Integer> pins = pins(sp);
        pins.remove(key);
        HashSet<String> never = new HashSet<>(sp.getStringSet("never", new HashSet<String>()));
        never.add(key);
        SharedPreferences.Editor e = sp.edit().putStringSet("never", never);
        savePins(e, pins);
        e.apply();
    }

    /** An app taken off may be on the page again, when its use brings it there. */
    public static void restore(Context c, String key) {
        SharedPreferences sp = sp(c);
        HashSet<String> never = new HashSet<>(sp.getStringSet("never", new HashSet<String>()));
        if (never.remove(key)) sp.edit().putStringSet("never", never).apply();
    }

    /**
     * The page was arranged by hand and is now in this order: the app that was moved is pinned
     * where it was put, and the ones pinned before are pinned where they are now.
     */
    public static void arranged(Context c, List<String> order, String moved) {
        SharedPreferences sp = sp(c);
        LinkedHashMap<String, Integer> pins = pins(sp);
        if (moved != null) pins.put(moved, 0);
        LinkedHashMap<String, Integer> now = new LinkedHashMap<>();
        for (int i = 0; i < order.size(); i++) {
            if (pins.containsKey(order.get(i))) now.put(order.get(i), i);
        }
        // One that is not on the page just now (its app is hidden, or gone for a while) keeps its place.
        for (Map.Entry<String, Integer> p : pins.entrySet()) {
            if (!now.containsKey(p.getKey())) now.put(p.getKey(), p.getValue());
        }
        SharedPreferences.Editor e = sp.edit().putString("order", TextUtils.join("\n", order));
        savePins(e, now);
        e.apply();
    }

    /** Forgets what was opened and how often. The pinned apps and the ones taken off stay as they are. */
    public static void forget(Context c) {
        SharedPreferences sp = sp(c);
        SharedPreferences.Editor e = sp.edit();
        for (String k : sp.getAll().keySet()) if (k.startsWith("s:")) e.remove(k);
        e.remove("w").remove("order").putBoolean("seeded", true).apply();
    }

    /** What was arranged by hand, for a file the user keeps: not what is opened and how often. */
    public static org.json.JSONObject arrangement(Context c) throws org.json.JSONException {
        SharedPreferences sp = sp(c);
        return new org.json.JSONObject().put("pins", sp.getString("pins", ""))
                .put("never", new org.json.JSONArray(sp.getStringSet("never", new HashSet<String>())));
    }

    /** The same, back from the file. What the page has learned stays. */
    public static void arrange(Context c, org.json.JSONObject saved) {
        if (saved == null) return;
        HashSet<String> never = new HashSet<>();
        org.json.JSONArray a = saved.optJSONArray("never");
        for (int i = 0; a != null && i < a.length(); i++) never.add(a.optString(i));
        sp(c).edit().putString("pins", saved.optString("pins", "")).putStringSet("never", never).apply();
    }

    // ---- the page ------------------------------------------------------------------------

    private static boolean usable(AppModel model, Set<String> hidden, String key) {
        return model.get(key) != null && !hidden.contains(key);
    }

    /**
     * The apps of the page, in the order they are shown in: at most as many as a page holds.
     * The order is remembered, so the next time little moves.
     */
    public static ArrayList<String> page(Context c, final AppModel model, Set<String> hidden, int capacity) {
        SharedPreferences sp = sp(c);
        double w = weight(sp);
        Set<String> never = sp.getStringSet("never", new HashSet<String>());
        ArrayList<String> pinKeys = new ArrayList<>();
        ArrayList<Integer> pinAt = new ArrayList<>();
        for (Map.Entry<String, Integer> p : pins(sp).entrySet()) {
            if (pinKeys.size() >= capacity || !usable(model, hidden, p.getKey())) continue;
            pinKeys.add(p.getKey());
            pinAt.add(p.getValue());
        }
        final HashMap<String, Double> worth = new HashMap<>();
        ArrayList<String> best = new ArrayList<>();
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (!e.getKey().startsWith("s:") || !(e.getValue() instanceof Long)) continue;
            String key = e.getKey().substring(2);
            if (pinKeys.contains(key) || never.contains(key) || !usable(model, hidden, key)) continue;
            double v = Double.longBitsToDouble((Long) e.getValue()) / w;
            if (v < MIN) continue;
            worth.put(key, v);
            best.add(key);
        }
        Collections.sort(best, (a, b) -> {
            int byWorth = Double.compare(worth.get(b), worth.get(a));
            return byWorth != 0 ? byWorth : model.get(a).folded.compareTo(model.get(b).folded);
        });
        int room = capacity - pinKeys.size();
        while (best.size() > room) best.remove(best.size() - 1);

        // The ones that were there keep their order, the new ones follow; then one goes before
        // another only when it is clearly worth more: two used about as much do not trade places.
        ArrayList<String> ordered = new ArrayList<>();
        String before = sp.getString("order", "");
        for (String k : before.split("\n")) if (best.contains(k) && !ordered.contains(k)) ordered.add(k);
        for (String k : best) if (!ordered.contains(k)) ordered.add(k);
        for (int i = 1; i < ordered.size(); i++) {
            for (int j = i; j > 0 && worth.get(ordered.get(j)) > worth.get(ordered.get(j - 1)) * 1.3 + 0.05; j--) {
                Collections.swap(ordered, j, j - 1);
            }
        }

        int n = pinKeys.size() + ordered.size();
        String[] slot = new String[n];
        for (int i = 0; i < pinKeys.size(); i++) {
            // Its place, or the next free one after it, or the last free one before it.
            int at = Math.min(pinAt.get(i), n - 1);
            int free = at;
            while (free < n && slot[free] != null) free++;
            if (free >= n) {
                free = at;
                while (slot[free] != null) free--;
            }
            slot[free] = pinKeys.get(i);
        }
        int next = 0;
        for (String k : ordered) {
            while (slot[next] != null) next++;
            slot[next] = k;
        }
        ArrayList<String> out = new ArrayList<>();
        Collections.addAll(out, slot);
        String now = TextUtils.join("\n", out);
        if (!now.equals(before)) sp.edit().putString("order", now).apply();
        return out;
    }

    // ---- the first time ------------------------------------------------------------------

    /**
     * Gives the page what is already known of the phone's use before anything was counted,
     * once: what the phone says was used lately (where the launcher may read it), what was
     * opened from the launcher lately, what was opened from the search. Nothing is made up:
     * where none of it is known the page starts empty and says so. All of it is worth little,
     * so what is really opened takes its place.
     *
     * @param recent the apps opened from the launcher lately, by {@link AppInfo#owner}
     */
    public static void seed(Context c, AppModel model, List<String> recent) {
        SharedPreferences sp = sp(c);
        if (sp.getBoolean("seeded", false) || !model.isLoaded() || model.all().isEmpty()) return;
        LinkedHashMap<String, Double> first = new LinkedHashMap<>();
        if (Priv.usageAccess(c)) {
            try {
                UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
                long now = System.currentTimeMillis();
                final Map<String, UsageStats> stats = usm.queryAndAggregateUsageStats(now - 30L * 24 * 60 * 60 * 1000, now);
                ArrayList<String> pkgs = new ArrayList<>();
                for (Map.Entry<String, UsageStats> e : stats.entrySet()) {
                    if (e.getValue().getTotalTimeInForeground() > 60_000 && model.forPackage(e.getKey()) != null) {
                        pkgs.add(e.getKey());
                    }
                }
                Collections.sort(pkgs, (a, b) -> Long.compare(stats.get(b).getTotalTimeInForeground(),
                        stats.get(a).getTotalTimeInForeground()));
                for (int i = 0; i < pkgs.size() && i < 12; i++) {
                    put(first, model.forPackage(pkgs.get(i)), 3.0 - i * 0.15);
                }
            } catch (RuntimeException e) {
                // The rest will do.
            }
        }
        for (int i = 0; recent != null && i < recent.size() && i < 8; i++) {
            put(first, model.forOwner(recent.get(i)), 1.6 - i * 0.1);
        }
        int n = 0;
        for (String key : History.top(c, "app:", 8)) put(first, model.get(key.substring(4)), 1.3 - 0.05 * n++);
        double w = weight(sp);
        SharedPreferences.Editor e = sp.edit().putBoolean("seeded", true);
        for (Map.Entry<String, Double> en : first.entrySet()) {
            e.putLong("s:" + en.getKey(), Double.doubleToRawLongBits(score(sp, en.getKey()) + en.getValue() * w));
        }
        e.apply();
    }

    private static void put(Map<String, Double> into, AppInfo a, double worth) {
        if (a == null) return;
        Double had = into.get(a.key);
        if (had == null || had < worth) into.put(a.key, worth);
    }

    // ---- choosing ------------------------------------------------------------------------

    /** Asks which apps are pinned to the page: every app, with a switch. */
    public static void choosePinned(final Context c, AppModel model, final int capacity, final Runnable changed) {
        final LinkedHashMap<String, Integer> pins = pins(c);
        final ArrayList<String> on = new ArrayList<>(pins.keySet());
        Sheet s = new Sheet(c, c.getString(R.string.set_frequent_pinned));
        s.note(c.getString(R.string.set_frequent_pinned_note, capacity));
        // The pinned ones first, then the rest by name.
        ArrayList<AppInfo> list = new ArrayList<>();
        for (String key : on) if (model.get(key) != null) list.add(model.get(key));
        for (AppInfo a : model.all()) if (!on.contains(a.key)) list.add(a);
        for (final AppInfo a : list) {
            s.toggle(a.icon, a.label, on.contains(a.key), yes -> {
                on.remove(a.key);
                if (yes) on.add(a.key);
            });
        }
        s.key(c.getString(R.string.done), true, false, null);
        s.onClosed(() -> {
            for (String key : new ArrayList<>(pins.keySet())) if (!on.contains(key)) unpin(c, key);
            // The new ones come after what the page shows.
            int at = 0;
            for (String line : sp(c).getString("order", "").split("\n")) if (!line.isEmpty()) at++;
            for (String key : on) if (!pins.containsKey(key)) pin(c, key, at++, capacity);
            if (changed != null) changed.run();
        });
        s.show();
    }

    /** Shows the apps taken off the page, each with a switch that lets it back. */
    public static void chooseRemoved(final Context c, AppModel model, final Runnable changed) {
        final Set<String> never = removed(c);
        final HashSet<String> back = new HashSet<>();
        Sheet s = new Sheet(c, c.getString(R.string.set_frequent_removed));
        s.note(c.getString(R.string.set_frequent_removed_note));
        for (final AppInfo a : model.all()) {
            if (!never.contains(a.key)) continue;
            s.toggle(a.icon, a.label, true, yes -> {
                if (yes) back.remove(a.key);
                else back.add(a.key);
            });
        }
        s.key(c.getString(R.string.done), true, false, null);
        s.onClosed(() -> {
            for (String key : back) restore(c, key);
            if (changed != null) changed.run();
        });
        s.show();
    }
}
