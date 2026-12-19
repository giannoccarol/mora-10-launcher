/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;
import android.widget.Toast;

/** Putting text on the clipboard, the same way wherever the launcher does it. */
public final class Clip {
    private Clip() {}

    /**
     * @param secret true for a code or anything else not to be shown around: the system then hides
     * it in its own preview of what was copied
     */
    public static void copy(Context c, String text, boolean secret) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return;
        ClipData clip = ClipData.newPlainText("", text);
        if (secret) {
            PersistableBundle extras = new PersistableBundle();
            // ClipDescription.EXTRA_IS_SENSITIVE, by name: the ROM build is compiled against Android 11.
            extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(extras);
        }
        try {
            cm.setPrimaryClip(clip);
        } catch (RuntimeException e) {
            return;
        }
        // From Android 13 the system shows what was copied itself.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(c, R.string.hub_copied, Toast.LENGTH_SHORT).show();
    }
}
