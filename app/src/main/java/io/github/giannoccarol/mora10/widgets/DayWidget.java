/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;

import io.github.giannoccarol.mora10.Berry;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.Agenda;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * The day on a berry: its eighteen drupelets are the hours from six in the morning to midnight.
 * Those gone by are full, the present one is filling, those with an appointment stand out; a touch
 * on one says what is in it. Beside it the time, the date and the appointment that comes next.
 *
 * <p>The berry is the one of the launcher's icon ({@link Berry}). The calendar is read while the
 * page is in sight, and nothing of it is kept.
 */
final class DayWidget extends SpotWidget {
    private static final int FIRST = 6;
    private static final int TIME = 100;
    private static final int EVENT = 101;
    private static final int NEW = 102;
    private static final int MORE = 110;
    private static final long AGAIN = 5 * 60 * 1000L;

    private static Berry.Shape shape;

    private final Path leaves = new Path();
    private final Path[] drops = new Path[Berry.DROPS];
    private final RectF[] boxes = new RectF[Berry.DROPS];
    private List<Agenda.Event> events = new ArrayList<>();
    private boolean read;
    private long readAt;
    /** The hour that was touched, or -1. */
    private int hour = -1;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            removeCallbacks(this);
            if (!isShownNow()) return;
            change();
            if (System.currentTimeMillis() - readAt > AGAIN) reload();
            postDelayed(this, 60000 - System.currentTimeMillis() % 60000 + 50);
        }
    };

    // Worked out in place().
    private boolean small;
    private boolean flat;
    private float timeTop;
    private boolean berry;
    private float pad;
    private float left;
    private float edge;
    private float timeSize;
    private String[] time;
    private String date;
    private String alarm;
    private String there;
    private String when;
    private String what;
    private String where;
    private boolean ask;
    private Agenda.Event shown;
    private final ArrayList<Agenda.Event> later = new ArrayList<>();
    private final int[] state = new int[Berry.DROPS];
    private int nowHour;
    private float nowPart;
    private StaticLayout title;
    private float eventTop;
    private float column;

    DayWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_day));
        for (int i = 0; i < drops.length; i++) {
            drops[i] = new Path();
            boxes[i] = new RectF();
        }
    }

    private String zone() {
        return item.conf.startsWith("zone=") ? item.conf.substring(5) : null;
    }

    @Override
    public Runnable settings(final Context c, final Runnable changed) {
        return () -> {
            Sheet s = new Sheet(c, c.getString(R.string.widget_clock_second));
            ClockWidget.cities(c, s, zone(), zone -> {
                item.conf = zone == null ? "" : "zone=" + zone;
                changed.run();
                change();
            });
            s.show();
        };
    }

    private void reload() {
        readAt = System.currentTimeMillis();
        Agenda.loadWhole(getContext(), 7, found -> {
            events = found;
            read = true;
            change();
        });
    }

    @Override
    protected void onShown() {
        hour = -1;
        reload();
        tick.run();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(tick);
    }

    // ---- what there is to say ------------------------------------------------------------------

    private static long at(int hour) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** The appointment in an hour of today, the first to begin in it before one that goes on; or null. */
    private Agenda.Event in(int h) {
        long from = at(h);
        long to = from + DateUtils.HOUR_IN_MILLIS;
        Agenda.Event goes = null;
        for (Agenda.Event e : events) {
            if (e.allDay || e.begin >= to || (e.end <= from && e.begin != from)) continue;
            if (e.begin >= from) return e;
            if (goes == null) goes = e;
        }
        return goes;
    }

    /**
     * What to show when no hour is chosen: what is about to begin; what is on, once it has been for
     * a while, only when nothing else is left today. A whole day comes when no hour has anything.
     */
    private Agenda.Event next(long now) {
        long tomorrow = Agenda.today() + DateUtils.DAY_IN_MILLIS;
        Agenda.Event on = null;
        Agenda.Event day = null;
        Agenda.Event further = null;
        for (Agenda.Event e : events) {
            if (e.end <= now && e.begin < now) continue;
            if (e.allDay) {
                if (day == null) day = e;
            } else if (e.begin <= now - 15 * DateUtils.MINUTE_IN_MILLIS) {
                if (on == null) on = e;
            } else if (e.begin < tomorrow) {
                return e;
            } else if (further == null) {
                further = e;
            }
        }
        if (on != null) return on;
        return day != null && day.begin < tomorrow ? day : further != null ? further : day;
    }

    private String hours(Agenda.Event e) {
        Context c = getContext();
        if (e.allDay) return c.getString(R.string.agenda_all_day);
        java.text.DateFormat f = DateFormat.getTimeFormat(c);
        return e.end > e.begin ? f.format(e.begin) + " – " + f.format(e.end) : f.format(e.begin);
    }

    private String titled(Agenda.Event e) {
        return TextUtils.isEmpty(e.title) ? getContext().getString(R.string.agenda_untitled) : e.title;
    }

    private void say(long now) {
        Context c = getContext();
        ask = !Agenda.allowed(c);
        shown = null;
        when = what = where = null;
        if (ask) {
            what = c.getString(R.string.agenda_allow);
            return;
        }
        if (!read) return;
        if (hour >= 0) {
            when = DateFormat.getTimeFormat(c).format(at(hour));
            shown = in(hour);
            if (shown == null) {
                what = c.getString(R.string.day_free);
                Agenda.Event after = null;
                for (Agenda.Event e : events) {
                    if (!e.allDay && e.begin >= at(hour) && e.begin < Agenda.today() + DateUtils.DAY_IN_MILLIS) {
                        after = e;
                        break;
                    }
                }
                where = after == null ? c.getString(R.string.day_rest)
                        : c.getString(R.string.day_until, DateFormat.getTimeFormat(c).format(after.begin));
                return;
            }
        } else {
            shown = next(now);
            if (shown == null) {
                what = c.getString(R.string.agenda_empty);
                return;
            }
            when = Agenda.near(c, shown, now);
            if (when == null) {
                long days = Math.max(0, (Math.max(shown.begin, Agenda.today()) - Agenda.today() + DateUtils.HOUR_IN_MILLIS * 2)
                        / DateUtils.DAY_IN_MILLIS);
                when = days == 0 ? c.getString(R.string.today) : days == 1 ? c.getString(R.string.tomorrow)
                        : upper(DateUtils.formatDateTime(c, shown.begin, DateUtils.FORMAT_SHOW_WEEKDAY));
            }
        }
        what = titled(shown);
        where = hours(shown) + (TextUtils.isEmpty(shown.place) ? "" : " · " + shown.place.replace('\n', ' '));
    }

    // ---- where it goes -------------------------------------------------------------------------

    @Override
    protected void place(int w, int h) {
        Context c = getContext();
        long now = System.currentTimeMillis();
        float uw = w / Ui.uf(1);
        small = uw < 440;
        pad = Ui.uf(small ? (uw < 320 ? 16 : 18) : uw < 640 ? 22 : 26);
        float tall = h - pad * 2;
        berry = tall > Ui.uf(110);
        flat = !small && tall < Ui.uf(200);
        Calendar cal = Calendar.getInstance();
        nowHour = cal.get(Calendar.HOUR_OF_DAY);
        nowPart = cal.get(Calendar.MINUTE) / 60f;

        left = pad;
        if (berry) {
            if (shape == null) shape = Berry.shape(c);
            float aspect = shape.bounds.width() / shape.bounds.height();
            float bw = Math.min(tall * aspect, (w - pad * 2) * (small ? 0.46f : 0.44f));
            float bh = bw / aspect;
            Matrix m = new Matrix();
            float top = (h - bh) / 2f;
            m.setRectToRect(shape.bounds, new RectF(pad, top, pad + bw, top + bh), Matrix.ScaleToFit.FILL);
            shape.leaves.transform(m, leaves);
            edge = bw * 0.016f;
            for (int i = 0; i < drops.length; i++) {
                shape.drops[i].transform(m, drops[i]);
                drops[i].computeBounds(boxes[i], true);
                final int at = i + FIRST;
                Agenda.Event e = in(at);
                state[i] = at < nowHour ? 0 : e == null ? 1 : 2;
                String name = DateFormat.getTimeFormat(c).format(at(at));
                spot(i, e == null ? name : name + ", " + titled(e), boxes[i].left, boxes[i].top, boxes[i].right, boxes[i].bottom,
                        () -> {
                            Haptics.tick(this);
                            hour = hour == at ? -1 : at;
                            change();
                        }).on = hour == at;
            }
            left = pad + bw + Ui.uf(small ? 14 : uw < 640 ? 22 : 28);
        }

        say(now);
        // One row has the height of two lines.
        if (!small && !berry && when != null) where = null;
        time = clock(c, now);
        String full = DateUtils.formatDateTime(c, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_NO_YEAR);
        String brief = DateUtils.formatDateTime(c, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_NO_YEAR | DateUtils.FORMAT_ABBREV_ALL);
        float room = w - pad - left;
        timeSize = Ui.uf(small ? (uw < 320 ? 43 : 52) : flat ? (berry ? 60 : h < Ui.uf(96) ? 42 : 50) : uw < 640 ? 74 : 90);
        // In two columns the hour and the date take the first.
        column = flat ? room * 0.44f : room;
        float wide = timeWidth(timeSize);
        if (wide > column) timeSize *= column / wide;
        face(Ui.regular, Ui.uf(small ? 19 : 23), look.textDim);
        date = small ? pick(room, brief) : pick(column, full, brief);

        alarm = there = null;
        if (!small && !flat) {
            long next = Agenda.nextAlarm(c);
            if (next != 0) {
                String at = DateFormat.getTimeFormat(c).format(next);
                alarm = DateUtils.isToday(next) || next - now < 12 * DateUtils.HOUR_IN_MILLIS ? at
                        : DateUtils.formatDateTime(c, next, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY)
                                + " " + at;
            }
            if (zone() != null) {
                java.text.DateFormat f = DateFormat.getTimeFormat(c);
                f.setTimeZone(TimeZone.getTimeZone(zone()));
                there = f.format(new java.util.Date(now));
            }
        }
        timeTop = berry && !flat ? pad : (h - timeSize * 0.92f - Ui.uf(small ? 26 : 34)) / 2f;
        spot(TIME, TextUtils.join(" ", time).trim() + ", " + full, left, timeTop, left + (flat ? column : room),
                timeTop + timeSize * 0.92f + Ui.uf(small ? 28 : 36), () -> {
                    if (hour >= 0) {
                        hour = -1;
                        change();
                    } else {
                        home.startSafely(new Intent(AlarmClock.ACTION_SHOW_ALARMS), null);
                    }
                });

        // The appointment, at the foot; with room to spare, those after it too.
        later.clear();
        title = null;
        float key = Ui.uf(56);
        float tx = flat ? left + column + Ui.uf(20) : left;
        float troom = w - pad - tx - (small || flat ? 0 : key + Ui.uf(14));
        if (small) {
            if (!berry && uw >= 320) what = null;
            if (what != null && berry) {
                face(Ui.semibold, Ui.uf(20), look.text);
                float free = tall - timeSize - Ui.uf(26) - (when == null ? 0 : Ui.uf(25)) - Ui.uf(6);
                int lines = Math.max(1, Math.min(3, (int) (free / Ui.uf(25))));
                title = StaticLayout.Builder.obtain(what, 0, what.length(), tp, Math.max(1, (int) troom))
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setMaxLines(lines)
                        .setEllipsize(TextUtils.TruncateAt.END).build();
                eventTop = h - pad - title.getHeight() - (when == null ? 0 : Ui.uf(25));
                spot(EVENT, say(), tx, eventTop, w - pad, h - pad, this::open);
            }
        } else {
            float block = Ui.uf(34) + (when == null ? 0 : Ui.uf(29)) + (where == null ? 0 : Ui.uf(29));
            if (!flat && hour < 0 && shown != null) {
                float free = tall - timeSize * 0.92f - Ui.uf(36) - block - Ui.uf(48);
                int most = Math.min(6, (int) (free / Ui.uf(36)));
                boolean after = false;
                for (Agenda.Event e : events) {
                    if (after && !e.allDay && e.end > now && later.size() < most) later.add(e);
                    after |= e == shown;
                }
            }
            // The ones after it a little apart from it.
            if (!later.isEmpty()) block += Ui.uf(8);
            eventTop = flat ? (h - block) / 2f : h - pad - block - later.size() * Ui.uf(36);
            if (what != null) spot(EVENT, say(), tx, eventTop, tx + troom, eventTop + block, this::open);
            for (int i = 0; i < later.size(); i++) {
                final Agenda.Event e = later.get(i);
                float top = eventTop + block + i * Ui.uf(36);
                spot(MORE + i, titled(e) + ", " + hours(e), tx, top, tx + troom, top + Ui.uf(36), () -> open(e));
            }
            if (!flat) {
                spot(NEW, c.getString(R.string.agenda_new), w - pad - key, h - pad - key, w - pad, h - pad, () -> {
                    Intent i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
                    if (hour >= 0) {
                        long from = at(hour) + (hour < nowHour ? DateUtils.DAY_IN_MILLIS : 0);
                        i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, from)
                                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, from + DateUtils.HOUR_IN_MILLIS);
                    }
                    home.startSafely(i, null);
                });
            }
        }
    }

    private String say() {
        StringBuilder b = new StringBuilder();
        for (String s : new String[] {when, what, where}) if (s != null) b.append(b.length() > 0 ? ", " : "").append(s);
        return b.toString();
    }

    private void open() {
        if (ask) {
            home.requestPermissions(new String[] {android.Manifest.permission.READ_CALENDAR}, HomeActivity.REQ_CALENDAR);
        } else if (shown != null) {
            open(shown);
        } else {
            home.startSafely(new Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
                    .appendPath(String.valueOf(System.currentTimeMillis())).build()), null);
        }
    }

    private void open(Agenda.Event e) {
        home.startSafely(new Intent(Intent.ACTION_VIEW, Agenda.uriOf(e))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end), null);
    }

    private float timeWidth(float size) {
        face(Ui.light, size, look.text);
        tp.setLetterSpacing(-0.02f);
        float wide = tp.measureText(time[0]);
        if (!time[1].isEmpty()) {
            tp.setTextSize(size * 0.34f);
            wide += tp.measureText(time[1]) + size * 0.1f;
        }
        return wide;
    }

    // ---- the drawing ---------------------------------------------------------------------------

    @Override
    protected void paint(Canvas c, int w, int h) {
        if (berry) berry(c);
        float base = base(timeTop, timeSize * 0.92f, timeSize);
        float wide = timeWidth(timeSize);
        face(Ui.light, timeSize, look.text);
        tp.setLetterSpacing(-0.02f);
        c.drawText(time[0], left - timeSize * 0.04f, base, tp);
        if (!time[1].isEmpty()) {
            float at = left + tp.measureText(time[0]) + timeSize * 0.06f;
            face(Ui.regular, timeSize * 0.34f, look.textDim);
            c.drawText(time[1], at, base, tp);
        }
        float y = timeTop + timeSize * 0.92f + Ui.uf(small ? 2 : 6);
        face(Ui.regular, Ui.uf(small ? 19 : 23), look.textDim);
        c.drawText(cut(date, flat ? column : w - pad - left), left, base(y, Ui.uf(small ? 26 : 30), Ui.uf(small ? 19 : 23)), tp);

        // The next alarm and the other city, at the right of the hour.
        float line = Ui.uf(32);
        float ty = pad;
        for (int i = 0; i < 2; i++) {
            String s = i == 0 ? alarm : there;
            if (s == null) continue;
            face(Ui.regular, Ui.uf(20), look.textDim);
            float room = w - pad - left - wide - Ui.uf(43);
            s = Ui.fit(s, tp, room, 0.8f);
            float x = w - pad - tp.measureText(s);
            c.drawText(s, x, base(ty, Ui.uf(26), Ui.uf(20)), tp);
            icon(c, i == 0 ? Glyph.ALARM : Glyph.GLOBE, x - Ui.uf(18), ty + Ui.uf(13), Ui.uf(22), look.textDim);
            ty += line;
        }

        float tx = flat ? left + column + Ui.uf(20) : left;
        if (small) {
            if (title == null) return;
            y = eventTop;
            if (when != null) {
                face(Ui.semibold, Ui.uf(19), look.brightWords);
                c.drawText(pick(w - pad - tx, when), tx, base(y, Ui.uf(25), Ui.uf(19)), tp);
                y += Ui.uf(25);
            }
            face(Ui.semibold, Ui.uf(20), ask ? look.accent : shown == null && hour < 0 ? look.textDim : look.text);
            c.save();
            c.translate(tx, y);
            title.draw(c);
            c.restore();
            return;
        }
        float key = Ui.uf(56);
        float room = w - pad - tx - (flat ? 0 : key + Ui.uf(14));
        y = eventTop;
        if (when != null) {
            face(Ui.semibold, Ui.uf(21), look.brightWords);
            c.drawText(pick(room, when), tx, base(y, Ui.uf(28), Ui.uf(21)), tp);
            y += Ui.uf(29);
        }
        if (what != null) {
            boolean quiet = shown == null && hour < 0;
            face(quiet ? Ui.regular : Ui.semibold, Ui.uf(quiet ? 23 : 27), ask ? look.accent : quiet ? look.textDim : look.text);
            c.drawText(pick(room, what), tx, base(y, Ui.uf(34), Ui.uf(quiet ? 23 : 27)), tp);
            y += Ui.uf(35);
        }
        if (where != null) {
            face(Ui.regular, Ui.uf(21), look.textDim);
            c.drawText(cut(where, room), tx, base(y, Ui.uf(28), Ui.uf(21)), tp);
            y += Ui.uf(28);
        }
        if (!later.isEmpty()) {
            y = h - pad - later.size() * Ui.uf(36);
            java.text.DateFormat f = DateFormat.getTimeFormat(getContext());
            long tomorrow = Agenda.today() + DateUtils.DAY_IN_MILLIS;
            for (Agenda.Event e : later) {
                String at = e.begin < tomorrow ? f.format(e.begin) : DateUtils.formatDateTime(getContext(), e.begin,
                        DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY) + " " + f.format(e.begin);
                face(Ui.regular, Ui.uf(21), look.textDim);
                float by = base(y, Ui.uf(36), Ui.uf(21));
                c.drawText(at, tx, by, tp);
                float x = tx + tp.measureText(at) + Ui.uf(14);
                tp.setColor(look.text);
                c.drawText(cut(titled(e), tx + room - x), x, by, tp);
                y += Ui.uf(36);
            }
        }
        if (!flat) key(c, NEW, Glyph.PLUS, w - pad - key / 2f, h - pad - key / 2f, key, Ui.uf(26), false);
    }

    private void berry(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(look.textDim);
        c.drawPath(leaves, paint);
        for (int i = 0; i < drops.length; i++) {
            int h = i + FIRST;
            paint.setColor(state[i] == 0 ? look.spent : state[i] == 1 ? look.grain : look.text);
            c.drawPath(drops[i], paint);
            if (h == nowHour) {
                // The present hour fills from below, as its minutes go.
                c.save();
                c.clipRect(boxes[i].left, boxes[i].bottom - boxes[i].height() * Math.max(0.06f, nowPart), boxes[i].right,
                        boxes[i].bottom);
                paint.setColor(look.bright);
                c.drawPath(drops[i], paint);
                c.restore();
            }
            float on = pressed(i);
            if (hour == h || on > 0f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(edge * (hour == h ? 1.6f : 1.6f * on));
                paint.setColor(look.bright);
                c.drawPath(drops[i], paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }
}
