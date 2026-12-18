/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.View;

/**
 * A button shaped like a key of the launcher's icon: a soft-cornered cap with a line icon and,
 * when asked, a word beside it. It takes the accent colour under the finger or the trackpad.
 */
public final class KeyButton extends View {
    private final Look look;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private String glyph;
    private String label;
    private boolean primary;
    private boolean round;
    private boolean bare;
    private boolean toned;
    private int toneFill;
    private int toneInk;
    private float glyphUnits = 30;

    public KeyButton(Context c, Look look, String glyph) {
        super(c);
        this.look = look;
        this.glyph = glyph;
        setFocusable(true);
        setClickable(true);
    }

    public KeyButton label(String text) {
        label = text;
        return this;
    }

    public String getLabel() {
        return label;
    }

    /** A key in colours of its own, for places that are not in the launcher's look (the first-launch guide). */
    public KeyButton tone(int fill, int ink) {
        toned = true;
        toneFill = fill;
        toneInk = ink;
        return this;
    }

    /** The main action of a bar: filled with the accent. */
    public KeyButton primary() {
        primary = true;
        return this;
    }

    /** A circular key, for the corners of a header. */
    public KeyButton round() {
        round = true;
        return this;
    }

    /** No cap at rest, only the icon; the cap appears when pressed or focused. */
    public KeyButton bare() {
        bare = true;
        return this;
    }

    public KeyButton glyphSize(float units) {
        glyphUnits = units;
        return this;
    }

    public void setGlyph(String g) {
        glyph = g;
        invalidate();
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        boolean active = isPressed() || isFocused();
        int fill;
        int ink;
        if (toned) {
            fill = isPressed() ? Ui.blend(toneFill, 0xFF7F8794, 0.3f) : toneFill;
            ink = toneInk;
        } else if (active || primary) {
            fill = isPressed() && primary ? Ui.blend(look.accentFill, 0xFF000000, 0.14f) : look.accentFill;
            ink = look.onAccent;
        } else if (isSelected()) {
            fill = look.tonal;
            ink = look.tonalText;
        } else {
            fill = look.key;
            ink = look.text;
        }
        float side = Math.min(w, h);
        if (round) rect.set((w - side) / 2f, (h - side) / 2f, (w + side) / 2f, (h + side) / 2f);
        else rect.set(0, 0, w, h);
        float radius = round ? side / 2f : Math.min(Ui.uf(20), h / 2f);
        paint.setStyle(Paint.Style.FILL);
        if (!bare || active || isSelected()) {
            paint.setColor(fill);
            c.drawRoundRect(rect, radius, radius, paint);
        } else {
            ink = look.text;
        }
        if ((primary || toned) && isFocused()) {
            // The main key is already in the accent: a ring tells the trackpad where it is.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(toned ? 4 : 3));
            paint.setColor(toned ? look.accentFill : look.text);
            float in = Ui.uf(toned ? 2f : 1.5f);
            rect.inset(in, in);
            c.drawRoundRect(rect, radius - in, radius - in, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        float g = Ui.uf(glyphUnits);
        paint.setColor(ink);
        if (label == null) {
            if (glyph != null) Glyph.draw(c, glyph, (w - g) / 2f, (h - g) / 2f, g, paint, 1.9f, scratch);
            return;
        }
        paint.setTypeface(Ui.semibold);
        paint.setTextSize(Ui.uf(23));
        float tw = paint.measureText(label);
        float gap = glyph != null ? Ui.uf(10) : 0;
        float gw = glyph != null ? g * 0.86f : 0;
        if (glyph != null && gw + gap + tw > w - Ui.uf(18)) {
            // Too narrow for icon and word (a small screen): the icon alone.
            Glyph.draw(c, glyph, (w - g) / 2f, (h - g) / 2f, g, paint, 1.9f, scratch);
            return;
        }
        float x = (w - (gw + gap + tw)) / 2f;
        if (glyph != null) Glyph.draw(c, glyph, x, (h - gw) / 2f, gw, paint, 2.0f, scratch);
        paint.setStyle(Paint.Style.FILL);
        c.drawText(label, x + gw + gap, h / 2f + Ui.uf(8), paint);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) && !event.isCanceled()) {
            performClick();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }
}
