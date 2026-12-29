/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;

import io.github.giannoccarol.mora10.App;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * How full the battery was over the last day. Android keeps that for its own settings and tells it
 * to no app, so the launcher writes it down: once an hour, and when the widget is looked at. An
 * hourly job costs next to nothing where following every change of the battery would not, and it
 * is there only while the widget is on the page.
 *
 * <p>The file is this phone's alone: it is in no backup, and older days are not kept.
 */
public final class BatteryLog extends JobService {
    private static final int JOB = 10;
    private static final long HOUR = 60 * 60 * 1000L;
    private static final long KEEP = 26 * HOUR;
    /** Two readings nearer than this are one, unless the charger came or went between them. */
    private static final long NEAR = 10 * 60 * 1000L;
    /** Between two readings further apart than this nothing is known. */
    private static final long GAP = 10 * HOUR;

    /** One reading. */
    private static final class Point {
        final long at;
        final int level;
        final boolean charging;

        Point(long at, int level, boolean charging) {
            this.at = at;
            this.level = level;
            this.charging = charging;
        }
    }

    private static ArrayList<Point> points;

    // ---- the job -------------------------------------------------------------------------------

    /** The widget is on the page: the job is there from now on. */
    static void begin(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null || js.getPendingJob(JOB) != null) return;
            js.schedule(new JobInfo.Builder(JOB, new ComponentName(c, BatteryLog.class)).setPeriodic(HOUR).build());
        } catch (RuntimeException e) {
            // Without it the history has only the times the page was looked at.
        }
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context c = getApplicationContext();
        App.IO.execute(() -> {
            boolean wanted = false;
            for (WidgetModel.Item it : WidgetModel.load(c).items) wanted |= MoraWidget.DEVICE.equals(it.kind);
            if (wanted) {
                write(c, c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
            } else {
                end(c);
            }
            jobFinished(params, false);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }

    // ---- the file ------------------------------------------------------------------------------

    private static File file(Context c) {
        return new File(c.getNoBackupFilesDir(), "battery");
    }

    private static ArrayList<Point> read(Context c) {
        if (points != null) return points;
        points = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new FileReader(file(c)))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                String[] w = line.split(" ");
                if (w.length < 3) continue;
                points.add(new Point(Long.parseLong(w[0]), Integer.parseInt(w[1]), "1".equals(w[2])));
            }
        } catch (IOException | NumberFormatException e) {
            // None yet.
        }
        return points;
    }

    /** The widget is on the page no more: the job stops, and what was written down goes. Any thread but the main one. */
    static synchronized void end(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js != null) js.cancel(JOB);
        points = null;
        file(c).delete();
    }

    static int level(Intent i) {
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return scale <= 0 ? -1 : Math.round(100f * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / scale);
    }

    static boolean charging(Intent i) {
        int s = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        return s == BatteryManager.BATTERY_STATUS_CHARGING || s == BatteryManager.BATTERY_STATUS_FULL;
    }

    /** Writes down what the battery says now ({@link Intent#ACTION_BATTERY_CHANGED}). Any thread. */
    static synchronized void write(Context c, Intent i) {
        if (i == null) return;
        int level = level(i);
        if (level < 0) return;
        boolean charging = charging(i);
        long now = System.currentTimeMillis();
        ArrayList<Point> all = read(c);
        // A clock that was put back leaves readings of a time still to come.
        all.removeIf(p -> p.at > now || p.at < now - KEEP);
        Point last = all.isEmpty() ? null : all.get(all.size() - 1);
        if (last != null && now - last.at < NEAR && last.charging == charging) return;
        all.add(new Point(now, level, charging));
        StringBuilder b = new StringBuilder();
        for (Point p : all) b.append(p.at).append(' ').append(p.level).append(' ').append(p.charging ? 1 : 0).append('\n');
        File tmp = new File(file(c).getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(b.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return;
        }
        if (!tmp.renameTo(file(c))) tmp.delete();
    }

    // ---- what is read from it ------------------------------------------------------------------

    /** How full it was at that time, or -1 when it is not known. */
    static synchronized int at(Context c, long when) {
        Point before = null;
        for (Point p : read(c)) {
            if (p.at <= when) {
                before = p;
                continue;
            }
            if (before == null) return p.at - when < HOUR / 2 ? p.level : -1;
            if (p.at - before.at > GAP) return -1;
            return Math.round(before.level + (p.level - before.level) * (when - before.at) / (float) (p.at - before.at));
        }
        return before != null && when - before.at < HOUR ? before.level : -1;
    }

    /** Whether it was charging for some of that time. */
    static synchronized boolean charged(Context c, long from, long to) {
        Point before = null;
        for (Point p : read(c)) {
            if (p.at >= from && p.at < to && p.charging) return true;
            if (before != null && before.charging && p.level > before.level && before.at < to && p.at > from) return true;
            before = p;
        }
        return false;
    }

    /**
     * When it will be empty, going on as it has gone: what Android itself expects, where it says so
     * (from Android 12), or else from the hours without the charger in the last day; 0 when there
     * are too few of them to tell.
     */
    static synchronized long lasts(Context c, int level) {
        long now = System.currentTimeMillis();
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
                // PowerManager.getBatteryDischargePrediction, newer than what the ROM is built with.
                Object left = PowerManager.class.getMethod("getBatteryDischargePrediction").invoke(pm);
                if (left instanceof java.time.Duration && ((java.time.Duration) left).toMillis() > 0) {
                    return now + ((java.time.Duration) left).toMillis();
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                // Counted here.
            }
        }
        float lost = 0;
        long time = 0;
        Point before = null;
        for (Point p : read(c)) {
            if (before != null && !before.charging && !p.charging && p.level <= before.level && p.at - before.at <= GAP) {
                lost += before.level - p.level;
                time += p.at - before.at;
            }
            before = p;
        }
        if (lost < 3 || time < HOUR) return 0;
        return now + Math.min(7 * 24 * HOUR, (long) (level * (time / (double) lost)));
    }

    /** When it will be full, or 0 when Android cannot tell. */
    static long full(Context c) {
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        long left = bm == null ? -1 : bm.computeChargeTimeRemaining();
        return left <= 0 ? 0 : System.currentTimeMillis() + left;
    }
}
