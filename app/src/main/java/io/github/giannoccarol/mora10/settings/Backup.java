/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.content.Context;
import android.content.SharedPreferences;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Dock;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.apps.Frequent;
import io.github.giannoccarol.mora10.apps.IconPicks;
import io.github.giannoccarol.mora10.apps.Layout;
import io.github.giannoccarol.mora10.frames.TaskSource;
import io.github.giannoccarol.mora10.widgets.WidgetModel;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The way the launcher is arranged, as one file that the user keeps: the pages with their icons
 * and folders, the page of the most used apps as far as it was arranged by hand, the widgets,
 * the pinned frames, the settings, and how the accounts of the Hub are set.
 *
 * <p>What the launcher has learned or was told by others is not in it: no messages, no history
 * of the search, no counts of what is opened, nothing about the people in the Hub.
 *
 * <p>Only the settings listed here are written, and only they are read back, each in its own
 * type and within its limits: the file may have been changed by hand, or come from another phone.
 */
public final class Backup {
    private Backup() {}

    private static final String FORMAT = "mora10-arrangement";
    private static final int VERSION = 1;
    /** A file larger than this is not one of these. */
    public static final int MOST = 8 * 1024 * 1024;

    /** Goes up with each restore: a home that was made before it is made again. */
    private static int generation;

    public static int generation() {
        return generation;
    }

    private static final String[] SWITCHES = {Prefs.TYPE_TO_SEARCH, Prefs.FRAME_LIMIT_CLOSE, Prefs.HUB_SILENT,
            Prefs.HUB_MARK_READ, Prefs.HUB_ROW_SWIPE, Prefs.EDGE_PEEK, Prefs.HUB_STACKS, Prefs.HUB_PICTURES, Prefs.HUB_CALLS,
            Prefs.HUB_SMS, Prefs.SHOW_BADGES, Prefs.WIDGETS_PAGE, Prefs.FREQUENT_PAGE, Prefs.WALL_DIM,
            Prefs.HIDE_STATUS_BAR, Prefs.HINTS, Prefs.SWIPE_DOWN_PANEL, Prefs.LAUNCH_VIA_FRAMES,
            Prefs.HOME_TO_FRAMES, Prefs.OWN_FONT, Prefs.ICON_LABELS, Prefs.SEARCH_HIDDEN, Prefs.SEARCH_HISTORY, Prefs.SEARCH_SHORTCUTS,
            Prefs.SEARCH_EVENTS, Prefs.SEARCH_APPS_FIRST};
    private static final String[] WORDS = {Prefs.HUB_QUICK_REPLIES, Prefs.GESTURE_UP, Prefs.GESTURE_DOWN,
            Prefs.GESTURE_DOUBLE, Prefs.ICON_STYLE, Prefs.SEARCH_KEYWORDS, Prefs.SEARCH_APPS, Dock.PREF_LEFT,
            Dock.PREF_RIGHT};
    /**
     * The numbers, with the least and the most each can be. How long the Hub keeps its messages
     * is not among them: a shorter time brought back from a file would throw messages away.
     */
    private static final LinkedHashMap<String, int[]> NUMBERS = new LinkedHashMap<>();

    static {
        NUMBERS.put(Prefs.COLS, new int[] {3, 7});
        NUMBERS.put(Prefs.ROWS, new int[] {0, 7});
        NUMBERS.put(Prefs.ICON_SIZE, new int[] {60, 160});
        NUMBERS.put(Prefs.FRAME_COLS, new int[] {0, 3});
        NUMBERS.put(Prefs.FRAME_ROWS, new int[] {0, 3});
        NUMBERS.put(Prefs.FRAME_ICON, new int[] {0, 2});
        NUMBERS.put(Prefs.FRAME_CLEAR, new int[] {0, 75});
        NUMBERS.put(Prefs.COUNT_COLOUR, new int[] {Integer.MIN_VALUE, 0});
        NUMBERS.put(Prefs.HUB_ROWS, new int[] {0, 3});
        NUMBERS.put(Prefs.HUB_SWIPE_ACTION, new int[] {0, 3});
        NUMBERS.put(Prefs.HUB_PINCH, new int[] {0, 2});
        NUMBERS.put(Prefs.HUB_TIDY_1, new int[] {0, 5});
        NUMBERS.put(Prefs.HUB_TIDY_2, new int[] {0, 5});
        NUMBERS.put(Prefs.HUB_START, new int[] {0, 1});
        NUMBERS.put(Prefs.HUB_AGENDA_DAYS, new int[] {0, 2});
        NUMBERS.put(Prefs.HUB_THEME, new int[] {0, 2});
        NUMBERS.put(Prefs.ACCENT, new int[] {Integer.MIN_VALUE, Integer.MAX_VALUE});
        NUMBERS.put(Prefs.SEARCH_ENGINE, new int[] {0, 20});
        NUMBERS.put(Prefs.SWIPE_DOWN, new int[] {0, 2});
    }

    private static boolean word(String key) {
        for (String w : WORDS) if (w.equals(key)) return true;
        return Shortcuts.isKey(key);
    }

    /** The whole file. Main thread: it asks the Hub how its accounts are set. */
    public static String make(Context c) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("format", FORMAT);
        root.put("version", VERSION);
        root.put("saved", System.currentTimeMillis());
        root.put("home", Layout.load(c).json());
        root.put("frequent", Frequent.arrangement(c));
        root.put("widgets", WidgetModel.load(c).json());
        root.put("icons", IconPicks.json(c));
        root.put("frames", new JSONArray(App.get().tasks().pinnedOwners()));
        root.put("accounts", App.get().hub().accountRules());
        JSONObject set = new JSONObject();
        for (Map.Entry<String, ?> e : Prefs.get(c).getAll().entrySet()) {
            Object v = e.getValue();
            boolean known = v instanceof String && word(e.getKey()) || v instanceof Integer && NUMBERS.containsKey(e.getKey());
            for (String s : SWITCHES) known |= v instanceof Boolean && s.equals(e.getKey());
            if (known) set.put(e.getKey(), v);
        }
        set.put(Prefs.HIDDEN_APPS, new JSONArray(Prefs.get(c).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>())));
        root.put("settings", set);
        return root.toString(1);
    }

    /** A file that was read and can be restored. */
    public static final class Saved {
        /** When it was saved. */
        public long at;
        private JSONObject root;
    }

    /** @return null when the text is not such a file, or one of a later launcher */
    public static Saved read(String text) {
        try {
            Saved s = new Saved();
            s.root = new JSONObject(text);
            if (!FORMAT.equals(s.root.optString("format")) || s.root.optInt("version") > VERSION) return null;
            s.at = s.root.optLong("saved", 0);
            // All of it is looked at before any of it is used.
            Layout.check(s.root.getJSONObject("home"));
            s.root.getJSONObject("settings");
            return s;
        } catch (JSONException e) {
            return null;
        }
    }

    /** Arranges the launcher as the file says. Main thread. */
    public static void restore(Context c, Saved s) {
        JSONObject root = s.root;
        JSONObject set = root.optJSONObject("settings");
        SharedPreferences sp = Prefs.get(c);
        SharedPreferences.Editor e = sp.edit();
        // A setting that the file does not have goes back to what it is out of the box.
        for (String key : sp.getAll().keySet()) {
            if (word(key) || NUMBERS.containsKey(key)) e.remove(key);
        }
        for (String key : SWITCHES) {
            if (set.opt(key) instanceof Boolean) e.putBoolean(key, (Boolean) set.opt(key));
            else e.remove(key);
        }
        java.util.Iterator<String> keys = set.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object v = set.opt(key);
            if (v instanceof String && word(key)) e.putString(key, (String) v);
            int[] within = NUMBERS.get(key);
            if (v instanceof Number && within != null) {
                e.putInt(key, Math.max(within[0], Math.min(within[1], ((Number) v).intValue())));
            }
        }
        e.putStringSet(Prefs.HIDDEN_APPS, strings(set.optJSONArray(Prefs.HIDDEN_APPS)));
        e.apply();
        Layout.restore(c, root.optJSONObject("home"));
        Frequent.arrange(c, root.optJSONObject("frequent"));
        IconPicks.restore(c, root.optJSONObject("icons"));
        WidgetModel.restore(c, root.optJSONObject("widgets"));
        java.util.ArrayList<String> frames = new java.util.ArrayList<>(strings(root.optJSONArray("frames")));
        while (frames.size() > TaskSource.MAX_PINNED) frames.remove(frames.size() - 1);
        App.get().tasks().setPinnedOwners(frames);
        App.get().hub().setAccountRules(root.optJSONArray("accounts"));
        generation++;
        App.get().apps().reload();
    }

    private static Set<String> strings(JSONArray a) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (int i = 0; a != null && i < a.length(); i++) if (a.opt(i) instanceof String) out.add(a.optString(i));
        return out;
    }
}
