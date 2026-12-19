/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.provider.Settings;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

import java.util.List;

/**
 * Things the phone and the launcher do at a word: the torch, the panels for volume and for the
 * network, rearranging the home, the wallpaper, the Hub, a page of the launcher's settings.
 */
final class CommandSource extends Source {
    private static boolean torchOn;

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
        add(out, q, c.getString(torchOn ? R.string.cmd_torch_off : R.string.cmd_torch_on), "torch torcia flashlight light luce",
                Glyph.INFO, null, () -> toggleTorch(c));
        add(out, q, c.getString(R.string.cmd_volume), "volume sound suono audio", Glyph.BELL,
                new Intent("android.settings.panel.action.VOLUME"), null);
        add(out, q, c.getString(R.string.cmd_internet), "internet network rete connection connessione wifi wi-fi mobile data dati",
                Glyph.GLOBE, new Intent("android.settings.panel.action.INTERNET_CONNECTIVITY"), null);
        if (home != null) {
            add(out, q, c.getString(R.string.menu_edit_home), "rearrange edit icons home riordina modifica icone",
                    Glyph.FRAMES, null, () -> home.setEditMode(true));
            add(out, q, c.getString(R.string.hub_title), "hub messages messaggi inbox", Glyph.HUB, null,
                    () -> home.openHub(true));
        }
        add(out, q, c.getString(R.string.set_wallpaper), "wallpaper background sfondo", Glyph.IMAGE,
                new Intent(Intent.ACTION_SET_WALLPAPER), null);
        // The pages of the launcher's own settings, by what is on each.
        String own = c.getString(R.string.settings_title);
        page(c, out, q, own + " · " + c.getString(R.string.set_sec_home), "home",
                "grid griglia columns colonne rows righe icon size dimensione icone labels nomi hidden apps nascoste search history cronologia");
        page(c, out, q, own + " · " + c.getString(R.string.set_sec_keyboard), "keyboard",
                "keyboard tastiera shortcuts scorciatoie keys tasti typing");
        page(c, out, q, own + " · " + c.getString(R.string.frames_title), "frames", "active frames riquadri row limit close chiudi");
        page(c, out, q, own + " · " + c.getString(R.string.hub_title), "hub",
                "hub accounts account quick replies risposte rapide gestures gesti agenda diagnostics diagnostica muted silenziati");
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

    /** The torch needs no permission: it is the camera's light, switched by the system. */
    private static void toggleTorch(Context c) {
        try {
            CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
            for (String id : cm.getCameraIdList()) {
                Boolean flash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash) {
                    torchOn = !torchOn;
                    cm.setTorchMode(id, torchOn);
                    return;
                }
            }
        } catch (CameraAccessException | RuntimeException ignored) {
            // No light on this phone, or the camera is in use.
            torchOn = false;
        }
    }

    @Override
    void help(Context c, List<SearchEngine.Result> out) {
        out.add(helpLine(c, R.string.help_cmd_ex, R.string.help_cmd, Glyph.INFO));
    }
}
