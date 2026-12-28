/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.app.ActivityManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.priv.Priv;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

/**
 * Where Active Frames come from.
 *
 * Privileged (REAL_GET_TASKS held): the system's own list of recent tasks, with screenshots and
 * real closing. Unprivileged: the apps opened from this launcher, plus the usage statistics when
 * the user has granted "usage access"; closing then only forgets the frame and asks the system to
 * stop the app's background processes.
 *
 * A few apps can be pinned. A pinned app has its frame before the others, in the order they were
 * pinned, whether it is open or not; the limit of open apps leaves it alone, and closing it only
 * empties its frame. Apps are told apart by package and profile, so the app of a work profile has
 * a frame of its own.
 */
public final class TaskSource {
    public static final int MAX_FRAMES = 8;
    /** Half the frames can be pinned: the other half is always there for whatever is opened next. */
    public static final int MAX_PINNED = 4;
    /** Asks the system for the tasks of the profiles beside the user's own (hidden RECENT_INCLUDE_PROFILES). */
    private static final int INCLUDE_PROFILES = 0x0004;
    private static final String KEY_LOCAL = "frames_local";
    private static final String KEY_CLOSED = "frames_closed";
    private static final String KEY_PINNED = "frames_pinned";
    private static final String KEY_ARRANGED = "frames_arranged";
    private static final long WINDOW_MS = 24L * 60 * 60 * 1000;

    public interface Listener {
        void onFramesChanged(List<FrameInfo> frames);
    }

    private final Context context;
    private final ActivityManager am;
    private final ArrayList<Listener> listeners = new ArrayList<>();
    private final HashMap<String, Long> local = new HashMap<>();
    private final HashMap<String, Long> closed = new HashMap<>();
    /** The pinned apps by {@link AppInfo#owner}, in the order they were pinned. */
    private final ArrayList<String> pinned = new ArrayList<>();
    private final java.util.concurrent.ConcurrentHashMap<String, Priv.Snapshot> thumbs =
            new java.util.concurrent.ConcurrentHashMap<>();
    private List<FrameInfo> frames = Collections.emptyList();
    /** The open apps as the system gave them last, by name: the last used first. */
    private List<String> recency = Collections.emptyList();
    /** The same as it was when the user last arranged the frames, and the order they were given then. */
    private final ArrayList<String> arrangedThen = new ArrayList<>();
    private final ArrayList<String> arranged = new ArrayList<>();

    public static TaskSource create(Context c) {
        return new TaskSource(c);
    }

    private TaskSource(Context context) {
        this.context = context;
        am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        SharedPreferences sp = Prefs.get(context);
        readMap(sp.getString(KEY_LOCAL, null), local);
        readMap(sp.getString(KEY_CLOSED, null), closed);
        try {
            JSONArray a = new JSONArray(sp.getString(KEY_PINNED, "[]"));
            for (int i = 0; i < a.length(); i++) pinned.add(a.getString(i));
        } catch (JSONException ignored) {
            // Nothing pinned.
        }
        try {
            JSONObject o = new JSONObject(sp.getString(KEY_ARRANGED, "{}"));
            read(o.optJSONArray("then"), arrangedThen);
            read(o.optJSONArray("order"), arranged);
        } catch (JSONException ignored) {
            // Never arranged.
        }
    }

    private static void read(JSONArray from, ArrayList<String> into) throws JSONException {
        for (int i = 0; from != null && i < from.length(); i++) into.add(from.getString(i));
    }

    // ---- arranged by hand ----------------------------------------------------------------

    /** What tells the frames apart here: the app, and a number for the second task of one. */
    private static List<String> names(List<FrameInfo> list) {
        ArrayList<String> out = new ArrayList<>();
        for (FrameInfo f : list) {
            String owner = f.owner != null ? f.owner : f.pkg;
            String name = owner;
            for (int n = 2; out.contains(name); n++) name = owner + "\n" + n;
            out.add(name);
        }
        return out;
    }

    /** The user has put the frames in this order: the pinned ones among themselves, the others after them. */
    public void arrange(List<FrameInfo> order) {
        ArrayList<String> pins = new ArrayList<>();
        ArrayList<FrameInfo> rest = new ArrayList<>();
        for (FrameInfo f : order) {
            if (f.pinned) pins.add(f.owner);
            else rest.add(f);
        }
        JSONArray p = new JSONArray();
        synchronized (this) {
            // An app that is pinned and not there now keeps its pin, after the ones that are.
            for (String owner : pinned) if (!pins.contains(owner)) pins.add(owner);
            pinned.clear();
            pinned.addAll(pins);
            for (String owner : pinned) p.put(owner);
            arrangedThen.clear();
            arrangedThen.addAll(recency);
            arranged.clear();
            arranged.addAll(names(rest));
        }
        Prefs.get(context).edit().putString(KEY_PINNED, p.toString()).apply();
        keepArranged();
        refresh();
    }

    private void keepArranged() {
        JSONObject o = new JSONObject();
        try {
            synchronized (this) {
                o.put("then", new JSONArray(arrangedThen));
                o.put("order", new JSONArray(arranged));
            }
        } catch (JSONException ignored) {
            return;
        }
        Prefs.get(context).edit().putString(KEY_ARRANGED, o.toString()).apply();
    }

    /** The open apps in the order to show them in: as the user left them, what was used since before it. */
    private List<FrameInfo> withArranged(List<FrameInfo> open) {
        List<String> now = names(open);
        List<String> order;
        synchronized (this) {
            recency = now;
            if (arranged.isEmpty()) return open;
            order = FrameOrder.apply(now, arrangedThen, arranged);
        }
        ArrayList<FrameInfo> out = new ArrayList<>();
        for (String name : order) out.add(open.get(now.indexOf(name)));
        return out;
    }

    // ---- pinned apps ---------------------------------------------------------------------

    public synchronized boolean isPinned(String owner) {
        return owner != null && pinned.contains(owner);
    }

    /** False when as many apps are pinned as can be. */
    public boolean canPin() {
        return pins().size() < MAX_PINNED;
    }

    /** Pins an app after the ones already pinned, or lets it go; the frames are read again. */
    public void setPinned(String owner, boolean on) {
        if (owner == null) return;
        JSONArray a = new JSONArray();
        ArrayList<String> installed = pins();
        synchronized (this) {
            pinned.remove(owner);
            // An app that is gone gives its place up to one that is pinned now.
            if (on && pinned.size() >= MAX_PINNED) pinned.retainAll(installed);
            if (on && pinned.size() < MAX_PINNED) pinned.add(owner);
            for (String p : pinned) a.put(p);
        }
        Prefs.get(context).edit().putString(KEY_PINNED, a.toString()).apply();
        refresh();
    }

    /** The pinned apps as they are written down, those that are not here included. */
    public synchronized List<String> pinnedOwners() {
        return new ArrayList<>(pinned);
    }

    /** Pins these and no others, in this order: an arrangement brought back from a file. */
    public void setPinnedOwners(List<String> owners) {
        synchronized (this) {
            pinned.clear();
            pinned.addAll(owners);
        }
        Prefs.get(context).edit().putString(KEY_PINNED, new JSONArray(owners).toString()).apply();
        refresh();
    }

    /**
     * The pinned apps that are there to be shown, in the order they were pinned. One that was
     * uninstalled, or whose profile is gone, keeps its pin and takes no place until it is back.
     */
    private ArrayList<String> pins() {
        ArrayList<String> out;
        synchronized (this) {
            out = new ArrayList<>(pinned);
        }
        // Before the apps are listed nothing can be told from one that is missing.
        if (App.get().apps().isLoaded()) {
            for (Iterator<String> it = out.iterator(); it.hasNext(); ) {
                if (App.get().apps().forOwner(it.next()) == null) it.remove();
            }
        }
        return out;
    }

    /**
     * Puts the pinned apps before the other frames, in the order they were pinned: each with the
     * frame of its open app, or with an empty one that opens it.
     */
    private List<FrameInfo> withPinned(List<FrameInfo> open) {
        ArrayList<String> pins = pins();
        if (pins.isEmpty()) return open;
        ArrayList<FrameInfo> rest = new ArrayList<>(open);
        ArrayList<FrameInfo> out = new ArrayList<>();
        for (String owner : pins) {
            FrameInfo f = null;
            for (int i = 0; i < rest.size(); i++) {
                if (owner.equals(rest.get(i).owner)) {
                    f = rest.remove(i);
                    break;
                }
            }
            if (f == null) {
                AppInfo app = App.get().apps().forOwner(owner);
                // Uninstalled, or its profile is gone: the pin waits for it without a frame.
                if (app == null) continue;
                f = new FrameInfo();
                f.pkg = app.pkg;
                f.owner = owner;
                f.component = app.component;
                f.app = app;
                f.label = app.label;
                f.resting = true;
            }
            f.pinned = true;
            out.add(f);
        }
        out.addAll(rest);
        return out;
    }

    /**
     * Moves a frame to where it belongs among these: a pinned one stays where it is, any other
     * becomes the first after the pinned ones, which is where the app just opened or left goes.
     *
     * @return the place it has now
     */
    public static int promote(ArrayList<FrameInfo> order, FrameInfo f) {
        int at = order.indexOf(f);
        if (f.pinned && at >= 0) return at;
        if (at >= 0) order.remove(at);
        int first = 0;
        while (first < order.size() && order.get(first).pinned) first++;
        order.add(first, f);
        return first;
    }

    private static void readMap(String json, HashMap<String, Long> out) {
        if (json == null) return;
        try {
            JSONObject o = new JSONObject(json);
            for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                out.put(k, o.getLong(k));
            }
        } catch (JSONException ignored) {
            // Start empty.
        }
    }

    private void persist() {
        JSONObject l = new JSONObject();
        JSONObject c = new JSONObject();
        try {
            synchronized (this) {
                for (HashMap.Entry<String, Long> e : local.entrySet()) l.put(e.getKey(), e.getValue());
                for (HashMap.Entry<String, Long> e : closed.entrySet()) c.put(e.getKey(), e.getValue());
            }
        } catch (JSONException ignored) {
            return;
        }
        Prefs.get(context).edit().putString(KEY_LOCAL, l.toString()).putString(KEY_CLOSED, c.toString()).apply();
    }

    public boolean privileged() {
        return Priv.canListTasks(context);
    }

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public List<FrameInfo> frames() {
        return frames;
    }

    /** The apps opened from the launcher lately, by {@link AppInfo#owner}: the last one first. */
    public synchronized List<String> recent(int max) {
        ArrayList<String> owners = new ArrayList<>(local.keySet());
        Collections.sort(owners, (a, b) -> Long.compare(local.get(b), local.get(a)));
        return owners.size() > max ? new ArrayList<>(owners.subList(0, max)) : owners;
    }

    /**
     * Remembers that an app was opened from the launcher.
     *
     * @param owner the app's package in its profile ({@link AppInfo#owner})
     */
    public void noteLaunch(String owner) {
        if (owner == null || owner.equals(context.getPackageName())) return;
        boolean again;
        synchronized (this) {
            local.put(owner, System.currentTimeMillis());
            closed.remove(owner);
            // It is used now: wherever it was put by hand, its frame comes first again.
            again = arranged.remove(owner) | arrangedThen.remove(owner);
        }
        if (again) keepArranged();
        persist();
    }

    /** An app has just been left, however it had been opened: its frame comes first, not where it was put by hand. */
    public void noteLeft(String owner) {
        boolean again;
        synchronized (this) {
            again = arranged.remove(owner) | arrangedThen.remove(owner);
        }
        if (again) keepArranged();
    }

    /** Reloads the list off the main thread and tells the listeners. */
    public void refresh() {
        App.IO.execute(() -> {
            final List<FrameInfo> list = withPinned(withArranged(privileged() ? loadSystem() : loadLocal()));
            for (FrameInfo f : list) {
                Priv.Snapshot t = thumbs.get(f.key());
                if (t != null) {
                    f.thumb = t.bitmap;
                    f.thumbTop = t.top;
                }
            }
            App.MAIN.post(() -> {
                frames = list;
                for (Listener l : new ArrayList<>(listeners)) l.onFramesChanged(list);
            });
        });
    }

    private List<FrameInfo> loadSystem() {
        ArrayList<FrameInfo> out = new ArrayList<>();
        List<ActivityManager.RecentTaskInfo> tasks;
        try {
            tasks = am.getRecentTasks(MAX_FRAMES + 8, ActivityManager.RECENT_IGNORE_UNAVAILABLE | INCLUDE_PROFILES);
        } catch (RuntimeException e) {
            return out;
        }
        boolean closeExtra = Prefs.bool(context, Prefs.FRAME_LIMIT_CLOSE, true) && Priv.canRemoveTasks(context);
        // Every pinned app has a place, open or not; the rest of the places is for the others.
        ArrayList<String> pins = pins();
        HashSet<String> pinsOpen = new HashSet<>();
        int free = MAX_FRAMES - pins.size();
        for (ActivityManager.RecentTaskInfo t : tasks) {
            ComponentName cn = t.baseActivity != null ? t.baseActivity
                    : t.baseIntent != null ? t.baseIntent.getComponent() : null;
            if (cn == null && t.topActivity != null) cn = t.topActivity;
            if (cn == null) continue;
            String pkg = cn.getPackageName();
            // Home screens are not frames (the system's own list leaves them out already).
            if (pkg.equals(context.getPackageName())
                    || (t.baseIntent != null && t.baseIntent.hasCategory(Intent.CATEGORY_HOME))) {
                continue;
            }
            String owner = App.get().apps().ownerById(pkg, userIdOf(t));
            if (pins.contains(owner) && pinsOpen.add(owner)) {
                // The task of a pinned app: it is never the one too many.
            } else if (free > 0) {
                free--;
            } else {
                // BB10 keeps eight apps open: opening one more closes the oldest.
                if (closeExtra) Priv.removeTask(t.taskId);
                continue;
            }
            FrameInfo f = new FrameInfo();
            f.taskId = t.taskId;
            f.pkg = pkg;
            f.owner = owner;
            f.component = cn;
            f.app = App.get().apps().forOwner(owner);
            if (f.app == null) f.app = App.get().apps().forPackage(pkg);
            CharSequence label = t.taskDescription != null ? t.taskDescription.getLabel() : null;
            f.label = label != null && label.length() > 0 ? label.toString()
                    : f.app != null ? f.app.label : pkg;
            out.add(f);
        }
        return out;
    }

    /** The system's number of the user a task belongs to, or -1 where it does not say. */
    private static int userIdOf(ActivityManager.RecentTaskInfo t) {
        try {
            return t.getClass().getField("userId").getInt(t);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    private List<FrameInfo> loadLocal() {
        HashMap<String, Long> seen = new HashMap<>();
        long now = System.currentTimeMillis();
        if (Priv.usageAccess(context)) {
            try {
                UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
                List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - WINDOW_MS, now);
                if (stats != null) {
                    for (UsageStats s : stats) {
                        long t = s.getLastTimeUsed();
                        if (t < now - WINDOW_MS || s.getTotalTimeInForeground() <= 0) continue;
                        Long old = seen.get(s.getPackageName());
                        if (old == null || old < t) seen.put(s.getPackageName(), t);
                    }
                }
            } catch (RuntimeException ignored) {
                // Fall back to what the launcher saw itself.
            }
        }
        HashMap<String, Long> closedCopy;
        synchronized (this) {
            for (HashMap.Entry<String, Long> e : local.entrySet()) {
                Long old = seen.get(e.getKey());
                if (old == null || old < e.getValue()) seen.put(e.getKey(), e.getValue());
            }
            closedCopy = new HashMap<>(closed);
        }
        ArrayList<FrameInfo> all = new ArrayList<>();
        for (HashMap.Entry<String, Long> e : seen.entrySet()) {
            // What the launcher opened is remembered by package and profile; the usage statistics
            // know the user's own profile only.
            String owner = e.getKey();
            if (owner.equals(context.getPackageName())) continue;
            Long closedAt = closedCopy.get(owner);
            if (closedAt != null && closedAt >= e.getValue()) continue;
            AppInfo app = App.get().apps().forOwner(owner);
            if (app == null) continue;
            FrameInfo f = new FrameInfo();
            f.pkg = app.pkg;
            f.owner = owner;
            f.component = app.component;
            f.app = app;
            f.label = app.label;
            f.time = e.getValue();
            all.add(f);
        }
        Collections.sort(all, (a, b) -> Long.compare(b.time, a.time));
        // Every pinned app has a place, open or not; the rest of the places is for the others.
        ArrayList<String> pins = pins();
        int free = MAX_FRAMES - pins.size();
        ArrayList<FrameInfo> out = new ArrayList<>();
        for (FrameInfo f : all) {
            if (pins.contains(f.owner)) out.add(f);
            else if (free-- > 0) out.add(f);
        }
        return out;
    }

    /** Closes the app behind a frame as far as this mode allows. */
    public void close(final FrameInfo f) {
        thumbs.remove(f.key());
        App.IO.execute(() -> {
            if (f.taskId >= 0 && Priv.canRemoveTasks(context)) {
                Priv.removeTask(f.taskId);
            } else {
                String owner = f.owner != null ? f.owner : f.pkg;
                synchronized (TaskSource.this) {
                    closed.put(owner, System.currentTimeMillis());
                    local.remove(owner);
                }
                persist();
                try {
                    // Only the user's own profile can be reached from here.
                    if (owner.equals(f.pkg)) am.killBackgroundProcesses(f.pkg);
                } catch (RuntimeException ignored) {
                    // Not fatal: the frame is forgotten either way.
                }
            }
            refresh();
        });
    }

    /** Loads the task screenshot when the mode allows it; calls back on the main thread. */
    public void loadThumb(final FrameInfo f, final Runnable done) {
        if (f.taskId < 0 || !Priv.canSnapshot(context)) return;
        App.IO.execute(() -> {
            final Priv.Snapshot b = Priv.taskSnapshot(f.taskId);
            if (b == null) return;
            App.MAIN.post(() -> {
                f.thumb = b.bitmap;
                f.thumbTop = b.top;
                thumbs.put(f.key(), b);
                if (done != null) done.run();
            });
        });
    }
}
