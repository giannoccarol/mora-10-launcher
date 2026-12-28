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
import android.view.animation.LinearInterpolator;

/**
 * One of the launcher's pictures (tools/setup_art.py). A picture is three vector layers: what is
 * behind, the subject, and the small things around it. They are drawn once into bitmaps, off the
 * main thread. The picture comes in whole, as everything else in the launcher does; then its
 * layers drift a little against each other, and it gives under a tap.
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
    private final Motion.Slide enter = new Motion.Slide(in -> invalidate());
    private final ValueAnimator loop = ValueAnimator.ofFloat(0f, 1f);
    /** The check of a step that is done, once the picture is there. */
    private final Motion.Level check = Motion.Level.state(this);
    private final Motion.Level press = Motion.Level.press(this);
    private int[] art;
    private boolean stamp;
    private int minHeight;
    private float side;
    private int generation;
    private boolean shown;
    private boolean entered;

    public Picture(Context c, int[] art) {
        super(c);
        this.art = art;
        loop.setDuration(3600);
        loop.setRepeatCount(ValueAnimator.INFINITE);
        loop.setInterpolator(new LinearInterpolator());
        loop.addUpdateListener(a -> invalidate());
        setOnClickListener(v -> give());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** A check stamped on the picture: what it asks for is done. */
    public Picture stamp(boolean on) {
        stamp = on;
        if (entered && !enter.running()) check.set(on);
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
        enter.stop();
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
        loop.cancel();
        check.jump(false);
        enter.hold(0f);
        enter.to(1f, Motion.OPEN, 0f, () -> check.set(stamp));
        loop.start();
    }

    private void give() {
        Haptics.tap(this);
        press.set(true);
        press.set(false);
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
            enter.stop();
            loop.cancel();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        shown = false;
        entered = false;
        enter.stop();
        loop.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (layers[1] == null || !entered) return;
        float in = enter.get();
        float phase = loop.isRunning() ? (float) loop.getAnimatedValue() : 0f;
        float wave = (float) Math.sin(phase * 2 * Math.PI);
        float left = (getWidth() - side) / 2f;
        float top = (getHeight() - side) / 2f + Ui.uf(26) * (1f - in);
        float cx = left + side / 2f;
        float cy = top + side / 2f;
        paint.setAlpha(Math.round(255 * in));
        c.save();
        float s = 1f - 0.05f * press.get();
        c.scale(s, s, cx, cy);
        // At rest the three layers drift: the back against the subject, the small things the most.
        c.drawBitmap(layers[0], left, top - wave * side * 0.006f, paint);
        c.drawBitmap(layers[1], left, top + wave * side * 0.008f, paint);
        c.save();
        c.rotate(wave * 1.6f, cx, cy);
        c.drawBitmap(layers[2], left, top - wave * side * 0.02f, paint);
        c.restore();
        paint.setAlpha(255);

        if (stamp && check.get() > 0f) {
            // The stamp: a check on a mint disc, with the pictures' outline and hard shadow.
            float r = side * 0.105f * check.get();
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
