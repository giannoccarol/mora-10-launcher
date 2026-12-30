/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.SparseArray;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.WeakHashMap;

/**
 * The soft shadows of what stands on the wallpaper, each blurred once and kept as a picture.
 *
 * <p>{@link Paint#setShadowLayer} has the graphics card blur the shape again whenever its size or
 * its place between two pixels changes, which on the home is every frame of every movement: one
 * blur for each page mark, one for each letter under the icons. It is what a slow card spends
 * most of its time on. A picture of the shadow looks the same and costs as much as an icon.
 *
 * <p>A picture holds only how dark the shadow is at each point; its colour comes when it is drawn.
 * For the main thread only.
 */
public final class Shade {
    /** A disc, for {@link #glyph}: the square it is given is the one around it. */
    public static final String DISC = "F:O 12 12 12";

    /** How wide the shadow of an {@link #edge} is, in units. */
    static final int EDGE = 22;
    private static LinearGradient cast;
    private static final Paint CAST = new Paint();

    /** Shadows of glyphs are kept for sizes this many pixels apart, and scaled in between. */
    private static final int STEP = 2;

    /** By glyph, then by size, blur and stroke. */
    private static final HashMap<String, SparseArray<Bitmap>> GLYPHS = new HashMap<>();
    private static final HashMap<String, SparseArray<Bitmap>> WORDS = new HashMap<>();
    private static final int MOST_WORDS = 64;
    private static final HashMap<String, WeakReference<Bitmap>> KEPT = new HashMap<>();
    private static final WeakHashMap<Bitmap, Bitmap> PICTURES = new WeakHashMap<>();

    private static final Paint BLUR = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint INK = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final RectF AT = new RectF();
    private static final Path SCRATCH = new Path();

    private Shade() {
    }

    /** What is slid over an app from the left casts this on it, from its right edge at x. */
    static void edge(Canvas c, float x, float height) {
        if (cast == null) cast = new LinearGradient(0, 0, Ui.uf(EDGE), 0, 0x59000000, 0, Shader.TileMode.CLAMP);
        CAST.setShader(cast);
        c.save();
        c.translate(x, 0);
        c.drawRect(0, 0, Ui.uf(EDGE), height, CAST);
        c.restore();
    }

    /** How far a shadow of this blur reaches around what casts it, in whole pixels. */
    public static int margin(float blur) {
        // Three times the deviation Android makes of a blur radius; there is nothing left beyond.
        return (int) Math.ceil(3f * (0.57735f * blur + 0.5f)) + 1;
    }

    /**
     * The shadow of a glyph that is drawn with {@link Glyph#draw} at the same place, without its
     * offset: the caller adds that to the place.
     *
     * @param blur as for {@link Paint#setShadowLayer}; 0 for the glyph itself, which costs less
     *     this way while its size changes at every frame
     */
    public static void glyph(Canvas c, String spec, float left, float top, float side, float strokeUnits,
            float blur, int color) {
        if (side <= 0f) return;
        int kept = Math.max(STEP, (int) Math.ceil(side / STEP) * STEP);
        int key = kept | Math.round(blur * 4f) << 12 | Math.round(strokeUnits * 10f) << 22;
        SparseArray<Bitmap> sizes = GLYPHS.get(spec);
        if (sizes == null) GLYPHS.put(spec, sizes = new SparseArray<>());
        Bitmap b = sizes.get(key);
        int m = margin(blur);
        if (b == null) {
            b = Bitmap.createBitmap(kept + 2 * m, kept + 2 * m, Bitmap.Config.ALPHA_8);
            BLUR.setColor(0xFF000000);
            BLUR.setMaskFilter(blur > 0f ? new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) : null);
            Glyph.draw(new Canvas(b), spec, m, m, kept, BLUR, strokeUnits, SCRATCH);
            sizes.put(key, b);
        }
        float k = side / kept;
        AT.set(left - m * k, top - m * k, left + side + m * k, top + side + m * k);
        INK.setColor(color);
        c.drawBitmap(b, null, AT, INK);
    }

    /**
     * The shadow of a word that is drawn with this paint at the same place, without its offset.
     * For the few short ones that are drawn again and again: counts, names that do not change.
     */
    public static void word(Canvas c, String text, float x, float y, Paint like, float blur, int color) {
        int key = Math.round(like.getTextSize() * 4f) | Math.round(blur * 4f) << 12;
        SparseArray<Bitmap> sizes = WORDS.get(text);
        if (sizes == null) {
            if (WORDS.size() >= MOST_WORDS) WORDS.clear();
            WORDS.put(text, sizes = new SparseArray<>());
        }
        int m = margin(blur);
        float width = like.measureText(text);
        int half = (int) Math.ceil(width / 2f) + m;
        int up = (int) Math.ceil(-like.ascent()) + m;
        Bitmap b = sizes.get(key);
        if (b == null) {
            b = mask(2 * half, up + (int) Math.ceil(like.descent()) + m);
            Paint p = blurred(like, blur);
            p.setTextAlign(Paint.Align.CENTER);
            new Canvas(b).drawText(text, half, up, p);
            sizes.put(key, b);
        }
        float middle = like.getTextAlign() == Paint.Align.CENTER ? x : x + width / 2f;
        draw(c, b, middle - half, y - up, color);
    }

    /**
     * The shadow of a square picture that is drawn at the same place, without its offset. It has
     * the outline of what the picture shows: a shadow layer would blur its square, in its colours.
     */
    public static void picture(Canvas c, Bitmap what, float left, float top, float side, float blur, int color) {
        int kept = Math.max(1, Math.round(side));
        int m = margin(blur);
        Bitmap b = PICTURES.get(what);
        if (b == null || b.getWidth() != kept + 2 * m) {
            Paint soft = new Paint();
            soft.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
            int[] at = new int[2];
            Bitmap shape = Bitmap.createScaledBitmap(what, kept, kept, true).extractAlpha(soft, at);
            // Pixel for pixel, also where the picture was made before the size of the display changed.
            shape.setDensity(Bitmap.DENSITY_NONE);
            b = mask(kept + 2 * m, kept + 2 * m);
            new Canvas(b).drawBitmap(shape, m + at[0], m + at[1], null);
            PICTURES.put(what, b);
        }
        draw(c, b, left - m, top - m, color);
    }

    private static final HashMap<Integer, Bitmap> PLATES = new HashMap<>();
    private static final Rect PART = new Rect();

    /**
     * The shadow of a plate with round corners, of any size: blurred once for a small one, whose
     * sides are then drawn out. It is made for what covers its middle.
     */
    public static void plate(Canvas c, float left, float top, float right, float bottom, float radius, float blur,
            int color) {
        int m = margin(blur);
        // From its outer edge to where the side is the same all along.
        int end = 2 * m + (int) Math.ceil(radius);
        int key = Math.round(radius * 4f) << 12 | Math.round(blur * 4f);
        Bitmap b = PLATES.get(key);
        if (b == null) {
            b = mask(2 * end + 1, 2 * end + 1);
            BLUR.setColor(0xFF000000);
            BLUR.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
            new Canvas(b).drawRoundRect(m, m, 2 * end + 1 - m, 2 * end + 1 - m, radius, radius, BLUR);
            PLATES.put(key, b);
        }
        INK.setColor(color);
        // A plate too small for its corners has them drawn smaller.
        float ex = Math.min(end, (right - left) / 2f + m);
        float ey = Math.min(end, (bottom - top) / 2f + m);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 1) continue;
                PART.set(col == 0 ? 0 : col == 1 ? end : end + 1, row == 0 ? 0 : row == 1 ? end : end + 1,
                        col == 0 ? end : col == 1 ? end + 1 : 2 * end + 1, row == 0 ? end : row == 1 ? end + 1 : 2 * end + 1);
                AT.set(col == 0 ? left - m : col == 1 ? left - m + ex : right + m - ex,
                        row == 0 ? top - m : row == 1 ? top - m + ey : bottom + m - ey,
                        col == 0 ? left - m + ex : col == 1 ? right + m - ex : right + m,
                        row == 0 ? top - m + ey : row == 1 ? bottom + m - ey : bottom + m);
                if (AT.width() > 0f && AT.height() > 0f) c.drawBitmap(b, PART, AT, INK);
            }
        }
    }

    /** A shadow of a caller's own, if it is still in use somewhere. */
    public static Bitmap kept(String key) {
        WeakReference<Bitmap> ref = KEPT.get(key);
        return ref == null ? null : ref.get();
    }

    /** Lets others that draw the same find it, for as long as someone holds it. */
    public static void keep(String key, Bitmap mask) {
        if (KEPT.size() > 400) KEPT.values().removeIf(ref -> ref.get() == null);
        KEPT.put(key, new WeakReference<>(mask));
    }

    /** An empty picture for a shadow of the caller's own. */
    public static Bitmap mask(int w, int h) {
        return Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ALPHA_8);
    }

    /** A paint that writes as this one does, but the shadow alone: for a picture of {@link #mask}. */
    public static Paint blurred(Paint like, float blur) {
        Paint p = new Paint(like);
        p.clearShadowLayer();
        p.setColor(0xFF000000);
        p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        return p;
    }

    /** Draws a shadow kept by the caller, at its own size. */
    public static void draw(Canvas c, Bitmap mask, float left, float top, int color) {
        INK.setColor(color);
        c.drawBitmap(mask, left, top, INK);
    }
}
