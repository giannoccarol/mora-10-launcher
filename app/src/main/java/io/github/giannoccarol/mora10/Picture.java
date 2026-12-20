/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * One of the launcher's pictures (tools/setup_art.py). A picture is three vector layers: what is
 * behind, the subject, and the small things around it. They are drawn once into bitmaps, off the
 * main thread, and then moved against each other: the subject lands with a bounce, the small
 * things pop in and bob, and a tap makes the subject jump.
 */
public final class Picture extends View {
    /** The ink of every outline. */
    public static final int INK = 0xFF15171E;

    // The first-launch guide: drawn for the coloured card of their step.
    public static final int[] WELCOME = {R.drawable.setup_welcome_back, R.drawable.setup_welcome_main,
            R.drawable.setup_welcome_float};
    public static final int[] HOME = {R.drawable.setup_home_back, R.drawable.setup_home_main,
            R.drawable.setup_home_float};
    public static final int[] HUB = {R.drawable.setup_hub_back, R.drawable.setup_hub_main, R.drawable.setup_hub_float};
    public static final int[] MORE = {R.drawable.setup_more_back, R.drawable.setup_more_main,
            R.drawable.setup_more_float};
    public static final int[] DONE = {R.drawable.setup_done_back, R.drawable.setup_done_main,
            R.drawable.setup_done_float};
    // Spot pictures: on a disc of their own, for any background.
    public static final int[] SPOT_HUB = {R.drawable.spot_hub_back, R.drawable.spot_hub_main, R.drawable.spot_hub_float};
    public static final int[] SPOT_FRAMES = {R.drawable.spot_frames_back, R.drawable.spot_frames_main,
            R.drawable.spot_frames_float};
    public static final int[] SPOT_INBOX = {R.drawable.spot_inbox_back, R.drawable.spot_inbox_main,
            R.drawable.spot_inbox_float};
    public static final int[] SPOT_SEARCH = {R.drawable.spot_search_back, R.drawable.spot_search_main,
            R.drawable.spot_search_float};
    public static final int[] SPOT_FREQUENT = {R.drawable.spot_frequent_back, R.drawable.spot_frequent_main,
            R.drawable.spot_frequent_float};
    public static final int[] SPOT_WIDGETS = {R.drawable.spot_widgets_back, R.drawable.spot_widgets_main,
            R.drawable.spot_widgets_float};

    /**
     * A thread of their own for drawing the pictures: on the launcher's shared one they would
     * wait behind the list of apps being read, which on a cold start takes a while.
     */
    private static final java.util.concurrent.ExecutorService DRAW =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path scratch = new Path();
    private final Bitmap[] layers = new Bitmap[3];
    private final ValueAnimator enter = ValueAnimator.ofFloat(0f, 1f);
    private final ValueAnimator loop = ValueAnimator.ofFloat(0f, 1f);
    private final ValueAnimator pop = ValueAnimator.ofFloat(0f, 1f);
    private int[] art;
    private boolean stamp;
    private int minHeight;
    private float tap;
    private float side;
    private int generation;
    private boolean shown;
    private boolean entered;

    public Picture(Context c, int[] art) {
        super(c);
        this.art = art;
        enter.setDuration(1000);
        enter.setInterpolator(new LinearInterpolator());
        enter.addUpdateListener(a -> invalidate());
        loop.setDuration(3600);
        loop.setRepeatCount(ValueAnimator.INFINITE);
        loop.setInterpolator(new LinearInterpolator());
        loop.addUpdateListener(a -> invalidate());
        pop.setDuration(520);
        pop.setStartDelay(350);
        pop.setInterpolator(new LinearInterpolator());
        pop.addUpdateListener(a -> invalidate());
        setOnClickListener(v -> jump());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** A check stamped on the picture: what it asks for is done. */
    public Picture stamp(boolean on) {
        stamp = on;
        return this;
    }

    /** As tall as it is given, and at least this much where its page has to scroll. */
    public Picture minHeight(float units) {
        minHeight = Ui.u(units);
        return this;
    }

    /**
     * Bobs for a few seconds and then rests, for a page of the launcher that can stay on screen
     * for hours; a tap wakes it again.
     */
    public Picture calm() {
        loop.setRepeatCount(1);
        return this;
    }

    /** Another picture in this place: it comes in like the first. */
    public void setArt(int[] next) {
        if (next == art) return;
        art = next;
        entered = false;
        enter.cancel();
        loop.cancel();
        render();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        if (minHeight <= 0) {
            super.onMeasure(widthSpec, heightSpec);
            return;
        }
        setMeasuredDimension(getDefaultSize(0, widthSpec), resolveSize(minHeight, heightSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        float s = Math.min(Math.min(w, h), Ui.uf(600));
        if (s <= 0 || Math.abs(s - side) < 1f) return;
        side = s;
        render();
    }

    /**
     * Drawing the vectors takes a moment: off the main thread, so the page is up at once and the
     * picture comes in when it is ready.
     */
    private void render() {
        if (side <= 0) return;
        final int px = Math.max(1, Math.round(side));
        final int gen = ++generation;
        final int[] ids = art;
        final Context c = getContext();
        DRAW.execute(() -> {
            final Bitmap[] made = new Bitmap[3];
            for (int i = 0; i < 3; i++) {
                Drawable d = c.getDrawable(ids[i]);
                made[i] = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
                d.setBounds(0, 0, px, px);
                d.draw(new Canvas(made[i]));
            }
            App.MAIN.post(() -> {
                if (gen != generation) {
                    for (Bitmap m : made) m.recycle();
                    return;
                }
                for (int i = 0; i < 3; i++) {
                    if (layers[i] != null) layers[i].recycle();
                    layers[i] = made[i];
                }
                if (shown && !entered) begin();
                invalidate();
            });
        });
    }

    /** The picture is ready and on screen: let it in. */
    private void begin() {
        entered = true;
        enter.cancel();
        loop.cancel();
        pop.cancel();
        enter.start();
        loop.start();
        if (stamp) pop.start();
    }

    private void jump() {
        Haptics.tap(this);
        ValueAnimator b = ValueAnimator.ofFloat(1f, 0f);
        b.setDuration(700);
        b.setInterpolator(new DecelerateInterpolator());
        b.addUpdateListener(a -> {
            tap = (float) a.getAnimatedValue();
            invalidate();
        });
        b.start();
        if (!loop.isRunning()) loop.start();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (isVisible == shown) return;
        shown = isVisible;
        if (isVisible) {
            if (layers[1] != null) begin();
        } else {
            // Out of sight: nothing left running, and it comes in again when it is back.
            entered = false;
            enter.cancel();
            loop.cancel();
            pop.cancel();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        shown = false;
        entered = false;
        enter.cancel();
        loop.cancel();
        pop.cancel();
        super.onDetachedFromWindow();
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    /** Goes a little past 1 and settles, for things that land. */
    private static float spring(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        return 1f - (float) (Math.exp(-6.5f * t) * Math.cos(11f * t));
    }

    @Override
    protected void onDraw(Canvas c) {
        if (layers[1] == null || !entered) return;
        float e = enter.isRunning() ? (float) enter.getAnimatedValue() : 1f;
        float phase = loop.isRunning() ? (float) loop.getAnimatedValue() : 0f;
        float wave = (float) Math.sin(phase * 2 * Math.PI);
        float left = (getWidth() - side) / 2f;
        float top = (getHeight() - side) / 2f;
        float cx = left + side / 2f;

        // Back: fades in and drifts a little against the rest.
        float eb = clamp(e * 2.2f);
        paint.setAlpha(Math.round(255 * eb));
        c.save();
        c.translate(0, -wave * side * 0.006f);
        c.scale(0.9f + 0.1f * eb, 0.9f + 0.1f * eb, cx, top + side / 2f);
        c.drawBitmap(layers[0], left, top, paint);
        c.restore();

        // The subject: grows from its foot with a bounce; a tap squashes it and lets it wobble.
        float em = spring(clamp(e * 1.5f));
        float squash = (float) Math.sin(tap * Math.PI) * 0.1f;
        paint.setAlpha(Math.round(255 * clamp(e * 5f)));
        c.save();
        c.translate(0, wave * side * 0.008f);
        c.rotate((1f - em) * -9f + (float) Math.sin(tap * Math.PI * 3) * 5f * tap, cx, top + side * 0.85f);
        c.scale((0.55f + 0.45f * em) * (1f + squash), (0.55f + 0.45f * em) * (1f - squash), cx, top + side * 0.85f);
        c.drawBitmap(layers[1], left, top, paint);
        c.restore();

        // The small things: pop in after the subject, then bob.
        float ef = spring(clamp((e - 0.3f) * 1.9f));
        if (ef > 0f) {
            paint.setAlpha(Math.round(255 * clamp((e - 0.3f) * 6f)));
            c.save();
            c.translate(0, -wave * side * 0.02f - tap * side * 0.03f);
            c.rotate(wave * 1.6f, cx, top + side / 2f);
            c.scale(0.7f + 0.3f * ef, 0.7f + 0.3f * ef, cx, top + side / 2f);
            c.drawBitmap(layers[2], left, top, paint);
            c.restore();
        }
        paint.setAlpha(255);

        if (stamp) {
            // The stamp: a check on a mint disc, with the pictures' outline and hard shadow.
            float p = spring(clamp(pop.isStarted() ? (float) pop.getAnimatedValue() : 1f));
            if (p > 0f) {
                float r = side * 0.105f * p;
                float bx = left + side * 0.83f;
                float by = top + side * 0.8f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(INK);
                c.drawCircle(bx + side * 0.012f, by + side * 0.016f, r, paint);
                paint.setColor(0xFF4FD1A1);
                c.drawCircle(bx, by, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(side * 0.0135f);
                paint.setColor(INK);
                c.drawCircle(bx, by, r, paint);
                paint.setStyle(Paint.Style.FILL);
                float g = r * 1.25f;
                Glyph.draw(c, Glyph.CHECK, bx - g / 2f, by - g / 2f, g, paint, 3.2f, scratch);
            }
        }
    }
}
