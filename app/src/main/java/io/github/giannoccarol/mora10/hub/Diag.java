/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * What the Hub made of each app's notifications, one entry for each kind of thing the app posts
 * (its conversations, its plain notices): whether it can be answered, where the picture came from. No text of any message is kept here. It is shown under the Hub's settings,
 * for checking how the Hub gets on with an app.
 */
public final class Diag {
    private Diag() {}

    public static final class Entry {
        public String pkg;
        public int kind;
        public boolean messagingStyle;
        /** How the conversation is told apart: "shortcut", "name" or "" when there is none. */
        public String conv = "";
        public boolean group;
        public boolean reply;
        public boolean markRead;
        /** Where the picture came from: "shortcut", "person", "large" or "". */
        public String face = "";
        public boolean picture;
        public int suggestions;
        public int count;
        public long time;
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("hub_diag", Context.MODE_PRIVATE);
    }

    static void note(Context c, Entry e) {
        SharedPreferences sp = sp(c);
        String key = e.pkg + "#" + e.kind;
        Entry old = parse(key, sp.getString(key, null));
        e.count = (old == null ? 0 : old.count) + 1;
        sp.edit().putString(key, e.kind + "|" + (e.messagingStyle ? 1 : 0) + "|" + e.conv + "|" + (e.group ? 1 : 0)
                + "|" + (e.reply ? 1 : 0) + "|" + (e.markRead ? 1 : 0) + "|" + e.face + "|" + (e.picture ? 1 : 0)
                + "|" + e.suggestions + "|" + e.count + "|" + e.time).apply();
    }

    private static Entry parse(String key, String s) {
        int hash = key.lastIndexOf('#');
        if (s == null || hash <= 0) return null;
        String pkg = key.substring(0, hash);
        String[] f = s.split("\\|", -1);
        if (f.length < 11) return null;
        try {
            Entry e = new Entry();
            e.pkg = pkg;
            e.kind = Integer.parseInt(f[0]);
            e.messagingStyle = "1".equals(f[1]);
            e.conv = f[2];
            e.group = "1".equals(f[3]);
            e.reply = "1".equals(f[4]);
            e.markRead = "1".equals(f[5]);
            e.face = f[6];
            e.picture = "1".equals(f[7]);
            e.suggestions = Integer.parseInt(f[8]);
            e.count = Integer.parseInt(f[9]);
            e.time = Long.parseLong(f[10]);
            return e;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Every app and kind seen so far, the latest first. */
    public static List<Entry> all(Context c) {
        ArrayList<Entry> out = new ArrayList<>();
        for (Map.Entry<String, ?> kv : sp(c).getAll().entrySet()) {
            Entry e = parse(kv.getKey(), String.valueOf(kv.getValue()));
            if (e != null) out.add(e);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.time, a.time));
        return out;
    }

    public static void clear(Context c) {
        sp(c).edit().clear().apply();
    }
}
