/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/**
 * The accessibility service that lets the launcher lock the screen ({@link ScreenLock}) on a
 * phone where it is an ordinary app. It asks for no events and no window content
 * (res/xml/lock_service.xml): it is told nothing of what happens on the screen. It is off until
 * the user turns it on in Android's settings.
 */
public final class LockService extends AccessibilityService {
    private static volatile LockService running;

    static LockService get() {
        return running;
    }

    static boolean running() {
        return running != null;
    }

    @Override
    protected void onServiceConnected() {
        running = this;
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        running = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        running = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // None are asked for.
    }

    @Override
    public void onInterrupt() {
        // Nothing is spoken or shown.
    }
}
