/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.TextPaint;
import android.view.View;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Ui;

import java.util.Locale;

/** Who wrote, as a disc: their picture when the Hub has one, else their initial on a colour of their own. */
public final class FaceView extends View {
    private final Look look;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Runnable arrived = this::invalidate;
    private String file;
    private String seed = "";
    private String initial = "?";
    private Bitmap shaded;
    private BitmapShader shader;

    public FaceView(Context c, Look look) {
        super(c);
        this.look = look;
    }

    /**
     * @param file the picture's file in {@link Faces}, or null
     * @param seed what the colour of the disc is taken from when there is no picture
     * @param name whose initial the disc shows then
     */
    public void set(String file, String seed, String name) {
        this.file = file;
        this.seed = seed == null ? "" : seed;
        initial = name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.getDefault());
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        App.get().hub().faces().addListener(arrived);
    }

    @Override
    protected void onDetachedFromWindow() {
        App.get().hub().faces().removeListener(arrived);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = Math.min(getWidth(), getHeight());
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        Bitmap face = App.get().hub().faces().get(file);
        if (face != null) {
            if (face != shaded) {
                shaded = face;
                shader = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            }
            matrix.setScale(d / face.getWidth(), d / face.getHeight());
            matrix.postTranslate(cx - d / 2f, cy - d / 2f);
            shader.setLocalMatrix(matrix);
            paint.setColor(0xFFFFFFFF);
            paint.setShader(shader);
            c.drawCircle(cx, cy, d / 2f, paint);
            paint.setShader(null);
            return;
        }
        paint.setColor(look.avatar(seed));
        c.drawCircle(cx, cy, d / 2f, paint);
        tp.setTypeface(Ui.semibold);
        tp.setTextSize(d * 0.46f);
        tp.setColor(0xFFFFFFFF);
        c.drawText(initial, cx - tp.measureText(initial) / 2f, cy + d * 0.165f, tp);
    }
}
