/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import io.github.giannoccarol.mora10.search.Letters;

/**
 * What makes a message a priority by itself: words in it, who wrote it, the app it came with. Of
 * the three, those that are given must all hold. Words and senders can be several, with commas
 * between them: one of them is enough. Plain Java, so that tools/search-check.sh can try it.
 */
public final class WordRule {
    /** Words or whole phrases, with commas between them; empty when any words will do. */
    public final String words;
    /** Names, or parts of names, with commas between them; empty for anyone. */
    public final String sender;
    /** The app it is about, or null for all of them. */
    public final String pkg;

    private final String[] flatWords;
    private final String[] flatSenders;

    public WordRule(String words, String sender, String pkg) {
        this.words = words == null ? "" : words.trim();
        this.sender = sender == null ? "" : sender.trim();
        this.pkg = pkg == null || pkg.isEmpty() ? null : pkg;
        flatWords = parts(this.words);
        flatSenders = parts(this.sender);
    }

    /** A rule without words and without a sender says nothing: a whole app has its own switch. */
    public boolean empty() {
        return flatWords.length == 0 && flatSenders.length == 0;
    }

    public boolean matches(String app, String title, String text) {
        if (empty() || (pkg != null && !pkg.equals(app))) return false;
        String who = flat(title);
        if (flatSenders.length > 0 && !any(flatSenders, who)) return false;
        return flatWords.length == 0 || any(flatWords, flat(text)) || any(flatWords, who);
    }

    private static boolean any(String[] parts, String in) {
        for (String p : parts) if (in.contains(p)) return true;
        return false;
    }

    private static String[] parts(String s) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (String p : s.split("[,;\n]")) {
            String f = flat(p);
            if (f.length() > 1) out.add(f);
        }
        return out.toArray(new String[0]);
    }

    /**
     * Lower case, without accents, every run of anything but letters and digits made one space,
     * with a space at both ends: a word is then found whole, and not inside a longer one.
     */
    static String flat(String s) {
        if (s == null) return " ";
        String f = Letters.fold(s);
        StringBuilder b = new StringBuilder(f.length() + 2).append(' ');
        for (int i = 0; i < f.length(); i++) {
            char ch = f.charAt(i);
            if (Character.isLetterOrDigit(ch) || Character.isSurrogate(ch)) b.append(ch);
            else if (b.charAt(b.length() - 1) != ' ') b.append(' ');
        }
        if (b.charAt(b.length() - 1) != ' ') b.append(' ');
        return b.toString();
    }
}
