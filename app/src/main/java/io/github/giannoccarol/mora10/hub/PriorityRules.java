/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.widget.EditText;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;

import java.util.ArrayList;
import java.util.List;

/**
 * The words that make a message a priority: the list of the rules, and the panel that writes one.
 * Reached from the Hub's settings and from the Priority account's own panel.
 */
public final class PriorityRules {
    private PriorityRules() {}

    public static void show(final Context c, final HubStore store, final Runnable changed) {
        final List<WordRule> rules = store.wordRules();
        Sheet s = new Sheet(c, c.getString(R.string.set_hub_words));
        s.note(c.getString(R.string.set_hub_words_note));
        for (int i = 0; i < rules.size(); i++) {
            final int at = i;
            WordRule r = rules.get(i);
            ArrayList<String> said = new ArrayList<>();
            if (!r.words.isEmpty() && !r.sender.isEmpty()) said.add(c.getString(R.string.hub_words_from, r.sender));
            if (r.pkg != null) said.add(Accounts.label(c, r.pkg));
            s.choice(Glyph.STAR, r.pkg == null ? null : Accounts.icon(c, r.pkg),
                    r.words.isEmpty() ? c.getString(R.string.hub_words_from, r.sender) : r.words,
                    said.isEmpty() ? null : TextUtils.join(" · ", said), false,
                    () -> edit(c, store, at, rules.get(at), changed));
        }
        if (rules.size() < 30) {
            s.choice(Glyph.PLUS, null, c.getString(R.string.hub_words_add), null, false,
                    () -> edit(c, store, -1, new WordRule("", "", null), changed));
        }
        s.show();
    }

    /** Writes a rule. The app is chosen in a panel of its own, which comes back here with it. */
    private static void edit(final Context c, final HubStore store, final int at, final WordRule now,
            final Runnable changed) {
        Sheet s = new Sheet(c, c.getString(at < 0 ? R.string.hub_words_add : R.string.hub_words_edit));
        final EditText[] fields = new EditText[2];
        final Runnable save = () -> {
            WordRule r = new WordRule(fields[0].getText().toString(), fields[1].getText().toString(), now.pkg);
            List<WordRule> rules = store.wordRules();
            if (at >= 0 && at < rules.size()) rules.set(at, r);
            else rules.add(r);
            store.setWordRules(rules);
            if (changed != null) changed.run();
            show(c, store, changed);
        };
        int type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        fields[0] = s.field(type, c.getString(R.string.hub_words_hint), t -> save.run());
        fields[0].setText(now.words);
        fields[0].setSelection(fields[0].getText().length());
        fields[1] = s.field(type, c.getString(R.string.hub_words_sender), t -> save.run());
        fields[1].setText(now.sender);
        s.choice(Glyph.WIDGETS, now.pkg == null ? null : Accounts.icon(c, now.pkg),
                now.pkg == null ? c.getString(R.string.hub_words_any_app) : Accounts.label(c, now.pkg), null, false,
                () -> chooseApp(c, store, now.pkg, pkg -> edit(c, store, at,
                        new WordRule(fields[0].getText().toString(), fields[1].getText().toString(), pkg), changed)));
        s.begin(fields[0]);
        if (at >= 0) {
            s.key(c.getString(R.string.delete), false, true, () -> {
                List<WordRule> rules = store.wordRules();
                if (at < rules.size()) rules.remove(at);
                store.setWordRules(rules);
                if (changed != null) changed.run();
                show(c, store, changed);
            });
        }
        s.key(c.getString(R.string.set_hub_quick_save), true, false, save);
        s.show();
    }

    private interface AppChosen {
        void onApp(String pkg);
    }

    /** One of the apps that have written to the Hub, or all of them. */
    private static void chooseApp(Context c, HubStore store, String current, final AppChosen done) {
        ArrayList<String> pkgs = new ArrayList<>();
        for (HubItem it : store.items()) if (!pkgs.contains(it.pkg)) pkgs.add(it.pkg);
        if (current != null && !pkgs.contains(current)) pkgs.add(current);
        java.util.Collections.sort(pkgs, (x, y) -> Accounts.label(c, x).compareToIgnoreCase(Accounts.label(c, y)));
        final String[] picked = {current};
        Sheet s = new Sheet(c, c.getString(R.string.hub_words_app));
        s.choice(Glyph.WIDGETS, null, c.getString(R.string.hub_words_any_app), null, current == null,
                () -> picked[0] = null);
        for (final String pkg : pkgs) {
            s.choice(Glyph.BELL, Accounts.icon(c, pkg), Accounts.label(c, pkg), null, pkg.equals(current),
                    () -> picked[0] = pkg);
        }
        // Whatever ended it, the rule being written comes back.
        s.onClosed(() -> done.onApp(picked[0]));
        s.show();
    }
}
