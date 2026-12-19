/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Measures turned into other measures: "12 km in mi", "70 f to c". Lengths, weights,
 * temperatures, volumes, speeds, areas, sizes of data and lengths of time, by the names and the
 * signs used in English and in Italian. Plain Java (tools/search-check.sh tries it).
 */
public final class Units {
    private Units() {}

    public static final class Answer {
        public double amount;
        /** The sign of the measure typed, and of the one asked for. */
        public String from;
        public String to;
        public double value;
    }

    private static final class Unit {
        final int kind;
        final double factor;
        final String sign;

        Unit(int kind, double factor, String sign) {
            this.kind = kind;
            this.factor = factor;
            this.sign = sign;
        }
    }

    private static final int TEMPERATURE = 2;
    private static final HashMap<String, Unit> UNITS = new HashMap<>();

    private static void add(int kind, double factor, String sign, String... names) {
        Unit u = new Unit(kind, factor, sign);
        UNITS.put(sign.toLowerCase(java.util.Locale.ROOT), u);
        for (String n : names) UNITS.put(n, u);
    }

    static {
        // Lengths, in metres.
        add(0, 0.001, "mm", "millimetre", "millimetres", "millimeter", "millimeters", "millimetro", "millimetri");
        add(0, 0.01, "cm", "centimetre", "centimetres", "centimeter", "centimeters", "centimetro", "centimetri");
        add(0, 1, "m", "metre", "metres", "meter", "meters", "metro", "metri");
        add(0, 1000, "km", "kilometre", "kilometres", "kilometer", "kilometers", "chilometro", "chilometri");
        add(0, 0.0254, "in", "inch", "inches", "pollice", "pollici", "\"");
        add(0, 0.3048, "ft", "foot", "feet", "piede", "piedi", "'");
        add(0, 0.9144, "yd", "yard", "yards", "iarda", "iarde");
        add(0, 1609.344, "mi", "mile", "miles", "miglio", "miglia");
        add(0, 1852, "nmi", "nautical mile", "nautical miles", "miglio nautico", "miglia nautiche");
        // Weights, in grams.
        add(1, 0.001, "mg", "milligram", "milligrams", "milligrammo", "milligrammi");
        add(1, 1, "g", "gram", "grams", "grammo", "grammi");
        add(1, 1000, "kg", "kilo", "kilos", "kilogram", "kilograms", "chilo", "chili", "chilogrammo", "chilogrammi");
        add(1, 1e6, "t", "tonne", "tonnes", "ton", "tons", "tonnellata", "tonnellate");
        add(1, 28.349523125, "oz", "ounce", "ounces", "oncia", "once");
        add(1, 453.59237, "lb", "lbs", "pound", "pounds", "libbra", "libbre");
        add(1, 6350.29318, "st", "stone", "stones");
        // Temperatures are not a matter of a factor: see convert().
        add(TEMPERATURE, 0, "°C", "c", "celsius", "centigrade", "centigradi", "°c");
        add(TEMPERATURE, 1, "°F", "f", "fahrenheit", "°f");
        add(TEMPERATURE, 2, "K", "k", "kelvin");
        // Volumes, in litres.
        add(3, 0.001, "ml", "millilitre", "millilitres", "milliliter", "milliliters", "millilitro", "millilitri");
        add(3, 0.01, "cl", "centilitre", "centilitres", "centilitro", "centilitri");
        add(3, 0.1, "dl", "decilitre", "decilitres", "decilitro", "decilitri");
        add(3, 1, "l", "litre", "litres", "liter", "liters", "litro", "litri");
        add(3, 1000, "m³", "m3", "cubic metre", "cubic metres", "cubic meter", "cubic meters", "metro cubo", "metri cubi");
        add(3, 3.785411784, "gal", "gallon", "gallons", "gallone", "galloni");
        add(3, 0.473176473, "pt", "pint", "pints", "pinta", "pinte");
        add(3, 0.2365882365, "cup", "cups", "tazza", "tazze");
        add(3, 0.0295735296, "fl oz", "floz", "fluid ounce", "fluid ounces");
        // Speeds, in metres a second.
        add(4, 1, "m/s", "mps", "metres per second", "meters per second", "metri al secondo");
        add(4, 1 / 3.6, "km/h", "kmh", "kph", "kilometres per hour", "kilometers per hour", "chilometri orari",
                "chilometri all'ora");
        add(4, 0.44704, "mph", "miles per hour", "miglia orarie", "miglia all'ora");
        add(4, 0.514444444, "kn", "kt", "knot", "knots", "nodo", "nodi");
        // Areas, in square metres.
        add(5, 0.0001, "cm²", "cm2", "square centimetres", "square centimeters", "centimetri quadrati");
        add(5, 1, "m²", "m2", "sqm", "square metre", "square metres", "square meter", "square meters", "metro quadro",
                "metri quadri", "metri quadrati");
        add(5, 1e6, "km²", "km2", "square kilometres", "square kilometers", "chilometri quadrati");
        add(5, 10000, "ha", "hectare", "hectares", "ettaro", "ettari");
        add(5, 0.09290304, "ft²", "ft2", "sqft", "square foot", "square feet", "piedi quadrati");
        add(5, 4046.8564224, "ac", "acre", "acres", "acro", "acri");
        // Sizes of data, in bytes.
        add(6, 1, "B", "byte", "bytes");
        add(6, 1e3, "kB", "kb", "kilobyte", "kilobytes");
        add(6, 1e6, "MB", "mb", "megabyte", "megabytes", "mega");
        add(6, 1e9, "GB", "gb", "gigabyte", "gigabytes", "giga");
        add(6, 1e12, "TB", "tb", "terabyte", "terabytes", "tera");
        add(6, 1024, "KiB", "kib");
        add(6, 1048576, "MiB", "mib");
        add(6, 1073741824, "GiB", "gib");
        // Lengths of time, in seconds.
        add(7, 0.001, "ms", "millisecond", "milliseconds", "millisecondo", "millisecondi");
        add(7, 1, "s", "sec", "second", "seconds", "secondo", "secondi");
        add(7, 60, "min", "minute", "minutes", "minuto", "minuti");
        add(7, 3600, "h", "hr", "hour", "hours", "ora", "ore");
        add(7, 86400, "d", "day", "days", "giorno", "giorni");
        add(7, 604800, "wk", "week", "weeks", "settimana", "settimane");
    }

    private static final Pattern ASKED = Pattern.compile(
            "^\\s*(-?[\\d.,]+)\\s*(.+?)\\s+(?:in|to|into|as|=|->)\\s+(.+?)\\s*$");

    /** The measure asked for, or null when what was typed is not one measure to be turned into another. */
    public static Answer convert(String text, char decimal) {
        if (text == null || text.length() > 60) return null;
        Matcher m = ASKED.matcher(text.trim().toLowerCase(java.util.Locale.ROOT));
        if (!m.matches()) return null;
        Unit from = UNITS.get(m.group(2).trim());
        Unit to = UNITS.get(m.group(3).trim());
        if (from == null || to == null || from.kind != to.kind || from == to) return null;
        double amount;
        try {
            amount = Calc.number(m.group(1), decimal);
        } catch (NumberFormatException e) {
            return null;
        }
        Answer a = new Answer();
        a.amount = amount;
        a.from = from.sign;
        a.to = to.sign;
        if (from.kind == TEMPERATURE) {
            double celsius = from.factor == 0 ? amount : from.factor == 1 ? (amount - 32) * 5 / 9 : amount - 273.15;
            a.value = to.factor == 0 ? celsius : to.factor == 1 ? celsius * 9 / 5 + 32 : celsius + 273.15;
        } else {
            a.value = amount * from.factor / to.factor;
        }
        return a;
    }
}
