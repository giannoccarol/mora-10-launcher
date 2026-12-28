/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the code in a message that sends one ("Your code is 482913"), so that the Hub can offer to
 * copy it. A run of four to eight digits counts only in a message that speaks of a code: a price,
 * a year or a phone number is not one.
 */
public final class Codes {
    private Codes() {}

    private static final Pattern DIGITS = Pattern.compile("(?<![\\d.,/:+-])(\\d{3}[ -]\\d{3}|\\d{4,8})(?![\\d/:]|[.,]\\d)");
    private static final String[] WORDS = {"code", "codice", "código", "codigo", "kode", "otp", "pin", "passcode",
            "password", "verification", "verify", "verifica", "token", "clave", "passwort", "mot de passe",
            "verifizierung", "bestätigung", "vérification", "verificación", "verificação", "weryfikac", "kod", "doğrulama",
            "şifre", "verifikasi", "sandi", "contraseña", "senha", "kennwort", "wachtwoord", "hasło", "hasła",
            "autenticazione", "authentication", "sicurezza", "security", "login", "accesso"};

    /** The code, digits only, or null when the text does not look like one that carries a code. */
    public static String find(String text) {
        if (text == null || text.length() < 4) return null;
        String lower = text.toLowerCase(Locale.ROOT);
        boolean speaksOfIt = false;
        for (String w : WORDS) {
            if (lower.contains(w)) {
                speaksOfIt = true;
                break;
            }
        }
        if (!speaksOfIt) return null;
        Matcher m = DIGITS.matcher(text);
        return m.find() ? m.group(1).replaceAll("[ -]", "") : null;
    }
}
