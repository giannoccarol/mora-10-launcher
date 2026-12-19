/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.app.Activity;
import android.text.InputType;
import android.text.TextUtils;
import android.widget.EditText;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;

import java.util.ArrayList;
import java.util.List;

/** The web searches to choose from and the keywords, as the settings show and change them. */
public final class Keywords {
    private Keywords() {}

    /** The names of the web searches, the first (empty) being the phone's own. */
    public static String[] engines() {
        String[] names = new String[WebSource.ENGINES.length];
        for (int i = 0; i < names.length; i++) names[i] = WebSource.ENGINES[i][0];
        return names;
    }

    /** Lists the keywords; one of the user's own is changed or removed at a touch, and one can be added. */
    public static void edit(final Activity a, final Runnable changed) {
        Sheet s = new Sheet(a, a.getString(R.string.set_search_keywords));
        s.note(a.getString(R.string.set_search_keyword_note));
        final ArrayList<String> own = own(a);
        for (final WebSource.Keyword k : WebSource.keywords(a)) {
            if (k.own) {
                s.choice(Glyph.COMPOSE, null, k.word + "  ·  " + k.name, k.url, false,
                        () -> one(a, own, k.word + " " + k.url, changed));
            } else {
                s.choice(Glyph.GLOBE, null, k.word + "  ·  " + k.name, null, false, () -> edit(a, changed));
            }
        }
        s.choice(Glyph.PLUS, null, a.getString(R.string.set_search_keyword_add), null, false,
                () -> one(a, own, null, changed));
        s.show();
    }

    private static ArrayList<String> own(Activity a) {
        ArrayList<String> out = new ArrayList<>();
        for (String line : Prefs.get(a).getString(Prefs.SEARCH_KEYWORDS, "").split("\n")) {
            if (!line.trim().isEmpty()) out.add(line.trim());
        }
        return out;
    }

    private static void one(final Activity a, final List<String> own, final String was, final Runnable changed) {
        Sheet s = new Sheet(a, a.getString(R.string.set_search_keyword_add));
        s.note(a.getString(R.string.set_search_keyword_note));
        final Sheet.Typed done = text -> {
            if (was != null) own.remove(was);
            if (text.contains(" ") && text.contains("%s")) own.add(text);
            Prefs.put(a, Prefs.SEARCH_KEYWORDS, TextUtils.join("\n", own));
            if (changed != null) changed.run();
            edit(a, changed);
        };
        final EditText field = s.field(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                a.getString(R.string.set_search_keyword_hint), done);
        if (was != null) {
            field.setText(was);
            field.setSelection(was.length());
            s.key(a.getString(R.string.delete), false, true, () -> {
                own.remove(was);
                Prefs.put(a, Prefs.SEARCH_KEYWORDS, TextUtils.join("\n", own));
                if (changed != null) changed.run();
                edit(a, changed);
            });
        }
        s.key(a.getString(R.string.set_hub_quick_save), true, false, () -> done.onTyped(field.getText().toString().trim()));
        s.show();
    }
}
