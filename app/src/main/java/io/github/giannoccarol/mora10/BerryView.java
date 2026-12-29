/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * The berry whose drupelets are the colours to choose from ({@link Berry}). A tap or a finger that
 * passes over them picks one, and so do the arrows, from each drupelet to the one beside it. It
 * only draws what it is given: which colour each is belongs to {@link AccentActivity}.
 */
final class BerryView extends View {
    interface Picked {
        void onPicked(int drop);
    }

    /** Room round the drawing for the drupelet that swells under the finger, in design units. */
    static final int ROOM = 24;

    private final Berry.Shape shape;
    private final Look look;
    private final Picked picked;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Motion.Level held = Motion.Level.press(this);
    private final Path leaves = new Path();
    private final Path[] drops = new Path[Berry.DROPS];
    /** Round each drupelet, without the gleam or the figures in it. */
    private final Path[] rounds = new Path[Berry.DROPS];
    private final float[] x = new float[Berry.DROPS];
    private final float[] y = new float[Berry.DROPS];
    private int[] colours = new int[Berry.DROPS];
    private int leaf;
    private int behind;
    private int chosen;
    private boolean plain;
    private float unit = 1f;

    BerryView(Context c, Look look, Berry.Shape shape, Picked picked) {
        super(c);
        this.look = look;
        this.shape = shape;
        this.picked = picked;
        for (int i = 0; i < drops.length; i++) {
            drops[i] = new Path();
            rounds[i] = new Path();
        }
        setFocusable(true);
        setFocusedByDefault(true);
        setDefaultFocusHighlightEnabled(false);
        int room = Ui.u(ROOM);
        setPadding(room, room, room, room);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    /** How wide the berry is for its height. */
    float aspect() {
        return shape.bounds.width() / shape.bounds.height();
    }

    /**
     * @param colours one for each drupelet, as they are to be drawn
     * @param leaf of the leaves: the colour chosen
     * @param behind what the berry stands on
     */
    void paint(int[] colours, int leaf, int behind) {
        this.colours = colours;
        this.leaf = leaf;
        this.behind = behind;
        invalidate();
    }

    /** @param plain all the drupelets are white, or black: none of them is the one chosen */
    void choose(int drop, boolean plain, String name) {
        chosen = drop;
        this.plain = plain;
        setContentDescription(name);
        invalidate();
    }

    /** The middle of a drupelet in this view. */
    float x(int drop) {
        return x[drop];
    }

    float y(int drop) {
        return y[drop];
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        RectF room = new RectF(getPaddingLeft(), getPaddingTop(), w - getPaddingRight(), h - getPaddingBottom());
        Matrix m = new Matrix();
        m.setRectToRect(shape.bounds, room, Matrix.ScaleToFit.CENTER);
        // The lines round the drupelets are as thick as those of the icon ask for: by its size.
        unit = m.mapRadius(1f);
        shape.leaves.transform(m, leaves);
        RectF box = new RectF();
        for (int i = 0; i < drops.length; i++) {
            shape.drops[i].transform(m, drops[i]);
            outline(drops[i], rounds[i]);
            drops[i].computeBounds(box, true);
            x[i] = box.centerX();
            y[i] = box.centerY();
        }
    }

    /** The longest of a path's lines. */
    private static void outline(Path all, Path out) {
        out.rewind();
        PathMeasure m = new PathMeasure(all, true);
        float longest = 0f;
        do {
            if (m.getLength() <= longest) continue;
            longest = m.getLength();
            out.rewind();
            m.getSegment(0f, longest, out, true);
            out.close();
        } while (m.nextContour());
    }

    @Override
    protected void onDraw(Canvas c) {
        draw(c, leaves, leaf);
        boolean keys = isFocused() && !isInTouchMode();
        boolean ringed = !plain || keys;
        for (int i = 0; i < drops.length; i++) if (!ringed || i != chosen) draw(c, drops[i], colours[i]);
        if (!ringed) return;
        // The one chosen comes last, over the lines of its neighbours.
        c.save();
        float swell = 1f + 0.1f * held.get();
        c.scale(swell, swell, x[chosen], y[chosen]);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(24 * unit);
        // With the arrows on the strip or on the keys above, the ring steps back.
        paint.setColor(keys || isInTouchMode() ? look.text : Ui.withAlpha(look.text, 0.5f));
        c.drawPath(rounds[chosen], paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colours[chosen]);
        c.drawPath(drops[chosen], paint);
        c.restore();
    }

    private void draw(Canvas c, Path p, int colour) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        c.drawPath(p, paint);
        if (!Accent.lost(colour, behind)) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(7 * unit);
        paint.setColor(Ui.withAlpha(look.text, 0.42f));
        c.drawPath(p, paint);
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect from) {
        super.onFocusChanged(gained, direction, from);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                int at = near(e.getX(), e.getY());
                if (at < 0) return false;
                held.set(true);
                pick(at);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                int at = near(e.getX(), e.getY());
                if (at >= 0) pick(at);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                held.set(false);
                return true;
            default:
                return true;
        }
    }

    private void pick(int drop) {
        if (drop == chosen && !plain) return;
        Haptics.tick(this);
        picked.onPicked(drop);
    }

    /** The drupelet nearest to a point, -1 for a point off the berry. */
    private int near(float px, float py) {
        int best = -1;
        float least = 190 * unit;
        for (int i = 0; i < drops.length; i++) {
            float far = (float) Math.hypot(x[i] - px, y[i] - py);
            if (far < least) {
                least = far;
                best = i;
            }
        }
        return best;
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        int dx = code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 0;
        int dy = code == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 0;
        if (dx == 0 && dy == 0) return super.onKeyDown(code, e);
        int best = -1;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < drops.length; i++) {
            float along = (x[i] - x[chosen]) * dx + (y[i] - y[chosen]) * dy;
            float aside = Math.abs((x[i] - x[chosen]) * dy) + Math.abs((y[i] - y[chosen]) * dx);
            if (i == chosen || along <= 60 * unit || along + 2 * aside >= least) continue;
            least = along + 2 * aside;
            best = i;
        }
        // Past the last one the focus goes on: up to the keys, down to the strip.
        if (best < 0) return dy == 0;
        pick(best);
        return true;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.SeekBar");
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            int step = action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : drops.length - 1;
            pick((chosen + step) % drops.length);
            return true;
        }
        return super.performAccessibilityAction(action, args);
    }
}
