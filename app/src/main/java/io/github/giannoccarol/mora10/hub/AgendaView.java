/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.List;
import java.util.Locale;

/**
 * The agenda that comes down over the top of the Hub's list when the list is pulled down, as the
 * calendar did on BB10: today's date, the next alarm, and the appointments still to come today and
 * in the days after. Touching one opens it in the calendar; a key makes a new one.
 */
final class AgendaView extends LinearLayout {
    interface Host {
        void askCalendar();

        void closeAgenda();
    }

    private final HomeActivity home;
    private final Look look;
    private final Host host;
    private final TextView date;
    private final LinearLayout rows;
    private boolean loaded;

    AgendaView(HomeActivity home, Look look, Host host) {
        super(home);
        this.home = home;
        this.look = look;
        this.host = host;
        setOrientation(VERTICAL);
        setBackground(look.sheet());
        setElevation(Ui.uf(16));
        setClickable(true);
        Ui.pad(this, 0, 14, 0, 10);

        LinearLayout head = new LinearLayout(home);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(head, 28, 0, 14, 6);
        date = Ui.line(home, 32, look.text, Ui.light);
        head.addView(date, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton add = new KeyButton(home, look, Glyph.PLUS).round();
        add.setContentDescription(home.getString(R.string.agenda_new));
        add.setOnClickListener(v -> home.startSafely(new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI),
                null));
        head.addView(add, new LayoutParams(Ui.u(58), Ui.u(58)));
        KeyButton close = new KeyButton(home, look, Glyph.UP).round().bare();
        close.setContentDescription(home.getString(R.string.close));
        close.setOnClickListener(v -> host.closeAgenda());
        LayoutParams clp = new LayoutParams(Ui.u(58), Ui.u(58));
        clp.leftMargin = Ui.u(6);
        head.addView(close, clp);
        addView(head, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        rows = new LinearLayout(home);
        rows.setOrientation(VERTICAL);
        ScrollView scroll = new ScrollView(home);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.addView(rows);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    /** Whether the rows have been read at least once, so that there is something to pull into view. */
    boolean loaded() {
        return loaded;
    }

    /** Reads the calendar again and draws the rows. */
    void reload() {
        final Context c = getContext();
        String day = DateUtils.formatDateTime(c, System.currentTimeMillis(), DateUtils.FORMAT_SHOW_DATE
                | DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_NO_YEAR);
        date.setText(day.isEmpty() ? day : day.substring(0, 1).toUpperCase(Locale.getDefault()) + day.substring(1));
        if (!loaded) fill(null);
        if (!Agenda.allowed(c)) {
            fill(null);
            return;
        }
        Agenda.load(c, days(c), this::fill);
        removeCallbacks(minute);
        postDelayed(minute, 60000 - System.currentTimeMillis() % 60000 + 50);
    }

    /** While it is in sight, how near each appointment is goes on with the clock. */
    private final Runnable minute = new Runnable() {
        @Override
        public void run() {
            if (!isShown()) return;
            for (int i = 0; i < rows.getChildCount(); i++) {
                if (rows.getChildAt(i) instanceof Row) ((Row) rows.getChildAt(i)).clock();
            }
            postDelayed(this, 60000 - System.currentTimeMillis() % 60000 + 50);
        }
    };

    /** How many days the agenda covers, as chosen: today, today and tomorrow, or a week. */
    static int days(Context c) {
        switch (Prefs.get(c).getInt(Prefs.HUB_AGENDA_DAYS, 0)) {
            case 1:
                return 1;
            case 2:
                return 7;
            default:
                return 2;
        }
    }

    private void fill(List<Agenda.Event> events) {
        final Context c = getContext();
        loaded = true;
        boolean focused = rows.hasFocus();
        rows.removeAllViews();
        final long alarm = Agenda.nextAlarm(c);
        if (alarm > 0) {
            String when = DateUtils.isToday(alarm) ? DateFormat.getTimeFormat(c).format(alarm)
                    : DateUtils.formatDateTime(c, alarm, DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_WEEKDAY
                            | DateUtils.FORMAT_ABBREV_WEEKDAY);
            Row r = new Row(c, Glyph.CLOCK, 0, when, "", c.getString(R.string.agenda_alarm), null);
            r.setOnClickListener(v -> home.startSafely(new Intent(AlarmClock.ACTION_SHOW_ALARMS), null));
            rows.addView(r, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(74)));
        }
        if (!Agenda.allowed(c)) {
            TextView t = Ui.label(c, 23, look.textDim, Ui.regular);
            t.setText(R.string.agenda_need);
            Ui.pad(t, 28, 10, 28, 10);
            rows.addView(t, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            KeyButton allow = new KeyButton(c, look, Glyph.CALENDAR).label(c.getString(R.string.agenda_allow)).primary();
            allow.setOnClickListener(v -> host.askCalendar());
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(68));
            lp.setMargins(Ui.u(22), Ui.u(4), Ui.u(22), Ui.u(10));
            rows.addView(allow, lp);
        } else if (events == null) {
            // Still being read: the rows that are there say enough for the moment.
        } else if (events.isEmpty()) {
            TextView t = Ui.label(c, 23, look.textDim, Ui.regular);
            t.setText(R.string.agenda_empty);
            Ui.pad(t, 28, 12, 28, 16);
            rows.addView(t, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        } else {
            long today = Agenda.today();
            long lastDay = -1;
            for (final Agenda.Event e : events) {
                long day = Math.max(0, (Math.max(e.begin, today) - today) / DateUtils.DAY_IN_MILLIS);
                if (day != lastDay) {
                    lastDay = day;
                    TextView h = Ui.line(c, 21, look.textFaint, Ui.semibold);
                    long at = today + day * DateUtils.DAY_IN_MILLIS;
                    String name = day == 0 ? c.getString(R.string.today) : day == 1 ? c.getString(R.string.tomorrow)
                            : DateUtils.formatDateTime(c, at, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE
                                    | DateUtils.FORMAT_NO_YEAR);
                    h.setText(name.toUpperCase(Locale.getDefault()));
                    h.setLetterSpacing(0.06f);
                    Ui.pad(h, 28, 12, 28, 4);
                    rows.addView(h, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
                }
                String from = e.allDay ? c.getString(R.string.agenda_all_day) : DateFormat.getTimeFormat(c).format(e.begin);
                String to = e.allDay ? "" : DateFormat.getTimeFormat(c).format(e.end);
                String title = TextUtils.isEmpty(e.title) ? c.getString(R.string.agenda_untitled) : e.title;
                Row r = new Row(c, null, e.color, from, to, title, e.place);
                r.of(e);
                r.setOnClickListener(v -> home.startSafely(new Intent(Intent.ACTION_VIEW, Agenda.uriOf(e))
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end), null));
                rows.addView(r, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(TextUtils.isEmpty(e.place) ? 74 : 88)));
            }
        }
        if (focused) focusFirst();
    }

    boolean focusFirst() {
        for (int i = 0; i < rows.getChildCount(); i++) {
            View v = rows.getChildAt(i);
            if (v.isFocusable()) {
                v.requestFocus();
                return true;
            }
        }
        return false;
    }

    /** One line of the agenda: a time at the left, behind a bar of the calendar's colour, then what and where. */
    private final class Row extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path scratch = new Path();
        private final Motion.Level lit = Motion.Level.press(this);
        private final String glyph;
        private final int color;
        private final String from;
        private final String to;
        private final String title;
        private final String place;
        private Agenda.Event event;
        /** "Now", "In 20 min", or null; and whether that is a matter of minutes. */
        private String near;
        private boolean pressing;

        Row(Context c, String glyph, int color, String from, String to, String title, String place) {
            super(c);
            this.glyph = glyph;
            this.color = color;
            this.from = from;
            this.to = to;
            this.title = title;
            this.place = place;
            setFocusable(true);
            setClickable(true);
            setDefaultFocusHighlightEnabled(false);
            setContentDescription(from + " " + title);
        }

        void of(Agenda.Event e) {
            event = e;
            clock();
        }

        void clock() {
            if (event == null) return;
            long now = System.currentTimeMillis();
            near = Agenda.near(getContext(), event, now);
            pressing = Agenda.pressing(event, now);
            String taken = event.taken == Agenda.FREE ? ", " + getContext().getString(R.string.agenda_free)
                    : event.taken == Agenda.TENTATIVE ? ", " + getContext().getString(R.string.agenda_tentative) : "";
            setContentDescription(from + " " + title + taken + (near == null ? "" : ", " + near));
            invalidate();
        }

        /**
         * The strip in the calendar's colour says how the time is taken: whole when it is, in
         * pieces when it is not sure, an outline when the event leaves the time free.
         */
        private void drawStrip(Canvas c, float x, int h) {
            float top = Ui.uf(14);
            float foot = h - Ui.uf(14);
            paint.setColor(color);
            if (event != null && event.taken == Agenda.FREE) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Ui.uf(1.6f));
                float in = Ui.uf(0.8f);
                rect.set(x + in, top + in, x + Ui.uf(6) - in, foot - in);
                c.drawRoundRect(rect, Ui.uf(2.2f), Ui.uf(2.2f), paint);
                paint.setStyle(Paint.Style.FILL);
                return;
            }
            int pieces = event != null && event.taken == Agenda.TENTATIVE ? 4 : 1;
            float gap = Ui.uf(5);
            float each = (foot - top - gap * (pieces - 1)) / pieces;
            for (int i = 0; i < pieces; i++) {
                float y = top + i * (each + gap);
                rect.set(x, y, x + Ui.uf(6), y + each);
                c.drawRoundRect(rect, Ui.uf(pieces > 1 ? 1.5f : 3), Ui.uf(pieces > 1 ? 1.5f : 3), paint);
            }
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            lit.set(isPressed() || isFocused());
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                performClick();
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            float on = lit.get();
            if (on > 0f) {
                rect.set(Ui.uf(Look.LIT_INSET), Ui.uf(3), w - Ui.uf(Look.LIT_INSET), h - Ui.uf(3));
                paint.setColor(Ui.withAlpha(look.tonal, on));
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
            }
            float x = Ui.uf(28);
            if (glyph != null) {
                paint.setColor(look.textDim);
                float g = Ui.uf(26);
                Glyph.draw(c, glyph, x, h / 2f - g / 2f, g, paint, 1.9f, scratch);
                paint.setStyle(Paint.Style.FILL);
            } else {
                drawStrip(c, x, h);
            }
            float tx = x + Ui.uf(40);
            boolean two = !TextUtils.isEmpty(to);
            tp.setTypeface(Ui.semibold);
            tp.setTextSize(Ui.uf(22));
            tp.setColor(look.text);
            c.drawText(from, tx, two ? h / 2f - Ui.uf(4) : h / 2f + Ui.uf(8), tp);
            if (two) {
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(20));
                tp.setColor(look.textFaint);
                c.drawText(to, tx, h / 2f + Ui.uf(22), tp);
            }
            float left = tx + Ui.uf(128);
            float room = w - left - Ui.uf(24);
            boolean where = !TextUtils.isEmpty(place);
            if (near != null) {
                tp.setTypeface(pressing ? Ui.semibold : Ui.regular);
                tp.setTextSize(Ui.uf(21));
                tp.setColor(pressing ? look.accent : look.textDim);
                float nw = tp.measureText(near);
                c.drawText(near, w - Ui.uf(28) - nw, where ? h / 2f - Ui.uf(5) : h / 2f + Ui.uf(8), tp);
                room -= nw + Ui.uf(18);
            }
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(27));
            tp.setColor(look.text);
            c.drawText(TextUtils.ellipsize(title, tp, room, TextUtils.TruncateAt.END).toString(), left,
                    where ? h / 2f - Ui.uf(4) : h / 2f + Ui.uf(9), tp);
            if (where) {
                tp.setTextSize(Ui.uf(21));
                tp.setColor(look.textDim);
                room = w - left - Ui.uf(24);
                c.drawText(TextUtils.ellipsize(place, tp, room, TextUtils.TruncateAt.END).toString(), left,
                        h / 2f + Ui.uf(24), tp);
            }
        }
    }
}
