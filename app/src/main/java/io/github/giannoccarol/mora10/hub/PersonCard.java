/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.ContactsContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.search.SearchEngine;

import java.util.ArrayList;

/**
 * One person, whatever app they wrote from: ways to reach them (call, text, mail, with the numbers
 * and addresses of the contact when there is one), their conversations in the Hub, and everything
 * they sent.
 */
final class PersonCard {
    private PersonCard() {}

    interface Host {
        void openEntry(HubItem it);

        /** Narrows the Hub to what carries this name. */
        void everythingFrom(String name);
    }

    /** The card of who an entry is from. */
    static void show(final HomeActivity home, final Host host, final HubItem it) {
        final HubStore store = App.get().hub();
        final String name = TextUtils.isEmpty(it.title) ? Accounts.label(home, it.pkg) : it.title;
        store.findPerson(it, p -> show(home, host, name, p, it));
    }

    /**
     * @param p the contact, or null when the person is not among the contacts (or they may not be read)
     * @param from the entry the card was opened from, or null when it was opened from a contact
     */
    static void show(final HomeActivity home, final Host host, final String name, final People.Person p,
            final HubItem from) {
        final Context c = home;
        final HubStore store = App.get().hub();
        Sheet s = new Sheet(home, name);
        FaceView face = new FaceView(c, s.look());
        face.set(from != null && from.kind != HubItem.KIND_NOTIFICATION ? from.face : null,
                from != null && from.conv != null ? from.conv : name, name);
        FrameLayout box = new FrameLayout(c);
        box.addView(face, new FrameLayout.LayoutParams(Ui.u(104), Ui.u(104), Gravity.CENTER));
        s.view(box, Ui.u(112));

        ArrayList<String> phones = new ArrayList<>();
        ArrayList<String> emails = new ArrayList<>();
        if (p != null) {
            phones.addAll(p.phones);
            emails.addAll(p.emails);
        } else if (from != null && from.person != null) {
            // Not a contact, but the app said how to reach them.
            if (from.person.startsWith("tel:")) phones.add(from.person.substring(4));
            else if (from.person.startsWith("mailto:")) emails.add(from.person.substring(7));
        }
        for (int i = 0; i < phones.size() && i < 3; i++) {
            final String number = phones.get(i);
            s.choice(Glyph.PHONE, null, c.getString(R.string.hub_card_call), number, false,
                    () -> home.startSafely(SearchEngine.dial(c, number), null));
            s.choice(Glyph.SMS, null, c.getString(R.string.hub_card_text), number, false,
                    () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)), null));
        }
        for (int i = 0; i < emails.size() && i < 2; i++) {
            final String address = emails.get(i);
            s.choice(Glyph.MAIL, null, c.getString(R.string.hub_card_mail), address, false,
                    () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", address, null)), null));
        }
        // What other apps keep in the contact: a chat with them, a call in that app.
        for (int i = 0; p != null && i < p.ways.size() && i < 8; i++) {
            final People.Way w = p.ways.get(i);
            final String pkg = w.opens.getPackageName();
            AppInfo app = App.get().apps().forPackage(pkg);
            s.choice(app == null ? (w.call ? Glyph.PHONE : Glyph.SMS) : null, app == null ? null : app.icon,
                    app == null ? pkg : app.label, w.detail, false, () -> {
                        home.noteExternalLaunch(pkg);
                        home.startSafely(w.intent(), null);
                    });
        }
        if (p == null && !People.allowed(c)) {
            s.choice(Glyph.PERSON, null, c.getString(R.string.hub_card_lookup), c.getString(R.string.hub_card_lookup_sum),
                    false, () -> home.requestPermissions(new String[] {Manifest.permission.READ_CONTACTS},
                            HomeActivity.REQ_CONTACTS));
        }

        // Their conversations, whatever app they are in.
        ArrayList<HubItem> theirs = new ArrayList<>();
        for (HubItem other : store.items()) {
            if (other.kind == HubItem.KIND_NOTIFICATION || other.later > 0) continue;
            People.Person op = store.personOf(other);
            boolean same = p != null && op != null ? op.id == p.id
                    : other.title != null && other.title.equalsIgnoreCase(name);
            if (same) theirs.add(other);
        }
        if (!theirs.isEmpty()) {
            s.section(c.getString(R.string.hub_card_in_hub));
            for (int i = 0; i < theirs.size() && i < 5; i++) {
                final HubItem other = theirs.get(i);
                String line = other.text == null ? "" : other.text.replace('\n', ' ');
                s.choice(null, Accounts.icon(c, other.pkg), Accounts.label(c, other.pkg), line.isEmpty() ? null : line,
                        other == from, () -> host.openEntry(other));
            }
            s.choice(Glyph.SEARCH, null, c.getString(R.string.hub_card_all, name), null, false,
                    () -> host.everythingFrom(name));
        }
        if (p != null) {
            s.key(c.getString(R.string.hub_card_open), true, false,
                    () -> home.startSafely(new Intent(Intent.ACTION_VIEW, p.lookup), null));
        } else if (People.allowed(c)) {
            s.key(c.getString(R.string.hub_card_add), false, false, () -> {
                Intent add = new Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
                        .putExtra(ContactsContract.Intents.Insert.NAME, name);
                if (!phones.isEmpty()) add.putExtra(ContactsContract.Intents.Insert.PHONE, phones.get(0));
                if (!emails.isEmpty()) add.putExtra(ContactsContract.Intents.Insert.EMAIL, emails.get(0));
                home.startSafely(add, null);
            });
        }
        s.show();
    }
}
