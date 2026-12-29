/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
import io.github.giannoccarol.mora10.hub.Times;
import io.github.giannoccarol.mora10.hub.WordRule;
import io.github.giannoccarol.mora10.search.Calc;
import io.github.giannoccarol.mora10.search.Units;
import io.github.giannoccarol.mora10.search.Verbs;
import io.github.giannoccarol.mora10.search.When;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    private static void verb(String text, String want) {
        Verbs.Said s = Verbs.read(text);
        same("verb \"" + text + "\"", s == null ? null : (s.verb == null ? "-" : s.verb) + " " + s.who, want);
    }

    private static String hour(String text) {
        int[] h = Verbs.hour(text);
        return h == null ? "none " : h[0] + ":" + h[1] + " ";
    }

    /** What the search's help tells to type, in every language there is, has to be understood. */
    private static void examples(File res) throws java.io.IOException {
        File[] dirs = res.listFiles((d, name) -> name.matches("values(-[a-z]{2})?"));
        Arrays.sort(dirs);
        for (File dir : dirs) {
            File f = new File(dir, "strings.xml");
            if (!f.exists()) continue;
            HashMap<String, String> t = new HashMap<>();
            Matcher m = Pattern.compile("<string name=\"([^\"]+)\">(.*?)</string>")
                    .matcher(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            while (m.find()) t.put(m.group(1), m.group(2).replace("\\'", "'").replace("\\\"", "\""));
            String[][] verbs = {{"call", Verbs.CALL}, {"text", Verbs.TEXT}, {"email", Verbs.EMAIL}, {"note", Verbs.NOTE},
                    {"timer", Verbs.TIMER}, {"alarm", Verbs.ALARM}, {"map", Verbs.MAP}, {"web", Verbs.WEB},
                    {"event_new", Verbs.EVENT}, {"play", Verbs.PLAY}, {"translate", Verbs.TRANSLATE}, {"copy", Verbs.COPY},
                    {"reply", Verbs.REPLY}};
            for (String[] v : verbs) {
                String text = t.get("help_" + v[0] + "_ex");
                // A language that lacks it shows the English one.
                if (text == null) continue;
                Verbs.Said s = Verbs.read(text);
                same(dir.getName() + " \"" + text + "\"", s == null ? null : s.verb, v[1]);
                if (s == null) continue;
                if (v[0].equals("alarm")) same(dir.getName() + " \"" + text + "\"", hour(s.rest), "7:30 ");
                if (v[0].equals("event_new")) moment(s.rest, "[" + s.rest.split(" ")[0]
                        + (s.rest.split(" ").length > 3 ? " " + s.rest.split(" ")[1] : "") + "] 2026-12-20 20:0");
            }
            if (t.get("help_calc_ex") != null) sum(t.get("help_calc_ex"), ',', "92");
            if (t.get("help_unit_ex") != null) measure(t.get("help_unit_ex"), "7.456454307 mi");
            if (t.get("help_date_ex") != null) when(t.get("help_date_ex"), "until 6 2026-12-25");
            if (t.get("help_zone_ex") != null) {
                TimeZone rome = TimeZone.getTimeZone("Europe/Rome");
                When.Answer a = When.parse(t.get("help_zone_ex"), 1797672600000L, rome);
                same(dir.getName() + " \"" + t.get("help_zone_ex") + "\"", a == null ? null : a.zone, "Asia/Tokyo");
            }
            if (t.get("widget_countdown_hint") != null) {
                String w = t.get("widget_countdown_hint");
                moment(w, "[" + w.split(" ")[0] + "] 2027-8-14");
            }
        }
    }

    /** A rule of the Hub ("words | from whom | app") against a message ("app | who | what"). */
    private static void rule(String rule, String message, boolean want) {
        String[] r = rule.split("\\|", -1);
        String[] m = message.split("\\|", -1);
        boolean got = new WordRule(r[0], r[1], r[2].trim()).matches(m[0].trim(), m[1].trim(), m[2].trim());
        same("rule " + rule + " / " + message, String.valueOf(got), String.valueOf(want));
    }

    /** The time an app gives, against when the Hub says that it came and when a message was written. */
    private static void time(String what, long given, long came, long said) {
        same("came " + what, String.valueOf(Times.came(given, POSTED, 30 * 24 * 3600000L)), String.valueOf(came));
        same("said " + what, String.valueOf(Times.said(given, POSTED)), String.valueOf(said));
    }

    /** 29 December 2026, 15:00 UTC. */
    private static final long POSTED = 1798556400000L;

    public static void main(String[] args) throws java.io.IOException {
        long hour = 3600000L;
        time("an hour before", POSTED - hour, POSTED - hour, POSTED - hour);
        time("no time", 0, POSTED, 0);
        time("less than none", -1, POSTED, 0);
        time("in seconds", (POSTED - hour) / 1000, POSTED - hour, POSTED - hour);
        time("in microseconds", POSTED * 1000, POSTED, 0);
        time("a number to be first", Long.MAX_VALUE, POSTED, 0);
        time("a number to be last", 1, POSTED, 0);
        time("since the phone started", 400000000L, POSTED, 0);
        time("a server's clock ahead", POSTED + 90000, POSTED, POSTED + 90000);
        time("an appointment next year", POSTED + 120 * hour, POSTED, 0);
        time("a letter of three days ago", POSTED - 72 * hour, POSTED - 72 * hour, POSTED - 72 * hour);
        time("a message of last year", POSTED - 9000 * hour, POSTED, POSTED - 9000 * hour);

        rule("invoice, urgent||", "mail | Elena | Your invoice is ready", true);
        rule("invoice, urgent||", "chat | Luca | This is URGENT!", true);
        rule("invoice, urgent||", "chat | Luca | Not so urgently", false);
        rule("invoice||", "mail | Invoice 42 | Hello", true);
        rule("train late||", "chat | Luca | The train, late again", true);
        rule("train late||", "chat | Luca | Late, the train", false);
        rule("perché||", "chat | Luca | perche no", true);
        rule("|anna|", "chat | Anna Ferri | Hi", true);
        rule("|anna|", "chat | Joanna | Hi", false);
        rule("dinner|anna, giulia|", "chat | Giulia Conti | Dinner tonight?", true);
        rule("dinner|anna, giulia|", "chat | Marco | Dinner tonight?", false);
        rule("dinner|anna|", "chat | Anna | Hi", false);
        rule("dinner||mail", "chat | Anna | dinner", false);
        rule("dinner||mail", "mail | Anna | dinner", true);
        rule("||mail", "mail | Anna | dinner", false);
        rule(" , ;||", "mail | Anna | dinner", false);
        rule("срочно||", "chat | Olga | Срочно!", true);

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

        // The other languages: a few ways to say each thing beside the examples of the help.
        sum("raiz de 16", ',', "4");
        sum("racine de 16", ',', "4");
        sum("wurzel aus 16", ',', "4");
        sum("15% von 80", ',', "12");
        sum("15% de 80", ',', "12");
        measure("70 f en c", "21.11111111 °C");
        measure("3 pies en metros", "0.9144 m");
        measure("5 kilomètres en milles", "3.106855961 mi");
        measure("10 zoll in cm", "25.4 cm");
        measure("2 heures en minutes", "120 min");
        measure("3 godziny na minuty", "180 min");
        measure("100 km/h em mph", "62.13711922 mph");
        when("¿cuántos días faltan para navidad?", null);
        when("cuánto falta para navidad", "until 6 2026-12-25");
        when("días desde el 1 de diciembre", "since 18 2026-12-1");
        when("días hasta el 25 de diciembre de 2027", "until 371 2027-12-25");
        when("jours avant noël", "until 6 2026-12-25");
        when("jours depuis le 1er décembre", "since 18 2026-12-1");
        when("faltam dias para o natal", "until 6 2026-12-25");
        when("dias desde 1 de dezembro", "since 18 2026-12-1");
        when("tage seit 1. dezember", "since 18 2026-12-1");
        when("noch tage bis weihnachten", "until 6 2026-12-25");
        when("dagen sinds 1 december", "since 18 2026-12-1");
        when("dni od 1 grudnia", "since 18 2026-12-1");
        when("25 aralık'a kaç gün kaldı", "until 6 2026-12-25");
        when("yılbaşı kaç gün", "until 13 2027-1-1");
        when("hari sejak 1 desember", "since 18 2026-12-1");
        when("qué día es el 25 de diciembre", "weekday 6 2026-12-25");
        when("welcher tag ist der 3. märz", "weekday 3 2026-3-3");
        when("semana", "week 51");
        when("kalenderwoche", "week 51");
        when("hora en londres", "time Europe/London Londres");
        when("heure à pékin", "time Asia/Shanghai Pekin");
        when("uhrzeit in münchen", "time Europe/Berlin Munchen");
        when("godzina w warszawie", "time Europe/Warsaw Warszawie");
        when("akıllı saat", null);
        when("to do", null);
        when("para ana", null);
        moment("cena mañana a las 20:00", "[cena] 2026-12-20 20:0");
        moment("cita el 3 de marzo 10:15", "[cita] 2027-3-3 10:15");
        moment("dîner vendredi 20h30", "[dîner] 2026-12-25 20:30");
        moment("dîner demain 20h", "[dîner] 2026-12-20 20:0");
        moment("jantar amanhã às 20:00", "[jantar] 2026-12-20 20:0");
        moment("reunião segunda-feira 15:00", "[reunião] 2026-12-21 15:0");
        moment("abendessen morgen um 20 uhr", "[abendessen] 2026-12-20 20:0");
        moment("zahnarzt am 3. märz um 10:15 uhr", "[zahnarzt] 2027-3-3 10:15");
        moment("urlaub 14. august", "[urlaub] 2027-8-14");
        moment("kolacja w piątek o 20:00", "[kolacja] 2026-12-25 20:0");
        moment("toplantı pazartesi saat 15:00", "[toplantı] 2026-12-21 15:0");
        moment("makan malam hari ini pukul 20:00", "[makan malam] 2026-12-19 20:0");
        verb("call anna", "call anna");
        verb("chiama anna", "call anna");
        verb("ruf anna an", "call anna");
        verb("Anna Müller anrufen", "call Anna Müller");
        verb("ligar para ana", "call ana");
        verb("écris à marc salut", "text marc salut");
        verb("zadzwoń do anna", "call anna");
        verb("anna", null);
        verb("gemini how tall is everest", "- how tall is everest");
        same("hour", hour("um 7:30 uhr") + hour("7h30") + hour("a las 7:30") + hour("7.30") + hour("25:00"),
                "7:30 7:30 7:30 7:30 none ");

        examples(new File(args[0]));

        System.out.println(failed == 0 ? "search-check: OK (" + tried + " cases)"
                : "search-check: " + failed + " of " + tried + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }
}
