/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
import io.github.giannoccarol.mora10.search.Calc;
import io.github.giannoccarol.mora10.search.Units;
import io.github.giannoccarol.mora10.search.When;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Tries the parts of the search that are plain Java: sums, measures, dates. Run by tools/search-check.sh. */
public final class Checks {
    private static int failed;
    private static int tried;

    private static void same(String what, String got, String want) {
        tried++;
        if (want == null ? got == null : want.equals(got)) return;
        failed++;
        System.out.println("  " + what + ": got " + got + ", expected " + want);
    }

    private static void sum(String text, char decimal, String want) {
        Double v = Calc.eval(text, decimal);
        same("sum \"" + text + "\"", v == null ? null : Calc.format(v, decimal), want);
    }

    private static void measure(String text, String want) {
        Units.Answer a = Units.convert(text, '.');
        same("measure \"" + text + "\"", a == null ? null : Calc.format(a.value, '.') + " " + a.to, want);
    }

    private static void when(String text, String want) {
        TimeZone rome = TimeZone.getTimeZone("Europe/Rome");
        Calendar now = Calendar.getInstance(rome, Locale.ROOT);
        // Saturday 19 December 2026, 10:30 in Rome.
        now.set(2026, Calendar.DECEMBER, 19, 10, 30, 0);
        When.Answer a = When.parse(text, now.getTimeInMillis(), rome);
        String got = null;
        if (a != null) {
            Calendar d = Calendar.getInstance(rome, Locale.ROOT);
            d.setTimeInMillis(a.date);
            String date = d.get(Calendar.YEAR) + "-" + (d.get(Calendar.MONTH) + 1) + "-" + d.get(Calendar.DAY_OF_MONTH);
            switch (a.kind) {
                case When.DAYS_UNTIL:
                    got = "until " + a.days + " " + date;
                    break;
                case When.DAYS_SINCE:
                    got = "since " + a.days + " " + date;
                    break;
                case When.WEEKDAY:
                    got = "weekday " + d.get(Calendar.DAY_OF_WEEK) + " " + date;
                    break;
                case When.WEEK:
                    got = "week " + a.week;
                    break;
                default:
                    got = "time " + a.zone + " " + a.place;
                    break;
            }
        }
        same("when \"" + text + "\"", got, want);
    }

    private static void moment(String text, String want) {
        TimeZone rome = TimeZone.getTimeZone("Europe/Rome");
        Calendar now = Calendar.getInstance(rome, Locale.ROOT);
        now.set(2026, Calendar.DECEMBER, 19, 10, 30, 0);
        When.Moment m = When.moment(text, now.getTimeInMillis(), rome);
        String got = null;
        if (m != null) {
            Calendar d = Calendar.getInstance(rome, Locale.ROOT);
            d.setTimeInMillis(m.at);
            got = "[" + m.title + "] " + d.get(Calendar.YEAR) + "-" + (d.get(Calendar.MONTH) + 1) + "-"
                    + d.get(Calendar.DAY_OF_MONTH) + (m.timed ? " " + d.get(Calendar.HOUR_OF_DAY) + ":" + d.get(Calendar.MINUTE) : "");
        }
        same("moment \"" + text + "\"", got, want);
    }

    public static void main(String[] args) {
        sum("2+2", '.', "4");
        sum("2 + 3 * 4", '.', "14");
        sum("(2 + 3) * 4", '.', "20");
        sum("10 / 4", '.', "2.5");
        sum("10 / 4", ',', "2,5");
        sum("2^10", '.', "1024");
        sum("3 x 4", '.', "12");
        sum("3x4", '.', "12");
        sum("7 × 6", '.', "42");
        sum("9 ÷ 3", '.', "3");
        sum("15% of 80", '.', "12");
        sum("15% di 80", ',', "12");
        sum("80 + 15%", '.', "92");
        sum("80 - 15%", '.', "68");
        sum("200 * 10%", '.', "20");
        sum("sqrt 16", '.', "4");
        sum("sqrt(2) * sqrt(2)", '.', "2");
        sum("radice 81", ',', "9");
        sum("-3 + 5", '.', "2");
        sum("1,5 + 2", ',', "3,5");
        sum("1.5 + 2", ',', "3,5");
        sum("1.000 + 1", ',', "1001");
        sum("1.000 + 1", '.', "2");
        sum("1,234.5 * 2", '.', "2469");
        sum("0.1 + 0.2", '.', "0.3");
        sum("1/3", '.', "0.3333333333");
        sum("2 + 2 =", '.', "4");
        sum("= 12 * 12", '.', "144");
        sum("10 / 0", '.', null);
        sum("42", '.', null);
        sum("333 123 4567", '.', null);
        sum("call anna", '.', null);
        sum("2 +", '.', null);
        sum("timer 5", '.', null);
        sum("7:30", '.', null);

        measure("12 km in mi", "7.456454307 mi");
        measure("1 mile to km", "1.609344 km");
        measure("70 f in c", "21.11111111 °C");
        measure("100 c to f", "212 °F");
        measure("0 c in k", "273.15 K");
        measure("5 kg in lb", "11.02311311 lb");
        measure("16 oz to g", "453.59237 g");
        measure("2 h in min", "120 min");
        measure("1 gb in mb", "1000 MB");
        measure("100 km/h in mph", "62.13711922 mph");
        measure("1 litro in ml", "1000 ml");
        measure("3 piedi in metri", "0.9144 m");
        measure("5 in in cm", "12.7 cm");
        measure("30 cm in in", "11.81102362 in");
        measure("1 ha in m2", "10000 m²");
        measure("12 km", null);
        measure("12 km in kg", null);
        measure("anna in rome", null);

        when("days until 25 dec", "until 6 2026-12-25");
        when("days until christmas", "until 6 2026-12-25");
        when("giorni a natale", "until 6 2026-12-25");
        when("giorni al 1 gennaio", "until 13 2027-1-1");
        when("how many days until 1 march", "until 72 2027-3-1");
        when("days until 2027-06-01", "until 164 2027-6-1");
        when("days since 1 dec", "since 18 2026-12-1");
        when("giorni dal 25/12", "since 359 2025-12-25");
        when("quanto manca a capodanno", "until 13 2027-1-1");
        when("what day is 3 march", "weekday 3 2026-3-3");
        when("che giorno è il 25 dicembre", "weekday 6 2026-12-25");
        when("what day is 30 feb", null);
        when("week", "week 51");
        when("settimana", "week 51");
        when("time in tokyo", "time Asia/Tokyo Tokyo");
        when("ora a londra", "time Europe/London Londra");
        when("che ore sono a new york", "time America/New_York New York");
        when("time in nowhereville", null);
        when("days until", null);
        when("anna", null);
        when("to do list", null);

        moment("dinner tomorrow 20:00", "[dinner] 2026-12-20 20:0");
        moment("cena domani alle 20:00", "[cena] 2026-12-20 20:0");
        moment("dentist 25/12 9:30", "[dentist] 2026-12-25 9:30");
        moment("call mum friday", "[call mum] 2026-12-25");
        moment("riunione luned\u00ec 15:00", "[riunione] 2026-12-21 15:0");
        moment("buy milk", "[buy milk] 2026-12-19");
        moment("gym 18:00", "[gym] 2026-12-19 18:0");
        moment("gym 9:00", "[gym] 2026-12-20 9:0");
        moment("lunch 1pm", "[lunch] 2026-12-19 13:0");
        moment("lunch at 1 pm", "[lunch] 2026-12-19 13:0");
        moment("visita il 3 marzo 10:15", "[visita] 2027-3-3 10:15");
        moment("saturday", "[saturday] 2026-12-19");

        System.out.println(failed == 0 ? "search-check: OK (" + tried + " cases)"
                : "search-check: " + failed + " of " + tried + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }
}
