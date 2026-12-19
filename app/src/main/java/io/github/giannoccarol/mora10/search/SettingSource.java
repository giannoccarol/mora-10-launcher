/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

import java.util.List;

/** The pages of the system's settings, by their name and by other words for what they are about, and the launcher's own. */
final class SettingSource extends Source {
    private static final Object[][] SETTINGS = {
            {R.string.set_wifi, "wifi wi-fi wlan rete network", Settings.ACTION_WIFI_SETTINGS},
            {R.string.set_bluetooth, "bluetooth bt", Settings.ACTION_BLUETOOTH_SETTINGS},
            {R.string.set_mobile, "mobile data dati sim apn roaming rete cellulare", Settings.ACTION_DATA_ROAMING_SETTINGS},
            {R.string.set_airplane, "airplane flight aereo offline", Settings.ACTION_AIRPLANE_MODE_SETTINGS},
            {R.string.set_display, "display screen brightness schermo luminosita", Settings.ACTION_DISPLAY_SETTINGS},
            {R.string.set_sound, "sound volume ringtone audio suoni suoneria", Settings.ACTION_SOUND_SETTINGS},
            {R.string.set_battery, "battery power batteria energia", Intent.ACTION_POWER_USAGE_SUMMARY},
            {R.string.set_storage, "storage memory space memoria spazio archiviazione", Settings.ACTION_INTERNAL_STORAGE_SETTINGS},
            {R.string.set_apps, "apps applications applicazioni", Settings.ACTION_APPLICATION_SETTINGS},
            {R.string.set_date, "date time clock data ora orologio", Settings.ACTION_DATE_SETTINGS},
            {R.string.set_language, "language locale lingua", Settings.ACTION_LOCALE_SETTINGS},
            {R.string.set_keyboard, "keyboard input tastiera", Settings.ACTION_HARD_KEYBOARD_SETTINGS},
            {R.string.set_security, "security lock password pin sicurezza blocco", Settings.ACTION_SECURITY_SETTINGS},
            {R.string.set_location, "location gps posizione", Settings.ACTION_LOCATION_SOURCE_SETTINGS},
            {R.string.set_accounts, "accounts sync account sincronizzazione", Settings.ACTION_SYNC_SETTINGS},
            {R.string.set_accessibility, "accessibility accessibilita", Settings.ACTION_ACCESSIBILITY_SETTINGS},
            {R.string.set_developer, "developer debug adb sviluppatore", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS},
            {R.string.set_about, "about phone device info telefono informazioni", Settings.ACTION_DEVICE_INFO_SETTINGS},
            {R.string.set_nfc, "nfc", Settings.ACTION_NFC_SETTINGS},
            {R.string.set_vpn, "vpn", Settings.ACTION_VPN_SETTINGS},
            {R.string.set_data_usage, "data usage traffico consumo dati", Settings.ACTION_DATA_USAGE_SETTINGS},
            {R.string.set_home, "home launcher default predefinita", Settings.ACTION_HOME_SETTINGS},
            {R.string.set_notifications, "notification access hub notifiche accesso", Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS},
            {R.string.set_wallpaper, "wallpaper background sfondo", Intent.ACTION_SET_WALLPAPER},
            {R.string.set_dnd, "do not disturb dnd silence non disturbare silenzio", "android.settings.ZEN_MODE_PRIORITY_SETTINGS"},
            {R.string.set_default_apps, "default apps browser dialer app predefinite", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS},
            {R.string.set_battery_saver, "battery saver risparmio energetico batteria", Settings.ACTION_BATTERY_SAVER_SETTINGS},
            {R.string.set_night, "night light blue luce notturna", Settings.ACTION_NIGHT_DISPLAY_SETTINGS},
            {R.string.set_privacy, "privacy permissions permessi", Settings.ACTION_PRIVACY_SETTINGS},
            {R.string.set_input, "input method ime on-screen keyboard tastiera su schermo", Settings.ACTION_INPUT_METHOD_SETTINGS},
            {R.string.set_cast, "cast screen mirror trasmetti schermo", Settings.ACTION_CAST_SETTINGS},
            {R.string.set_print, "print printer stampa stampante", Settings.ACTION_PRINT_SETTINGS},
            {R.string.set_usage, "usage access accesso dati utilizzo", Settings.ACTION_USAGE_ACCESS_SETTINGS},
            {R.string.set_screensaver, "screen saver daydream salvaschermo", Settings.ACTION_DREAM_SETTINGS},
            {R.string.set_all, "settings options impostazioni opzioni", Settings.ACTION_SETTINGS},
    };

    @Override
    int kind() {
        return SearchEngine.SETTING;
    }

    @Override
    void find(Context c, Query q, List<SearchEngine.Result> out) {
        for (Object[] s : SETTINGS) {
            String title = c.getString((Integer) s[0]);
            int score = Math.max(Match.score(AppInfo.fold(title), q), words((String) s[1], q));
            if (score == 0) continue;
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.SETTING;
            r.title = title;
            r.glyph = Glyph.GEAR;
            r.intent = new Intent((String) s[2]);
            // A setting is rarely what is meant when an app or a person answers as well.
            r.score = score - 6;
            r.key = "set:" + s[2];
            out.add(r);
        }
        String own = c.getString(R.string.settings_title);
        int score = Math.max(Match.score(AppInfo.fold(own), q), words("launcher mora home", q));
        if (score > 0) {
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.SETTING;
            r.title = own;
            r.glyph = Glyph.GEAR;
            r.intent = new Intent(c, SettingsActivity.class);
            r.score = score - 6;
            r.key = "set:mora";
            out.add(r);
        }
    }

    /** The other words a page answers to: one of them must begin with what was typed. */
    private static int words(String words, Query q) {
        if (q.folded.length() < 2) return 0;
        for (String w : words.split(" ")) if (w.startsWith(q.folded)) return Match.WORD;
        return 0;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_setting_ex, R.string.help_setting, Glyph.GEAR));
    }
}
