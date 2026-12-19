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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What can be done by typing it: a number to call or text, an address to open, and the verbs
 * ("call anna", "text marco running late", "timer 5"), in English and in Italian.
 */
final class ActionSource extends Source {
    private static final Pattern NUMBER = Pattern.compile("^[+*#0-9][0-9 *#()\\-]{2,}$");
    private static final Pattern VERB = Pattern.compile("^(\\p{L}+)\\s+(.+)$");
    private static final Pattern TIME = Pattern.compile("^(\\d{1,2})[:.](\\d{2})$");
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
    void find(Context c, Query query, List<SearchEngine.Result> out) {
        String q = query.text;
        boolean contacts = SearchEngine.contactsAllowed(c);
        if (NUMBER.matcher(q).matches()) {
            String number = q.replaceAll("[ ()\\-]", "");
            out.add(action(c.getString(R.string.act_call, q), null, Glyph.PHONE, SearchEngine.dial(c, number)));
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
                                SearchEngine.dial(c, rest.replaceAll("[ ()\\-]", ""))));
                    } else if (contacts) {
                        for (SearchEngine.Contact ct : SearchEngine.phones(c, rest, 3)) {
                            out.add(action(c.getString(R.string.act_call, ct.name), ct.number, Glyph.PHONE,
                                    SearchEngine.dial(c, ct.number)));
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
                case "email":
                case "mail":
                    if (rest.contains("@")) {
                        out.add(action(c.getString(R.string.act_email, rest), null, Glyph.MAIL,
                                new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", rest, null))));
                    } else if (contacts) {
                        for (SearchEngine.Contact ct : SearchEngine.emails(c, rest, 3)) {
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
                case "cerca": {
                    SearchEngine.Result w = WebSource.of(c, rest);
                    w.type = SearchEngine.ACTION;
                    w.score = 200;
                    out.add(w);
                    break;
                }
                default:
                    break;
            }
        }
        if (URL.matcher(q).matches() && q.contains(".") && !q.contains(" ")) {
            String url = q.startsWith("http") ? q : "https://" + q;
            out.add(action(c.getString(R.string.act_open, q), null, Glyph.GLOBE,
                    new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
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
    }
}
