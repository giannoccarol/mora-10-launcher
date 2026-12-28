/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What can be done by typing it: a number to call or text, an address to open, and the verbs
 * ("call anna", "text marco running late", "timer 5"), in the languages {@link Verbs} knows.
 */
final class ActionSource extends Source {
    private static final Pattern NUMBER = Pattern.compile("^[+*#0-9][0-9 *#()\\-]{2,}$");
    private static final Pattern URL = Pattern.compile("^(https?://)?[\\w\\-]+(\\.[\\w\\-]+)+(/\\S*)?$");

    @Override
    int kind() {
        return SearchEngine.ACTION;
    }

    @Override
    boolean in(int scope) {
        return scope == SearchEngine.ALL;
    }

    @Override
    void find(final Context c, Query query, List<SearchEngine.Result> out) {
        String q = query.text;
        boolean contacts = SearchEngine.contactsAllowed(c);
        if (NUMBER.matcher(q).matches()) {
            String number = q.replaceAll("[ ()\\-]", "");
            out.add(action(c.getString(R.string.act_call, q), null, Glyph.PHONE, SearchEngine.dial(c, number)));
            out.add(action(c.getString(R.string.act_text, q), null, Glyph.SMS,
                    new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))));
        }
        Verbs.Said said = Verbs.read(q);
        if (said != null) {
            String v = AppInfo.fold(said.word);
            String rest = said.rest;
            // A keyword of the user's own wins over a verb of some language that is written the same.
            switch (said.verb == null || WebSource.own(c, v) ? "" : said.verb) {
                case Verbs.CALL:
                    if (NUMBER.matcher(rest).matches()) {
                        out.add(action(c.getString(R.string.act_call, rest), null, Glyph.PHONE,
                                SearchEngine.dial(c, rest.replaceAll("[ ()\\-]", ""))));
                    } else if (contacts) {
                        for (SearchEngine.Contact ct : SearchEngine.phones(c, said.who, 3)) {
                            out.add(action(c.getString(R.string.act_call, ct.name), ct.number, Glyph.PHONE,
                                    SearchEngine.dial(c, ct.number)));
                        }
                    }
                    break;
                case Verbs.TEXT:
                    if (contacts) {
                        // "text anna running late": the longest contact match takes the name, the rest is the message.
                        String[] words = said.who.split("\\s+");
                        boolean found = false;
                        for (int n = Math.min(3, words.length); n >= 1 && !found; n--) {
                            String name = TextUtils.join(" ", Arrays.copyOfRange(words, 0, n));
                            String body = TextUtils.join(" ", Arrays.copyOfRange(words, n, words.length));
                            for (SearchEngine.Contact ct : SearchEngine.phones(c, name, 2)) {
                                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", ct.number, null));
                                if (!body.isEmpty()) i.putExtra("sms_body", body);
                                out.add(action(c.getString(R.string.act_text, ct.name),
                                        body.isEmpty() ? ct.number : body, Glyph.SMS, i));
                                found = true;
                            }
                        }
                    }
                    break;
                case Verbs.EMAIL:
                    if (rest.contains("@")) {
                        out.add(action(c.getString(R.string.act_email, said.who), null, Glyph.MAIL,
                                new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", said.who, null))));
                    } else if (contacts) {
                        for (SearchEngine.Contact ct : SearchEngine.emails(c, said.who, 3)) {
                            out.add(action(c.getString(R.string.act_email, ct.name), ct.number, Glyph.MAIL,
                                    new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", ct.number, null))));
                        }
                    }
                    break;
                case Verbs.NOTE:
                    out.add(action(c.getString(R.string.act_note), rest, Glyph.NOTE,
                            Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, rest), null)));
                    break;
                case Verbs.TIMER: {
                    try {
                        int minutes = Integer.parseInt(rest.replaceAll("\\D", ""));
                        out.add(action(c.getString(R.string.act_timer, minutes), null, Glyph.CLOCK,
                                new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)));
                    } catch (NumberFormatException ignored) {
                        // Not a number of minutes.
                    }
                    break;
                }
                case Verbs.ALARM: {
                    int[] at = Verbs.hour(rest);
                    if (at != null) {
                        out.add(action(c.getString(R.string.act_alarm, String.format(Locale.ROOT, "%d:%02d", at[0], at[1])),
                                null, Glyph.CLOCK, new Intent(AlarmClock.ACTION_SET_ALARM)
                                        .putExtra(AlarmClock.EXTRA_HOUR, at[0]).putExtra(AlarmClock.EXTRA_MINUTES, at[1])));
                    }
                    break;
                }
                case Verbs.MAP:
                    out.add(action(c.getString(R.string.act_map, rest), null, Glyph.PIN,
                            new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(rest)))));
                    break;
                case Verbs.WEB: {
                    SearchEngine.Result w = WebSource.of(c, rest);
                    w.type = SearchEngine.ACTION;
                    w.score = 200;
                    out.add(w);
                    break;
                }
                case Verbs.EVENT: {
                    // "event dinner tomorrow 20:00": the day and the hour come off the end, the rest is its name.
                    When.Moment m = When.moment(rest, System.currentTimeMillis(), java.util.TimeZone.getDefault());
                    if (m == null) break;
                    Intent i = new Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                            .putExtra(android.provider.CalendarContract.Events.TITLE, m.title)
                            .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, m.at);
                    if (m.timed) i.putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, m.at + 60 * 60 * 1000L);
                    else i.putExtra(android.provider.CalendarContract.EXTRA_EVENT_ALL_DAY, true);
                    String when = android.text.format.DateUtils.formatDateTime(c, m.at,
                            android.text.format.DateUtils.FORMAT_SHOW_DATE | android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY
                                    | android.text.format.DateUtils.FORMAT_ABBREV_ALL
                                    | (m.timed ? android.text.format.DateUtils.FORMAT_SHOW_TIME : 0));
                    out.add(action(c.getString(R.string.act_event, m.title), when, Glyph.CALENDAR, i));
                    break;
                }
                case Verbs.PLAY:
                    out.add(action(c.getString(R.string.act_play, rest), null, Glyph.SEND,
                            new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                                    .putExtra(android.app.SearchManager.QUERY, rest)
                                    .putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")));
                    break;
                case Verbs.TRANSLATE: {
                    Intent i = new Intent(Intent.ACTION_TRANSLATE).putExtra(Intent.EXTRA_TEXT, rest);
                    if (i.resolveActivity(c.getPackageManager()) == null) i = WebSource.of(c, said.word + " " + rest).intent;
                    out.add(action(c.getString(R.string.act_translate, rest), null, Glyph.GLOBE, i));
                    break;
                }
                case Verbs.DEFINE: {
                    Intent i = new Intent(Intent.ACTION_DEFINE).putExtra(Intent.EXTRA_TEXT, rest);
                    if (i.resolveActivity(c.getPackageManager()) == null) i = WebSource.of(c, said.word + " " + rest).intent;
                    out.add(action(c.getString(R.string.act_define, rest), null, Glyph.NOTE, i));
                    break;
                }
                case Verbs.SHARE:
                    out.add(action(c.getString(R.string.act_share, rest), null, Glyph.SEND,
                            Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, rest), null)));
                    break;
                case Verbs.COPY: {
                    final String words = rest;
                    SearchEngine.Result r = action(c.getString(R.string.act_copy, rest), null, Glyph.NOTE, null);
                    r.run = () -> io.github.giannoccarol.mora10.Clip.copy(c, words, false);
                    out.add(r);
                    break;
                }
                case Verbs.REPLY:
                    reply(c, said.who, out);
                    break;
                default: {
                    // A keyword and its words: "w rome", "yt bb10 review".
                    SearchEngine.Result k = WebSource.keyword(c, v, rest);
                    // Or the name of an app chosen to take a search: "gemini how tall is everest".
                    if (k == null) k = AppSearch.named(c, v, rest);
                    if (k != null) out.add(k);
                    break;
                }
            }
        }
        if (URL.matcher(q).matches() && q.contains(".") && !q.contains(" ")) {
            String url = q.startsWith("http") ? q : "https://" + q;
            out.add(action(c.getString(R.string.act_open, q), null, Glyph.GLOBE,
                    new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
        }
    }

    /**
     * "reply anna on my way": the conversation in the Hub whose name the first words begin, when it
     * can be answered from there; the rest is what to say. With nothing to say it opens to be answered.
     */
    private static void reply(final Context c, String rest, List<SearchEngine.Result> out) {
        final io.github.giannoccarol.mora10.hub.HubStore store = io.github.giannoccarol.mora10.App.get().hub();
        String[] words = rest.split("\\s+");
        for (int n = Math.min(3, words.length); n >= 1; n--) {
            String name = AppInfo.fold(TextUtils.join(" ", Arrays.copyOfRange(words, 0, n)));
            final String text = TextUtils.join(" ", Arrays.copyOfRange(words, n, words.length));
            for (final io.github.giannoccarol.mora10.hub.HubItem it : new java.util.ArrayList<>(store.items())) {
                if (it.title == null || it.later > 0 || !AppInfo.fold(it.title).startsWith(name)) continue;
                if (store.replyFor(it) == null) continue;
                SearchEngine.Result r = action(c.getString(R.string.act_reply, it.title),
                        text.isEmpty() ? io.github.giannoccarol.mora10.hub.Accounts.label(c, it.pkg) : text, Glyph.REPLY, null);
                r.run = () -> {
                    if (text.isEmpty() || !store.reply(it, text)) {
                        if (c instanceof io.github.giannoccarol.mora10.HomeActivity) {
                            ((io.github.giannoccarol.mora10.HomeActivity) c).openHubItem(it);
                        }
                    }
                };
                out.add(r);
                return;
            }
        }
    }

    static SearchEngine.Result action(String title, String subtitle, String glyph, Intent intent) {
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.ACTION;
        r.title = title;
        r.subtitle = subtitle;
        r.glyph = glyph;
        r.intent = intent;
        // Something asked for in so many words comes before anything merely found.
        r.score = 200;
        return r;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_call_ex, R.string.help_call, Glyph.PHONE));
        out.add(helpLine(c, R.string.help_text_ex, R.string.help_text, Glyph.SMS));
        out.add(helpLine(c, R.string.help_email_ex, R.string.help_email, Glyph.MAIL));
        out.add(helpLine(c, R.string.help_note_ex, R.string.help_note, Glyph.NOTE));
        out.add(helpLine(c, R.string.help_timer_ex, R.string.help_timer, Glyph.CLOCK));
        out.add(helpLine(c, R.string.help_alarm_ex, R.string.help_alarm, Glyph.CLOCK));
        out.add(helpLine(c, R.string.help_map_ex, R.string.help_map, Glyph.PIN));
        out.add(helpLine(c, R.string.help_open_ex, R.string.help_open, Glyph.GLOBE));
        out.add(helpLine(c, R.string.help_event_new_ex, R.string.help_event_new, Glyph.CALENDAR));
        out.add(helpLine(c, R.string.help_reply_ex, R.string.help_reply, Glyph.REPLY));
        out.add(helpLine(c, R.string.help_play_ex, R.string.help_play, Glyph.SEND));
        out.add(helpLine(c, R.string.help_translate_ex, R.string.help_translate, Glyph.GLOBE));
        out.add(helpLine(c, R.string.help_copy_ex, R.string.help_copy, Glyph.NOTE));
    }
}
