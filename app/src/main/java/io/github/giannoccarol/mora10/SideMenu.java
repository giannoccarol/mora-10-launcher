/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The context menu that slides in from the right edge, as on BB10: a column of actions for the
 * thing that was long-pressed.
 */
public final class SideMenu extends FrameLayout {
    public static final class Action {
        final String glyph;
        final CharSequence label;
        final Runnable run;
        boolean danger;

        public Action(String glyph, CharSequence label, Runnable run) {
            this.glyph = glyph;
            this.label = label;
            this.run = run;
        }

        public Action danger() {
            danger = true;
            return this;
        }
    }

    private static SideMenu current;

    private final LinearLayout panel;
    private final View restoreFocus;
    private final SwipeAway swipe;
    private boolean closing;

    public static SideMenu current() {
        return current;
    }

    public static SideMenu show(ViewGroup root, CharSequence title, List<Action> actions) {
        if (current != null) current.dismiss();
        SideMenu m = new SideMenu(root.getContext(), title, actions, root.findFocus());
        root.addView(m, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        current = m;
        m.enter();
        return m;
    }

    private SideMenu(Context c, CharSequence title, List<Action> actions, View restoreFocus) {
        super(c);
        this.restoreFocus = restoreFocus;
        setBackgroundColor(0x8C000000);
        setOnClickListener(v -> dismiss());
        setFocusable(false);
        swipe = new SwipeAway(c, SwipeAway.TO_RIGHT, new SwipeAway.Panel() {
            @Override
            public void onDrag(float distance) {
                panel.animate().cancel();
                panel.setTranslationX(distance);
                getBackground().setAlpha(Math.round(255 * Math.max(0f, 1f - distance / extent())));
            }

            @Override
            public float extent() {
                return Math.max(1, panel.getWidth());
            }

            @Override
            public void onRelease(boolean dismiss) {
                if (dismiss) {
                    dismiss();
                } else {
                    getBackground().setAlpha(255);
                    panel.animate().translationX(0).setDuration(140).start();
                }
            }
        });

        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Ui.PANEL);
        panel.setClickable(true);
        if (title != null && title.length() > 0) {
            TextView t = Ui.line(c, 23, Ui.TEXT_DIM, Ui.regular);
            t.setText(title);
            Ui.pad(t, 22, 18, 22, 14);
            panel.addView(t, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            View line = new View(c);
            line.setBackgroundColor(Ui.LINE);
            panel.addView(line, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Ui.u(1.5f))));
        }
        LinearLayout rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (final Action a : actions) {
            Row r = new Row(c, a);
            r.setOnClickListener(v -> {
                dismiss();
                a.run.run();
            });
            rows.addView(r, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(76)));
        }
        ScrollView sv = new ScrollView(c);
        sv.setFocusable(false);
        sv.addView(rows);
        panel.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        LayoutParams lp = new LayoutParams(Ui.u(330), LayoutParams.MATCH_PARENT, Gravity.END);
        addView(panel, lp);
    }

    private void enter() {
        setAlpha(0f);
        animate().alpha(1f).setDuration(140).start();
        panel.setTranslationX(Ui.u(330));
        panel.animate().translationX(0).setDuration(200).setInterpolator(new DecelerateInterpolator(2f)).start();
        post(() -> {
            ArrayList<View> f = new ArrayList<>();
            panel.addFocusables(f, FOCUS_DOWN);
            if (!f.isEmpty()) f.get(0).requestFocus();
        });
    }

    public void dismiss() {
        if (closing) return;
        closing = true;
        if (current == this) current = null;
        panel.animate().translationX(Ui.u(330)).setDuration(160).start();
        animate().alpha(0f).setDuration(160).withEndAction(() -> {
            ViewGroup p = (ViewGroup) getParent();
            if (p != null) p.removeView(this);
            if (restoreFocus != null && restoreFocus.isAttachedToWindow()) restoreFocus.requestFocus();
        }).start();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return swipe.intercept(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean was = swipe.dragging();
        if (swipe.touch(e)) {
            if (!was) cancelOwnTouch(e);
            return true;
        }
        return super.onTouchEvent(e);
    }

    /** The drag took over: the tap that was building up on this view must not fire. */
    private void cancelOwnTouch(MotionEvent e) {
        MotionEvent cancel = MotionEvent.obtain(e);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.onTouchEvent(cancel);
        cancel.recycle();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_ESCAPE
                || code == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (event.getAction() == KeyEvent.ACTION_UP) dismiss();
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT) return true;
        return super.dispatchKeyEvent(event);
    }

    @Override
    public View focusSearch(View focused, int direction) {
        // Focus stays inside the menu while it is open.
        View next = super.focusSearch(focused, direction);
        for (View v = next; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (v == panel) return next;
        }
        return focused;
    }

    private static final class Row extends View {
        private final Action action;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();

        Row(Context c, Action a) {
            super(c);
            action = a;
            setFocusable(true);
            setClickable(true);
            setContentDescription(a.label);
            paint.setTypeface(Ui.regular);
            paint.setTextSize(Ui.uf(26));
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            boolean active = isFocused() || isPressed();
            paint.setStyle(Paint.Style.FILL);
            if (active) {
                paint.setColor(Ui.ACCENT);
                c.drawRect(0, 0, getWidth(), getHeight(), paint);
            }
            int color = active ? 0xFFFFFFFF : action.danger ? 0xFFFF6B5E : Ui.TEXT;
            paint.setColor(color);
            float s = Ui.uf(34);
            float left = Ui.uf(22);
            if (action.glyph != null) {
                Glyph.draw(c, action.glyph, left, (getHeight() - s) / 2f, s, paint, 1.8f, scratch);
            }
            paint.setStyle(Paint.Style.FILL);
            String label = android.text.TextUtils.ellipsize(action.label, new android.text.TextPaint(paint),
                    getWidth() - left - s - Ui.uf(34), android.text.TextUtils.TruncateAt.END).toString();
            c.drawText(label, left + s + Ui.uf(18), getHeight() / 2f + Ui.uf(9), paint);
            paint.setColor(Ui.LINE);
            c.drawRect(0, getHeight() - 1, getWidth(), getHeight(), paint);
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
