/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.Manifest;
import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.hub.Accounts;
import io.github.giannoccarol.mora10.hub.HubItem;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What typing on the home screen finds: instant actions ("call anna", "text 333...", "timer 5"),
 * apps, contacts, system settings and Hub entries, and a web search as the last line.
 */
public final class SearchEngine {
    private SearchEngine() {}

    public static final int ACTION = 0;
    public static final int APP = 1;
    public static final int CONTACT = 2;
    public static final int SETTING = 3;
    public static final int HUB = 4;
    public static final int WEB = 5;
    public static final int GRANT = 6;

    public static final class Result {
        public int type;
        public String title;
        public String subtitle;
        public Bitmap icon;
        public String glyph;
        public Intent intent;
        public AppInfo app;
        public HubItem hubItem;
        /** The time of the message found in that entry, 0 when the entry itself matched. */
        public long hubTime;
    }

    private static final Pattern NUMBER = Pattern.compile("^[+*#0-9][0-9 *#()\\-]{2,}$");
    private static final Pattern VERB = Pattern.compile("^(\\p{L}+)\\s+(.+)$");
    private static final Pattern TIME = Pattern.compile("^(\\d{1,2})[:.](\\d{2})$");
    private static final Pattern URL = Pattern.compile("^(https?://)?[\\w\\-]+(\\.[\\w\\-]+)+(/\\S*)?$");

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
            {R.string.set_all, "settings options impostazioni opzioni", Settings.ACTION_SETTINGS},
    };

    public static boolean contactsAllowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    private static final class Contact {
        String name;
        String number;
        Uri uri;
    }

    /** Runs on the worker thread. */
    public static List<Result> query(Context c, String raw) {
        ArrayList<Result> out = new ArrayList<>();
        String q = raw.trim();
        if (q.isEmpty()) return out;
        String folded = AppInfo.fold(q);
        boolean contacts = contactsAllowed(c);

        // --- instant actions --------------------------------------------------------------
        if (NUMBER.matcher(q).matches()) {
            String number = q.replaceAll("[ ()\\-]", "");
            out.add(action(c.getString(R.string.act_call, q), null, Glyph.PHONE, dial(c, number)));
            out.add(action(c.getString(R.string.act_text, q), null, Glyph.SMS,
                    new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))));
        }
        Matcher verb = VERB.matcher(q);
        if (verb.matches()) {
            String v = AppInfo.fold(verb.group(1));
            String rest = verb.group(2).trim();
            switch (v) {
                case "call":
                case "chiama":
                case "tel":
                    if (NUMBER.matcher(rest).matches()) {
                        out.add(action(c.getString(R.string.act_call, rest), null, Glyph.PHONE,
                                dial(c, rest.replaceAll("[ ()\\-]", ""))));
                    } else if (contacts) {
                        for (Contact ct : phones(c, rest, 3)) {
                            out.add(action(c.getString(R.string.act_call, ct.name), ct.number, Glyph.PHONE,
                                    dial(c, ct.number)));
                        }
                    }
                    break;
                case "text":
                case "sms":
                case "msg":
                case "message":
                case "messaggio":
                case "scrivi":
                    if (contacts) {
                        // "text anna running late": the longest contact match takes the name, the rest is the message.
                        String[] words = rest.split("\\s+");
                        boolean found = false;
                        for (int n = Math.min(3, words.length); n >= 1 && !found; n--) {
                            String name = TextUtils.join(" ", java.util.Arrays.copyOfRange(words, 0, n));
                            String body = TextUtils.join(" ", java.util.Arrays.copyOfRange(words, n, words.length));
                            for (Contact ct : phones(c, name, 2)) {
                                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", ct.number, null));
                                if (!body.isEmpty()) i.putExtra("sms_body", body);
                                out.add(action(c.getString(R.string.act_text, ct.name),
                                        body.isEmpty() ? ct.number : body, Glyph.SMS, i));
                                found = true;
                            }
                        }
                    }
                    break;
                case "email":
                case "mail":
                    if (rest.contains("@")) {
                        out.add(action(c.getString(R.string.act_email, rest), null, Glyph.MAIL,
                                new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", rest, null))));
                    } else if (contacts) {
                        for (Contact ct : emails(c, rest, 3)) {
                            out.add(action(c.getString(R.string.act_email, ct.name), ct.number, Glyph.MAIL,
                                    new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", ct.number, null))));
                        }
                    }
                    break;
                case "note":
                case "nota":
                case "appunto":
                    out.add(action(c.getString(R.string.act_note), rest, Glyph.NOTE,
                            Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, rest), null)));
                    break;
                case "timer": {
                    try {
                        int minutes = Integer.parseInt(rest.replaceAll("\\D", ""));
                        out.add(action(c.getString(R.string.act_timer, minutes), null, Glyph.CLOCK,
                                new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)));
                    } catch (NumberFormatException ignored) {
                        // Not a number of minutes.
                    }
                    break;
                }
                case "alarm":
                case "sveglia": {
                    Matcher t = TIME.matcher(rest);
                    if (t.matches()) {
                        int hh = Integer.parseInt(t.group(1));
                        int mm = Integer.parseInt(t.group(2));
                        if (hh < 24 && mm < 60) {
                            out.add(action(c.getString(R.string.act_alarm, String.format(Locale.ROOT, "%d:%02d", hh, mm)),
                                    null, Glyph.CLOCK, new Intent(AlarmClock.ACTION_SET_ALARM)
                                            .putExtra(AlarmClock.EXTRA_HOUR, hh).putExtra(AlarmClock.EXTRA_MINUTES, mm)));
                        }
                    }
                    break;
                }
                case "map":
                case "maps":
                case "mappa":
                case "naviga":
                    out.add(action(c.getString(R.string.act_map, rest), null, Glyph.PIN,
                            new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(rest)))));
                    break;
                case "web":
                case "search":
                case "cerca":
                    out.add(web(c, rest));
                    break;
                default:
                    break;
            }
        }
        if (URL.matcher(q).matches() && q.contains(".") && !q.contains(" ")) {
            String url = q.startsWith("http") ? q : "https://" + q;
            out.add(action(c.getString(R.string.act_open, q), null, Glyph.GLOBE,
                    new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
        }

        // --- apps -------------------------------------------------------------------------
        ArrayList<AppInfo> first = new ArrayList<>();
        ArrayList<AppInfo> second = new ArrayList<>();
        ArrayList<AppInfo> third = new ArrayList<>();
        boolean showHidden = Prefs.bool(c, Prefs.SEARCH_HIDDEN, true);
        java.util.Set<String> hidden = Prefs.get(c).getStringSet(Prefs.HIDDEN_APPS, new java.util.HashSet<>());
        for (AppInfo a : App.get().apps().all()) {
            if (!showHidden && hidden.contains(a.key)) continue;
            if (a.folded.startsWith(folded)) first.add(a);
            else if (a.folded.contains(" " + folded)) second.add(a);
            else if (a.folded.contains(folded) || initials(a.folded).startsWith(folded)) third.add(a);
        }
        first.addAll(second);
        first.addAll(third);
        for (int i = 0; i < first.size() && i < 8; i++) {
            AppInfo a = first.get(i);
            Result r = new Result();
            r.type = APP;
            r.title = a.label;
            r.icon = a.icon;
            r.app = a;
            out.add(r);
        }

        // --- contacts ---------------------------------------------------------------------
        if (contacts) {
            for (Contact ct : phones(c, q, 4)) {
                Result r = new Result();
                r.type = CONTACT;
                r.title = ct.name;
                r.subtitle = ct.number;
                r.glyph = Glyph.PERSON;
                r.intent = new Intent(Intent.ACTION_VIEW, ct.uri);
                out.add(r);
            }
        } else if (q.length() >= 2) {
            Result r = new Result();
            r.type = GRANT;
            r.title = c.getString(R.string.search_contacts_off);
            r.subtitle = c.getString(R.string.search_contacts_grant);
            r.glyph = Glyph.PERSON;
            out.add(r);
        }

        // --- settings ---------------------------------------------------------------------
        int settings = 0;
        for (Object[] s : SETTINGS) {
            String title = c.getString((Integer) s[0]);
            String hay = AppInfo.fold(title) + " " + s[1];
            if (!matchesWord(hay, folded)) continue;
            Result r = new Result();
            r.type = SETTING;
            r.title = title;
            r.glyph = Glyph.GEAR;
            r.intent = new Intent((String) s[2]);
            out.add(r);
            if (++settings >= 4) break;
        }
        String own = c.getString(R.string.settings_title);
        if (matchesWord(AppInfo.fold(own) + " launcher mora home", folded)) {
            Result r = new Result();
            r.type = SETTING;
            r.title = own;
            r.glyph = Glyph.GEAR;
            r.intent = new Intent(c, SettingsActivity.class);
            out.add(r);
        }

        // --- hub --------------------------------------------------------------------------
        if (folded.length() >= 2) {
            // Rows and every message kept: an entry found by a message shows that message's line.
            ArrayList<HubItem> rows = new ArrayList<>(App.get().hub().items());
            int hub = 0;
            for (io.github.giannoccarol.mora10.hub.HubStore.Found f : App.get().hub().searchNow(folded, rows)) {
                HubItem it = f.item;
                if (it.later > 0) continue;
                Result r = new Result();
                r.type = HUB;
                r.title = TextUtils.isEmpty(it.title) ? Accounts.label(c, it.pkg) : it.title;
                r.subtitle = f.line == null ? it.text : f.line;
                r.icon = Accounts.icon(c, it.pkg);
                r.hubItem = it;
                r.hubTime = f.time;
                out.add(r);
                if (++hub >= 3) break;
            }
        }

        out.add(web(c, q));
        return out;
    }

    private static boolean matchesWord(String hay, String needle) {
        if (hay.startsWith(needle)) return true;
        return hay.contains(" " + needle);
    }

    private static String initials(String folded) {
        StringBuilder b = new StringBuilder();
        for (String w : folded.split("\\s+")) if (!w.isEmpty()) b.append(w.charAt(0));
        return b.toString();
    }

    private static Result action(String title, String subtitle, String glyph, Intent intent) {
        Result r = new Result();
        r.type = ACTION;
        r.title = title;
        r.subtitle = subtitle;
        r.glyph = glyph;
        r.intent = intent;
        return r;
    }

    private static Result web(Context c, String q) {
        Result r = new Result();
        r.type = WEB;
        r.title = c.getString(R.string.act_web, q);
        r.glyph = Glyph.GLOBE;
        Intent i = new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q);
        if (i.resolveActivity(c.getPackageManager()) == null) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(q)));
        }
        r.intent = i;
        return r;
    }

    /** Calls directly when the user allowed it; otherwise opens the dialler with the number. */
    private static Intent dial(Context c, String number) {
        boolean direct = c.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        return new Intent(direct ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", number, null));
    }

    private static List<Contact> phones(Context c, String name, int max) {
        ArrayList<Contact> out = new ArrayList<>();
        Uri uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(name));
        try (Cursor cur = c.getContentResolver().query(uri,
                new String[] {ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                        ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY},
                null, null, null)) {
            while (cur != null && cur.moveToNext() && out.size() < max) {
                Contact ct = new Contact();
                ct.name = cur.getString(0);
                ct.number = cur.getString(1);
                ct.uri = ContactsContract.Contacts.getLookupUri(cur.getLong(2), cur.getString(3));
                if (ct.name != null && ct.number != null) out.add(ct);
            }
        } catch (RuntimeException ignored) {
            // No contacts provider or no permission.
        }
        return out;
    }

    private static List<Contact> emails(Context c, String name, int max) {
        ArrayList<Contact> out = new ArrayList<>();
        Uri uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Email.CONTENT_FILTER_URI, Uri.encode(name));
        try (Cursor cur = c.getContentResolver().query(uri,
                new String[] {ContactsContract.CommonDataKinds.Email.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Email.ADDRESS},
                null, null, null)) {
            while (cur != null && cur.moveToNext() && out.size() < max) {
                Contact ct = new Contact();
                ct.name = cur.getString(0);
                ct.number = cur.getString(1);
                if (ct.name != null && ct.number != null) out.add(ct);
            }
        } catch (RuntimeException ignored) {
            // No contacts provider or no permission.
        }
        return out;
    }
}
