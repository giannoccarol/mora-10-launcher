/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import io.github.giannoccarol.mora10.App;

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
        App.get().hub().onRemoved(sbn);
    }
}
