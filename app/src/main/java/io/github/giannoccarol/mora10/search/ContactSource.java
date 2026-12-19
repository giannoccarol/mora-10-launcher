/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;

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
    void find(Context c, Query q, List<SearchEngine.Result> out) {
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
        for (SearchEngine.Contact ct : SearchEngine.phones(c, q.text, 8)) {
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.CONTACT;
            r.title = ct.name;
            r.subtitle = ct.number;
            r.glyph = Glyph.PERSON;
            r.intent = new Intent(Intent.ACTION_VIEW, ct.uri);
            String folded = AppInfo.fold(ct.name);
            r.score = Math.max(Match.score(folded, q), Match.INSIDE - 5);
            r.key = "contact:" + ct.name;
            if (folded.length() == ct.name.length()) {
                r.markAt = Match.at(folded, q);
                r.markLen = q.folded.length();
            }
            r.more(Glyph.PHONE, c.getString(R.string.act_call, ct.name), SearchEngine.dial(c, ct.number));
            r.more(Glyph.SMS, c.getString(R.string.act_text, ct.name),
                    new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", ct.number, null)));
            out.add(r);
        }
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_contact_ex, R.string.help_contact, Glyph.PERSON));
    }
}
