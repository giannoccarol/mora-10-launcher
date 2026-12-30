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
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The context menu that comes in from the right edge, as on BB10: a column of actions for the
 * thing that was held. It is a floating panel; each action carries its icon on a small key, and
 * the one under the finger is lit by a drop that runs along with it ({@link DropList}). A finger
 * that is still down from holding something can go on to the menu and take an action as it leaves.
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
    private final DropList rows;
    private final ViewGroup root;
    private final Motion.Slide slide = new Motion.Slide(this::place);
    private final View restoreFocus;
    private final SwipeAway swipe;
    private final ColorDrawable scrim;
    private final int travel;
    private boolean closing;
    // The finger that was down as the menu came in: where it was, and whether the rows know of it.
    private boolean guided;
    private boolean awaited;
    private float guideX;
    private float guideY;

    public static SideMenu current() {
        return current;
    }

    public static SideMenu show(ViewGroup root, CharSequence title, List<Action> actions) {
        if (current != null) current.dismiss();
        SideMenu m = new SideMenu(root, title, actions);
        root.addView(m, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        current = m;
        m.enter();
        if (root instanceof MenuRoot) ((MenuRoot) root).menuCame(m);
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
        rows = new DropList(c, look, 4);
        rows.ground(panel);
        if (title != null && title.length() > 0) {
            TextView t = Ui.line(c, 30, look.text, Ui.light);
            t.setText(title);
            Ui.pad(t, 28, 16, 24, 10);
            // A finger may set off from the name too, and go on to the actions.
            t.setOnTouchListener((v, e) -> {
                float y = e.getY() + v.getTop() - ((View) rows.getParent()).getTop() - rows.getTop();
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) rows.await(e.getX(), y);
                lead(e, e.getX(), y);
                return true;
            });
            panel.addView(t, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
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
        // The finger moves the drop; it scrolls the menu, when that is longer than the screen, at its ends.
        ScrollView sv = new ScrollView(c) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent e) {
                return false;
            }
        };
        rows.scrolledBy(sv);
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

    /**
     * The finger that was down as the menu came in goes on here: it had held something, and is
     * now on its way to an action. In coordinates of the whole screen of the home.
     */
    void guide(MotionEvent e) {
        if (!guided) {
            guided = true;
            guideX = e.getX();
            guideY = e.getY();
        }
        // The first moves may come before the menu has its place.
        if (panel.getWidth() == 0) return;
        // Where the panel will stand, not where it is on its way in.
        float dx = panel.getLeft();
        float dy = panel.getTop() + ((View) rows.getParent()).getTop() + rows.getTop();
        if (!awaited) {
            awaited = true;
            rows.await(guideX - dx, guideY - dy);
        }
        lead(e, e.getX() - dx, e.getY() - dy);
    }

    /** A finger that did not come down on the actions, at this place of theirs. */
    private void lead(MotionEvent e, float x, float y) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL) {
            rows.letGo();
            return;
        }
        rows.follow(x, y);
        if (action == MotionEvent.ACTION_UP) rows.leave();
    }

    /** The panel, the veil and what is behind, with the menu this far in. */
    private void place(float in) {
        panel.setTranslationX(Motion.px(travel * (1f - in)));
        scrim.setAlpha(Math.round(255 * in));
        if (root instanceof MenuRoot && (current == this || current == null)) ((MenuRoot) root).stepAside(in);
    }

    private void enter() {
        swipe.feel(this);
        slide.hold(0f);
        slide.open();
        post(this::focusFirst);
    }

    /** The first action, for who moves with the trackpad or the arrows. */
    private void focusFirst() {
        if (closing || isInTouchMode() || panel.hasFocus()) return;
        ArrayList<View> f = new ArrayList<>();
        panel.addFocusables(f, FOCUS_DOWN);
        if (!f.isEmpty()) f.get(0).requestFocus();
    }

    /**
     * The first arrow after a finger only leaves the touch mode, and Android then gives the focus to
     * the first thing it finds in the window, which is behind the menu.
     */
    private final ViewTreeObserver.OnTouchModeChangeListener touchMode = in -> {
        if (!in) post(this::focusFirst);
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnTouchModeChangeListener(touchMode);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnTouchModeChangeListener(touchMode);
        super.onDetachedFromWindow();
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

    /** One action: its icon on a small key, then its name. */
    private static final class Row extends View implements DropList.Row {
        private final Action action;
        private final Look look;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();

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
        public boolean danger() {
            return action.danger;
        }

        @Override
        protected void onDraw(Canvas c) {
            draw(c, getWidth(), action.danger ? look.dangerTonal : look.key, action.danger ? look.danger : look.text);
        }

        @Override
        public void drawLit(Canvas c, int width, int fill, int ink) {
            draw(c, width, Ui.blend(fill, 0xFF000000, 0.16f), ink);
        }

        private void draw(Canvas c, int w, int key, int ink) {
            int h = getHeight();
            paint.setStyle(Paint.Style.FILL);
            float chip = Ui.uf(50);
            float left = Ui.uf(22);
            float top = (h - chip) / 2f;
            rect.set(left, top, left + chip, top + chip);
            if (action.icon != null) {
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(action.icon, null, rect, paint);
            }
            paint.setColor(key);
            if (action.icon == null) c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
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
