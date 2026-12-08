/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.ten.settings;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.provider.MediaStore;

import io.github.giannoccarol.ten.App;
import io.github.giannoccarol.ten.HomeActivity;
import io.github.giannoccarol.ten.Prefs;
import io.github.giannoccarol.ten.R;
import io.github.giannoccarol.ten.apps.AppInfo;

/**
 * One-key shortcuts on the home screen, in the manner of the BB10 keyboard phones: every letter
 * can open an app, do a launcher action or dial a number. A long press always runs the shortcut;
 * a short press does too when "typing on the home" is set to shortcuts instead of search.
 */
public final class Shortcuts {
    private Shortcuts() {}

    private static final String PREFIX = "shortcut_";
    public static final String NONE = "none";

    /** Built-in actions, in the order shown when choosing one. */
    public static final String[] ACTIONS = {
            "act:hub", "act:search", "act:frames", "act:phone", "act:sms", "act:compose", "act:contacts",
            "act:browser", "act:calendar", "act:calculator", "act:clock", "act:camera", "act:settings",
            "act:launcher_settings",
    };

    private static String defaultFor(char letter) {
        switch (letter) {
            case 'm':
                return "act:hub";
            case 's':
                return "act:search";
            case 'f':
                return "act:frames";
            case 'p':
                return "act:phone";
            case 't':
                return "act:sms";
            case 'c':
                return "act:compose";
            case 'a':
                return "act:contacts";
            case 'b':
                return "act:browser";
            case 'l':
                return "act:calendar";
            case 'u':
                return "act:calculator";
            case 'r':
                return "act:clock";
            case 'o':
                return "act:settings";
            default:
                return null;
        }
    }

    /** The action bound to a letter, or null. */
    public static String forKey(Context c, char letter) {
        letter = Character.toLowerCase(letter);
        if (letter < 'a' || letter > 'z') return null;
        String v = Prefs.get(c).getString(PREFIX + letter, null);
        if (v == null) return defaultFor(letter);
        return NONE.equals(v) ? null : v;
    }

    public static void set(Context c, char letter, String action) {
        Prefs.put(c, PREFIX + Character.toLowerCase(letter), action == null ? NONE : action);
    }

    public static String describe(Context c, String action) {
        if (action == null) return c.getString(R.string.shortcut_none);
        if (action.startsWith("app:")) {
            AppInfo app = App.get().apps().get(action.substring(4));
            return app != null ? app.label : c.getString(R.string.shortcut_missing_app);
        }
        if (action.startsWith("tel:")) return c.getString(R.string.act_call, action.substring(4));
        switch (action) {
            case "act:hub":
                return c.getString(R.string.hub_title);
            case "act:search":
                return c.getString(R.string.dock_search);
            case "act:frames":
                return c.getString(R.string.frames_title);
            case "act:phone":
                return c.getString(R.string.dock_phone);
            case "act:sms":
                return c.getString(R.string.hub_text_messages);
            case "act:compose":
                return c.getString(R.string.hub_compose);
            case "act:contacts":
                return c.getString(R.string.sec_contacts);
            case "act:browser":
                return c.getString(R.string.shortcut_browser);
            case "act:calendar":
                return c.getString(R.string.shortcut_calendar);
            case "act:calculator":
                return c.getString(R.string.shortcut_calculator);
            case "act:clock":
                return c.getString(R.string.shortcut_clock);
            case "act:camera":
                return c.getString(R.string.dock_camera);
            case "act:settings":
                return c.getString(R.string.set_all);
            case "act:launcher_settings":
                return c.getString(R.string.settings_title);
            default:
                return action;
        }
    }

    public static void run(HomeActivity home, String action) {
        if (action == null) return;
        if (action.startsWith("app:")) {
            AppInfo app = App.get().apps().get(action.substring(4));
            if (app != null) home.launchApp(app, null);
            return;
        }
        if (action.startsWith("tel:")) {
            home.startSafely(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", action.substring(4), null)), null);
            return;
        }
        switch (action) {
            case "act:hub":
                home.openHub(true);
                break;
            case "act:search":
                home.openSearch("");
                break;
            case "act:frames":
                home.showFrames();
                break;
            case "act:phone":
                home.startSafely(new Intent(Intent.ACTION_DIAL), null);
                break;
            case "act:sms":
                home.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING), null);
                break;
            case "act:compose":
                home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")), null);
                break;
            case "act:contacts":
                home.startSafely(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI), null);
                break;
            case "act:browser":
                home.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER), null);
                break;
            case "act:calendar":
                home.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR), null);
                break;
            case "act:calculator":
                home.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR), null);
                break;
            case "act:clock":
                home.startSafely(new Intent(AlarmClock.ACTION_SHOW_ALARMS), null);
                break;
            case "act:camera":
                home.startSafely(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), null);
                break;
            case "act:settings":
                home.startSafely(new Intent(android.provider.Settings.ACTION_SETTINGS), null);
                break;
            case "act:launcher_settings":
                home.startSafely(new Intent(home, SettingsActivity.class), null);
                break;
            default:
                break;
        }
    }
}
