/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.text.format.DateUtils;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.hub.Agenda;

import java.util.List;

/** The appointments in the phone's calendars, by what they are called and where they are; only when the calendar was allowed. */
final class EventSource extends Source {
    @Override
    int kind() {
        return SearchEngine.EVENT;
    }

    @Override
    boolean slow() {
        return true;
    }

    @Override
    boolean in(int scope) {
        return scope == SearchEngine.ALL;
    }

    @Override
    void find(Context c, Query q, List<SearchEngine.Result> out) {
        if (q.folded.length() < 3 || !Agenda.allowed(c) || !Prefs.bool(c, Prefs.SEARCH_EVENTS, true)) return;
        for (final Agenda.Event e : Agenda.find(c, q.text, 5)) {
            SearchEngine.Result r = new SearchEngine.Result();
            r.type = SearchEngine.EVENT;
            r.title = TextUtils.isEmpty(e.title) ? c.getString(R.string.agenda_untitled) : e.title;
            String when = DateUtils.formatDateTime(c, e.begin, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                    | DateUtils.FORMAT_ABBREV_ALL | (e.allDay ? 0 : DateUtils.FORMAT_SHOW_TIME));
            r.subtitle = TextUtils.isEmpty(e.place) ? when : when + " · " + e.place;
            r.glyph = Glyph.CALENDAR;
            r.intent = new Intent(Intent.ACTION_VIEW, Agenda.uriOf(e))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end);
            int name = Match.score(AppInfo.fold(r.title), q);
            r.score = (name > 0 ? name : Match.INSIDE) - 10;
            out.add(r);
        }
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_event_ex, R.string.help_event, Glyph.CALENDAR));
    }
}
