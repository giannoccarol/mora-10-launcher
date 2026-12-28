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
 * another city. In every language of the launcher at once: what is typed does not say which one it
 * is in. All the words here are as {@link Letters} leaves them, without accents. Plain Java
 * (tools/search-check.sh tries it).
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

    // English, Italian, Spanish, French, Portuguese, German, Dutch, Polish (as it is and as a date
    // has it), Turkish (the same), Indonesian. A name that two languages share is written once.
    private static final String[][] MONTHS = {
            {"january", "jan", "gennaio", "gen", "enero", "ene", "janvier", "janv", "janeiro", "januar", "januari",
                    "styczen", "stycznia", "ocak", "ocaga"},
            {"february", "feb", "febbraio", "febrero", "fevrier", "fevr", "fev", "fevereiro", "februar", "februari",
                    "luty", "lutego", "subat", "subata"},
            {"march", "mar", "marzo", "mars", "marco", "marz", "maart", "marzec", "marca", "mart", "marta", "maret"},
            {"april", "apr", "aprile", "abril", "abr", "avril", "avr", "kwiecien", "kwietnia", "nisan", "nisana"},
            {"may", "maggio", "mag", "mayo", "mai", "maio", "mei", "maj", "maja", "mayis", "mayisa"},
            {"june", "jun", "giugno", "giu", "junio", "juin", "junho", "juni", "czerwiec", "czerwca", "haziran", "hazirana"},
            {"july", "jul", "luglio", "lug", "julio", "juillet", "juil", "julho", "juli", "lipiec", "lipca", "temmuz",
                    "temmuza"},
            {"august", "aug", "agosto", "ago", "aout", "augustus", "sierpien", "sierpnia", "agustos", "agustosa", "agustus"},
            {"september", "sep", "sept", "settembre", "set", "septiembre", "setiembre", "septembre", "setembro",
                    "wrzesien", "wrzesnia", "eylul", "eylule"},
            {"october", "oct", "ottobre", "ott", "octubre", "octobre", "outubro", "out", "oktober", "okt", "pazdziernik",
                    "pazdziernika", "ekim", "ekime"},
            {"november", "nov", "novembre", "noviembre", "novembro", "listopad", "listopada", "kasim", "kasima"},
            {"december", "dec", "dicembre", "dic", "diciembre", "decembre", "dezembro", "dez", "dezember", "grudzien",
                    "grudnia", "aralik", "araliga", "desember", "des"}};

    /** Cities by the names each language gives them, and a few that share the clock of a bigger one. */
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
                {"cape town", "johannesburg"}, {"nairobi", "nairobi"}, {"lagos", "lagos"},
                // Spanish, French, Portuguese, German, Dutch, Polish, Turkish, Indonesian.
                {"londres", "london"}, {"londen", "london"}, {"londyn", "london"},
                {"parijs", "paris"}, {"paryz", "paris"}, {"moscu", "moscow"}, {"moscou", "moscow"}, {"moscovo", "moscow"},
                {"moskau", "moscow"}, {"moskou", "moscow"}, {"moskwa", "moscow"}, {"moskwie", "moscow"},
                {"moskova", "moscow"}, {"berlim", "berlin"}, {"berlijn", "berlin"},
                {"lisboa", "lisbon"}, {"lisbonne", "lisbon"}, {"lissabon", "lisbon"}, {"lizbona", "lisbon"},
                {"lizbon", "lisbon"}, {"atenas", "athens"}, {"athenes", "athens"}, {"athen", "athens"},
                {"athene", "athens"}, {"ateny", "athens"}, {"atina", "athens"}, {"athena", "athens"},
                {"el cairo", "cairo"}, {"le caire", "cairo"}, {"kairo", "cairo"}, {"kair", "cairo"}, {"kahire", "cairo"},
                {"rom", "rome"}, {"rzym", "rome"}, {"mailand", "rome"}, {"milaan", "rome"}, {"mediolan", "rome"},
                {"milao", "rome"}, {"toquio", "tokyo"}, {"pekin", "shanghai"}, {"pequim", "shanghai"},
                {"peking", "shanghai"}, {"nueva delhi", "kolkata"}, {"nova deli", "kolkata"}, {"neu-delhi", "kolkata"},
                {"nueva york", "new york"}, {"nova york", "new york"}, {"nova iorque", "new york"},
                {"nowy jork", "new york"}, {"nowym jorku", "new york"}, {"los angeles", "los angeles"},
                {"barcelone", "madrid"}, {"madryt", "madrid"}, {"zurique", "zurich"},
                {"zurych", "zurich"}, {"zurih", "zurich"}, {"ginebra", "zurich"}, {"geneve", "zurich"},
                {"genebra", "zurich"}, {"genf", "zurich"}, {"bruselas", "brussels"}, {"bruxelas", "brussels"},
                {"brussel", "brussels"}, {"bruksela", "brussels"}, {"bruksel", "brussels"}, {"estocolmo", "stockholm"},
                {"sztokholm", "stockholm"}, {"stokholm", "stockholm"}, {"varsovia", "warsaw"}, {"varsovie", "warsaw"},
                {"warschau", "warsaw"}, {"warszawa", "warsaw"}, {"warszawie", "warsaw"}, {"varsova", "warsaw"},
                {"krakow", "warsaw"}, {"gdansk", "warsaw"}, {"prag", "prague"}, {"praag", "prague"},
                {"yakarta", "jakarta"}, {"jacarta", "jakarta"}, {"djakarta", "jakarta"}, {"bandung", "jakarta"},
                {"surabaya", "jakarta"}, {"bali", "makassar"}, {"denpasar", "makassar"},
                {"ciudad de mexico", "mexico city"}, {"mexico", "mexico city"}, {"cidade do mexico", "mexico city"},
                {"mexiko-stadt", "mexico city"}, {"rio de janeiro", "sao paulo"}, {"rio", "sao paulo"},
                {"brasilia", "sao paulo"}, {"curitiba", "sao paulo"}, {"belo horizonte", "sao paulo"},
                {"porto alegre", "sao paulo"}, {"munchen", "berlin"}, {"munique", "berlin"}, {"monachium", "berlin"},
                {"munih", "berlin"}, {"koln", "berlin"}, {"hamburg", "berlin"}, {"francfort", "berlin"},
                {"lyon", "paris"}, {"marseille", "paris"}, {"sevilla", "madrid"}, {"valencia", "madrid"},
                {"porto", "lisbon"}, {"rotterdam", "amsterdam"}, {"copenhague", "copenhagen"},
                {"copenhaga", "copenhagen"}, {"kopenhagen", "copenhagen"}, {"kopenhaga", "copenhagen"},
                {"kopenhag", "copenhagen"}, {"edimbourg", "london"}, {"edynburg", "london"}, {"viena", "vienna"},
                {"vienne", "vienna"}, {"wien", "vienna"}, {"wenen", "vienna"}, {"wieden", "vienna"}, {"viyana", "vienna"},
                {"ciudad del cabo", "johannesburg"}, {"le cap", "johannesburg"}, {"cidade do cabo", "johannesburg"},
                {"kapstadt", "johannesburg"}, {"kaapstad", "johannesburg"}, {"singapur", "singapore"},
                {"singapour", "singapore"}, {"singapura", "singapore"}, {"la habana", "havana"}, {"la havane", "havana"},
                {"ankara", "istanbul"}, {"izmir", "istanbul"}, {"estambul", "istanbul"}, {"stambul", "istanbul"},
                {"sidney", "sydney"}, {"dubai", "dubai"}};
        for (String[] x : p) PLACES.put(x[0], x[1]);
    }

    // Before the day: what says that days are asked for, then the word that says until or since.
    private static final Pattern UNTIL = Pattern.compile(
            "^(?:how many |quanti |quanto manca |cuantos |cuanto falta |combien de |quantos |quanto falta |faltam |wie viele |"
                    + "noch |hoeveel |ile |berapa |)(?:days|giorni|dias|jours|tage|dagen|dni|hari|)\\s*"
                    + "(until|till|to|before|a|al|all'|allo|alla|ai|agli|fino a|fino al|prima di|"
                    + "hasta|para|jusqu'au|jusqu'a|avant|ate|bis|bis zum|tot|do|sampai|menuju|lagi|ke|"
                    + "since|from|after|da|dal|dall'|dallo|dalla|dopo|desde|depuis|apres|depois de|seit|sinds|vanaf|od|sejak)"
                    + "\\s+(?:il |the |el |le |la |o |dem |den |)(.+)$");
    private static final java.util.HashSet<String> SINCE = new java.util.HashSet<>(java.util.Arrays.asList(
            "since", "from", "after", "da", "dal", "dall'", "dallo", "dalla", "dopo", "desde", "depuis", "apres",
            "depois de", "seit", "sinds", "vanaf", "od", "sejak"));
    /** What must be in a question about days, so that "to do list" is not one. */
    private static final Pattern DAYS = Pattern.compile("\\b(?:days?|giorn[oi]|dias?|jours?|tage?|dagen|dag|dni|hari|"
            + "manca|falta|faltam)\\b");
    /** Turkish asks the other way round: "25 aralık kaç gün", "25 aralık'a kaç gün kaldı". */
    private static final Pattern UNTIL_AFTER = Pattern.compile("^(.+?)(?:'y?[ae])? (?:icin )?kac gun(?: kaldi| var)?$");
    private static final Pattern DAY = Pattern.compile(
            "^(?:what day is|what day was|what day will|which day is|weekday of|che giorno e|che giorno era|"
                    + "che giorno sara|che giorno cade|que dia es|que dia cae|que dia fue|quel jour est|quel jour tombe|"
                    + "quel jour etait|que dia e|que dia cai|que dia foi|welcher tag ist|welcher wochentag ist|wochentag|"
                    + "welke dag is|welke dag was|jaki dzien to|jaki dzien jest|jaki to dzien|hari apa)"
                    + "\\s+(?:il |the |on |be |el |le |o |der |am |tanggal |)(.+)$");
    private static final Pattern DAY_AFTER = Pattern.compile("^(.+?) (?:hangi gun|gunlerden ne|hari apa)$");
    private static final Pattern TIME = Pattern.compile(
            "^(?:what time is it in|what time in|time in|time at|ora a|ora in|ore a|che ora e a|che ora e in|"
                    + "che ore sono a|che ore sono in|hora en|que hora es en|heure a|heure en|quelle heure est-il a|"
                    + "quelle heure a|hora em|que horas sao em|que hora e em|horas em|uhrzeit in|zeit in|"
                    + "wie spat ist es in|wie viel uhr ist es in|tijd in|hoe laat is het in|godzina w|ktora godzina w|"
                    + "ktora jest godzina w|czas w|jam di|jam berapa di|waktu di|pukul berapa di)\\s+(.+)$");
    /** Turkish: "tokyo'da saat kaç", "tokyo saat". */
    private static final Pattern TIME_AFTER = Pattern.compile("^(.+?)(?:'[dt][ae])? saat(?: kac)?$");
    private static final java.util.HashSet<String> WEEKS = new java.util.HashSet<>(java.util.Arrays.asList(
            "week", "week number", "what week is it", "settimana", "numero settimana", "che settimana e",
            "semana", "numero de semana", "numero da semana", "que semana es", "que semana e", "semaine",
            "numero de semaine", "quelle semaine", "woche", "kalenderwoche", "kw", "weeknummer", "welke week is het",
            "tydzien", "numer tygodnia", "hafta", "kacinci hafta", "minggu ke berapa"));

    /**
     * Reads a question; null when what was typed is not one of these.
     *
     * @param now the present moment
     * @param tz the phone's time zone
     */
    public static Answer parse(String text, long now, TimeZone tz) {
        if (text == null || text.length() > 70) return null;
        String s = Letters.fold(text).replaceAll("^[¿¡]+", "").replaceAll("[?!.]+$", "").trim().replaceAll("\\s+", " ");
        if (s.isEmpty()) return null;
        if (WEEKS.contains(s)) {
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
        if (!m.matches()) m = TIME_AFTER.matcher(s);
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
        if (!m.matches()) m = DAY_AFTER.matcher(s);
        if (m.matches()) {
            Long date = date(m.group(1).trim(), now, tz, 0);
            if (date == null) return null;
            Answer a = new Answer();
            a.kind = WEEKDAY;
            a.date = date;
            return a;
        }
        m = UNTIL.matcher(s);
        boolean before = m.matches() && DAYS.matcher(s).find();
        Matcher after = UNTIL_AFTER.matcher(s);
        if (before || after.matches()) {
            boolean since = before && SINCE.contains(m.group(1));
            Long date = date((before ? m.group(2) : after.group(1)).trim(), now, tz, since ? -1 : 1);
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
            case "hoy":
            case "aujourd'hui":
            case "hoje":
            case "heute":
            case "vandaag":
            case "dzis":
            case "dzisiaj":
            case "bugun":
            case "hari ini":
                return c.getTimeInMillis();
            case "tomorrow":
            case "domani":
            case "manana":
            case "demain":
            case "amanha":
            case "morgen":
            case "jutro":
            case "yarin":
            case "besok":
                c.add(Calendar.DAY_OF_YEAR, 1);
                return c.getTimeInMillis();
            case "yesterday":
            case "ieri":
            case "ayer":
            case "hier":
            case "ontem":
            case "gestern":
            case "gisteren":
            case "wczoraj":
            case "dun":
            case "kemarin":
                c.add(Calendar.DAY_OF_YEAR, -1);
                return c.getTimeInMillis();
            case "christmas":
            case "xmas":
            case "natale":
            case "navidad":
            case "noel":
            case "natal":
            case "weihnachten":
            case "kerst":
            case "kerstmis":
            case "boze narodzenie":
            case "bozego narodzenia":
                month = 11;
                day = 25;
                break;
            case "new year":
            case "new year's day":
            case "capodanno":
            case "ano nuevo":
            case "nouvel an":
            case "ano novo":
            case "neujahr":
            case "nieuwjaar":
            case "nowy rok":
            case "nowego roku":
            case "yilbasi":
            case "tahun baru":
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
            Matcher m = Pattern.compile("^(\\d{1,2})[/.\\-](\\d{1,2})(?:[/.\\-](\\d{2,4}))?$").matcher(t);
            if (m.matches()) {
                day = Integer.parseInt(m.group(1));
                month = Integer.parseInt(m.group(2)) - 1;
                if (m.group(3) != null) year = year(m.group(3));
            }
        }
        if (day < 0) {
            Matcher m = Pattern.compile("^(\\d{1,2})(?:st|nd|rd|th|er|°|º|\\.)?(?: of| di| de)? ([a-z]+)(?:,?(?: de| del)? (\\d{4}))?$").matcher(t);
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

    private static final String[][] WEEKDAYS = {
            {"sunday", "domenica", "domingo", "dimanche", "sonntag", "zondag", "niedziela", "niedziele", "pazar", "minggu"},
            {"monday", "lunedi", "lunes", "lundi", "segunda", "segunda-feira", "montag", "maandag", "poniedzialek",
                    "pazartesi", "senin"},
            {"tuesday", "martedi", "martes", "mardi", "terca", "terca-feira", "dienstag", "dinsdag", "wtorek", "sali",
                    "selasa"},
            {"wednesday", "mercoledi", "miercoles", "mercredi", "quarta", "quarta-feira", "mittwoch", "woensdag", "sroda",
                    "srode", "carsamba", "rabu"},
            {"thursday", "giovedi", "jueves", "jeudi", "quinta", "quinta-feira", "donnerstag", "donderdag", "czwartek",
                    "persembe", "kamis"},
            {"friday", "venerdi", "viernes", "vendredi", "sexta", "sexta-feira", "freitag", "vrijdag", "piatek", "cuma",
                    "jumat"},
            {"saturday", "sabato", "sabado", "samedi", "samstag", "sonnabend", "zaterdag", "sobota", "sobote",
                    "cumartesi", "sabtu"}};

    /** Small words that stand before an hour ("at 8", "a las 8", "um 8") and before a day. */
    private static final java.util.HashSet<String> BEFORE_HOUR = new java.util.HashSet<>(java.util.Arrays.asList(
            "at", "@", "alle", "ore", "a", "las", "la", "as", "vers", "um", "om", "o", "saat", "jam", "pukul"));
    private static final java.util.HashSet<String> BEFORE_DAY = new java.util.HashSet<>(java.util.Arrays.asList(
            "on", "the", "il", "per", "el", "le", "em", "no", "na", "dia", "am", "op", "w", "we", "pada", "tanggal"));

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
        String last = Letters.fold(w[end - 1]);
        // "20 uhr", "20:00 uhr": the word after the hour says only that it is one.
        if ((last.equals("uhr") || last.equals("uur")) && end >= 2) {
            String before = Letters.fold(w[end - 2]);
            if (before.matches("\\d{1,2}(?:[:.]\\d{2})?")) {
                last = before.matches("\\d{1,2}") ? before + ":00" : before;
                end--;
            }
        }
        // "20:00", "20.00", and "20h" or "20h30" as French and Portuguese write it.
        Matcher m = Pattern.compile("^(\\d{1,2})(?:[:.h](\\d{2})|h)$").matcher(last);
        Matcher ap = Pattern.compile("^(\\d{1,2})(?:[:.](\\d{2}))?(am|pm)$").matcher(last);
        if (m.matches()) {
            hour = Integer.parseInt(m.group(1));
            minute = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
            end--;
        } else if (ap.matches()) {
            hour = Integer.parseInt(ap.group(1)) % 12 + (ap.group(3).equals("pm") ? 12 : 0);
            minute = ap.group(2) == null ? 0 : Integer.parseInt(ap.group(2));
            end--;
        } else if ((last.equals("am") || last.equals("pm")) && end >= 2 && Letters.fold(w[end - 2]).matches("\\d{1,2}")) {
            hour = Integer.parseInt(Letters.fold(w[end - 2])) % 12 + (last.equals("pm") ? 12 : 0);
            end -= 2;
        }
        if (hour > 23 || minute > 59) return null;
        while (hour >= 0 && end > 1 && BEFORE_HOUR.contains(Letters.fold(w[end - 1]))) end--;
        Long day = null;
        // Up to five words: "25 de diciembre de 2027".
        for (int n = 5; n >= 1 && day == null; n--) {
            if (end - n < 1) continue;
            StringBuilder b = new StringBuilder();
            for (int i = end - n; i < end; i++) b.append(i > end - n ? " " : "").append(Letters.fold(w[i]));
            Long d = date(b.toString(), now, tz, 1);
            if (d == null && n == 1) d = weekday(b.toString(), now, tz);
            if (d != null) {
                day = d;
                end -= n;
            }
        }
        while (day != null && end > 1 && BEFORE_DAY.contains(Letters.fold(w[end - 1]))) end--;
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
