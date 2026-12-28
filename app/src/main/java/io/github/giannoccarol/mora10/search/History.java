/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.SharedPreferences;

import io.github.giannoccarol.mora10.Prefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * What the search remembers of its use, to put first what is usually wanted: how often and how
 * lately each result was chosen, which result was chosen for which letters, and the last things
 * searched for. It stays in the launcher's private storage, can be emptied, and can be turned off.
 */
public final class History {
    private History() {}

    private static final int RECENT = 6;
    private static final int PICKS = 160;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("search_history", Context.MODE_PRIVATE);
    }

    public static boolean on(Context c) {
        return Prefs.bool(c, Prefs.SEARCH_HISTORY, true);
    }

    /** A result was chosen for these letters. */
    public static void picked(Context c, String key, String folded, String text) {
        if (!on(c) || key == null) return;
        SharedPreferences sp = sp(c);
        SharedPreferences.Editor e = sp.edit();
        e.putInt("n:" + key, sp.getInt("n:" + key, 0) + 1);
        e.putLong("t:" + key, System.currentTimeMillis());
        if (folded.length() >= 1 && folded.length() <= 24) {
            // What these letters, and every beginning of them, led to.
            for (int len = 1; len <= folded.length(); len++) e.putString("q:" + folded.substring(0, len), key);
        }
        if (text.length() >= 2) {
            ArrayList<String> recent = new ArrayList<>(recent(c));
            recent.remove(text);
            recent.add(0, text);
            while (recent.size() > RECENT) recent.remove(recent.size() - 1);
            e.putString("recent", android.text.TextUtils.join("\n", recent));
        }
        e.apply();
        trim(sp);
    }

    /** How much a result gains for having been chosen before, and for these very letters. */
    public static int boost(Context c, String key, String folded) {
        if (!on(c) || key == null) return 0;
        SharedPreferences sp = sp(c);
        int n = sp.getInt("n:" + key, 0);
        if (n == 0) return 0;
        int b = Math.min(18, n * 3);
        long age = System.currentTimeMillis() - sp.getLong("t:" + key, 0);
        if (age < 24L * 60 * 60 * 1000) b += 8;
        else if (age < 7 * 24L * 60 * 60 * 1000) b += 4;
        if (key.equals(sp.getString("q:" + folded, null))) b += 45;
        return b;
    }

    /** The last things searched for, the newest first. */
    public static List<String> recent(Context c) {
        ArrayList<String> out = new ArrayList<>();
        if (!on(c)) return out;
        String s = sp(c).getString("recent", "");
        for (String line : s.split("\n")) if (!line.isEmpty()) out.add(line);
        return out;
    }

    /** The last things searched for in the Hub, the newest first. */
    public static List<String> inHub(Context c) {
        ArrayList<String> out = new ArrayList<>();
        if (!on(c)) return out;
        for (String line : sp(c).getString("hub", "").split("\n")) if (!line.isEmpty()) out.add(line);
        return out;
    }

    /** Words searched for in the Hub that led to something. */
    public static void searchedHub(Context c, String text) {
        String words = text.trim().replace('\n', ' ');
        if (!on(c) || words.length() < 2) return;
        List<String> recent = inHub(c);
        // What was typed on the way to it, or the same in other letters, gives way to it.
        for (int i = recent.size() - 1; i >= 0; i--) if (recent.get(i).equalsIgnoreCase(words)) recent.remove(i);
        recent.add(0, words);
        while (recent.size() > RECENT) recent.remove(recent.size() - 1);
        sp(c).edit().putString("hub", android.text.TextUtils.join("\n", recent)).apply();
    }

    public static void clearHub(Context c) {
        sp(c).edit().remove("hub").apply();
    }

    /** The results of one kind chosen most, by the beginning of their key ("app:"), the first being the most used. */
    public static List<String> top(Context c, String prefix, int max) {
        ArrayList<String> keys = new ArrayList<>();
        if (!on(c)) return keys;
        final SharedPreferences sp = sp(c);
        for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (e.getKey().startsWith("n:" + prefix)) keys.add(e.getKey().substring(2));
        }
        Collections.sort(keys, (a, b) -> Integer.compare(boost(sp, b), boost(sp, a)));
        return keys.size() > max ? new ArrayList<>(keys.subList(0, max)) : keys;
    }

    private static int boost(SharedPreferences sp, String key) {
        long age = System.currentTimeMillis() - sp.getLong("t:" + key, 0);
        return sp.getInt("n:" + key, 0) * 3 + (age < 24L * 60 * 60 * 1000 ? 8 : age < 7 * 24L * 60 * 60 * 1000 ? 4 : 0);
    }

    public static void clear(Context c) {
        sp(c).edit().clear().apply();
    }

    /** Keeps the letters-to-result memory from growing without end. */
    private static void trim(SharedPreferences sp) {
        Map<String, ?> all = sp.getAll();
        int picks = 0;
        for (String k : all.keySet()) if (k.startsWith("q:")) picks++;
        if (picks <= PICKS * 2) return;
        SharedPreferences.Editor e = sp.edit();
        int drop = picks - PICKS;
        for (String k : all.keySet()) {
            if (drop <= 0) break;
            if (k.startsWith("q:") && k.length() > 6) {
                e.remove(k);
                drop--;
            }
        }
        e.apply();
    }
}
