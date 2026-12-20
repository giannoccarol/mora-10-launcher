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
import java.util.HashSet;
import java.util.List;

/**
 * The people in the phone's contacts, when the user allowed them. The one found first, when the
 * letters begin the name, also brings the ways to reach them: a call, a message, and the chats
 * that other apps keep in the contact ({@link People.Way}).
 */
final class ContactSource extends Source {
    /** How many ways to reach a person the search lists; the person's card has them all. */
    private static final int WAYS = 5;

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
        People.Person best = null;
        int bestScore = 0;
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
            if (r.score > bestScore) {
                best = p;
                bestScore = r.score;
            }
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
        // A letter or two, or letters from the middle of a name, are not yet asking for someone.
        if (best != null && q.folded.length() >= 2 && bestScore >= Match.WORD) reach(c, best, bestScore, out);
    }

    /**
     * The ways to reach a person: a call, a chat for each app that keeps one, a text message, a
     * mail. Where there is little room the first ones are what is shown: whoever has a chat with
     * someone in an app usually writes to them there. What is chosen comes first the next time.
     */
    private static void reach(final Context c, People.Person p, int score, List<SearchEngine.Result> out) {
        ArrayList<SearchEngine.Result> ways = new ArrayList<>();
        String number = p.phones.isEmpty() ? null : p.phones.get(0);
        if (number != null) {
            ways.add(way(p, score, "call", Glyph.PHONE, c.getString(R.string.hub_card_call), number,
                    SearchEngine.dial(c, number)));
        }
        // One line an app: its chat, or its call when it keeps no chat.
        HashSet<String> apps = new HashSet<>();
        for (int calls = 0; calls < 2; calls++) {
            for (final People.Way w : p.ways) {
                final String pkg = w.opens.getPackageName();
                if (w.call != (calls == 1) || !apps.add(pkg)) continue;
                AppInfo app = App.get().apps().forPackage(pkg);
                SearchEngine.Result r = way(p, score, pkg, app == null ? Glyph.SMS : null,
                        app == null ? pkg : app.label, w.detail, null);
                if (app != null) r.icon = app.icon;
                if (c instanceof HomeActivity) {
                    r.run = () -> {
                        // The app is opened as from its icon: its frame, and its place among the most used.
                        ((HomeActivity) c).noteExternalLaunch(pkg);
                        ((HomeActivity) c).startSafely(w.intent(), null);
                    };
                } else {
                    r.intent = w.intent();
                }
                ways.add(r);
            }
        }
        if (number != null) {
            ways.add(way(p, score, "text", Glyph.SMS, c.getString(R.string.hub_card_text), number,
                    new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))));
        }
        if (!p.emails.isEmpty()) {
            ways.add(way(p, score, "mail", Glyph.MAIL, c.getString(R.string.hub_card_mail), p.emails.get(0),
                    new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", p.emails.get(0), null))));
        }
        for (int i = 0; i < ways.size() && i < WAYS; i++) out.add(ways.get(i));
    }

    private static SearchEngine.Result way(People.Person p, int score, String what, String glyph, String title,
            String sub, Intent intent) {
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.REACH;
        r.section = p.name;
        r.title = title;
        r.subtitle = sub;
        r.glyph = glyph;
        r.intent = intent;
        // As good an answer as the person is: the card stands with theirs.
        r.score = score;
        r.key = "reach:" + what + ":" + p.name;
        return r;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_contact_ex, R.string.help_contact, Glyph.PERSON));
    }
}
