/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

import io.github.giannoccarol.mora10.priv.Priv;

/**
 * Turns the screen off, as the power key does.
 *
 * <p>An ordinary app has no call for that. Android gives it to two kinds of app: one signed with
 * the platform's key, as the launcher of a ROM is, which asks the power manager; and an
 * accessibility service the user turned on, which may ask for the lock screen
 * ({@link LockService}). The launcher's service asks for no events and cannot read the screen:
 * locking is all it does.
 */
public final class ScreenLock {
    private ScreenLock() {}

    private static final String DEVICE_POWER = "android.permission.DEVICE_POWER";

    /** True when the screen can be turned off from here now. */
    public static boolean ready(Context c) {
        return Priv.has(c, DEVICE_POWER) || LockService.running();
    }

    /** @return false when it could not be done: see {@link #explain} */
    public static boolean lock(Context c) {
        if (Priv.has(c, DEVICE_POWER)) {
            try {
                PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
                pm.getClass().getMethod("goToSleep", long.class).invoke(pm, SystemClock.uptimeMillis());
                return true;
            } catch (ReflectiveOperationException | RuntimeException e) {
                // The service below, if it is on.
            }
        }
        LockService s = LockService.get();
        return s != null && s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
    }

    /** Says what locking needs on this phone, and offers the page of Android's settings where it is turned on. */
    public static void explain(final Context c) {
        Sheet.confirm(c, c.getString(R.string.shortcut_lock), c.getString(R.string.lock_explain_text),
                c.getString(R.string.lock_explain_open), false, () -> {
                    try {
                        c.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (RuntimeException e) {
                        // No such page on this phone.
                    }
                });
    }
}
