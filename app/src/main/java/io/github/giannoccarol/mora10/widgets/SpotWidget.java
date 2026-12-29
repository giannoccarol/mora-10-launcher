/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Locale;

/**
 * A widget with several things to touch. Each is a {@link Spot}: where it is, what it is called
 * and what it does. They are reached with the finger, with the arrows and Enter once the focus is
 * in the widget, and one by one by who has the screen read out.
 *
 * <p>What is shown is worked out in {@link #place}, which runs only after {@link #change}; drawing
 * again, as for a key that lights up, asks nobody for anything.
 */
abstract class SpotWidget extends MoraWidget {
    static final class Spot {
        final RectF at = new RectF();
        int id;
        String name;
        Runnable run;
        /** For something that is on or off: which of the two; null for a plain key. */
        Boolean on;
        /** For something with a length: called along it, 0 to 1, and with true when the finger leaves. */
        Slide slide;
        /** The same, a step back or on: for the arrows. */
        java.util.function.IntConsumer step;
    }

    interface Slide {
        void to(float part, boolean done);
    }

    protected final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    protected final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    protected final Path scratch = new Path();
    protected final RectF rect = new RectF();
    private final ArrayList<Spot> spots = new ArrayList<>();
    private final Motion.Level press = Motion.Level.press(this);
    private final int slop;
    private boolean dirty = true;
    /** The spot under the finger, or the last that was; -1 for none. */
    private int touched = -1;
    private boolean byTouch;
    private int lit = -1;
    /** The spot the arrows are on. */
    private int cursor = -1;
    private boolean sliding;
    private float downX;
    private float downY;

    SpotWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        slop = ViewConfiguration.get(home).getScaledTouchSlop();
        setClickable(true);
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    /** Works out what is shown in a widget this large, and says what can be touched ({@link #spot}). */
    protected abstract void place(int w, int h);

    protected abstract void paint(Canvas c, int w, int h);

    /** What is shown is no longer true. */
    protected final void change() {
        dirty = true;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        dirty = true;
    }

    @Override
    protected final void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (dirty) {
            dirty = false;
            spots.clear();
            place(w, h);
            if (cursor >= spots.size()) cursor = spots.size() - 1;
        }
        paint(c, w, h);
        if (cursor >= 0 && isFocused() && !isInTouchMode()) {
            // Where the arrows are: a thin frame round it.
            RectF at = spots.get(cursor).at;
            float out = Ui.uf(4);
            rect.set(at.left - out, at.top - out, at.right + out, at.bottom + out);
            float r = Math.min(Ui.uf(Look.R_KEY) + out, Math.min(rect.width(), rect.height()) / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(3));
            paint.setColor(look.text);
            c.drawRoundRect(rect, r, r, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    protected final Spot spot(int id, String name, float l, float t, float r, float b, Runnable run) {
        Spot s = new Spot();
        s.id = id;
        s.name = name;
        s.at.set(l, t, r, b);
        s.run = run;
        spots.add(s);
        return s;
    }

    /** How much a spot is pressed, 0 to 1. */
    protected final float pressed(int id) {
        return lit == id ? press.get() : 0f;
    }

    // ---- what the widgets draw with ------------------------------------------------------------

    /** Where the words of a line stand, for a line that begins there, is that tall, and in that size. */
    protected static float base(float top, float line, float size) {
        return top + line / 2f + size * 0.35f;
    }

    protected final void face(Typeface face, float size, int colour) {
        tp.setTypeface(face);
        tp.setTextSize(size);
        tp.setColor(colour);
        tp.setLetterSpacing(0f);
    }

    /** A line of words cut to its room, with the paint as {@link #face} left it. */
    protected final String cut(String s, float room) {
        return TextUtils.ellipsize(s, tp, Math.max(1f, room), TextUtils.TruncateAt.END).toString();
    }

    /** The first of these that fits the room; else the last, a little smaller and then cut. */
    protected final String pick(float room, String... lines) {
        for (String line : lines) if (tp.measureText(line) <= room) return line;
        return Ui.fit(lines[lines.length - 1], tp, room, 0.82f);
    }

    protected final void icon(Canvas c, String glyph, float cx, float cy, float side, int colour) {
        paint.setColor(colour);
        Glyph.draw(c, glyph, cx - side / 2f, cy - side / 2f, side, paint, 1.9f, scratch);
        paint.setStyle(Paint.Style.FILL);
    }

    /** One of the keys: square with soft corners and grey, or round and filled with the accent. */
    protected final void key(Canvas c, int id, String glyph, float cx, float cy, float side, float icon, boolean main) {
        float on = pressed(id);
        paint.setStyle(Paint.Style.FILL);
        if (main) {
            paint.setColor(on == 0f ? look.accentFill : Ui.blend(look.accentFill, look.onAccent, 0.16f * on));
            c.drawCircle(cx, cy, side / 2f, paint);
            look.rim(c, cx, cy, side / 2f, paint);
        } else {
            float r = Ui.uf(Look.R_KEY);
            paint.setColor(on == 0f ? look.key : Ui.blend(look.key, look.tonal, on));
            c.drawRoundRect(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f, r, r, paint);
        }
        icon(c, glyph, cx, cy, icon, main ? look.onAccent : look.text);
    }

    /** Round grains of one size and colour, all at once. */
    protected final void grains(Canvas c, float[] at, int count, float size, int colour) {
        if (count == 0) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(size);
        paint.setColor(colour);
        c.drawPoints(at, 0, count * 2, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** An hour as the phone writes it, the figures apart from the "AM" or "PM" there may be. */
    protected static String[] clock(Context c, long at) {
        Locale l = Locale.getDefault();
        if (DateFormat.is24HourFormat(c)) {
            return new String[] {DateFormat.format(DateFormat.getBestDateTimePattern(l, "Hm"), at).toString(), ""};
        }
        String p = DateFormat.getBestDateTimePattern(l, "hm").replaceAll("[ab\\u00A0\\u202F ]+", "");
        return new String[] {DateFormat.format(p, at).toString(), DateFormat.format("a", at).toString()};
    }

    protected static String lower(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toLowerCase(Locale.getDefault()) + s.substring(1);
    }

    protected static String upper(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
    }

    // ---- the finger ----------------------------------------------------------------------------

    /** The spot at a point, or the nearest within a finger's width of it. */
    private int find(float x, float y) {
        int best = -1;
        float least = Ui.uf(14);
        for (int i = 0; i < spots.size(); i++) {
            RectF r = spots.get(i).at;
            float dx = Math.max(0f, Math.max(r.left - x, x - r.right));
            float dy = Math.max(0f, Math.max(r.top - y, y - r.bottom));
            float far = (float) Math.hypot(dx, dy);
            // Two that overlap, as the drupelets do: the one whose middle is nearer.
            if (far == 0f) far = -1f / (1f + (float) Math.hypot(r.centerX() - x, r.centerY() - y));
            if (far < least) {
                least = far;
                best = i;
            }
        }
        return best;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                byTouch = true;
                touched = find(downX, downY);
                lit = touched < 0 ? -1 : spots.get(touched).id;
                sliding = false;
                // Along something with a length the finger moves it, and not the pages.
                if (slides()) getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (!slides()) break;
                if (!sliding) {
                    float dx = Math.abs(e.getX() - downX);
                    float dy = Math.abs(e.getY() - downY);
                    if (dy > slop && dy > dx) {
                        getParent().requestDisallowInterceptTouchEvent(false);
                        touched = -1;
                    } else if (dx > slop) {
                        sliding = true;
                    }
                }
                if (sliding) slide(e.getX(), false);
                break;
            case MotionEvent.ACTION_UP:
                if (slides()) {
                    slide(e.getX(), true);
                    touched = -1;
                    sliding = false;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                touched = -1;
                sliding = false;
                break;
            default:
                break;
        }
        return super.onTouchEvent(e);
    }

    private boolean slides() {
        return touched >= 0 && touched < spots.size() && spots.get(touched).slide != null;
    }

    private void slide(float x, boolean done) {
        Spot s = spots.get(touched);
        s.slide.to(Math.max(0f, Math.min(1f, (x - s.at.left) / Math.max(1f, s.at.width()))), done);
    }

    @Override
    public void setPressed(boolean on) {
        super.setPressed(on);
        if (press == null) return;
        if (on && !byTouch) lit = cursor >= 0 && cursor < spots.size() ? spots.get(cursor).id : -1;
        press.set(on && lit >= 0);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        int i = byTouch ? touched : cursor;
        byTouch = false;
        touched = -1;
        if (i < 0 || i >= spots.size()) return false;
        Spot s = spots.get(i);
        if (s.run != null) s.run.run();
        return true;
    }

    // ---- the keys ------------------------------------------------------------------------------

    @Override
    protected void onFocusChanged(boolean gained, int direction, Rect from) {
        super.onFocusChanged(gained, direction, from);
        if (gained && cursor < 0 && !spots.isEmpty()) cursor = 0;
        invalidate();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        int dx = code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 0;
        int dy = code == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 0;
        byTouch = false;
        if ((dx == 0 && dy == 0) || cursor < 0 || cursor >= spots.size()) return super.onKeyDown(code, e);
        Spot now = spots.get(cursor);
        if (dx != 0 && now.step != null) {
            now.step.accept(dx);
            return true;
        }
        int best = -1;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < spots.size(); i++) {
            RectF r = spots.get(i).at;
            float along = (r.centerX() - now.at.centerX()) * dx + (r.centerY() - now.at.centerY()) * dy;
            float aside = dx != 0 ? gap(r.top, r.bottom, now.at.top, now.at.bottom) : gap(r.left, r.right, now.at.left, now.at.right);
            if (i == cursor || along < Ui.uf(8)) continue;
            float far = along + 3 * aside;
            if (far >= least) continue;
            least = far;
            best = i;
        }
        // Past the last one the focus goes on to the next widget.
        if (best < 0) return super.onKeyDown(code, e);
        cursor = best;
        invalidate();
        return true;
    }

    /** How far two stretches are from standing in line: 0 when they share a good part of the shorter. */
    private static float gap(float a1, float a2, float b1, float b2) {
        return Math.max(0f, 0.4f * Math.min(a2 - a1, b2 - b1) - Math.min(a2, b2) + Math.max(a1, b1));
    }

    // ---- read out ------------------------------------------------------------------------------

    private AccessibilityNodeProvider nodes;
    private int spoken = -1;
    private int hovered = -1;

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        if (nodes == null) nodes = new Nodes();
        return nodes;
    }

    @Override
    public boolean dispatchHoverEvent(MotionEvent e) {
        AccessibilityManager am = (AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null || !am.isTouchExplorationEnabled()) return super.dispatchHoverEvent(e);
        int at = e.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT ? -1 : find(e.getX(), e.getY());
        if (at != hovered) {
            int before = hovered;
            hovered = at;
            tell(at, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER);
            tell(before, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT);
        }
        return true;
    }

    private void tell(int i, int type) {
        AccessibilityManager am = (AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (i < 0 || i >= spots.size() || am == null || !am.isEnabled() || getParent() == null) return;
        AccessibilityEvent e = AccessibilityEvent.obtain(type);
        e.setPackageName(getContext().getPackageName());
        e.setClassName("android.widget.Button");
        e.setContentDescription(spots.get(i).name);
        e.setSource(this, i);
        getParent().requestSendAccessibilityEvent(this, e);
    }

    private final class Nodes extends AccessibilityNodeProvider {
        @Override
        public AccessibilityNodeInfo createAccessibilityNodeInfo(int id) {
            if (id == HOST_VIEW_ID) {
                AccessibilityNodeInfo all = AccessibilityNodeInfo.obtain(SpotWidget.this);
                onInitializeAccessibilityNodeInfo(all);
                for (int i = 0; i < spots.size(); i++) all.addChild(SpotWidget.this, i);
                return all;
            }
            if (id < 0 || id >= spots.size()) return null;
            Spot s = spots.get(id);
            AccessibilityNodeInfo n = AccessibilityNodeInfo.obtain(SpotWidget.this, id);
            n.setPackageName(getContext().getPackageName());
            n.setClassName(s.slide != null ? "android.widget.SeekBar" : "android.widget.Button");
            n.setParent(SpotWidget.this);
            n.setContentDescription(s.name);
            n.setEnabled(true);
            n.setVisibleToUser(isShown());
            if (s.on != null) {
                n.setCheckable(true);
                n.setChecked(s.on);
            }
            int[] at = new int[2];
            getLocationOnScreen(at);
            Rect r = new Rect(Math.round(s.at.left), Math.round(s.at.top), Math.round(s.at.right), Math.round(s.at.bottom));
            r.offset(at[0], at[1]);
            n.setBoundsInScreen(r);
            if (s.run != null) {
                n.setClickable(true);
                n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
            }
            if (s.step != null) {
                n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
                n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
            }
            n.setAccessibilityFocused(spoken == id);
            n.addAction(spoken == id ? AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                    : AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS);
            return n;
        }

        @Override
        public boolean performAction(int id, int action, Bundle args) {
            if (id == HOST_VIEW_ID) return performAccessibilityAction(action, args);
            if (id < 0 || id >= spots.size()) return false;
            Spot s = spots.get(id);
            switch (action) {
                case AccessibilityNodeInfo.ACTION_CLICK:
                    if (s.run == null) return false;
                    s.run.run();
                    tell(id, AccessibilityEvent.TYPE_VIEW_CLICKED);
                    return true;
                case AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:
                case AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD:
                    if (s.step == null) return false;
                    s.step.accept(action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1);
                    return true;
                case AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS:
                    if (spoken == id) return false;
                    spoken = id;
                    invalidate();
                    tell(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
                    return true;
                case AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS:
                    if (spoken != id) return false;
                    spoken = -1;
                    invalidate();
                    tell(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);
                    return true;
                default:
                    return false;
            }
        }
    }
}
