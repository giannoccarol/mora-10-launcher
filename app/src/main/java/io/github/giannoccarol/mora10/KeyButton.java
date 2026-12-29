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
    private Look look;
    private final android.text.TextPaint paint = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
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
    private final Motion.Level press = Motion.Level.press(this);
    private final Motion.Level glow = Motion.Level.press(this);
    private final Motion.Level chosen = Motion.Level.press(this);

    public KeyButton(Context c, Look look, String glyph) {
        super(c);
        this.look = look;
        this.glyph = glyph;
        setFocusable(true);
        // It shows the focus itself: none of Android's own grey rectangle over it.
        setDefaultFocusHighlightEnabled(false);
        setClickable(true);
    }

    public KeyButton label(String text) {
        label = text;
        return this;
    }

    public String getLabel() {
        return label;
    }

    /** Takes on another look: on the page where the accent is chosen. */
    void look(Look look) {
        this.look = look;
        invalidate();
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

    /**
     * A key that lies over something else (the Hub's keys over its list): it casts a light
     * shadow, so that it does not run into what passes under it.
     */
    public KeyButton raised() {
        setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline o) {
                int w = v.getWidth();
                int h = v.getHeight();
                int side = Math.min(w, h);
                if (round) o.setOval((w - side) / 2, (h - side) / 2, (w + side) / 2, (h + side) / 2);
                else o.setRoundRect(0, 0, w, h, Math.min(Ui.uf(Look.R_KEY), h / 2f));
            }
        });
        setElevation(Ui.uf(round ? 7 : 4));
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
        press.set(isPressed());
        glow.set(isPressed() || isFocused());
        chosen.set(isSelected());
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        press.jump(isPressed());
        glow.jump(isPressed() || isFocused());
        chosen.jump(isSelected());
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        // How far the key is pressed, lit (under the finger or the trackpad) and chosen: numbers
        // that follow the state, so the cap sinks, lights up and comes back instead of flicking.
        float p = press.get();
        float lit = Math.max(0f, Math.min(1f, glow.get()));
        float sel = Math.max(0f, Math.min(1f, chosen.get()));
        int fill;
        int ink;
        if (toned) {
            fill = Ui.blend(toneFill, 0xFF7F8794, 0.3f * Math.max(0f, Math.min(1f, p)));
            ink = toneInk;
        } else if (primary) {
            fill = Ui.blend(look.accentFill, 0xFF000000, 0.14f * Math.max(0f, Math.min(1f, p)));
            ink = look.onAccent;
        } else {
            fill = Ui.blend(Ui.blend(look.key, look.tonal, sel), look.accentFill, lit);
            ink = Ui.blend(Ui.blend(look.text, look.tonalText, sel), look.onAccent, lit);
        }
        float side = Math.min(w, h);
        float radius = round ? side / 2f : Math.min(Ui.uf(Look.R_KEY), h / 2f);
        c.save();
        float sink = 1f - 0.045f * p;
        c.scale(sink, sink, w / 2f, h / 2f);
        if (round) rect.set((w - side) / 2f, (h - side) / 2f, (w + side) / 2f, (h + side) / 2f);
        else rect.set(0, 0, w, h);
        paint.setStyle(Paint.Style.FILL);
        float cap = bare ? Math.max(lit, sel) : 1f;
        if (cap > 0f) {
            paint.setColor(bare ? Ui.withAlpha(fill, cap) : fill);
            c.drawRoundRect(rect, radius, radius, paint);
            if (!toned) look.rim(c, rect, radius, paint, primary ? 1f : lit);
        }
        if (bare) ink = Ui.blend(look.text, ink, cap);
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
        drawFace(c, w, h, ink);
        c.restore();
    }

    private void drawFace(Canvas c, int w, int h, int ink) {
        float g = Ui.uf(glyphUnits);
        paint.setColor(ink);
        if (label == null) {
            if (glyph != null) Glyph.draw(c, glyph, (w - g) / 2f, (h - g) / 2f, g, paint, 1.9f, scratch);
            return;
        }
        paint.setTypeface(Ui.semibold);
        paint.setTextSize(Ui.uf(23));
        float tw = paint.measureText(label);
        String shown = label;
        float gap = glyph != null ? Ui.uf(10) : 0;
        float gw = glyph != null ? g * 0.86f : 0;
        float room = w - Ui.uf(18) - gw - gap;
        if (tw > room && (glyph == null || tw * 0.75f <= room)) {
            // Words that are long in this language: smaller, before they are cut or left out.
            shown = Ui.fit(label, paint, room, 0.75f);
            tw = paint.measureText(shown);
        }
        if (glyph != null && gw + gap + tw > w - Ui.uf(18)) {
            // Too narrow for icon and word (a small screen): the icon alone.
            Glyph.draw(c, glyph, (w - g) / 2f, (h - g) / 2f, g, paint, 1.9f, scratch);
            return;
        }
        float x = (w - (gw + gap + tw)) / 2f;
        if (glyph != null) Glyph.draw(c, glyph, x, (h - gw) / 2f, gw, paint, 2.0f, scratch);
        paint.setStyle(Paint.Style.FILL);
        c.drawText(shown, x + gw + gap, h / 2f + Ui.uf(8), paint);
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
