/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.EdgePeek;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Feeds the Hub with the notifications the system shows. Needs "notification access". */
public final class HubService extends NotificationListenerService {
    private static HubService instance;

    public static boolean connected() {
        return instance != null;
    }

    /** False in builds made without the listener (the "preview" build): the Hub then stays empty. */
    public static boolean declared(Context c) {
        try {
            c.getPackageManager().getServiceInfo(new ComponentName(c, HubService.class), 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static boolean granted(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm.isNotificationListenerAccessGranted(new ComponentName(c, HubService.class));
    }

    /** Removes a notification from the status bar (the Hub has dealt with it). */
    public static void cancel(String key) {
        if (instance != null && key != null) {
            try {
                instance.cancelNotification(key);
            } catch (RuntimeException ignored) {
                // Listener got disconnected in the meantime.
            }
        }
    }

    /** Puts a notification off: the system takes it away and posts it again after that long. */
    public static void snooze(String key, long millis) {
        if (instance != null && key != null && millis > 0) {
            try {
                instance.snoozeNotification(key, millis);
            } catch (RuntimeException ignored) {
                // Listener got disconnected in the meantime: the Hub brings the row back itself.
            }
        }
    }

    public static void resync() {
        if (instance != null) instance.sync();
    }

    private void sync() {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            RankingMap ranking = getCurrentRanking();
            HubStore store = App.get().hub();
            store.syncActive(active, ranking);
        } catch (RuntimeException ignored) {
            // Not connected yet.
        }
    }

    @Override
    public void onListenerConnected() {
        instance = this;
        sync();
        // The launcher may have been started for this alone, with an app in front.
        EdgePeek.follow();
    }

    @Override
    public void onListenerDisconnected() {
        instance = null;
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn, RankingMap rankingMap) {
        App.get().hub().onPosted(sbn, rankingMap);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap, int reason) {
        App.get().hub().onRemoved(sbn, reason);
    }

    /**
     * "dumpsys activity service" on this service prints the Hub, one row a line: tools/hub-check.sh
     * compares it with what it expects. Only a debug build prints titles and texts; any other
     * prints what kind of rows there are and nothing of what they say.
     */
    @Override
    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        final boolean texts = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        final HubStore store = App.get().hub();
        try {
            // The system asks on the main thread, where the Hub lives.
            List<String[]> rows = store.describe(texts);
            // What was being written is written before the messages are counted.
            App.IO.submit(() -> { }).get(3, TimeUnit.SECONDS);
            pw.println("Hub: " + rows.size() + " rows, connected=" + connected());
            for (String[] row : rows) {
                pw.println(row[1] == null ? row[0] : row[0] + " msgs=" + store.messageCount(row[1]));
            }
        } catch (InterruptedException | ExecutionException | TimeoutException | RuntimeException e) {
            pw.println("Hub: not available (" + e + ")");
        }
    }
}
