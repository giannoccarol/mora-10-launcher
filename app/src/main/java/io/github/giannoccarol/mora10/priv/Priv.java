/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.priv;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ColorSpace;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Bundle;
import android.os.Process;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * What the launcher may do beyond a normal app, and the calls that need those rights.
 *
 * Every capability is checked by its permission, so the same APK runs unprivileged (from an
 * app store or adb) and privileged (built into a ROM as a platform-signed priv-app). The
 * non-SDK calls below are reached by reflection and only when the matching permission is held.
 */
public final class Priv {
    private Priv() {}

    private static final String TAG = "MoraPriv";

    public static final String REAL_GET_TASKS = "android.permission.REAL_GET_TASKS";
    public static final String REMOVE_TASKS = "android.permission.REMOVE_TASKS";
    public static final String READ_FRAME_BUFFER = "android.permission.READ_FRAME_BUFFER";
    public static final String REMOTE_ANIMATIONS = "android.permission.CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS";
    public static final String START_FROM_RECENTS = "android.permission.START_TASKS_FROM_RECENTS";
    public static final String STATUS_BAR = "android.permission.EXPAND_STATUS_BAR";

    private static Object taskManager;
    private static boolean taskManagerTried;

    public static boolean has(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean canListTasks(Context c) {
        return has(c, REAL_GET_TASKS);
    }

    public static boolean canRemoveTasks(Context c) {
        return has(c, REMOVE_TASKS) && taskManager() != null;
    }

    public static boolean canSnapshot(Context c) {
        return has(c, READ_FRAME_BUFFER) && taskManager() != null;
    }

    public static boolean canRemoteAnimate(Context c) {
        return has(c, REMOTE_ANIMATIONS);
    }

    public static boolean canStartFromRecents(Context c) {
        return has(c, START_FROM_RECENTS) && taskManager() != null;
    }

    /** True when the user (or the ROM) allowed this app to read usage statistics. */
    public static boolean usageAccess(Context c) {
        AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        int mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        if (mode == AppOpsManager.MODE_DEFAULT) return has(c, "android.permission.PACKAGE_USAGE_STATS");
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private static synchronized Object taskManager() {
        if (!taskManagerTried) {
            taskManagerTried = true;
            try {
                Class<?> atm = Class.forName("android.app.ActivityTaskManager");
                taskManager = atm.getMethod("getService").invoke(null);
            } catch (Throwable t) {
                Log.w(TAG, "No task manager service: " + t);
            }
        }
        return taskManager;
    }

    /** A task screenshot and how many of its top rows belong to the status bar. */
    public static final class Snapshot {
        public final Bitmap bitmap;
        public final int top;

        Snapshot(Bitmap bitmap, int top) {
            this.bitmap = bitmap;
            this.top = top;
        }
    }

    /** The last screenshot the system kept for a task, or null. Needs READ_FRAME_BUFFER. */
    public static Snapshot taskSnapshot(int taskId) {
        Object atm = taskManager();
        if (atm == null) return null;
        try {
            Method get = atm.getClass().getMethod("getTaskSnapshot", int.class, boolean.class);
            Object snap = get.invoke(atm, taskId, false);
            if (snap == null) return null;
            Object buffer = snap.getClass().getMethod("getSnapshot").invoke(snap);
            if (buffer == null) return null;
            ColorSpace cs = null;
            try {
                cs = (ColorSpace) snap.getClass().getMethod("getColorSpace").invoke(snap);
            } catch (Throwable ignored) {
                // Older builds have no colour space on the snapshot.
            }
            Bitmap bitmap;
            if (buffer instanceof HardwareBuffer) {
                bitmap = Bitmap.wrapHardwareBuffer((HardwareBuffer) buffer, cs);
            } else {
                Method wrap = Bitmap.class.getMethod("wrapHardwareBuffer", buffer.getClass(), ColorSpace.class);
                bitmap = (Bitmap) wrap.invoke(null, buffer, cs);
            }
            if (bitmap == null) return null;
            int top = 0;
            try {
                // The screenshot covers the whole window: find the strip that lay under the status bar.
                Rect insets = (Rect) snap.getClass().getMethod("getContentInsets").invoke(snap);
                Point size = (Point) snap.getClass().getMethod("getTaskSize").invoke(snap);
                if (insets != null && size != null && size.x > 0) {
                    top = Math.round(insets.top * (bitmap.getWidth() / (float) size.x));
                }
            } catch (Throwable ignored) {
                // Keep the whole picture.
            }
            return new Snapshot(bitmap, Math.max(0, Math.min(top, bitmap.getHeight() / 3)));
        } catch (Throwable t) {
            Log.w(TAG, "getTaskSnapshot failed: " + t);
            return null;
        }
    }

    /** Closes a task for good, as the Overview screen does. Needs REMOVE_TASKS. */
    public static boolean removeTask(int taskId) {
        Object atm = taskManager();
        if (atm == null) return false;
        try {
            Object r = atm.getClass().getMethod("removeTask", int.class).invoke(atm, taskId);
            return !(r instanceof Boolean) || (Boolean) r;
        } catch (Throwable t) {
            Log.w(TAG, "removeTask failed: " + t);
            return false;
        }
    }

    /** Brings a task back exactly as it was left. Needs START_TASKS_FROM_RECENTS. */
    public static boolean startFromRecents(int taskId, Bundle options) {
        Object atm = taskManager();
        if (atm == null) return false;
        try {
            atm.getClass().getMethod("startActivityFromRecents", int.class, Bundle.class).invoke(atm, taskId, options);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "startActivityFromRecents failed: " + t);
            return false;
        }
    }

    /** Opens the system notification shade or quick settings. */
    public static void expandStatusBar(Context c, boolean settings) {
        try {
            Object sb = c.getSystemService("statusbar");
            if (sb == null) return;
            sb.getClass().getMethod(settings ? "expandSettingsPanel" : "expandNotificationsPanel").invoke(sb);
        } catch (Throwable t) {
            Log.w(TAG, "expand status bar failed: " + t);
        }
    }
}
