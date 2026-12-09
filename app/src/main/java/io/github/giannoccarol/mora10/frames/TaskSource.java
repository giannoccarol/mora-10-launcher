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

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;

/**
 * Where Active Frames come from.
 *
 * Privileged (REAL_GET_TASKS held): the system's own list of recent tasks, with screenshots and
 * real closing. Unprivileged: the apps opened from this launcher, plus the usage statistics when
 * the user has granted "usage access"; closing then only forgets the frame and asks the system to
 * stop the app's background processes.
 */
public final class TaskSource {
    public static final int MAX_FRAMES = 8;
    private static final String KEY_LOCAL = "frames_local";
    private static final String KEY_CLOSED = "frames_closed";
    private static final long WINDOW_MS = 24L * 60 * 60 * 1000;

    public interface Listener {
        void onFramesChanged(List<FrameInfo> frames);
    }

    private final Context context;
    private final ActivityManager am;
    private final ArrayList<Listener> listeners = new ArrayList<>();
    private final HashMap<String, Long> local = new HashMap<>();
    private final HashMap<String, Long> closed = new HashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, Priv.Snapshot> thumbs =
            new java.util.concurrent.ConcurrentHashMap<>();
    private List<FrameInfo> frames = Collections.emptyList();

    public static TaskSource create(Context c) {
        return new TaskSource(c);
    }

    private TaskSource(Context context) {
        this.context = context;
        am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        SharedPreferences sp = Prefs.get(context);
        readMap(sp.getString(KEY_LOCAL, null), local);
        readMap(sp.getString(KEY_CLOSED, null), closed);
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

    /** Remembers that an app was opened from the launcher. */
    public void noteLaunch(String pkg) {
        if (pkg == null || pkg.equals(context.getPackageName())) return;
        synchronized (this) {
            local.put(pkg, System.currentTimeMillis());
            closed.remove(pkg);
        }
        persist();
    }

    /** Reloads the list off the main thread and tells the listeners. */
    public void refresh() {
        App.IO.execute(() -> {
            final List<FrameInfo> list = privileged() ? loadSystem() : loadLocal();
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
            tasks = am.getRecentTasks(MAX_FRAMES + 8, ActivityManager.RECENT_IGNORE_UNAVAILABLE);
        } catch (RuntimeException e) {
            return out;
        }
        boolean closeExtra = Prefs.bool(context, Prefs.FRAME_LIMIT_CLOSE, true) && Priv.canRemoveTasks(context);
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
            if (out.size() >= MAX_FRAMES) {
                // BB10 keeps eight apps open: opening one more closes the oldest.
                if (closeExtra) Priv.removeTask(t.taskId);
                continue;
            }
            FrameInfo f = new FrameInfo();
            f.taskId = t.taskId;
            f.pkg = pkg;
            f.component = cn;
            f.app = App.get().apps().forPackage(pkg);
            CharSequence label = t.taskDescription != null ? t.taskDescription.getLabel() : null;
            f.label = label != null && label.length() > 0 ? label.toString()
                    : f.app != null ? f.app.label : pkg;
            out.add(f);
        }
        return out;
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
        ArrayList<FrameInfo> out = new ArrayList<>();
        for (HashMap.Entry<String, Long> e : seen.entrySet()) {
            String pkg = e.getKey();
            if (pkg.equals(context.getPackageName())) continue;
            Long closedAt = closedCopy.get(pkg);
            if (closedAt != null && closedAt >= e.getValue()) continue;
            AppInfo app = App.get().apps().forPackage(pkg);
            if (app == null) continue;
            FrameInfo f = new FrameInfo();
            f.pkg = pkg;
            f.component = app.component;
            f.app = app;
            f.label = app.label;
            f.time = e.getValue();
            out.add(f);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.time, a.time));
        while (out.size() > MAX_FRAMES) out.remove(out.size() - 1);
        return out;
    }

    /** Closes the app behind a frame as far as this mode allows. */
    public void close(final FrameInfo f) {
        thumbs.remove(f.key());
        App.IO.execute(() -> {
            if (f.taskId >= 0 && Priv.canRemoveTasks(context)) {
                Priv.removeTask(f.taskId);
            } else {
                synchronized (TaskSource.this) {
                    closed.put(f.pkg, System.currentTimeMillis());
                    local.remove(f.pkg);
                }
                persist();
                try {
                    am.killBackgroundProcesses(f.pkg);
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
