/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.view.View;
import android.widget.EditText;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.ScreenLock;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.night.BedsideActivity;
import io.github.giannoccarol.mora10.priv.Priv;


/**
 * One-key shortcuts on the home screen, in the manner of the BB10 keyboard phones: every letter
 * can open an app, do a launcher action or dial a number. A long press always runs the shortcut;
 * a short press does too when "typing on the home" is set to shortcuts instead of search.
 */
public final class Shortcuts {
    private Shortcuts() {}

    private static final String PREFIX = "shortcut_";
    public static final String NONE = "none";

    /** Whether a setting is the shortcut of a letter. */
    static boolean isKey(String pref) {
        int n = PREFIX.length();
        return pref.length() == n + 1 && pref.startsWith(PREFIX) && pref.charAt(n) >= 'a' && pref.charAt(n) <= 'z';
    }

    /** Built-in actions, in the order shown when choosing one. */
    public static final String[] ACTIONS = {
            "act:hub", "act:search", "act:frames", "act:notifications", "act:quick_settings", "act:lock",
            "act:phone", "act:sms", "act:compose", "act:contacts",
            "act:browser", "act:calendar", "act:calculator", "act:clock", "act:camera", "act:settings",
            "act:launcher_settings", "act:bedside",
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
            case "act:notifications":
                return c.getString(R.string.set_swipe_notifications);
            case "act:quick_settings":
                return c.getString(R.string.set_swipe_quick);
            case "act:lock":
                return c.getString(R.string.shortcut_lock);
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
            case "act:bedside":
                return c.getString(R.string.bedside);
            default:
                return action;
        }
    }

    /** The line icon that stands for an action, for the dock and for lists. */
    public static String glyph(String action) {
        if (action == null) return Glyph.CLOSE;
        if (action.startsWith("tel:")) return Glyph.PHONE;
        if (action.startsWith("app:")) return Glyph.FRAMES;
        switch (action) {
            case "act:hub":
                return Glyph.MAIL;
            case "act:search":
                return Glyph.SEARCH;
            case "act:frames":
                return Glyph.FRAMES;
            case "act:notifications":
                return Glyph.BELL;
            case "act:lock":
                return Glyph.LOCK;
            case "act:phone":
                return Glyph.PHONE;
            case "act:sms":
                return Glyph.SMS;
            case "act:compose":
                return Glyph.COMPOSE;
            case "act:contacts":
                return Glyph.PERSON;
            case "act:browser":
                return Glyph.GLOBE;
            case "act:calendar":
                return Glyph.CALENDAR;
            case "act:calculator":
                return Glyph.CALCULATOR;
            case "act:clock":
                return Glyph.CLOCK;
            case "act:camera":
                return Glyph.CAMERA;
            case "act:bedside":
                return Glyph.MOON;
            default:
                return Glyph.GEAR;
        }
    }

    public interface Chosen {
        /** @param action the chosen action, or null for "none" */
        void onChosen(String action);
    }

    /**
     * Asks the user for an action: none, an app, a number to dial, or a built-in one.
     *
     * @param current the action in place now, which is shown as chosen; may be null
     */
    public static void choose(final Context c, CharSequence title, boolean allowNone, final String current,
            final Chosen done) {
        Sheet s = new Sheet(c, title);
        if (allowNone) {
            s.choice(Glyph.CLOSE, null, c.getString(R.string.shortcut_none), null, current == null,
                    () -> done.onChosen(null));
        }
        final boolean app = current != null && current.startsWith("app:");
        final boolean tel = current != null && current.startsWith("tel:");
        s.choice(Glyph.FRAMES, null, c.getString(R.string.shortcut_app), app ? describe(c, current) : null, app,
                () -> chooseApp(c, app ? current.substring(4) : null, done));
        s.choice(Glyph.PHONE, null, c.getString(R.string.shortcut_dial), tel ? current.substring(4) : null, tel,
                () -> chooseNumber(c, tel ? current.substring(4) : "", done));
        s.section(c.getString(R.string.shortcut_actions));
        for (final String a : ACTIONS) {
            s.choice(glyph(a), null, describe(c, a), null, a.equals(current), () -> done.onChosen(a));
        }
        s.show();
    }

    private static void chooseApp(Context c, String currentKey, final Chosen done) {
        Sheet s = new Sheet(c, c.getString(R.string.shortcut_app));
        for (final AppInfo a : App.get().apps().all()) {
            s.choice(null, a.icon, a.label, null, a.key.equals(currentKey), () -> done.onChosen("app:" + a.key));
        }
        s.show();
    }

    private static void chooseNumber(Context c, String number, final Chosen done) {
        Sheet s = new Sheet(c, c.getString(R.string.shortcut_dial));
        final Sheet.Typed typed = text -> {
            if (!text.isEmpty()) done.onChosen("tel:" + text);
        };
        final EditText input = s.field(Sheet.PHONE, c.getString(R.string.shortcut_dial_hint), typed);
        input.setText(number);
        input.setSelection(number.length());
        s.key(c.getString(android.R.string.cancel), false, false, null);
        s.key(c.getString(android.R.string.ok), true, false, () -> typed.onTyped(input.getText().toString().trim()));
        s.show();
    }

    public static void run(HomeActivity home, String action) {
        run(home, action, null);
    }

    /** @param source the key on the home that was pressed for it, which an app sets off from; or null */
    public static void run(HomeActivity home, String action, View source) {
        if (action == null) return;
        if (action.startsWith("app:")) {
            AppInfo app = App.get().apps().get(action.substring(4));
            if (app != null) home.launchApp(app, source);
            return;
        }
        if (action.startsWith("tel:")) {
            home.launchIntent(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", action.substring(4), null)), source);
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
            case "act:notifications":
                Priv.expandStatusBar(home, false);
                break;
            case "act:quick_settings":
                Priv.expandStatusBar(home, true);
                break;
            case "act:lock":
                // Where the phone does not let the launcher do it yet, it says what is needed.
                if (!ScreenLock.lock(home)) ScreenLock.explain(home);
                break;
            case "act:bedside":
                home.startSafely(new Intent(home, BedsideActivity.class), null);
                break;
            case "act:phone":
                home.launchIntent(new Intent(Intent.ACTION_DIAL), source);
                break;
            case "act:sms":
                home.launchIntent(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING), source);
                break;
            case "act:compose":
                home.launchIntent(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")), source);
                break;
            case "act:contacts":
                home.launchIntent(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI), source);
                break;
            case "act:browser":
                home.launchIntent(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER), source);
                break;
            case "act:calendar":
                home.launchIntent(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR), source);
                break;
            case "act:calculator":
                home.launchIntent(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR), source);
                break;
            case "act:clock":
                home.launchIntent(new Intent(AlarmClock.ACTION_SHOW_ALARMS), source);
                break;
            case "act:camera":
                home.launchIntent(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), source);
                break;
            case "act:settings":
                home.launchIntent(new Intent(android.provider.Settings.ACTION_SETTINGS), source);
                break;
            case "act:launcher_settings":
                home.startSafely(new Intent(home, SettingsActivity.class), null);
                break;
            default:
                break;
        }
    }
}
