/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Questions about days and hours answered from the phone's own clock: how many days until a date
 * or since one, what day of the week a date is, the number of the week, and what time it is in
 * another city. English and Italian. Plain Java (tools/search-check.sh tries it).
 */
public final class When {
    private When() {}

    public static final int DAYS_UNTIL = 0;
    public static final int DAYS_SINCE = 1;
    public static final int WEEKDAY = 2;
    public static final int WEEK = 3;
    public static final int TIME_IN = 4;

    public static final class Answer {
        public int kind;
        /** For days until or since: how many. */
        public long days;
        /** The date asked about, at noon of that day; for a week, today. */
        public long date;
        /** For a week: its number in the year. */
        public int week;
        /** For the time in a city: its time zone, and the city as the zone names it. */
        public String zone;
        public String place;
    }

    private static final String[][] MONTHS = {
            {"january", "jan", "gennaio", "gen"}, {"february", "feb", "febbraio"}, {"march", "mar", "marzo"},
            {"april", "apr", "aprile"}, {"may", "maggio", "mag"}, {"june", "jun", "giugno", "giu"},
            {"july", "jul", "luglio", "lug"}, {"august", "aug", "agosto", "ago"},
            {"september", "sep", "sept", "settembre", "set"}, {"october", "oct", "ottobre", "ott"},
            {"november", "nov", "novembre"}, {"december", "dec", "dicembre", "dic"}};

    /** Cities by the names Italian gives them, and a few that share the clock of a bigger one. */
    private static final HashMap<String, String> PLACES = new HashMap<>();

    static {
        String[][] p = {{"londra", "london"}, {"parigi", "paris"}, {"mosca", "moscow"}, {"berlino", "berlin"},
                {"lisbona", "lisbon"}, {"atene", "athens"}, {"il cairo", "cairo"}, {"roma", "rome"}, {"milano", "rome"},
                {"milan", "rome"}, {"tokio", "tokyo"}, {"pechino", "shanghai"}, {"beijing", "shanghai"},
                {"delhi", "kolkata"}, {"nuova delhi", "kolkata"}, {"new delhi", "kolkata"}, {"mumbai", "kolkata"},
                {"san francisco", "los angeles"}, {"seattle", "los angeles"}, {"washington", "new york"},
                {"boston", "new york"}, {"miami", "new york"}, {"barcellona", "madrid"}, {"barcelona", "madrid"},
                {"zurigo", "zurich"}, {"ginevra", "zurich"}, {"geneva", "zurich"}, {"bruxelles", "brussels"},
                {"stoccolma", "stockholm"}, {"varsavia", "warsaw"}, {"praga", "prague"}, {"giacarta", "jakarta"},
                {"citta del messico", "mexico city"}, {"san paolo", "sao paulo"}, {"monaco", "berlin"},
                {"munich", "berlin"}, {"francoforte", "berlin"}, {"frankfurt", "berlin"}, {"dublino", "dublin"},
                {"copenaghen", "copenhagen"}, {"edimburgo", "london"}, {"edinburgh", "london"},
                {"montreal", "toronto"}, {"melbourne", "melbourne"}, {"citta del capo", "johannesburg"},
                {"cape town", "johannesburg"}, {"nairobi", "nairobi"}, {"lagos", "lagos"}};
        for (String[] x : p) PLACES.put(x[0], x[1]);
    }

    private static final Pattern UNTIL = Pattern.compile(
            "^(?:how many |quanti |quanto manca |)(?:days|giorni|)\\s*(until|till|to|before|a|al|all'|allo|alla|ai|agli|"
                    + "fino a|fino al|prima di|since|from|after|da|dal|dall'|dallo|dalla|dopo)\\s+(?:il |the |)(.+)$");
    private static final Pattern DAY = Pattern.compile(
            "^(?:what day is|what day was|what day will|which day is|weekday of|che giorno e|che giorno era|"
                    + "che giorno sara|che giorno cade)\\s+(?:il |the |on |be |)(.+)$");
    private static final Pattern TIME = Pattern.compile(
            "^(?:what time is it in|what time in|time in|time at|ora a|ora in|ore a|che ora e a|che ora e in|"
                    + "che ore sono a|che ore sono in)\\s+(.+)$");

    /**
     * Reads a question; null when what was typed is not one of these.
     *
     * @param now the present moment
     * @param tz the phone's time zone
     */
    public static Answer parse(String text, long now, TimeZone tz) {
        if (text == null || text.length() > 70) return null;
        String s = fold(text).replaceAll("[?!.]+$", "").trim().replaceAll("\\s+", " ");
        if (s.isEmpty()) return null;
        if (s.equals("week") || s.equals("week number") || s.equals("settimana") || s.equals("numero settimana")
                || s.equals("che settimana e") || s.equals("what week is it")) {
            Calendar c = calendar(now, tz);
            c.setMinimalDaysInFirstWeek(4);
            c.setFirstDayOfWeek(Calendar.MONDAY);
            Answer a = new Answer();
            a.kind = WEEK;
            a.week = c.get(Calendar.WEEK_OF_YEAR);
            a.date = now;
            return a;
        }
        Matcher m = TIME.matcher(s);
        if (m.matches()) {
            String[] zone = zoneOf(m.group(1).trim());
            if (zone == null) return null;
            Answer a = new Answer();
            a.kind = TIME_IN;
            a.zone = zone[0];
            a.place = zone[1];
            a.date = now;
            return a;
        }
        m = DAY.matcher(s);
        if (m.matches()) {
            Long date = date(m.group(1).trim(), now, tz, 0);
            if (date == null) return null;
            Answer a = new Answer();
            a.kind = WEEKDAY;
            a.date = date;
            return a;
        }
        m = UNTIL.matcher(s);
        if (m.matches() && (s.contains("day") || s.contains("giorn") || s.contains("manca"))) {
            String word = m.group(1);
            boolean since = word.equals("since") || word.equals("from") || word.equals("after") || word.startsWith("da")
                    || word.equals("dopo");
            Long date = date(m.group(2).trim(), now, tz, since ? -1 : 1);
            if (date == null) return null;
            Answer a = new Answer();
            a.kind = since ? DAYS_SINCE : DAYS_UNTIL;
            a.date = date;
            long days = Math.round((date - noon(now, tz)) / 86400000.0);
            a.days = since ? -days : days;
            return a;
        }
        return null;
    }

    private static String fold(String s) {
        String n = java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "");
    }

    private static Calendar calendar(long now, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(now);
        return c;
    }

    private static long noon(long now, TimeZone tz) {
        Calendar c = calendar(now, tz);
        c.set(Calendar.HOUR_OF_DAY, 12);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /**
     * A date as people write it: "25 dec", "dec 25", "25 dicembre 2027", "25/12", "2027-12-25",
     * "christmas", "tomorrow". Without a year it is this year's, or (toward = 1) the next time that
     * day comes, or (toward = -1) the last time it came. Noon of that day, or null.
     */
    static Long date(String t, long now, TimeZone tz, int toward) {
        Calendar c = calendar(noon(now, tz), tz);
        int year = -1;
        int month = -1;
        int day = -1;
        switch (t) {
            case "today":
            case "oggi":
                return c.getTimeInMillis();
            case "tomorrow":
            case "domani":
                c.add(Calendar.DAY_OF_YEAR, 1);
                return c.getTimeInMillis();
            case "yesterday":
            case "ieri":
                c.add(Calendar.DAY_OF_YEAR, -1);
                return c.getTimeInMillis();
            case "christmas":
            case "xmas":
            case "natale":
                month = 11;
                day = 25;
                break;
            case "new year":
            case "new year's day":
            case "capodanno":
                month = 0;
                day = 1;
                break;
            default:
                break;
        }
        if (day < 0) {
            Matcher m = Pattern.compile("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$").matcher(t);
            if (m.matches()) {
                year = Integer.parseInt(m.group(1));
                month = Integer.parseInt(m.group(2)) - 1;
                day = Integer.parseInt(m.group(3));
            }
        }
        if (day < 0) {
            Matcher m = Pattern.compile("^(\\d{1,2})[/.](\\d{1,2})(?:[/.](\\d{2,4}))?$").matcher(t);
            if (m.matches()) {
                day = Integer.parseInt(m.group(1));
                month = Integer.parseInt(m.group(2)) - 1;
                if (m.group(3) != null) year = year(m.group(3));
            }
        }
        if (day < 0) {
            Matcher m = Pattern.compile("^(\\d{1,2})(?:st|nd|rd|th|°)?(?: of| di)? ([a-z]+)(?:,? (\\d{4}))?$").matcher(t);
            if (m.matches()) {
                day = Integer.parseInt(m.group(1));
                month = month(m.group(2));
                if (m.group(3) != null) year = Integer.parseInt(m.group(3));
            } else {
                m = Pattern.compile("^([a-z]+) (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?$").matcher(t);
                if (m.matches()) {
                    month = month(m.group(1));
                    day = Integer.parseInt(m.group(2));
                    if (m.group(3) != null) year = Integer.parseInt(m.group(3));
                }
            }
        }
        if (day < 1 || day > 31 || month < 0 || month > 11) return null;
        boolean given = year >= 0;
        c.setLenient(false);
        try {
            c.set(given ? year : c.get(Calendar.YEAR), month, day, 12, 0, 0);
            long at = c.getTimeInMillis();
            if (!given && toward > 0 && at < noon(now, tz)) {
                c.add(Calendar.YEAR, 1);
                at = c.getTimeInMillis();
            } else if (!given && toward < 0 && at > noon(now, tz)) {
                c.add(Calendar.YEAR, -1);
                at = c.getTimeInMillis();
            }
            return at;
        } catch (IllegalArgumentException e) {
            // The thirtieth of February.
            return null;
        }
    }

    /** A thing to do with its day and, when one was given, its hour: "dinner tomorrow 20:00". */
    public static final class Moment {
        public String title;
        public long at;
        /** False when no hour was given: the thing is for the whole day. */
        public boolean timed;
    }

    private static final String[][] WEEKDAYS = {{"sunday", "domenica"}, {"monday", "lunedi"}, {"tuesday", "martedi"},
            {"wednesday", "mercoledi"}, {"thursday", "giovedi"}, {"friday", "venerdi"}, {"saturday", "sabato"}};

    /**
     * Takes the day and the hour off the end of what was typed and leaves the rest as the title:
     * "dinner tomorrow 20:00", "dentist 25/12 9:30", "call mum friday", "lunch 1pm". With no day it
     * is today, or tomorrow when the hour has passed; with no hour it is for the whole day.
     */
    public static Moment moment(String text, long now, TimeZone tz) {
        if (text == null || text.trim().isEmpty()) return null;
        String[] w = text.trim().split("\\s+");
        int end = w.length;
        int hour = -1;
        int minute = 0;
        String last = fold(w[end - 1]);
        Matcher m = Pattern.compile("^(\\d{1,2})[:.](\\d{2})$").matcher(last);
        Matcher ap = Pattern.compile("^(\\d{1,2})(?:[:.](\\d{2}))?(am|pm)$").matcher(last);
        if (m.matches()) {
            hour = Integer.parseInt(m.group(1));
            minute = Integer.parseInt(m.group(2));
            end--;
        } else if (ap.matches()) {
            hour = Integer.parseInt(ap.group(1)) % 12 + (ap.group(3).equals("pm") ? 12 : 0);
            minute = ap.group(2) == null ? 0 : Integer.parseInt(ap.group(2));
            end--;
        } else if ((last.equals("am") || last.equals("pm")) && end >= 2 && fold(w[end - 2]).matches("\\d{1,2}")) {
            hour = Integer.parseInt(fold(w[end - 2])) % 12 + (last.equals("pm") ? 12 : 0);
            end -= 2;
        }
        if (hour > 23 || minute > 59) return null;
        if (hour >= 0 && end > 1) {
            String before = fold(w[end - 1]);
            if (before.equals("at") || before.equals("alle") || before.equals("ore") || before.equals("@")) end--;
        }
        Long day = null;
        for (int n = 2; n >= 1 && day == null; n--) {
            if (end - n < 1) continue;
            StringBuilder b = new StringBuilder();
            for (int i = end - n; i < end; i++) b.append(i > end - n ? " " : "").append(fold(w[i]));
            Long d = date(b.toString(), now, tz, 1);
            if (d == null && n == 1) d = weekday(b.toString(), now, tz);
            if (d != null) {
                day = d;
                end -= n;
            }
        }
        if (day != null && end > 1) {
            String before = fold(w[end - 1]);
            if (before.equals("on") || before.equals("il") || before.equals("the") || before.equals("per")) end--;
        }
        if (end < 1) return null;
        StringBuilder title = new StringBuilder();
        for (int i = 0; i < end; i++) title.append(i > 0 ? " " : "").append(w[i]);
        Calendar c = calendar(day != null ? day : noon(now, tz), tz);
        Moment out = new Moment();
        out.title = title.toString();
        out.timed = hour >= 0;
        if (hour >= 0) {
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            // An hour that has passed, with no day named, is tomorrow's.
            if (day == null && c.getTimeInMillis() < now) c.add(Calendar.DAY_OF_YEAR, 1);
        }
        out.at = c.getTimeInMillis();
        return out;
    }

    /** The next day of that name after today, at noon; null when it is not the name of a day. */
    private static Long weekday(String name, long now, TimeZone tz) {
        for (int i = 0; i < WEEKDAYS.length; i++) {
            for (String n : WEEKDAYS[i]) {
                if (!n.equals(name)) continue;
                Calendar c = calendar(noon(now, tz), tz);
                int ahead = (i + 1 - c.get(Calendar.DAY_OF_WEEK) + 7) % 7;
                c.add(Calendar.DAY_OF_YEAR, ahead == 0 ? 7 : ahead);
                return c.getTimeInMillis();
            }
        }
        return null;
    }

    private static int year(String s) {
        int y = Integer.parseInt(s);
        return s.length() <= 2 ? 2000 + y : y;
    }

    private static int month(String name) {
        for (int i = 0; i < MONTHS.length; i++) for (String n : MONTHS[i]) if (n.equals(name)) return i;
        return -1;
    }

    /** The time zone of a city, and the city as the zone names it; null when no zone is named after it. */
    static String[] zoneOf(String place) {
        String want = PLACES.containsKey(place) ? PLACES.get(place) : place;
        String begins = null;
        for (String id : TimeZone.getAvailableIDs()) {
            int slash = id.lastIndexOf('/');
            if (slash < 0 || id.startsWith("Etc/") || id.startsWith("SystemV/")) continue;
            String city = id.substring(slash + 1).replace('_', ' ');
            String lower = city.toLowerCase(Locale.ROOT);
            if (lower.equals(want)) return new String[] {id, PLACES.containsKey(place) ? capital(place) : city};
            if (begins == null && want.length() >= 4 && lower.startsWith(want)) begins = id;
        }
        if (begins == null) return null;
        return new String[] {begins, begins.substring(begins.lastIndexOf('/') + 1).replace('_', ' ')};
    }

    private static String capital(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : s.split(" ")) {
            if (b.length() > 0) b.append(' ');
            b.append(w.length() > 2 || b.length() == 0 ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w);
        }
        return b.toString();
    }
}
