/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.night;

import android.service.dreams.DreamService;

/** The bedside clock as a screen saver of Android's: chosen in its settings, it comes by itself on the charger. */
public final class BedsideDream extends DreamService {
    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Any touch or key wakes the phone.
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        setContentView(new BedsideView(this, this::finish));
    }
}
