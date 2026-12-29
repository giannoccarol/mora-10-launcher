/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.apps.AppInfo;

/**
 * The key shortcuts as the keyboard they belong to: three rows of keys, each with its letter and
 * what it opens. A key that has a shortcut is lit; touching one, or moving to it with the trackpad
 * and pressing, asks what it should do.
 */
final class KeysView extends View {
    interface Listener {
        void onKey(char letter);
    }

    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private final Look look;
    private final Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private final Rect src = new Rect();
    private final String[] actions = new String[26];
    private int cursorRow;
    private int cursorCol;
    private char pressed;

    KeysView(Context c, Look look, Listener listener) {
        super(c);
        this.look = look;
        this.listener = listener;
        setFocusable(true);
        // It shows the focus itself: none of Android's own grey rectangle over it.
        setDefaultFocusHighlightEnabled(false);
        reload();
    }

    /** Reads the shortcuts again, after one was changed. */
    void reload() {
        StringBuilder said = new StringBuilder();
        for (char ch = 'a'; ch <= 'z'; ch++) {
            actions[ch - 'a'] = Shortcuts.forKey(getContext(), ch);
            if (actions[ch - 'a'] != null) {
                if (said.length() > 0) said.append(", ");
                said.append(Character.toUpperCase(ch)).append(' ').append(Shortcuts.describe(getContext(), actions[ch - 'a']));
            }
        }
        setContentDescription(said);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = getDefaultSize(0, widthSpec);
        setMeasuredDimension(w, Math.round(3 * keyHeight(w) + 2 * gap()));
    }

    private float gap() {
        return Ui.uf(7);
    }

    private float keyWidth(float w) {
        return (w - 9 * gap()) / 10f;
    }

    private float keyHeight(float w) {
        return Math.min(Ui.uf(96), keyWidth(w) * 1.42f);
    }

    /** Where key {@code col} of row {@code row} is drawn. */
    private void place(int row, int col, RectF out) {
        float w = getWidth();
        float kw = keyWidth(w);
        float kh = keyHeight(w);
        float indent = (w - ROWS[row].length() * kw - (ROWS[row].length() - 1) * gap()) / 2f;
        float x = indent + col * (kw + gap());
        float y = row * (kh + gap());
        out.set(x, y, x + kw, y + kh);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        boolean focus = isFocused() && !isInTouchMode();
        for (int r = 0; r < ROWS.length; r++) {
            for (int i = 0; i < ROWS[r].length(); i++) {
                char letter = ROWS[r].charAt(i);
                String action = actions[letter - 'a'];
                boolean active = letter == pressed || (focus && r == cursorRow && i == cursorCol);
                place(r, i, rect);
                float radius = rect.width() * 0.3f;
                paint.setStyle(Paint.Style.FILL);
                // A key is a cap with a face set a little high, as in the launcher's icon.
                int cap = active ? Ui.blend(look.accentFill, 0xFF000000, 0.22f)
                        : action != null ? Ui.blend(look.tonal, look.tonalText, look.dark ? 0.1f : 0.22f)
                        : Ui.blend(look.key, look.text, 0.1f);
                int face = active ? look.accentFill : action != null ? look.tonal : look.key;
                paint.setColor(cap);
                c.drawRoundRect(rect, radius, radius, paint);
                float lip = Math.max(Ui.uf(3), rect.height() * 0.06f);
                float l = rect.left;
                float t = rect.top;
                float kw = rect.width();
                float kh = rect.height() - lip;
                rect.set(l, t, l + kw, t + kh);
                paint.setColor(face);
                c.drawRoundRect(rect, radius, radius, paint);
                if (active) look.rim(c, rect, radius, paint, 1f);

                int ink = active ? look.onAccent : action != null ? look.tonalText : look.textDim;
                paint.setColor(ink);
                paint.setTypeface(Ui.semibold);
                paint.setTextAlign(Paint.Align.CENTER);
                if (action == null) {
                    paint.setTextSize(Math.min(Ui.uf(30), kw * 0.52f));
                    c.drawText(String.valueOf(Character.toUpperCase(letter)), l + kw / 2f,
                            t + kh / 2f + paint.getTextSize() * 0.34f, paint);
                } else {
                    paint.setTextSize(Math.min(Ui.uf(21), kw * 0.36f));
                    c.drawText(String.valueOf(Character.toUpperCase(letter)), l + kw / 2f,
                            t + kh * 0.14f + paint.getTextSize() * 0.8f, paint);
                    float g = Math.min(kw * 0.58f, kh * 0.4f);
                    float gx = l + (kw - g) / 2f;
                    float gy = t + kh * 0.47f;
                    Bitmap icon = null;
                    if (action.startsWith("app:")) {
                        AppInfo app = App.get().apps().get(action.substring(4));
                        if (app != null) icon = app.icon;
                    }
                    if (icon != null) {
                        src.set(0, 0, icon.getWidth(), icon.getHeight());
                        float s = g * 1.12f;
                        rect.set(l + (kw - s) / 2f, gy - (s - g) / 2f, l + (kw + s) / 2f, gy + s - (s - g) / 2f);
                        paint.setColor(0xFFFFFFFF);
                        c.drawBitmap(icon, src, rect, paint);
                    } else {
                        Glyph.draw(c, Shortcuts.glyph(action), gx, gy, g, paint, 2.1f, scratch);
                    }
                }
                paint.setTextAlign(Paint.Align.LEFT);
            }
        }
    }

    private char keyAt(float x, float y) {
        for (int r = 0; r < ROWS.length; r++) {
            for (int i = 0; i < ROWS[r].length(); i++) {
                place(r, i, rect);
                rect.inset(-gap() / 2f, -gap() / 2f);
                if (rect.contains(x, y)) return ROWS[r].charAt(i);
            }
        }
        return 0;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = keyAt(e.getX(), e.getY());
                invalidate();
                return pressed != 0;
            case MotionEvent.ACTION_MOVE:
                if (pressed != 0 && keyAt(e.getX(), e.getY()) != pressed) {
                    pressed = 0;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP: {
                char k = pressed;
                pressed = 0;
                invalidate();
                if (k != 0) {
                    Haptics.tap(this);
                    listener.onKey(k);
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                pressed = 0;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (cursorCol > 0) {
                    cursorCol--;
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (cursorCol < ROWS[cursorRow].length() - 1) {
                    cursorCol++;
                    invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (cursorRow == 0) return super.onKeyDown(keyCode, event);
                cursorRow--;
                cursorCol = Math.min(cursorCol, ROWS[cursorRow].length() - 1);
                invalidate();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (cursorRow == ROWS.length - 1) return super.onKeyDown(keyCode, event);
                cursorRow++;
                cursorCol = Math.min(cursorCol, ROWS[cursorRow].length() - 1);
                invalidate();
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            listener.onKey(ROWS[cursorRow].charAt(cursorCol));
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }
}
