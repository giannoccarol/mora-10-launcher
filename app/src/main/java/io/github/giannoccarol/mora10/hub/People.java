/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.Manifest;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.ContactsContract;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * Who the Hub's entries are from, as the phone's contacts know them: a picture, whether they are
 * a favourite, their numbers and addresses. An entry is tied to a contact by what its app said
 * about the sender (a contact, a number, an address) or, failing that, by a name that only one
 * contact has. Read only when the user allowed contacts; nothing is copied but the small picture.
 *
 * <p>A contact also holds the lines other apps wrote in it: a chat in a messaging app, a call in
 * it. The contacts app shows them under the numbers; here they are a person's {@link Way}s. No
 * app is known by name: a line counts when it is of a kind that an app made its own and an
 * activity says it opens that kind.
 */
public final class People {
    public static final class Person {
        public long id;
        public Uri lookup;
        public String name;
        public boolean starred;
        public Uri photo;
        public final ArrayList<String> phones = new ArrayList<>();
        public final ArrayList<String> emails = new ArrayList<>();
        /** The lines other apps keep in the contact, in the order they were written. */
        public final ArrayList<Way> ways = new ArrayList<>();
    }

    /** A line an app keeps in a contact, which that app opens: a chat with the person, a call. */
    public static final class Way {
        /** The line among the contacts' data, and its kind: what the app is opened with. */
        public long id;
        public String mime;
        /** The activity that opens it. */
        public ComponentName opens;
        /** What the app wrote on the line ("Message +39 333 ..."), or null. */
        public String detail;
        /** A call rather than words, as far as the kind of line says. */
        public boolean call;

        /** Opens the line in its app, as the contacts app does. */
        public Intent intent() {
            return new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, id), mime)
                    .setComponent(opens)
                    // Without the second flag a line asked for again only brings the app's task forward.
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        }
    }

    /** The kinds of line Android itself defines are plain names; an app's own begin with "vnd.". */
    private static final String ITEM = "vnd.android.cursor.item/";
    /** How long what was learnt of the kinds of line is kept: apps come and go. */
    private static final long KEEP = 60_000;
    /** By kind of line: the activity that opens it, or null when none does. Guarded by itself. */
    private final HashMap<String, ComponentName> openers = new HashMap<>();
    private long openersAt;

    public interface Callback {
        /** The contact, or null when there is none (or contacts are not allowed). */
        void onPerson(Person p);
    }

    private static final Person NONE = new Person();
    private static final String[] COLS = {ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME, ContactsContract.Contacts.STARRED,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI};

    private final Context context;
    /** By sender (see HubStore.senderKey): the contact found, or NONE. Main thread. */
    private final HashMap<String, Person> known = new HashMap<>();
    private final HashMap<String, ArrayList<Callback>> waiting = new HashMap<>();

    People(Context c) {
        context = c;
    }

    public static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Forgets what was found: contacts were just allowed, or changed. */
    void forget() {
        known.clear();
        synchronized (openers) {
            openers.clear();
        }
    }

    /** The activity that opens a kind of line that is not Android's own, or null. Worker thread. */
    private ComponentName opener(long id, String mime) {
        long now = SystemClock.elapsedRealtime();
        synchronized (openers) {
            if (now - openersAt > KEEP) {
                openers.clear();
                openersAt = now;
            }
            if (openers.containsKey(mime)) return openers.get(mime);
        }
        ComponentName found = null;
        try {
            Intent view = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, id), mime);
            ResolveInfo r = context.getPackageManager().resolveActivity(view, PackageManager.MATCH_DEFAULT_ONLY);
            ActivityInfo ai = r == null ? null : r.activityInfo;
            // One app's own, that anyone may start: not the system's chooser, and not this launcher.
            if (ai != null && ai.exported && !"android".equals(ai.packageName)
                    && !context.getPackageName().equals(ai.packageName)
                    && (ai.permission == null
                    || context.checkSelfPermission(ai.permission) == PackageManager.PERMISSION_GRANTED)) {
                found = new ComponentName(ai.packageName, ai.name);
            }
        } catch (RuntimeException e) {
            // Nothing opens it.
        }
        synchronized (openers) {
            openers.put(mime, found);
        }
        return found;
    }

    /** What is already known about a sender, without looking it up: the contact, or null. */
    Person cached(String key) {
        Person p = known.get(key);
        return p == NONE ? null : p;
    }

    boolean lookedUp(String key) {
        return known.containsKey(key);
    }

    /** Looks a sender up, once; the answer comes on the main thread. */
    void find(final String key, final String personUri, final String name, Callback cb) {
        Person have = known.get(key);
        if (have != null) {
            if (cb != null) cb.onPerson(have == NONE ? null : have);
            return;
        }
        if (!allowed(context)) {
            if (cb != null) cb.onPerson(null);
            return;
        }
        ArrayList<Callback> queue = waiting.get(key);
        if (queue != null) {
            if (cb != null) queue.add(cb);
            return;
        }
        queue = new ArrayList<>();
        if (cb != null) queue.add(cb);
        waiting.put(key, queue);
        App.IO.execute(() -> {
            Person found = null;
            try {
                found = resolve(personUri, name);
            } catch (RuntimeException ignored) {
                // No contacts provider, or the permission went away meanwhile.
            }
            final Person p = found;
            App.MAIN.post(() -> {
                known.put(key, p == null ? NONE : p);
                ArrayList<Callback> q = waiting.remove(key);
                if (q != null) for (Callback c : q) c.onPerson(p);
            });
        });
    }

    /** Worker thread. */
    private Person resolve(String personUri, String name) {
        Person p = null;
        if (personUri != null) {
            if (personUri.startsWith("content://com.android.contacts")) {
                p = first(Uri.parse(personUri), null, null);
            } else if (personUri.startsWith("tel:")) {
                p = first(Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                        Uri.encode(personUri.substring(4))), null, null);
            } else if (personUri.startsWith("mailto:")) {
                p = byData(Uri.withAppendedPath(ContactsContract.CommonDataKinds.Email.CONTENT_LOOKUP_URI,
                        Uri.encode(personUri.substring(7))));
            }
        }
        if (p == null && !TextUtils.isEmpty(name)) {
            // A name counts only when one contact alone carries it.
            try (Cursor c = context.getContentResolver().query(ContactsContract.Contacts.CONTENT_URI, COLS,
                    ContactsContract.Contacts.DISPLAY_NAME + "=? COLLATE NOCASE", new String[] {name}, null)) {
                if (c != null && c.getCount() == 1 && c.moveToFirst()) p = read(c);
            }
        }
        if (p != null) details(p);
        return p;
    }

    private Person first(Uri uri, String where, String[] args) {
        try (Cursor c = context.getContentResolver().query(uri, COLS, where, args, null)) {
            return c != null && c.moveToFirst() ? read(c) : null;
        }
    }

    private Person byData(Uri uri) {
        long id = -1;
        try (Cursor c = context.getContentResolver().query(uri,
                new String[] {ContactsContract.CommonDataKinds.Email.CONTACT_ID}, null, null, null)) {
            if (c != null && c.moveToFirst()) id = c.getLong(0);
        }
        return id < 0 ? null : first(ContactsContract.Contacts.CONTENT_URI, ContactsContract.Contacts._ID + "=?",
                new String[] {String.valueOf(id)});
    }

    private static Person read(Cursor c) {
        Person p = new Person();
        p.id = c.getLong(0);
        p.lookup = ContactsContract.Contacts.getLookupUri(p.id, c.getString(1));
        p.name = c.getString(2);
        p.starred = c.getInt(3) != 0;
        String photo = c.getString(4);
        p.photo = photo == null ? null : Uri.parse(photo);
        return p;
    }

    private void details(Person p) {
        String[] id = {String.valueOf(p.id)};
        try (Cursor c = context.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[] {ContactsContract.CommonDataKinds.Phone.NUMBER},
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID + "=?", id, null)) {
            while (c != null && c.moveToNext()) {
                String n = c.getString(0);
                if (n != null && !p.phones.contains(n)) p.phones.add(n);
            }
        }
        try (Cursor c = context.getContentResolver().query(ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                new String[] {ContactsContract.CommonDataKinds.Email.ADDRESS},
                ContactsContract.CommonDataKinds.Email.CONTACT_ID + "=?", id, null)) {
            while (c != null && c.moveToNext()) {
                String a = c.getString(0);
                if (a != null && !p.emails.contains(a)) p.emails.add(a);
            }
        }
        // The lines other apps keep in the contact.
        try (Cursor c = context.getContentResolver().query(ContactsContract.Data.CONTENT_URI,
                new String[] {ContactsContract.Data._ID, ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1,
                        ContactsContract.Data.DATA3},
                ContactsContract.Data.CONTACT_ID + "=?", id, ContactsContract.Data._ID)) {
            HashSet<String> seen = new HashSet<>();
            while (c != null && c.moveToNext()) {
                String mime = c.getString(1);
                if (mime == null || (mime.startsWith(ITEM) && !mime.startsWith(ITEM + "vnd."))) continue;
                ComponentName opens = opener(c.getLong(0), mime);
                // Two copies of a contact that were joined carry the same line twice.
                if (opens == null || !seen.add(mime + "\n" + c.getString(2))) continue;
                Way w = new Way();
                w.id = c.getLong(0);
                w.mime = mime;
                w.opens = opens;
                String words = c.getString(3);
                w.detail = TextUtils.isEmpty(words) ? null : words;
                String kind = mime.toLowerCase(java.util.Locale.ROOT);
                w.call = kind.contains("call") || kind.contains("voip") || kind.contains("video");
                p.ways.add(w);
            }
        }
    }

    /** The contacts marked as favourites, by name. Worker thread. */
    public List<Person> favourites(int max) {
        ArrayList<Person> out = new ArrayList<>();
        if (!allowed(context)) return out;
        try (Cursor c = context.getContentResolver().query(ContactsContract.Contacts.CONTENT_URI, COLS,
                ContactsContract.Contacts.STARRED + "=1", null, ContactsContract.Contacts.DISPLAY_NAME + " COLLATE NOCASE")) {
            while (c != null && c.moveToNext() && out.size() < max) {
                Person p = read(c);
                details(p);
                out.add(p);
            }
        } catch (RuntimeException ignored) {
            // No contacts provider.
        }
        return out;
    }

    /** Contacts whose name begins with, or holds, these letters. Worker thread. */
    public List<Person> search(String query, int max) {
        ArrayList<Person> out = new ArrayList<>();
        if (!allowed(context) || TextUtils.isEmpty(query)) return out;
        Uri uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query));
        try (Cursor c = context.getContentResolver().query(uri, COLS, null, null, null)) {
            while (c != null && c.moveToNext() && out.size() < max) {
                Person p = read(c);
                details(p);
                out.add(p);
            }
        } catch (RuntimeException ignored) {
            // No contacts provider.
        }
        return out;
    }
}
