/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.hub.People;

import java.util.ArrayList;
import java.util.List;

/** The people in the phone's contacts, when the user allowed them. */
final class ContactSource extends Source {
    @Override
    int kind() {
        return SearchEngine.CONTACT;
    }

    @Override
    boolean slow() {
        return true;
    }

    @Override
    void find(final Context c, Query q, List<SearchEngine.Result> out) {
        if (!SearchEngine.contactsAllowed(c)) {
            if (q.text.length() >= 2) {
                SearchEngine.Result r = new SearchEngine.Result();
                r.type = SearchEngine.GRANT;
                r.title = c.getString(R.string.search_contacts_off);
                r.subtitle = c.getString(R.string.search_contacts_grant);
                r.glyph = Glyph.PERSON;
                r.score = 10;
                out.add(r);
            }
            return;
        }
        for (final People.Person p : App.get().hub().people().search(q.text, 8)) {
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.CONTACT;
            r.title = p.name;
            ArrayList<String> ways = new ArrayList<>(p.phones);
            ways.addAll(p.emails);
            r.subtitle = ways.isEmpty() ? null : ways.size() == 1 ? ways.get(0) : ways.get(0) + " · +" + (ways.size() - 1);
            r.glyph = Glyph.PERSON;
            // The person's card: every number and address, and their conversations in the Hub.
            if (c instanceof HomeActivity) r.run = () -> ((HomeActivity) c).showPerson(p.name, p);
            else r.intent = new Intent(Intent.ACTION_VIEW, p.lookup);
            String folded = AppInfo.fold(p.name);
            r.score = Math.max(Match.score(folded, q), Match.INSIDE - 5) + (p.starred ? 4 : 0);
            r.key = "contact:" + p.name;
            if (folded.length() == p.name.length()) {
                r.markAt = Match.at(folded, q);
                r.markLen = q.folded.length();
            }
            if (!p.phones.isEmpty()) {
                final String number = p.phones.get(0);
                r.more(Glyph.PHONE, c.getString(R.string.act_call, p.name), SearchEngine.dial(c, number));
                r.more(Glyph.SMS, c.getString(R.string.act_text, p.name),
                        new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)));
            }
            if (!p.emails.isEmpty()) {
                r.more(Glyph.MAIL, c.getString(R.string.act_email, p.name),
                        new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", p.emails.get(0), null)));
            }
            out.add(r);
        }
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_contact_ex, R.string.help_contact, Glyph.PERSON));
    }
}
