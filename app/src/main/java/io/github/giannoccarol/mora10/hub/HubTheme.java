/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.res.Configuration;

import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.Ui;

/** The Hub's colours: light or dark, following the system theme unless the user fixed one. */
public final class HubTheme {
    public final boolean dark;
    public final int bg;
    public final int header;
    public final int headerText;
    public final int band;
    public final int bandText;
    public final int text;
    public final int textRead;
    public final int textDim;
    public final int textFaint;
    public final int line;
    public final int bar;
    public final int barIcon;
    public final int selection;
    public final int bubbleIn;
    public final int bubbleInText;
    public final int bubbleOut;
    public final int input;
    public final int drawer;
    public final int drawerCurrent;

    private HubTheme(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = Ui.BG;
            header = Ui.PANEL;
            headerText = Ui.TEXT;
            band = 0xFF000000;
            bandText = Ui.TEXT_DIM;
            text = Ui.TEXT;
            textRead = 0xFFCFCFCF;
            textDim = Ui.TEXT_DIM;
            textFaint = Ui.TEXT_FAINT;
            line = Ui.LINE;
            bar = 0xFF000000;
            barIcon = Ui.TEXT;
            selection = Ui.withAlpha(Ui.ACCENT, 0.45f);
            bubbleIn = Ui.PANEL_HI;
            bubbleInText = Ui.TEXT;
            bubbleOut = Ui.ACCENT_DARK;
            input = 0xFF0A0A0A;
            drawer = Ui.PANEL;
            drawerCurrent = Ui.PANEL_HI;
        } else {
            bg = 0xFFFFFFFF;
            header = 0xFFFFFFFF;
            headerText = 0xFF161616;
            band = 0xFFFFFFFF;
            bandText = 0xFF4A4A4A;
            text = 0xFF0E0E0E;
            textRead = 0xFF2E2E2E;
            textDim = 0xFF666666;
            textFaint = 0xFF8A8A8A;
            line = 0xFFD9D9D9;
            bar = 0xFFF1F1F1;
            barIcon = 0xFF262626;
            selection = Ui.withAlpha(Ui.ACCENT, 0.30f);
            bubbleIn = 0xFFE9E9E9;
            bubbleInText = 0xFF111111;
            bubbleOut = Ui.ACCENT_DARK;
            input = 0xFFFFFFFF;
            drawer = 0xFFF6F6F6;
            drawerCurrent = 0xFFE4E4E4;
        }
    }

    public static HubTheme get(Context c) {
        int mode = Prefs.get(c).getInt(Prefs.HUB_THEME, 0);
        if (mode == 1) return new HubTheme(false);
        if (mode == 2) return new HubTheme(true);
        int night = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return new HubTheme(night == Configuration.UI_MODE_NIGHT_YES);
    }
}
