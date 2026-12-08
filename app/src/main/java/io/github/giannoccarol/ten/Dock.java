/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.ten;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;

/** The bar at the bottom of the home: phone, search and camera. */
public final class Dock extends LinearLayout {
    public static final int PHONE = 0;
    public static final int SEARCH = 1;
    public static final int CAMERA = 2;

    public interface Listener {
        void onDockAction(int which, View source);
    }

    private final Button[] buttons = new Button[3];

    public Dock(Context context, Listener listener) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackgroundColor(0xB8000000);
        String[] glyphs = {Glyph.PHONE, Glyph.SEARCH, Glyph.CAMERA};
        int[] names = {R.string.dock_phone, R.string.dock_search, R.string.dock_camera};
        for (int i = 0; i < 3; i++) {
            final int which = i;
            Button b = new Button(context, glyphs[i]);
            b.setContentDescription(context.getString(names[i]));
            b.setOnClickListener(v -> listener.onDockAction(which, v));
            buttons[i] = b;
            addView(b, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
    }

    public View button(int which) {
        return buttons[which];
    }

    @Override
    public View focusSearch(View focused, int direction) {
        int i = focused == buttons[0] ? 0 : focused == buttons[1] ? 1 : focused == buttons[2] ? 2 : -1;
        if (i < 0) return super.focusSearch(focused, direction);
        switch (direction) {
            case FOCUS_LEFT:
                return buttons[Math.max(0, i - 1)];
            case FOCUS_RIGHT:
                return buttons[Math.min(2, i + 1)];
            case FOCUS_UP:
                return ((HomeActivity) getContext()).focusFromDock(i, focused);
            default:
                return focused;
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        Paint p = new Paint();
        p.setColor(0x33FFFFFF);
        canvas.drawRect(0, 0, getWidth(), Math.max(1, Ui.u(1.5f)), p);
    }

    /** A dock key: a line icon that lights up under the finger or the trackpad. */
    public static final class Button extends View {
        private final String glyph;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();

        public Button(Context context, String glyph) {
            super(context);
            this.glyph = glyph;
            setFocusable(true);
            setClickable(true);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            boolean active = isPressed() || isFocused();
            if (active) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Ui.withAlpha(Ui.ACCENT, 0.42f));
                c.drawRect(0, 0, getWidth(), getHeight(), paint);
                paint.setColor(Ui.ACCENT);
                c.drawRect(0, 0, getWidth(), Ui.u(5), paint);
            }
            float s = Ui.uf(46);
            paint.setColor(Ui.TEXT);
            Glyph.draw(c, glyph, (getWidth() - s) / 2f, (getHeight() - s) / 2f, s, paint, 1.8f, scratch);
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                performClick();
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }
    }
}
