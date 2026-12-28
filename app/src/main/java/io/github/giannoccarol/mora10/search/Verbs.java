/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import java.util.HashMap;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The words that ask for something to be done ("call anna", "llama a ana", "anna anrufen"), in
 * every language of the launcher at once: what is typed does not say which one it is in, and many
 * people type in more than one. Each means one of the English ones, which {@link ActionSource}
 * carries out. Plain Java (tools/search-check.sh tries it on the examples the search's help shows).
 */
public final class Verbs {
    private Verbs() {}

    public static final String CALL = "call";
    public static final String TEXT = "text";
    public static final String EMAIL = "email";
    public static final String NOTE = "note";
    public static final String TIMER = "timer";
    public static final String ALARM = "alarm";
    public static final String MAP = "map";
    public static final String WEB = "web";
    public static final String EVENT = "event";
    public static final String PLAY = "play";
    public static final String TRANSLATE = "translate";
    public static final String DEFINE = "define";
    public static final String SHARE = "share";
    public static final String COPY = "copy";
    public static final String REPLY = "reply";

    private static final HashMap<String, String> WORDS = new HashMap<>();

    private static void add(String verb, String... words) {
        WORDS.put(verb, verb);
        for (String some : words) for (String w : some.split(" ")) WORDS.put(w, verb);
    }

    // English and Italian first, then Spanish, French, Portuguese, German, Dutch, Polish, Turkish and
    // Indonesian; a word two languages share stands where it comes first. Without accents (Letters).
    static {
        add(CALL, "chiama tel", "llama llamar", "appelle appeler", "liga ligar ligue", "anrufen anruf ruf rufe",
                "bel bellen", "zadzwon dzwon", "ara", "telepon hubungi");
        add(TEXT, "sms msg message messaggio scrivi", "mensaje escribe escribir", "ecris ecrire",
                "mensagem escreve escreva escrever", "schreib schreibe nachricht", "bericht stuur", "napisz wiadomosc",
                "mesaj yaz", "pesan kirim tulis");
        add(EMAIL, "mail", "correo", "e-mail courriel", "e-posta eposta", "surel");
        add(NOTE, "nota appunto", "apunte anota", "anotar anotacao", "notiz", "notitie", "notatka zanotuj", "not",
                "catatan catat");
        add(TIMER, "temporizador", "minuteur", "minutnik", "zamanlayici");
        add(ALARM, "sveglia", "alarma despertador", "reveil alarme", "wecker", "wekker", "budzik");
        add(MAP, "maps mappa naviga", "mapa", "carte itineraire", "karte navigiere", "kaart", "harita", "peta");
        add(WEB, "search cerca", "busca buscar", "cherche chercher recherche", "pesquisa pesquisar", "suche",
                "zoek zoeken", "szukaj wyszukaj", "cari");
        add(EVENT, "evento appuntamento meeting remind ricorda ricordami promemoria",
                "cita recuerda recuerdame recordatorio reunion", "evenement rdv rendez-vous rappel rappelle-moi",
                "compromisso lembrete lembrar reuniao", "termin erinnerung erinnere besprechung", "afspraak herinnering",
                "wydarzenie spotkanie przypomnij", "etkinlik randevu hatirlat", "acara janji ingatkan");
        add(PLAY, "suona ascolta", "reproduce reproducir pon escucha", "joue jouer ecoute ecouter", "toca tocar ouvir",
                "spiel spiele", "speel", "odtworz zagraj", "cal", "putar mainkan");
        add(TRANSLATE, "traduci", "traduce traducir", "traduis traduire", "traduz traduza traduzir",
                "ubersetze ubersetzen", "vertaal vertalen", "przetlumacz tlumacz", "cevir", "terjemahkan");
        add(DEFINE, "definisci definizione", "definir definicion", "definis definition", "definicao", "definiere",
                "definieer", "zdefiniuj definicja", "tanimla", "artikan");
        add(SHARE, "condividi", "comparte compartir", "partage partager", "compartilha compartilhe compartilhar",
                "teile teilen", "deel delen", "udostepnij", "paylas", "bagikan");
        add(COPY, "copia", "copiar", "copie copier", "kopiere kopieren", "kopieer", "kopiuj skopiuj", "kopyala", "salin");
        add(REPLY, "rispondi", "responde responder", "reponds repondre", "antworte antworten", "antwoord beantwoord",
                "odpowiedz", "yanitla cevapla", "balas");
    }

    private static final Pattern SAID = Pattern.compile("^(\\p{L}[\\p{L}\\-]*)\\s+(.+)$");
    /** German says who first: "anna anrufen". */
    private static final Pattern CALL_AFTER = Pattern.compile("^(.+?)\\s+anrufen$", Pattern.CASE_INSENSITIVE);
    /** "to" before a name, which is no part of it: "llama a ana", "écris à marc", "sms an anna". */
    private static final Pattern TO = Pattern.compile(
            "^(?:to|a|à|al|ad|para|pra|pour|an|aan|naar|do|ke|kepada)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** An hour alone or with a word or two around it: "7:30", "7h30", "um 7:30 uhr", "a las 7:30". */
    private static final Pattern HOUR = Pattern.compile("^(?:\\p{L}+ ){0,2}(\\d{1,2})[:.h](\\d{2})(?: \\p{L}+)?$");

    /** What was typed, taken apart. */
    public static final class Said {
        /** One of the verbs above, or null when the first word is not one of them. */
        public String verb;
        /** The first word as it was typed. */
        public String word;
        /** The words after it. */
        public String rest;
        /** The same without the "to" that may stand before a name. */
        public String who;
    }

    /** Null when there is nothing after the first word. */
    public static Said read(String text) {
        Matcher after = CALL_AFTER.matcher(text);
        Matcher m = SAID.matcher(after.matches() ? "anrufen " + after.group(1) : text);
        if (!m.matches()) return null;
        Said s = new Said();
        s.word = m.group(1);
        s.rest = m.group(2).trim();
        s.verb = WORDS.get(Letters.fold(s.word));
        s.who = s.rest;
        // "ruf anna an": the end of the German verb is not part of the name.
        if (CALL.equals(s.verb) && Letters.fold(s.word).startsWith("ruf") && s.who.toLowerCase(Locale.ROOT).endsWith(" an")) {
            s.who = s.who.substring(0, s.who.length() - 3).trim();
        }
        Matcher to = TO.matcher(s.who);
        if (to.matches()) s.who = to.group(1);
        return s;
    }

    /** Hours and minutes of "7:30" and its like, or null. */
    public static int[] hour(String text) {
        Matcher m = HOUR.matcher(text.trim());
        if (!m.matches()) return null;
        int h = Integer.parseInt(m.group(1));
        int min = Integer.parseInt(m.group(2));
        return h < 24 && min < 60 ? new int[] {h, min} : null;
    }
}
