/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.provider.AlarmClock;
import android.text.TextPaint;
import android.text.format.DateFormat;
import android.text.format.DateUtils;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.Agenda;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The time, large, with the date and the next alarm. It can be shown with hands instead of
 * figures, and can carry the time of another city under it. A touch opens the alarms.
 */
final class ClockWidget extends MoraWidget {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            // Again at the turn of the next minute.
            if (isShownNow()) postDelayed(this, 60000 - System.currentTimeMillis() % 60000 + 50);
        }
    };

    ClockWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setOnClickListener(v -> home.startSafely(new Intent(AlarmClock.ACTION_SHOW_ALARMS), null));
        setContentDescription(home.getString(R.string.widget_clock));
    }

    private static final String[] FACES = {"", "stack", "hands", "day"};

    /** How the time is shown: 0 in figures, 1 hours over minutes, 2 with hands, 3 the day first. */
    private int face() {
        String first = item.conf.split(";")[0];
        for (int i = 1; i < FACES.length; i++) if (FACES[i].equals(first)) return i;
        return 0;
    }

    private boolean hands() {
        return face() == 2;
    }

    /** The time zone of the second city, or null when there is none. */
    private String zone() {
        for (String part : item.conf.split(";")) if (part.startsWith("zone=")) return part.substring(5);
        return null;
    }

    @Override
    protected void onShown() {
        removeCallbacks(tick);
        tick.run();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(tick);
    }

    @Override
    public Runnable settings(final Context c, final Runnable changed) {
        return () -> {
            Sheet s = new Sheet(c, c.getString(R.string.widget_clock));
            s.keys(c.getString(R.string.widget_clock_face), new String[] {c.getString(R.string.widget_clock_figures),
                    c.getString(R.string.widget_clock_stack), c.getString(R.string.widget_clock_hands),
                    c.getString(R.string.widget_clock_day)}, face(), which -> {
                        String zone = zone();
                        item.conf = FACES[which] + (zone == null ? "" : ";zone=" + zone);
                        changed.run();
                        invalidate();
                    });
            s.section(c.getString(R.string.widget_clock_second));
            cities(c, s, zone(), zone -> setZone(zone, changed));
            s.show();
        };
    }

    /** The cities whose time can stand beside the phone's own, in a sheet; null for none of them. */
    static void cities(Context c, Sheet s, String now, java.util.function.Consumer<String> chosen) {
        s.choice(Glyph.CLOSE, null, c.getString(R.string.widget_clock_none), null, now == null, () -> chosen.accept(null));
        for (String id : new String[] {"Europe/London", "Europe/Rome", "America/New_York", "America/Los_Angeles",
                "Asia/Tokyo", "Asia/Shanghai", "Asia/Kolkata", "Asia/Dubai", "Australia/Sydney", "America/Sao_Paulo"}) {
            final String zone = id;
            s.choice(Glyph.GLOBE, null, city(zone), null, zone.equals(now), () -> chosen.accept(zone));
        }
    }

    private void setZone(String zone, Runnable changed) {
        item.conf = FACES[face()] + (zone == null ? "" : ";zone=" + zone);
        changed.run();
        invalidate();
    }

    static String city(String zone) {
        return zone.substring(zone.lastIndexOf('/') + 1).replace('_', ' ');
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        Context ctx = getContext();
        long now = System.currentTimeMillis();
        String zone = zone();
        float pad = Ui.uf(28);

        String date = DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_NO_YEAR);
        date = capital(date);
        // The same, shorter, for a narrow widget.
        String brief = capital(DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_NO_YEAR | DateUtils.FORMAT_ABBREV_ALL));
        long alarm = Agenda.nextAlarm(ctx);
        String alarmAt = alarm == 0 ? null : (DateUtils.isToday(alarm) ? "" : DateUtils.formatDateTime(ctx, alarm,
                DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY) + " ") + DateFormat.getTimeFormat(ctx).format(alarm);

        float textLeft = pad;
        int face = face();
        if (face == 1) {
            // Hours over minutes, as large as the height allows: the hours heavy, the minutes light.
            Calendar cal = Calendar.getInstance();
            boolean day24 = DateFormat.is24HourFormat(ctx);
            int hour = day24 ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR) == 0 ? 12 : cal.get(Calendar.HOUR);
            String hh = String.format(Locale.US, day24 ? "%02d" : "%d", hour);
            String mm = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE));
            float size = Math.min((h - Ui.uf(30)) / 1.86f, w * 0.3f);
            tp.setTextSize(size);
            tp.setTypeface(Ui.semibold);
            tp.setColor(look.text);
            float top = (h - size * 1.86f) / 2f;
            c.drawText(hh, pad - size * 0.04f, top + size * 0.84f, tp);
            float wide = tp.measureText(hh);
            tp.setTypeface(Ui.light);
            tp.setColor(look.accent);
            c.drawText(mm, pad - size * 0.04f, top + size * 1.74f, tp);
            wide = Math.max(wide, tp.measureText(mm));
            textLeft = pad + wide + Ui.uf(26);
        } else if (face == 3) {
            // The day of the month first, like a leaf of a calendar; the time among the lines beside it.
            Calendar cal = Calendar.getInstance();
            String dd = String.valueOf(cal.get(Calendar.DAY_OF_MONTH));
            float size = Math.min(h * 0.62f, w * 0.3f);
            tp.setTypeface(Ui.light);
            tp.setTextSize(size);
            tp.setColor(look.accent);
            c.drawText(dd, pad - size * 0.04f, h / 2f + size * 0.35f, tp);
            textLeft = pad + tp.measureText(dd) + Ui.uf(24);
            String time = DateFormat.getTimeFormat(ctx).format(now);
            date = capital(DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_WEEKDAY)) + ", " + time;
            brief = capital(DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_ALL))
                    + ", " + time;
        } else if (hands()) {
            // A plain face: twelve marks, two hands.
            float r = Math.min(h / 2f - Ui.uf(18), w * 0.2f);
            float cx = pad + r;
            float cy = h / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Ui.uf(3));
            paint.setColor(look.line);
            c.drawCircle(cx, cy, r, paint);
            paint.setColor(look.textDim);
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * i / 12;
                float in = r * (i % 3 == 0 ? 0.8f : 0.88f);
                c.drawLine(cx + (float) Math.sin(a) * in, cy - (float) Math.cos(a) * in,
                        cx + (float) Math.sin(a) * r * 0.94f, cy - (float) Math.cos(a) * r * 0.94f, paint);
            }
            Calendar cal = Calendar.getInstance();
            double hour = Math.PI * 2 * ((cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60.0) / 12);
            double min = Math.PI * 2 * (cal.get(Calendar.MINUTE) / 60.0);
            paint.setColor(look.text);
            paint.setStrokeWidth(Ui.uf(6));
            c.drawLine(cx, cy, cx + (float) Math.sin(hour) * r * 0.5f, cy - (float) Math.cos(hour) * r * 0.5f, paint);
            paint.setStrokeWidth(Ui.uf(4));
            paint.setColor(look.accent);
            c.drawLine(cx, cy, cx + (float) Math.sin(min) * r * 0.76f, cy - (float) Math.cos(min) * r * 0.76f, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy, Ui.uf(5), paint);
            textLeft = cx + r + Ui.uf(28);
        }

        float lines = 1 + (alarmAt != null ? 1 : 0) + (zone != null ? 1 : 0);
        float y;
        if (face == 3) {
            // Under the weekday and the time, the month and the year.
            lines += 1;
            y = h / 2f - (lines - 1) * Ui.uf(17) + Ui.uf(9);
            tp.setTypeface(Ui.semibold);
            tp.setTextSize(Ui.uf(27));
            tp.setColor(look.text);
            c.drawText(pick(w - textLeft - Ui.uf(14), date, brief), textLeft, y, tp);
            y += Ui.uf(34);
            date = capital(DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_NO_MONTH_DAY
                    | DateUtils.FORMAT_SHOW_YEAR));
            brief = capital(DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_NO_MONTH_DAY
                    | DateUtils.FORMAT_SHOW_YEAR | DateUtils.FORMAT_ABBREV_ALL));
        } else if (face == 0) {
            float size = Math.min(h * 0.46f, w * 0.26f);
            tp.setTypeface(Ui.light);
            tp.setTextSize(size);
            tp.setColor(look.text);
            String time = DateFormat.getTimeFormat(ctx).format(now);
            float block = size + lines * Ui.uf(34);
            y = (h - block) / 2f + size * 0.82f;
            c.drawText(time, textLeft - size * 0.04f, y, tp);
            y += Ui.uf(40);
        } else {
            y = h / 2f - (lines - 1) * Ui.uf(17) + Ui.uf(9);
        }
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(26));
        tp.setColor(look.textDim);
        c.drawText(pick(w - textLeft - Ui.uf(14), date, brief), textLeft, y, tp);
        if (alarmAt != null) {
            y += Ui.uf(34);
            float g = Ui.uf(22);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(look.textFaint);
            Glyph.draw(c, Glyph.CLOCK, textLeft, y - g + Ui.uf(3), g, paint, 2f, scratch);
            paint.setStyle(Paint.Style.FILL);
            tp.setTextSize(Ui.uf(23));
            tp.setColor(look.textFaint);
            c.drawText(alarmAt, textLeft + g + Ui.uf(10), y, tp);
        }
        if (zone != null) {
            y += Ui.uf(34);
            java.text.DateFormat there = DateFormat.getTimeFormat(ctx);
            there.setTimeZone(TimeZone.getTimeZone(zone));
            tp.setTextSize(Ui.uf(23));
            tp.setColor(look.textFaint);
            c.drawText(fit(city(zone) + "  " + there.format(new java.util.Date(now)), w - textLeft - Ui.uf(14)), textLeft, y, tp);
        }
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
    }

    /** The first of the lines that fits the room, with the paint as it is set; else the last, cut. */
    private String pick(float room, String... lines) {
        for (String line : lines) if (tp.measureText(line) <= room) return line;
        return fit(lines[lines.length - 1], room);
    }

    /** A line cut to the room it has, with the paint as it is set. */
    private String fit(String text, float room) {
        return android.text.TextUtils.ellipsize(text, tp, Math.max(1, room), android.text.TextUtils.TruncateAt.END).toString();
    }
}
