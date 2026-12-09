/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.widget.Toast;

import java.io.IOException;

/**
 * The launcher's own wallpaper, drawn in code: thin rings spreading from a corner on a near-black
 * ground. Original artwork for this project; nothing is bundled as an image.
 */
public final class Wallpapers {
    private Wallpapers() {}

    public static Bitmap rings(int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w * 0.4f, h, 0xFF07080B, 0xFF141A24, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        float cx = w * 0.80f;
        float cy = h * 1.04f;
        float unit = Math.min(w, h);
        p.setShader(new RadialGradient(cx, cy, unit * 0.9f, 0x3A0C9FE0, 0x000C9FE0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        int n = 0;
        for (float r = unit * 0.10f; r < unit * 1.7f; r += unit * 0.052f, n++) {
            boolean lit = n % 6 == 2;
            p.setStrokeWidth(Math.max(1f, unit * (lit ? 0.0035f : 0.0020f)));
            float fade = Math.max(0f, 1f - r / (unit * 1.7f));
            p.setColor(lit ? Ui.withAlpha(Ui.ACCENT, 0.20f + 0.45f * fade) : Ui.withAlpha(0xFFFFFFFF, 0.03f + 0.11f * fade));
            c.drawCircle(cx, cy, r, p);
        }
        return b;
    }

    /** Sets the rings as the system wallpaper; runs off the main thread. */
    public static void apply(final Context context) {
        final Context c = context.getApplicationContext();
        App.IO.execute(() -> {
            int side = Math.max(Ui.screenW, Ui.screenH);
            boolean ok = true;
            try {
                WallpaperManager.getInstance(c).setBitmap(rings(side, side));
            } catch (IOException | RuntimeException e) {
                ok = false;
            }
            final boolean done = ok;
            App.MAIN.post(() -> Toast.makeText(c, done ? R.string.wallpaper_set : R.string.app_not_found,
                    Toast.LENGTH_SHORT).show());
        });
    }
}
