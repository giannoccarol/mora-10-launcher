/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.Manifest;
import android.app.AlarmManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import io.github.giannoccarol.mora10.App;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * What is coming up: the appointments of the next days from the phone's calendars, and the next
 * alarm. The calendar is read only when the user allowed it, each time the agenda is shown, and
 * nothing of it is kept. The next alarm needs no permission.
 */
public final class Agenda {
    private Agenda() {}

    public static final class Event {
        public long id;
        public String title;
        public String place;
        /** Start and end, in the phone's own time; for an event of a whole day, that day's midnights. */
        public long begin;
        public long end;
        public boolean allDay;
        public int color;
        /** How the time is taken: one of BUSY, FREE, TENTATIVE. */
        public int taken;
    }

    public static final int BUSY = 0;
    public static final int FREE = 1;
    public static final int TENTATIVE = 2;

    /** How far ahead an event says in how long it begins. */
    private static final long NEAR = 6 * 60 * 60 * 1000L;

    /**
     * How near an event is, in a few letters: "Now", "< 5 min", "In 20 min", "In 2 h"; null for one
     * that is over, that is further off, or that has no hour.
     */
    public static String near(Context c, Event e, long now) {
        if (e.allDay || now >= e.end || e.begin - now > NEAR) return null;
        if (now >= e.begin) return c.getString(io.github.giannoccarol.mora10.R.string.agenda_now);
        int min = (int) ((e.begin - now + 59999) / 60000);
        if (min < 5) return c.getString(io.github.giannoccarol.mora10.R.string.agenda_soon);
        if (min < 60) return c.getString(io.github.giannoccarol.mora10.R.string.agenda_in_min, min);
        // Past the hour the minutes go by fives.
        min = (min + 2) / 5 * 5;
        return min % 60 == 0 ? c.getString(io.github.giannoccarol.mora10.R.string.agenda_in_hours, min / 60)
                : c.getString(io.github.giannoccarol.mora10.R.string.agenda_in_both, min / 60, min % 60);
    }

    /** On, or about to be: when it says "Now" or "< 5 min". */
    static boolean pressing(Event e, long now) {
        return !e.allDay && now < e.end && e.begin - now <= 4 * 60 * 1000L;
    }

    private static int taken(Cursor cur, int availability, int status) {
        int a = cur.isNull(availability) ? BUSY : cur.getInt(availability);
        // An invitation not answered yet is as little sure as an event marked so.
        boolean unsure = !cur.isNull(status) && cur.getInt(status) == CalendarContract.Events.STATUS_TENTATIVE;
        if (a == CalendarContract.Events.AVAILABILITY_FREE) return FREE;
        return unsure || a == CalendarContract.Events.AVAILABILITY_TENTATIVE ? TENTATIVE : BUSY;
    }

    public interface Callback {
        void onEvents(List<Event> events);
    }

    public static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    /** When the next alarm goes off, or 0 when none is set. */
    public static long nextAlarm(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            AlarmManager.AlarmClockInfo next = am == null ? null : am.getNextAlarmClock();
            return next == null ? 0 : next.getTriggerTime();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** The start of today, in the phone's time. */
    public static long today() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** What is still to come today and in the days after, for that many days in all. Answers on the main thread. */
    public static void load(final Context c, final int days, final Callback cb) {
        App.IO.execute(() -> {
            final List<Event> events = read(c, days);
            App.MAIN.post(() -> cb.onEvents(events));
        });
    }

    /** The same, with what is already over today: for who shows the whole day. */
    public static void loadWhole(final Context c, final int days, final Callback cb) {
        App.IO.execute(() -> {
            final List<Event> events = read(c, days, true);
            App.MAIN.post(() -> cb.onEvents(events));
        });
    }

    /** Worker thread. Also used by the home's search, with a longer span and words to look for. */
    public static List<Event> read(Context c, int days) {
        return read(c, days, false);
    }

    private static List<Event> read(Context c, int days, boolean over) {
        ArrayList<Event> out = new ArrayList<>();
        if (!allowed(c)) return out;
        long now = System.currentTimeMillis();
        long from = today();
        long to = from + days * 24L * 60 * 60 * 1000;
        Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(b, from);
        ContentUris.appendId(b, to);
        int offset = TimeZone.getDefault().getOffset(now);
        try (Cursor cur = c.getContentResolver().query(b.build(),
                new String[] {CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
                        CalendarContract.Instances.DISPLAY_COLOR, CalendarContract.Instances.AVAILABILITY,
                        CalendarContract.Instances.STATUS},
                CalendarContract.Instances.VISIBLE + "=1", null, CalendarContract.Instances.BEGIN + " ASC")) {
            while (cur != null && cur.moveToNext()) {
                Event e = new Event();
                e.id = cur.getLong(0);
                e.title = cur.getString(1);
                e.place = cur.getString(2);
                e.begin = cur.getLong(3);
                e.end = cur.getLong(4);
                e.allDay = cur.getInt(5) != 0;
                e.color = cur.getInt(6) | 0xFF000000;
                e.taken = taken(cur, 7, 8);
                if (e.allDay) {
                    // A whole day is kept in universal time: brought to the phone's own midnights.
                    e.begin -= offset;
                    e.end -= offset;
                    if (e.end <= from || e.begin >= to) continue;
                } else if (e.end < now && !over) {
                    continue;
                }
                out.add(e);
            }
        } catch (RuntimeException ignored) {
            // No calendar on this phone, or the permission went away meanwhile.
        }
        return out;
    }

    /**
     * The appointments, from a month ago to a year from now, whose name or place holds these words;
     * those still to come first. Worker thread.
     */
    public static List<Event> find(Context c, String words, int max) {
        ArrayList<Event> out = new ArrayList<>();
        if (!allowed(c) || words == null || words.trim().isEmpty()) return out;
        long now = System.currentTimeMillis();
        Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(b, now - 31L * 24 * 60 * 60 * 1000);
        ContentUris.appendId(b, now + 366L * 24 * 60 * 60 * 1000);
        String like = "%" + words.trim().replace("%", "").replace("_", " ") + "%";
        int offset = TimeZone.getDefault().getOffset(now);
        ArrayList<Event> past = new ArrayList<>();
        try (Cursor cur = c.getContentResolver().query(b.build(),
                new String[] {CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
                        CalendarContract.Instances.DISPLAY_COLOR, CalendarContract.Instances.AVAILABILITY,
                        CalendarContract.Instances.STATUS},
                CalendarContract.Instances.VISIBLE + "=1 AND (" + CalendarContract.Instances.TITLE + " LIKE ? OR "
                        + CalendarContract.Instances.EVENT_LOCATION + " LIKE ?)",
                new String[] {like, like}, CalendarContract.Instances.BEGIN + " ASC")) {
            while (cur != null && cur.moveToNext()) {
                Event e = new Event();
                e.id = cur.getLong(0);
                e.title = cur.getString(1);
                e.place = cur.getString(2);
                e.begin = cur.getLong(3);
                e.end = cur.getLong(4);
                e.allDay = cur.getInt(5) != 0;
                e.color = cur.getInt(6) | 0xFF000000;
                e.taken = taken(cur, 7, 8);
                if (e.allDay) {
                    e.begin -= offset;
                    e.end -= offset;
                }
                if (e.end >= now) out.add(e);
                else past.add(0, e);
                if (out.size() >= max) break;
            }
        } catch (RuntimeException ignored) {
            // No calendar on this phone, or the permission went away meanwhile.
        }
        for (Event e : past) if (out.size() < max) out.add(e);
        return out;
    }

    /** The address that opens an event in the calendar app. */
    public static Uri uriOf(Event e) {
        return ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id);
    }
}
