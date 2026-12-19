/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.text.format.DateFormat;
import android.text.format.DateUtils;

import io.github.giannoccarol.mora10.Clip;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;

import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * What can be worked out from what was typed, on the phone and without the network: a sum
 * ({@link Calc}), a measure in another measure ({@link Units}), a question about days and hours
 * ({@link When}). The answer is the first result; choosing it copies it.
 */
final class AnswerSource extends Source {
    @Override
    int kind() {
        return SearchEngine.ANSWER;
    }

    @Override
    boolean in(int scope) {
        return scope == SearchEngine.ALL;
    }

    @Override
    void find(final Context c, Query q, List<SearchEngine.Result> out) {
        char decimal = DecimalFormatSymbols.getInstance().getDecimalSeparator();
        Double sum = Calc.eval(q.text, decimal);
        if (sum != null) {
            String value = Calc.format(sum, decimal);
            out.add(answer(c, "= " + value, q.text, Glyph.CALCULATOR, value));
            return;
        }
        Units.Answer u = Units.convert(q.text, decimal);
        if (u != null) {
            String value = Calc.format(u.value, decimal, 6) + " " + u.to;
            out.add(answer(c, value, Calc.format(u.amount, decimal) + " " + u.from, Glyph.CALCULATOR, value));
            return;
        }
        long now = System.currentTimeMillis();
        When.Answer w = When.parse(q.text, now, TimeZone.getDefault());
        if (w == null) return;
        int dateFlags = DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_YEAR;
        String date = DateUtils.formatDateTime(c, w.date, dateFlags);
        switch (w.kind) {
            case When.DAYS_UNTIL:
            case When.DAYS_SINCE: {
                String days = w.days == 0 ? c.getString(R.string.today)
                        : Math.abs(w.days) == 1 ? c.getString(R.string.ans_day) : c.getString(R.string.ans_days, Math.abs(w.days));
                out.add(answer(c, days, c.getString(w.kind == When.DAYS_UNTIL ? R.string.ans_until : R.string.ans_since,
                        date), Glyph.CALENDAR, String.valueOf(Math.abs(w.days))));
                break;
            }
            case When.WEEKDAY: {
                String day = DateUtils.formatDateTime(c, w.date, DateUtils.FORMAT_SHOW_WEEKDAY);
                String shown = day.isEmpty() ? day : day.substring(0, 1).toUpperCase(Locale.getDefault()) + day.substring(1);
                out.add(answer(c, shown, DateUtils.formatDateTime(c, w.date, DateUtils.FORMAT_SHOW_DATE
                        | DateUtils.FORMAT_SHOW_YEAR), Glyph.CALENDAR, shown));
                break;
            }
            case When.WEEK:
                out.add(answer(c, c.getString(R.string.ans_week, w.week), date, Glyph.CALENDAR, String.valueOf(w.week)));
                break;
            default: {
                TimeZone there = TimeZone.getTimeZone(w.zone);
                java.text.DateFormat time = DateFormat.getTimeFormat(c);
                time.setTimeZone(there);
                java.text.DateFormat day = new java.text.SimpleDateFormat("EEEE", Locale.getDefault());
                day.setTimeZone(there);
                String at = time.format(new java.util.Date(now));
                // How far ahead or behind that city is, in hours.
                double ahead = (there.getOffset(now) - TimeZone.getDefault().getOffset(now)) / 3600000.0;
                String gap = ahead == 0 ? "" : " · " + (ahead > 0 ? "+" : "−")
                        + Calc.format(Math.abs(ahead), decimal) + " h";
                out.add(answer(c, at, w.place + " · " + day.format(new java.util.Date(now)) + gap, Glyph.CLOCK, at));
                break;
            }
        }
    }

    private static SearchEngine.Result answer(final Context c, String title, String subtitle, String glyph,
            final String copied) {
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.ANSWER;
        r.title = title;
        r.subtitle = subtitle + " · " + c.getString(R.string.ans_copy);
        r.glyph = glyph;
        // An answer is what was asked for: nothing comes before it.
        r.score = 300;
        r.run = () -> Clip.copy(c, copied, false);
        return r;
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_calc_ex, R.string.help_calc, Glyph.CALCULATOR));
        out.add(helpLine(c, R.string.help_unit_ex, R.string.help_unit, Glyph.CALCULATOR));
        out.add(helpLine(c, R.string.help_date_ex, R.string.help_date, Glyph.CALENDAR));
        out.add(helpLine(c, R.string.help_zone_ex, R.string.help_zone, Glyph.CLOCK));
    }
}
