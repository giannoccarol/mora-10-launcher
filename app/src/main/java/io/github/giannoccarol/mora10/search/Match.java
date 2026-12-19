/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

/**
 * How well a name answers what was typed. A name that begins with it comes before one that has a
 * word beginning with it, then one that holds the typed words in any order, one that holds the
 * letters anywhere, one whose initials they are, and last one that is a slip of the finger away.
 */
public final class Match {
    private Match() {}

    public static final int EXACT = 100;
    public static final int PREFIX = 90;
    public static final int WORD = 80;
    public static final int WORDS = 72;
    public static final int INSIDE = 60;
    public static final int INITIALS = 55;
    public static final int TYPO = 40;

    /** 0 when the name does not answer the query at all. The name is folded already. */
    public static int score(String name, Query q) {
        String f = q.folded;
        if (f.isEmpty() || name == null || name.isEmpty()) return 0;
        if (name.equals(f)) return EXACT;
        if (name.startsWith(f)) return PREFIX;
        if (name.contains(" " + f)) return WORD;
        if (q.words.length > 1 && allWords(name, q.words)) return WORDS;
        if (name.contains(f)) return INSIDE;
        if (f.length() >= 2 && f.indexOf(' ') < 0 && initials(name).startsWith(f)) return INITIALS;
        if (f.length() >= 4 && f.indexOf(' ') < 0 && slip(name, f)) return TYPO;
        return 0;
    }

    /** Where the typed letters stand in the name, to mark them; -1 when they are not there as typed. */
    public static int at(String name, Query q) {
        if (q.folded.isEmpty() || name == null) return -1;
        if (name.startsWith(q.folded)) return 0;
        int i = name.indexOf(" " + q.folded);
        if (i >= 0) return i + 1;
        return name.indexOf(q.folded);
    }

    private static boolean allWords(String name, String[] words) {
        String[] have = name.split("\\s+");
        for (String w : words) {
            boolean found = false;
            for (String h : have) {
                if (h.startsWith(w)) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    static String initials(String name) {
        StringBuilder b = new StringBuilder();
        for (String w : name.split("\\s+")) if (!w.isEmpty()) b.append(w.charAt(0));
        return b.toString();
    }

    /** Whether some word of the name begins with the typed letters but for one slip: a letter wrong, missing, extra or swapped. */
    private static boolean slip(String name, String typed) {
        for (String w : name.split("\\s+")) {
            for (int len = typed.length() - 1; len <= typed.length() + 1; len++) {
                if (len < 1 || len > w.length()) continue;
                if (oneApart(w.substring(0, len), typed)) return true;
            }
        }
        return false;
    }

    private static boolean oneApart(String a, String b) {
        if (a.equals(b)) return true;
        int la = a.length();
        int lb = b.length();
        if (Math.abs(la - lb) > 1) return false;
        int i = 0;
        while (i < la && i < lb && a.charAt(i) == b.charAt(i)) i++;
        if (la == lb) {
            // One letter wrong, or two next to each other swapped.
            if (a.substring(i + 1).equals(b.substring(i + 1))) return true;
            return i + 1 < la && a.charAt(i) == b.charAt(i + 1) && a.charAt(i + 1) == b.charAt(i)
                    && a.substring(i + 2).equals(b.substring(i + 2));
        }
        // One letter more on one side.
        return la > lb ? a.substring(i + 1).equals(b.substring(i)) : b.substring(i + 1).equals(a.substring(i));
    }
}
