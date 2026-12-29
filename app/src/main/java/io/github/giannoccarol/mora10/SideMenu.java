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
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The context menu that comes in from the right edge, as on BB10: a column of actions for the
 * thing that was held. It is a floating panel; each action carries its icon on a small key.
 */
public final class SideMenu extends FrameLayout {
    public static final class Action {
        final String glyph;
        final CharSequence label;
        final Runnable run;
        boolean danger;
        /** A picture of its own instead of the line icon: a place inside an app has one. */
        Bitmap icon;
        /** A line under it: what follows is of another kind. */
        boolean last;

        public Action(String glyph, CharSequence label, Runnable run) {
            this.glyph = glyph;
            this.label = label;
            this.run = run;
        }

        public Action danger() {
            danger = true;
            return this;
        }

        public Action icon(Bitmap picture) {
            icon = picture;
            return this;
        }

        /** The same action, with something done just before it. */
        Action before(Runnable first) {
            Action a = new Action(glyph, label, () -> {
                first.run();
                run.run();
            });
            a.danger = danger;
            a.icon = icon;
            a.last = last;
            return a;
        }

        public Action last() {
            last = true;
            return this;
        }
    }

    private static SideMenu current;

    /** How far what is behind a panel from the side steps aside for it, in parts of the width. */
    public static final float ASIDE = 0.15f;

    private final LinearLayout panel;
    private final ViewGroup root;
    private final Motion.Slide slide = new Motion.Slide(this::place);
    private final View restoreFocus;
    private final SwipeAway swipe;
    private final ColorDrawable scrim;
    private final int travel;
    private boolean closing;

    public static SideMenu current() {
        return current;
    }

    public static SideMenu show(ViewGroup root, CharSequence title, List<Action> actions) {
        if (current != null) current.dismiss();
        SideMenu m = new SideMenu(root, title, actions);
        root.addView(m, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        current = m;
        m.enter();
        return m;
    }

    private SideMenu(ViewGroup root, CharSequence title, List<Action> actions) {
        super(root.getContext());
        final Context c = getContext();
        this.root = root;
        restoreFocus = root.findFocus();
        final Look look = Look.get(c);
        scrim = new ColorDrawable(look.scrim);
        setBackground(scrim);
        setOnClickListener(v -> dismiss());
        setFocusable(false);
        // Wide enough for its longest action, within the screen: the words are longer in some languages.
        TextPaint words = new TextPaint();
        words.setTypeface(Ui.regular);
        words.setTextSize(Ui.uf(27));
        float longest = 0f;
        for (Action a : actions) longest = Math.max(longest, words.measureText(a.label.toString()));
        int width = Math.max(Ui.u(372), Math.round(longest) + Ui.u(116));
        width = Math.min(width, Math.round(Ui.screenW * 0.84f));
        travel = width + Ui.u(20);

        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(look.sheet());
        panel.setElevation(Ui.uf(20));
        panel.setClickable(true);
        // Taking touches would make it take the focus too, and the arrows would never reach the actions.
        panel.setFocusable(false);
        Ui.pad(panel, 0, 10, 0, 6);
        if (title != null && title.length() > 0) {
            TextView t = Ui.line(c, 30, look.text, Ui.light);
            t.setText(title);
            Ui.pad(t, 28, 16, 24, 10);
            panel.addView(t, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        LinearLayout rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (final Action a : actions) {
            Row r = new Row(c, a, look);
            r.setOnClickListener(v -> {
                dismiss();
                a.run.run();
            });
            rows.addView(r, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(76)));
            if (a.last) {
                View line = new View(c);
                line.setBackgroundColor(look.line);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,
                        Math.max(1, Ui.u(1.5f)));
                llp.setMargins(Ui.u(22), Ui.u(6), Ui.u(22), Ui.u(6));
                rows.addView(line, llp);
            }
        }
        ScrollView sv = new ScrollView(c);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(OVER_SCROLL_NEVER);
        sv.addView(rows);
        panel.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        // As tall as its actions need, never taller than the screen; anchored to the right edge.
        LayoutParams lp = new LayoutParams(width, LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.CENTER_VERTICAL);
        lp.setMargins(0, Ui.u(14), Ui.u(14), Ui.u(14));
        addView(panel, lp);

        swipe = new SwipeAway(c, SwipeAway.TO_RIGHT, new SwipeAway.Panel() {
            @Override
            public void onDrag(float distance) {
                slide.hold(Math.max(0f, 1f - distance / travel));
            }

            @Override
            public float extent() {
                return Math.max(1, panel.getWidth());
            }

            @Override
            public void onRelease(boolean dismiss, float speed) {
                if (dismiss) dismiss(speed);
                else slide.letGo(true, speed, travel, null);
            }
        });
    }

    /** The panel, the veil and what is behind, with the menu this far in. */
    private void place(float in) {
        panel.setTranslationX(Motion.px(travel * (1f - in)));
        scrim.setAlpha(Math.round(255 * in));
        if (root instanceof HomeRoot && (current == this || current == null)) ((HomeRoot) root).stepAside(in);
    }

    private void enter() {
        swipe.feel(this);
        slide.hold(0f);
        slide.open();
        post(() -> {
            ArrayList<View> f = new ArrayList<>();
            panel.addFocusables(f, FOCUS_DOWN);
            if (!f.isEmpty() && !isInTouchMode()) f.get(0).requestFocus();
        });
    }

    public void dismiss() {
        dismiss(0f);
    }

    private void dismiss(float speed) {
        if (closing) return;
        closing = true;
        if (current == this) current = null;
        slide.letGo(false, speed, travel, () -> {
            ViewGroup p = (ViewGroup) getParent();
            if (p != null) p.removeView(this);
            if (restoreFocus != null && restoreFocus.isAttachedToWindow() && !restoreFocus.isInTouchMode()) {
                restoreFocus.requestFocus();
            }
        });
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return swipe.intercept(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean was = swipe.dragging();
        if (swipe.touch(e)) {
            if (!was) {
                // The drag took over: the tap that was building up on the scrim must not fire.
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.onTouchEvent(cancel);
                cancel.recycle();
            }
            return true;
        }
        return super.onTouchEvent(e);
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
        if (!panel.hasFocus() && (code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_UP)) {
            // First trackpad move after a touch: start from the top action.
            ArrayList<View> f = new ArrayList<>();
            panel.addFocusables(f, FOCUS_DOWN);
            if (!f.isEmpty() && event.getAction() == KeyEvent.ACTION_DOWN) f.get(0).requestFocus();
            return true;
        }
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

    /** One action: its icon on a small key, then its name. The whole row lights up when chosen. */
    private static final class Row extends View {
        private final Action action;
        private final Look look;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private final Motion.Level glow = Motion.Level.press(this);

        Row(Context c, Action a, Look look) {
            super(c);
            action = a;
            this.look = look;
            setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
            setClickable(true);
            setContentDescription(a.label);
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(27));
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            glow.set(isFocused() || isPressed());
            invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            glow.jump(isFocused() || isPressed());
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            float lit = Math.max(0f, Math.min(1f, glow.get()));
            paint.setStyle(Paint.Style.FILL);
            if (lit > 0f) {
                rect.set(Ui.uf(Look.LIT_INSET), Ui.uf(4), w - Ui.uf(Look.LIT_INSET), h - Ui.uf(4));
                paint.setColor(Ui.withAlpha(look.accentFill, lit));
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
                look.rim(c, rect, Ui.uf(Look.R_KEY), paint, lit);
            }
            float chip = Ui.uf(50);
            float left = Ui.uf(22);
            float top = (h - chip) / 2f;
            rect.set(left, top, left + chip, top + chip);
            if (action.icon != null) {
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(action.icon, null, rect, paint);
            }
            paint.setColor(Ui.blend(action.danger ? look.dangerTonal : look.key,
                    Ui.blend(look.accentFill, 0xFF000000, 0.16f), lit));
            if (action.icon == null) c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
            int ink = Ui.blend(action.danger ? look.danger : look.text, look.onAccent, lit);
            paint.setColor(ink);
            if (action.icon == null && action.glyph != null) {
                float g = Ui.uf(28);
                Glyph.draw(c, action.glyph, left + (chip - g) / 2f, top + (chip - g) / 2f, g, paint, 1.9f, scratch);
            }
            tp.setColor(ink);
            float x = left + chip + Ui.uf(18);
            tp.setTextSize(Ui.uf(27));
            c.drawText(Ui.fit(action.label.toString(), tp, w - x - Ui.uf(24), 0.8f), x, h / 2f + Ui.uf(9), tp);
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
