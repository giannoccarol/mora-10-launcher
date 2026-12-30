/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;

import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.settings.Shortcuts;

/**
 * The bottom row of the home, drawn straight on the wallpaper: a shortcut in each corner and the
 * page indicator between them. Both shortcuts can be changed (hold one, or use the settings); out
 * of the box they are the phone and the camera.
 */
public final class Dock extends LinearLayout {
    /** Height of the bar, in units: BB10's. */
    static final int HEIGHT = 108;
    public static final int LEFT = 0;
    public static final int RIGHT = 1;
    public static final String PREF_LEFT = "dock_left";
    public static final String PREF_RIGHT = "dock_right";
    public static final String DEFAULT_LEFT = "act:phone";
    public static final String DEFAULT_RIGHT = "act:camera";

    public interface Listener {
        void onDockAction(String action, View source);

        void onDockConfigure(int which);
    }

    private final Button[] buttons = new Button[2];
    private final PageIndicator indicator;

    public Dock(Context context, final Listener listener) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        // The page indicator draws above the bar while a finger slides along it.
        setClipChildren(false);
        indicator = new PageIndicator(context);
        for (int i = 0; i < 2; i++) {
            final int which = i;
            final Button b = new Button(context, Glyph.PHONE_SOLID).wallpaper();
            b.setOnClickListener(v -> listener.onDockAction(b.action, v));
            b.setOnLongClickListener(v -> {
                listener.onDockConfigure(which);
                return true;
            });
            buttons[i] = b;
        }
        // As wide as the bar is high: the shape in it stands 16 units from the edges, as on BB10.
        int corner = Math.min(Ui.u(HEIGHT), Ui.screenW / 5);
        addView(buttons[LEFT], new LayoutParams(corner, LayoutParams.MATCH_PARENT));
        addView(indicator, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        addView(buttons[RIGHT], new LayoutParams(corner, LayoutParams.MATCH_PARENT));
        refresh();
    }

    public static String action(Context c, int which) {
        return Prefs.get(c).getString(which == LEFT ? PREF_LEFT : PREF_RIGHT,
                which == LEFT ? DEFAULT_LEFT : DEFAULT_RIGHT);
    }

    /** Re-reads the two shortcuts from the settings. */
    public void refresh() {
        for (int i = 0; i < 2; i++) {
            String action = action(getContext(), i);
            Button b = buttons[i];
            b.action = action;
            b.icon = null;
            if (action.startsWith("app:")) {
                AppInfo app = App.get().apps().get(action.substring(4));
                if (app != null) b.icon = app.icon;
            }
            // On the wallpaper the shortcuts are solid white shapes, as on BB10.
            b.glyph = Glyph.solid(Shortcuts.glyph(action));
            b.setContentDescription(Shortcuts.describe(getContext(), action));
            b.invalidate();
        }
    }

    public View button(int which) {
        return buttons[which];
    }

    public PageIndicator indicator() {
        return indicator;
    }

    @Override
    public View focusSearch(View focused, int direction) {
        int i = focused == buttons[LEFT] ? LEFT : focused == buttons[RIGHT] ? RIGHT : -1;
        if (i < 0) return super.focusSearch(focused, direction);
        switch (direction) {
            case FOCUS_LEFT:
                return buttons[LEFT];
            case FOCUS_RIGHT:
                return buttons[RIGHT];
            case FOCUS_UP:
                return ((HomeActivity) getContext()).focusFromDock(i, focused);
            default:
                return focused;
        }
    }

    /** A flat key: a line icon (or an app icon) that lights up under the finger or the trackpad. */
    public static final class Button extends View {
        String glyph;
        String action;
        Bitmap icon;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private int tint = Ui.TEXT;
        private int active = Look.dot();
        private boolean onWallpaper;
        private boolean disc;
        private String label;
        private float size = 46;

        public Button(Context context, String glyph) {
            super(context);
            this.glyph = glyph;
            setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
            setClickable(true);
        }

        /** For keys that sit straight on the wallpaper: larger, with a shadow instead of a bar. */
        Button wallpaper() {
            onWallpaper = true;
            size = 58;
            return this;
        }

        /** Whether what it shows is a mark of its own and not the icon of the app it opens. */
        boolean marked() {
            return icon == null;
        }

        /**
         * Where an app sets off from: the icon it shows, or for a mark the square an icon would
         * have round it.
         */
        void art(Rect out) {
            int side = Math.round(Ui.uf(size) * (icon != null ? 1.15f : 1.5f));
            out.set((getWidth() - side) / 2, (getHeight() - side) / 2, (getWidth() + side) / 2, (getHeight() + side) / 2);
        }

        /** A picture of what it shows, as large as {@link #art}. */
        Bitmap snapshot() {
            Rect r = new Rect();
            art(r);
            Bitmap b = Bitmap.createBitmap(Math.max(1, r.width()), Math.max(1, r.height()), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.translate(-r.left, -r.top);
            drawArt(c, getWidth(), getHeight() / 2f, false);
            return b;
        }

        /** What it shows has left with the app it opens; back, it grows into its place again. */
        void away(boolean gone) {
            if (gone) here.jump(false);
            else here.set(true);
        }

        /** Colours for use on a light or dark bar. */
        public Button colors(int tint, int active) {
            this.tint = tint;
            this.active = active;
            onWallpaper = false;
            size = 46;
            return this;
        }

        private final Motion.Level press = Motion.Level.press(this);
        private final Motion.Level glow = Motion.Level.state(this);
        private final Motion.Level here = Motion.Level.state(this);

        public Button size(float units) {
            size = units;
            return this;
        }

        /** Small caption under the icon, as in the BB10 action bar. */
        public Button label(String text) {
            label = text;
            return this;
        }

        /** Draws the icon white on a filled accent disc: the bar's main action. */
        public Button disc() {
            disc = true;
            return this;
        }

        public void setGlyph(String g) {
            glyph = g;
            invalidate();
        }

        private final Stray stray = new Stray(getContext());

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            return stray.gone(e, super::onTouchEvent) || super.onTouchEvent(e);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            press.set(isPressed());
            // On the wallpaper the plate is for the trackpad; under a finger the icon gives.
            glow.set(lit());
            invalidate();
        }

        private boolean lit() {
            return isFocused() || isSelected() || (isPressed() && !onWallpaper);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            press.jump(isPressed());
            glow.jump(lit());
            here.jump(true);
        }

        @Override
        protected void onDraw(Canvas c) {
            float lit = Math.max(0f, Math.min(1f, glow.get()));
            boolean on = lit > 0.5f;
            int w = getWidth();
            int h = getHeight();
            float textH = label != null ? Ui.uf(22) : 0;
            float cy = (h - textH) / 2f;
            paint.setStyle(Paint.Style.FILL);
            if (!onWallpaper && lit > 0f && !disc) {
                paint.setColor(Ui.withAlpha(active, 0.30f * lit));
                c.drawRect(0, 0, w, h, paint);
                paint.setColor(Ui.withAlpha(active, lit));
                c.drawRect(0, 0, w, Ui.u(5), paint);
            }
            // The icon gives under the finger.
            // On the wallpaper there is no highlight: with the trackpad on it the icon grows.
            float back = here.get();
            float sink = (1f - 0.1f * press.get()) * (onWallpaper ? 1f + 0.26f * glow.get() : 1f) * (0.7f + 0.3f * back);
            if (back > 0f) {
                int saved = back < 1f ? c.saveLayerAlpha(0, 0, w, h, Math.round(255 * back)) : c.save();
                c.scale(sink, sink, w / 2f, cy);
                drawArt(c, w, cy, on);
                c.restoreToCount(saved);
            }
            if (label != null) {
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(Ui.regular);
                paint.setTextSize(Ui.uf(17));
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setColor(tint);
                c.drawText(label, w / 2f, h - Ui.uf(9), paint);
                paint.setTextAlign(Paint.Align.LEFT);
            }
        }

        private void drawArt(Canvas c, int w, float cy, boolean on) {
            float s = Ui.uf(size);
            paint.setStyle(Paint.Style.FILL);
            if (icon != null) {
                float is = s * 1.15f;
                rect.set(w / 2f - is / 2, cy - is / 2, w / 2f + is / 2, cy + is / 2);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, null, rect, paint);
            } else if (glyph != null) {
                if (disc) {
                    paint.setColor(on ? Ui.blend(Look.fill(), 0xFF000000, 0.25f) : Look.fill());
                    c.drawCircle(w / 2f, cy, s * 0.72f, paint);
                    Look.rimOnHome(c, w / 2f, cy, s * 0.72f, paint, 1f);
                    paint.setColor(Look.ink());
                    float g = s * 0.78f;
                    Glyph.draw(c, glyph, w / 2f - g / 2, cy - g / 2, g, paint, 2.0f, scratch);
                } else {
                    float line = onWallpaper ? 1.7f : 1.8f;
                    if (onWallpaper) {
                        Shade.glyph(c, glyph, w / 2f - s / 2, cy - s / 2 + Ui.uf(1.5f), s, line, Ui.uf(5), 0xB0000000);
                    }
                    paint.setColor(tint);
                    Glyph.draw(c, glyph, w / 2f - s / 2, cy - s / 2, s, paint, line, scratch);
                }
            }
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)
                    && !event.isCanceled()) {
                performClick();
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }
    }
}
