/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import java.text.Normalizer;

/**
 * Text as the search compares it: small letters without their marks, so that "citta" finds "Città"
 * and "lodz" finds "Łódź". Plain Java (tools/search-check.sh uses it).
 */
public final class Letters {
    private Letters() {}

    public static String fold(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) continue;
            c = Character.toLowerCase(c);
            // Letters that are not a plain one with a mark on it, and that people type as one.
            switch (c) {
                case 'ß':
                    b.append("ss");
                    break;
                case 'ł':
                    b.append('l');
                    break;
                case 'ı':
                    b.append('i');
                    break;
                case 'ø':
                    b.append('o');
                    break;
                case 'đ':
                    b.append('d');
                    break;
                case 'æ':
                    b.append("ae");
                    break;
                case 'œ':
                    b.append("oe");
                    break;
                case '’':
                    b.append('\'');
                    break;
                default:
                    b.append(c);
                    break;
            }
        }
        return b.toString().trim();
    }
}
