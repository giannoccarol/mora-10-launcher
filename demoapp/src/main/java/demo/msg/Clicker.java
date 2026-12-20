/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package demo.msg;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;

/**
 * An accessibility service that does what the touchpad keyboards of some phones do through the
 * same doors (the "scroll assistant" and "slide and click" of the Titan phones, TalkBack's double
 * tap): it clicks an element of the screen and scrolls what scrolls, by asking the app, not by
 * touching the glass. It is in the Chat demo app (demoapp/src/chat), switched off until:
 *
 *   adb shell settings put secure enabled_accessibility_services demo.msg.chat/demo.msg.Clicker
 *   adb shell settings put secure accessibility_enabled 1
 *
 * then, with the launcher on screen:
 *
 *   adb shell am broadcast -p demo.msg.chat -a demo.msg.CLICK -e text Clock     clicks "Clock"
 *   adb shell am broadcast -p demo.msg.chat -a demo.msg.CLICK -e scroll forward (or backward)
 *
 * and logcat -s demo.msg says what it found and whether the app took the action.
 */
public final class Clicker extends AccessibilityService {
    private static final String TAG = "demo.msg";

    private final BroadcastReceiver ask = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) {
                Log.i(TAG, "clicker: no window");
                return;
            }
            String text = i.getStringExtra("text");
            String scroll = i.getStringExtra("scroll");
            if (text != null) click(root, text);
            else if (scroll != null) scroll(root, "backward".equals(scroll));
        }
    };

    @Override
    protected void onServiceConnected() {
        registerReceiver(ask, new IntentFilter("demo.msg.CLICK"));
        Log.i(TAG, "clicker: on");
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(ask);
        super.onDestroy();
    }

    private void click(AccessibilityNodeInfo root, String text) {
        AccessibilityNodeInfo found = find(root, n -> text.contentEquals(label(n)));
        if (found == null) {
            Log.i(TAG, "clicker: nothing called " + text);
            return;
        }
        Log.i(TAG, "clicker: " + text + " is " + found.getClassName() + ", clickable=" + found.isClickable()
                + ", click taken=" + found.performAction(AccessibilityNodeInfo.ACTION_CLICK));
    }

    private void scroll(AccessibilityNodeInfo root, boolean back) {
        AccessibilityNodeInfo found = find(root, AccessibilityNodeInfo::isScrollable);
        if (found == null) {
            Log.i(TAG, "clicker: nothing scrolls");
            return;
        }
        int action = back ? AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD : AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
        Log.i(TAG, "clicker: scrolling " + found.getClassName() + (back ? " back" : " on") + ", taken="
                + found.performAction(action));
    }

    private static CharSequence label(AccessibilityNodeInfo n) {
        CharSequence d = n.getContentDescription();
        if (d != null) return d;
        CharSequence t = n.getText();
        return t == null ? "" : t;
    }

    private interface Test {
        boolean ok(AccessibilityNodeInfo n);
    }

    /** The first node, in breadth-first order, that passes the test and is on screen. */
    private static AccessibilityNodeInfo find(AccessibilityNodeInfo root, Test test) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo n = queue.poll();
            if (n.isVisibleToUser() && test.ok(n)) return n;
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo child = n.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        return null;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }
}
