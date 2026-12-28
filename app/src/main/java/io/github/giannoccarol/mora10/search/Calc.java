/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Sums typed into the search: the four operations, powers, brackets, roots and percentages
 * ("15% of 80", "80 + 15%"), with a comma or a point for the decimals. Plain Java, so that it can
 * be tried on a computer (tools/search-check.sh).
 */
public final class Calc {
    private Calc() {}

    private static final class Value {
        final double v;
        /** Written with a percent sign: "80 + 15%" adds fifteen hundredths of eighty. */
        final boolean percent;

        Value(double v, boolean percent) {
            this.v = v;
            this.percent = percent;
        }
    }

    private static final class Parser {
        final String s;
        final char decimal;
        int i;
        /** Whether anything was worked out: a number by itself is not a sum. */
        int done;

        Parser(String s, char decimal) {
            this.s = s;
            this.decimal = decimal;
        }

        void space() {
            while (i < s.length() && s.charAt(i) == ' ') i++;
        }

        boolean eat(String word) {
            space();
            if (!s.startsWith(word, i)) return false;
            // A word must end where it ends: "of" is not the beginning of something else.
            if (Character.isLetter(word.charAt(word.length() - 1)) && i + word.length() < s.length()
                    && Character.isLetter(s.charAt(i + word.length()))) {
                return false;
            }
            i += word.length();
            return true;
        }

        Value expr() {
            Value a = term();
            while (true) {
                if (eat("+")) {
                    Value b = term();
                    a = new Value(b.percent ? a.v + a.v * b.v / 100 : a.v + b.v, false);
                    done++;
                } else if (eat("-")) {
                    Value b = term();
                    a = new Value(b.percent ? a.v - a.v * b.v / 100 : a.v - b.v, false);
                    done++;
                } else {
                    return a;
                }
            }
        }

        Value term() {
            Value a = factor();
            while (true) {
                if (eat("*")) {
                    a = new Value(part(a) * part(factor()), false);
                    done++;
                } else if (eat("/")) {
                    a = new Value(part(a) / part(factor()), false);
                    done++;
                } else if (of()) {
                    a = new Value(part(a) * part(factor()), false);
                    done++;
                } else {
                    return a;
                }
            }
        }

        /** "15% of 80", in each language; Indonesian "dari". */
        boolean of() {
            return eat("of") || eat("di") || eat("de") || eat("von") || eat("van") || eat("z") || eat("dari");
        }

        /** In a product a percentage counts as so many hundredths. */
        double part(Value x) {
            return x.percent ? x.v / 100 : x.v;
        }

        Value factor() {
            Value a = unary();
            if (eat("^")) {
                a = new Value(Math.pow(part(a), part(factor())), false);
                done++;
            }
            return a;
        }

        Value unary() {
            if (eat("-")) return new Value(-part(unary()), false);
            if (eat("+")) return unary();
            Value a = primary();
            if (eat("%")) {
                done++;
                return new Value(a.v, true);
            }
            return a;
        }

        Value primary() {
            space();
            if (eat("(")) {
                Value a = expr();
                if (!eat(")")) throw new IllegalArgumentException();
                return new Value(part(a), false);
            }
            for (String f : new String[] {"sqrt", "radice", "raiz", "racine", "wurzel", "wortel", "pierwiastek",
                    "karekok", "akar", "√", "abs", "log", "ln"}) {
                if (eat(f)) {
                    // "raiz de 16", "wurzel aus 16".
                    if (Character.isLetter(f.charAt(0)) && !of()) eat("aus");
                    double x = part(primary());
                    done++;
                    switch (f) {
                        case "abs":
                            return new Value(Math.abs(x), false);
                        case "log":
                            return new Value(Math.log10(x), false);
                        case "ln":
                            return new Value(Math.log(x), false);
                        default:
                            return new Value(Math.sqrt(x), false);
                    }
                }
            }
            if (eat("pi") || eat("π")) {
                done++;
                return new Value(Math.PI, false);
            }
            int from = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' || s.charAt(i) == ',')) i++;
            if (i == from) throw new IllegalArgumentException();
            return new Value(number(s.substring(from, i), decimal), false);
        }
    }

    /**
     * Reads a number written with a point or a comma. With both, the last one stands before the
     * decimals. One kind alone, written once and followed by three digits, is read the way the
     * language writes thousands ("1.000" is a thousand in Italian, one in English).
     */
    static double number(String t, char decimal) {
        int point = t.lastIndexOf('.');
        int comma = t.lastIndexOf(',');
        if (point >= 0 && comma >= 0) {
            char dec = point > comma ? '.' : ',';
            char group = dec == '.' ? ',' : '.';
            return Double.parseDouble(t.replace(String.valueOf(group), "").replace(dec, '.'));
        }
        char only = point >= 0 ? '.' : comma >= 0 ? ',' : 0;
        if (only == 0) return Double.parseDouble(t);
        int first = t.indexOf(only);
        int last = t.lastIndexOf(only);
        boolean thousands = first != last || (only != decimal && t.length() - last == 4 && first > 0 && first <= 3);
        if (thousands) return Double.parseDouble(t.replace(String.valueOf(only), ""));
        return Double.parseDouble(t.replace(only, '.'));
    }

    /**
     * The value of what was typed, or null when it is not a sum (a number by itself, a word).
     *
     * @param decimal the mark the user's language puts before the decimals
     */
    public static Double eval(String text, char decimal) {
        if (text == null) return null;
        String s = Letters.fold(text);
        if (s.endsWith("=")) s = s.substring(0, s.length() - 1).trim();
        if (s.startsWith("=")) s = s.substring(1).trim();
        if (s.isEmpty() || s.length() > 80) return null;
        s = s.replace('×', '*').replace('·', '*').replace('÷', '/').replace('−', '-')
                .replace('–', '-');
        // "3 x 4" and "3x4": the letter between two numbers is the sign of a product.
        s = s.replaceAll("(?<=[\\d)])\\s*x\\s*(?=[\\d(])", "*");
        Parser p = new Parser(s, decimal);
        try {
            Value v = p.expr();
            p.space();
            if (p.i != s.length() || p.done == 0) return null;
            double r = p.part(v);
            return Double.isNaN(r) || Double.isInfinite(r) ? null : r;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** A value as it is shown: ten figures at most, no zeros trailing, the language's own decimal mark. */
    public static String format(double v, char decimal) {
        return format(v, decimal, 10);
    }

    /** The same with that many figures: a measure does not need the ten a sum gets. */
    public static String format(double v, char decimal, int figures) {
        if (v == 0) return "0";
        BigDecimal b = new BigDecimal(v).round(new MathContext(figures, RoundingMode.HALF_UP));
        if (Math.abs(v) >= 1e15 || Math.abs(v) < 1e-9) {
            return b.round(new MathContext(6)).toString().replace('.', decimal);
        }
        String s = b.stripTrailingZeros().toPlainString();
        return decimal == '.' ? s : s.replace('.', decimal);
    }
}
