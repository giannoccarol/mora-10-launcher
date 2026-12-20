/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.appwidget.AppWidgetHostView;
import android.content.Context;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Ui;

/**
 * The frame every widget on the page stands in: soft corners, the same for the launcher's own
 * widgets and for those of other apps. It is arranged as on Android's own home: held, it lifts
 * and follows the finger to another place, or up to where it is taken off the page; let go
 * where it was, it shows the outline with the handles that change its size (the page draws it).
 *
 * The hold is watched here, over whatever the widget holds: a widget made of keys and lists
 * takes every touch for itself, and would never say it was held.
 */
final class WidgetCard extends FrameLayout {
    interface Host {
        /** The card was held and is now in the hand, the finger at this point of the screen. */
        void lifted(WidgetCard card, float rawX, float rawY);

        /** The finger moves with the card in the hand. */
        void dragged(WidgetCard card, float rawX, float rawY);

        /**
         * The finger left the card.
         *
         * @param moved false when it was held and let go where it was
         */
        void released(WidgetCard card, boolean moved);

        /** With the keys: earlier or later in the page. */
        void move(WidgetCard card, int by);

        void resize(WidgetCard card, int w, int h);

        void remove(WidgetCard card);

        /** The card to arrange with the keys, or null to end it. */
        void choose(WidgetCard card);

        WidgetHost widgets();
    }

    final WidgetModel.Item item;
    /** Opens what the widget can be set to, or null. */
    final Runnable settings;
    /** The column the page put it in, at its last layout. */
    int col;
    private final Host host;
    private final View content;
    private final int slop;
    private boolean chosen;
    private boolean held;
    private boolean moved;
    private boolean touching;
    private float downX;
    private float downY;
    private final Runnable hold = this::onHold;

    WidgetCard(Context c, Look look, WidgetModel.Item item, View content, Runnable settings, Host host) {
        super(c);
        this.item = item;
        this.host = host;
        this.content = content;
        this.settings = settings;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        // The launcher's own widgets stand on a panel; another app's widget brings its own ground.
        setBackground(look.keycap(item.own() ? Ui.withAlpha(look.surface, 0.94f) : 0, Look.R_PANEL));
        setClipToOutline(true);
        setElevation(item.own() ? Ui.uf(6) : 0);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (content instanceof AppWidgetHostView && w > 0 && h > 0) host.widgets().size((AppWidgetHostView) content, w, h);
    }

    @Override
    protected void onFocusChanged(boolean gain, int direction, android.graphics.Rect previous) {
        super.onFocusChanged(gain, direction, previous);
        // The trackpad on a card: it grows a little, as an icon of the home does.
        if (!held) grow(gain ? 1.02f : 1f, 0f, Motion.MOVE);
    }

    private void grow(float scale, float z, int millis) {
        animate().scaleX(scale).scaleY(scale).translationZ(z).setDuration(millis)
                .setInterpolator(millis == Motion.MOVE ? Motion.OUT : Motion.SPRING).start();
    }

    /** In the hand, a little larger and above the others; set down, back in its place. */
    void setLifted(boolean on) {
        if (on) {
            grow(1.05f, Ui.uf(16), Motion.SETTLE);
        } else {
            animate().scaleX(isFocused() ? 1.02f : 1f).scaleY(isFocused() ? 1.02f : 1f).alpha(1f)
                    .translationX(0f).translationY(0f).translationZ(0f)
                    .setDuration(Motion.SETTLE).setInterpolator(Motion.SPRING).start();
        }
    }

    /** Over the place that takes it off the page it shrinks and fades: letting go there removes it. */
    void setLeaving(boolean on) {
        animate().scaleX(on ? 0.9f : 1.05f).scaleY(on ? 0.9f : 1.05f).alpha(on ? 0.6f : 1f)
                .setDuration(Motion.QUICK).setInterpolator(Motion.OUT).start();
    }

    /** Arranged with the keys: the arrows move it instead of the focus. */
    void setChosen(boolean on) {
        chosen = on;
    }

    // ---- the finger ----------------------------------------------------------------------

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touching = true;
            held = false;
            moved = false;
            downX = e.getRawX();
            downY = e.getRawY();
            removeCallbacks(hold);
            postDelayed(hold, ViewConfiguration.getLongPressTimeout());
        }
        if (held) {
            // In the hand: what is inside the card sees no more of this touch.
            onHeld(e);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (Math.abs(e.getRawX() - downX) > slop || Math.abs(e.getRawY() - downY) > slop) removeCallbacks(hold);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touching = false;
            removeCallbacks(hold);
        }
        boolean taken = super.dispatchTouchEvent(e);
        // A widget that only shows something takes no touch: the card keeps it, to be held.
        return taken || action == MotionEvent.ACTION_DOWN;
    }

    private void onHold() {
        if (!touching || held) return;
        held = true;
        // Whatever was pressed inside lets go, and the page under the card stops following the
        // finger: it is the card that follows it now.
        long now = SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        host.lifted(this, downX, downY);
    }

    private void onHeld(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (!moved && (Math.abs(e.getRawX() - downX) > slop || Math.abs(e.getRawY() - downY) > slop)) {
                    moved = true;
                }
                if (moved) host.dragged(this, e.getRawX(), e.getRawY());
                break;
            case MotionEvent.ACTION_UP:
                touching = false;
                held = false;
                host.released(this, moved);
                break;
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                held = false;
                host.released(this, false);
                break;
            default:
                break;
        }
    }

    // ---- the keys ------------------------------------------------------------------------

    private static boolean confirm(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!chosen) {
            if (confirm(keyCode)) {
                // Held, it is arranged; pressed, the focus goes into the widget.
                event.startTracking();
                return true;
            }
            return super.onKeyDown(keyCode, event);
        }
        // Being arranged: the arrows move it, with Shift or Alt they change its size.
        boolean size = event.isShiftPressed() || event.isAltPressed();
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (size) host.resize(this, WidgetModel.COLS / 2, item.h);
                else host.move(this, -1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (size) host.resize(this, WidgetModel.COLS, item.h);
                else host.move(this, 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (size) host.resize(this, item.w, item.h - 1);
                else host.move(this, -1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (size) host.resize(this, item.w, item.h + 1);
                else host.move(this, 1);
                return true;
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL:
                host.remove(this);
                return true;
            case KeyEvent.KEYCODE_ESCAPE:
                host.choose(null);
                return true;
            default:
                return confirm(keyCode) || super.onKeyDown(keyCode, event);
        }
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (confirm(keyCode) && !chosen) {
            host.choose(this);
            return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (confirm(keyCode)) {
            if (chosen) {
                // The key that was held to arrange it comes up cancelled: it ends nothing.
                if (!event.isCanceled()) host.choose(null);
            } else if (event.isTracking() && !event.isCanceled()) {
                // Into the widget: its own keys and rows take the focus, or it is pressed as a whole.
                if (!content.requestFocus()) content.performClick();
            }
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }
}
