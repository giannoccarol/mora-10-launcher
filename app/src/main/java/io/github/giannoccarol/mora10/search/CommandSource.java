/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Torch;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.night.BedsideActivity;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

import java.util.List;

/**
 * Things the phone and the launcher do at a word: the torch, the panels for volume and for the
 * network, rearranging the home, the wallpaper, the Hub, a page of the launcher's settings.
 */
final class CommandSource extends Source {
    @Override
    int kind() {
        return SearchEngine.COMMAND;
    }

    @Override
    boolean in(int scope) {
        return scope == SearchEngine.ALL || scope == SearchEngine.SETTING;
    }

    @Override
    void find(final Context c, Query q, List<SearchEngine.Result> out) {
        if (q.folded.length() < 2) return;
        final HomeActivity home = c instanceof HomeActivity ? (HomeActivity) c : null;
        add(out, q, c.getString(Torch.isOn() ? R.string.cmd_torch_off : R.string.cmd_torch_on),
                "torch torcia flashlight light luce linterna lampe lanterna taschenlampe zaklamp latarka fener feneri senter", Glyph.TORCH, null, () -> Torch.toggle(c));
        add(out, q, c.getString(R.string.cmd_volume), "volume sound suono audio", Glyph.BELL,
                new Intent("android.settings.panel.action.VOLUME"), null);
        add(out, q, c.getString(R.string.cmd_internet), "internet network rete connection connessione wifi wi-fi mobile data dati",
                Glyph.GLOBE, new Intent("android.settings.panel.action.INTERNET_CONNECTIVITY"), null);
        if (home != null) {
            add(out, q, c.getString(R.string.menu_edit_home), "rearrange edit icons home riordina modifica icone",
                    Glyph.FRAMES, null, () -> home.setEditMode(true));
            add(out, q, c.getString(R.string.hub_title), "hub messages messaggi inbox", Glyph.HUB, null,
                    () -> home.openHub(true));
            if (home.widgetsOn()) {
                add(out, q, c.getString(R.string.widget_add), "widget widgets add aggiungi", Glyph.PLUS, null, home::addWidget);
            }
        }
        add(out, q, c.getString(R.string.set_wallpaper), "wallpaper background sfondo fondo fond papel hintergrund achtergrond tapeta duvar", Glyph.IMAGE,
                new Intent(Intent.ACTION_SET_WALLPAPER), null);
        add(out, q, c.getString(R.string.bedside), "bedside night clock screensaver comodino notte orologio salvaschermo noche mesilla nuit"
                + " chevet noite cabeceira nacht nachttisch nachtklok noc zegar gece saat malam", Glyph.MOON,
                new Intent(c, BedsideActivity.class), null);
        // The pages of the launcher's own settings, by what is on each.
        String own = c.getString(R.string.settings_title);
        page(c, out, q, own + " · " + c.getString(R.string.set_sec_home), "home",
                "grid griglia columns colonne rows righe icon size dimensione icone labels nomi hidden apps nascoste search history cronologia"
                        + " widget widgets page pagina");
        page(c, out, q, own + " · " + c.getString(R.string.set_sec_keyboard), "keyboard",
                "keyboard tastiera shortcuts scorciatoie keys tasti typing");
        page(c, out, q, own + " · " + c.getString(R.string.frames_title), "frames", "active frames riquadri row limit close chiudi home swipe gesto icon icona size dimensione");
        page(c, out, q, own + " · " + c.getString(R.string.hub_title), "hub",
                "hub accounts account quick replies risposte rapide gestures gesti agenda diagnostics diagnostica muted silenziati"
                        + " apps app hidden nascoste notifications notifiche rows righe size dimensione");
        page(c, out, q, own + " · " + c.getString(R.string.set_sec_permissions), "access",
                "permissions permessi access accesso notification notifiche contacts contatti calendar calendario usage");
    }

    private static void page(Context c, List<SearchEngine.Result> out, Query q, String title, String section, String words) {
        add(out, q, title, words, Glyph.GEAR,
                new Intent(c, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, section), null);
    }

    /** Adds the command when its name or one of its other words begins with what was typed. */
    private static void add(List<SearchEngine.Result> out, Query q, String title, String words, String glyph,
            Intent intent, Runnable run) {
        int score = Match.score(AppInfo.fold(title), q);
        if (score == 0) {
            for (String w : words.split(" ")) {
                if (w.startsWith(q.folded)) {
                    score = Match.WORD;
                    break;
                }
            }
            // Several words typed: each must begin one of the command's.
            if (score == 0 && q.words.length > 1) {
                boolean all = true;
                for (String typed : q.words) {
                    boolean found = false;
                    for (String w : words.split(" ")) found |= w.startsWith(typed);
                    all &= found;
                }
                if (all) score = Match.WORDS;
            }
        }
        if (score == 0) return;
        SearchEngine.Result r = new SearchEngine.Result();
        r.type = SearchEngine.COMMAND;
        r.title = title;
        r.glyph = glyph;
        r.intent = intent;
        r.run = run;
        r.score = score - 4;
        r.key = "cmd:" + title;
        out.add(r);
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_cmd_ex, R.string.help_cmd, Glyph.INFO));
    }
}
