/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Who the Hub's entries are from, as the phone's contacts know them: a picture, whether they are
 * a favourite, their numbers and addresses. An entry is tied to a contact by what its app said
 * about the sender (a contact, a number, an address) or, failing that, by a name that only one
 * contact has. Read only when the user allowed contacts; nothing is copied but the small picture.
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
    }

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
