/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.ContactsContract;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.hub.HubItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What typing on the home screen finds. Each place it looks in is a {@link Source}; this class
 * asks them, the quick ones first and those that read a database a moment later, and puts what
 * they found in order: what was asked for in so many words, then each kind of result by how well
 * its best one answers, with what is usually chosen ahead, and the web as the last line.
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
    /** A sum, a measure, a date worked out from what was typed. */
    public static final int ANSWER = 7;
    public static final int HELP = 8;
    /** Something searched for before, offered when nothing is typed yet. */
    public static final int RECENT = 9;
    /** An appointment in the calendar. */
    public static final int EVENT = 10;
    /** Something the phone or the launcher does at a word: the torch, a panel, a page of the settings. */
    public static final int COMMAND = 11;
    /** A way to reach the person found first: a call, a message, a chat in an app. */
    public static final int REACH = 12;
    /** Every kind: the scope of a search that was not narrowed. */
    public static final int ALL = -1;

    /** Something else that can be done with a result, besides opening it. */
    public static final class Extra {
        public String glyph;
        public String label;
        public Intent intent;
        public Runnable run;
    }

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
        /** How well it answers what was typed; see {@link Match}. */
        public int score;
        /** The same with what the history adds: what the results are put in order by. */
        public int rank;
        /** What the history knows it by, or null for a result it does not follow. */
        public String key;
        /** For a result that is something to type: choosing it puts these words in the field. */
        public String fill;
        /** For a result that does something of the launcher's own instead of opening anything. */
        public Runnable run;
        /** Where the typed letters stand in the title, to mark them; -1 when they are not marked. */
        public int markAt = -1;
        public int markLen;
        /** What else can be done with it: shown when the result is held, or with the menu key. */
        public final ArrayList<Extra> more = new ArrayList<>();
        /** For the row that stands for the results left out of a card: the kind it shows all of. */
        public int moreOf = ALL;
        /** For a result whose card is named after what it is about (a person), that name. */
        public String section;

        public Result more(String glyph, String label, Intent intent) {
            Extra e = new Extra();
            e.glyph = glyph;
            e.label = label;
            e.intent = intent;
            more.add(e);
            return this;
        }

        public Result more(String glyph, String label, Runnable run) {
            Extra e = new Extra();
            e.glyph = glyph;
            e.label = label;
            e.run = run;
            more.add(e);
            return this;
        }
    }

    public interface Listener {
        /**
         * Called on the main thread, once with what the quick sources found and, when there are
         * slower ones to wait for, again with everything.
         */
        void onResults(List<Result> results, boolean complete);
    }

    static final class Contact {
        String name;
        String number;
        Uri uri;
    }

    private static final Source[] SOURCES = {new AnswerSource(), new ActionSource(), new AppSource(),
            new ShortcutSource(), new ContactSource(), new HubSource(), new EventSource(), new CommandSource(),
            new SettingSource(), new WebSource()};

    public static boolean contactsAllowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Looks for what was typed, in everything or in one kind of result only. */
    public static void search(final Context c, String raw, final int scope, final Listener l) {
        final Query q = new Query(raw, scope);
        App.IO.execute(() -> {
            if (asksForHelp(q.text)) {
                final ArrayList<Result> help = new ArrayList<>();
                for (Source s : SOURCES) s.help(c, help);
                // The first line typed about stands nearest the field, as the first result does.
                App.MAIN.post(() -> l.onResults(help, true));
                return;
            }
            final ArrayList<Result> found = new ArrayList<>();
            boolean wait = false;
            for (Source s : SOURCES) {
                if (!s.in(scope)) continue;
                if (s.slow()) wait = true;
                else ask(s, c, q, found);
            }
            final List<Result> first = arrange(c, q, found);
            final boolean more = wait;
            App.MAIN.post(() -> l.onResults(first, !more));
            if (!wait) return;
            for (Source s : SOURCES) if (s.in(scope) && s.slow()) ask(s, c, q, found);
            final List<Result> all = arrange(c, q, found);
            App.MAIN.post(() -> l.onResults(all, true));
        });
    }

    /** A question mark, or the word for help, asks what the search can do. */
    public static boolean asksForHelp(String text) {
        String t = text.trim().toLowerCase(java.util.Locale.ROOT);
        return t.equals("?") || t.equals("help") || t.equals("aiuto");
    }

    private static void ask(Source s, Context c, Query q, List<Result> out) {
        try {
            s.find(c, q, out);
        } catch (RuntimeException ignored) {
            // One source failing (a provider gone, a permission taken back) leaves the others.
        }
    }

    /** Kind by kind, the best first; within a kind, the best first. */
    private static List<Result> arrange(Context c, Query q, List<Result> found) {
        ArrayList<Result> all = new ArrayList<>(found);
        for (Result r : all) r.rank = r.score + History.boost(c, r.key, q.folded);
        Collections.sort(all, (a, b) -> Integer.compare(b.rank, a.rank));
        ArrayList<Integer> kinds = new ArrayList<>();
        for (Result r : all) {
            int k = kindOf(r);
            if (k != WEB && !kinds.contains(k)) kinds.add(k);
        }
        // What was asked for in so many words, and what was worked out, come before what was found.
        for (int first : new int[] {ANSWER, ACTION}) {
            if (kinds.remove((Integer) first)) kinds.add(0, first);
        }
        // The ways to reach a person stand right under the people, unless what is usually
        // chosen has put them first.
        int people = kinds.indexOf(CONTACT);
        int reach = kinds.indexOf(REACH);
        if (people >= 0 && reach > people + 1) {
            kinds.remove(reach);
            kinds.add(people + 1, REACH);
        }
        kinds.add(WEB);
        ArrayList<Result> out = new ArrayList<>();
        for (int k : kinds) for (Result r : all) if (kindOf(r) == k) out.add(r);
        return out;
    }

    /** The card a result goes on: asking for the contacts stands where the contacts would. */
    public static int kindOf(Result r) {
        return r.type == GRANT ? CONTACT : r.type;
    }

    /** What stands under the field before anything is typed: the apps opened most from here, and the last searches. */
    public static List<Result> zero(Context c) {
        ArrayList<Result> out = new ArrayList<>();
        int rank = 100;
        for (String key : History.top(c, "app:", 4)) {
            AppInfo a = App.get().apps().get(key.substring(4));
            if (a == null) continue;
            Result r = AppSource.of(c, a, rank--, null);
            r.rank = r.score;
            out.add(r);
        }
        for (String text : History.recent(c)) {
            Result r = new Result();
            r.type = RECENT;
            r.title = text;
            r.glyph = Glyph.CLOCK;
            r.fill = text;
            out.add(r);
        }
        return out;
    }

    /** Calls directly when the user allowed it; otherwise opens the dialler with the number. */
    public static Intent dial(Context c, String number) {
        boolean direct = c.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        return new Intent(direct ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", number, null));
    }

    static List<Contact> phones(Context c, String name, int max) {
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

    static List<Contact> emails(Context c, String name, int max) {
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
