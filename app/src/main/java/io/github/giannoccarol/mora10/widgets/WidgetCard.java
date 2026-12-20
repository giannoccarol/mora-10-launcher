/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.appwidget.AppWidgetHostView;
import android.content.Context;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;

/**
 * The frame every widget on the page stands in: soft corners, the same for the launcher's own
 * widgets and for those of other apps. Held, it lifts and shows the keys that move it, change its
 * size, set it up and take it off the page; it can then be dragged onto another to take its place.
 */
final class WidgetCard extends FrameLayout {
    interface Host {
        void move(WidgetCard card, int by);

        void resize(WidgetCard card, boolean width, int by);

        void remove(WidgetCard card);

        void arranging(WidgetCard card, boolean on);

        /** The card was let go at this point of the page, while being arranged. */
        void dropped(WidgetCard card, float x, float y);

        WidgetHost widgets();
    }

    final WidgetModel.Item item;
    private final Look look;
    private final Host host;
    private final View content;
    private FrameLayout keys;
    private LinearLayout box;
    /** Every key of the arranging, in order: up, down, width, taller, shorter, settings if any, remove, done. */
    private final ArrayList<KeyButton> all = new ArrayList<>();
    private boolean arranging;
    private float downX;
    private float downY;
    private boolean dragging;

    WidgetCard(Context c, Look look, WidgetModel.Item item, View content, Runnable settings, Host host) {
        super(c);
        this.item = item;
        this.look = look;
        this.host = host;
        this.content = content;
        // The launcher's own widgets stand on a panel; another app's widget brings its own ground.
        setBackground(look.keycap(item.own() ? Ui.withAlpha(look.surface, 0.94f) : 0, Look.R_PANEL));
        setClipToOutline(true);
        setElevation(item.own() ? Ui.uf(6) : 0);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
        OnLongClickListener hold = v -> {
            setArranging(true);
            return true;
        };
        setOnLongClickListener(hold);
        content.setOnLongClickListener(hold);
        this.settings = settings;
    }

    private final Runnable settings;

    boolean arranging() {
        return arranging;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (content instanceof AppWidgetHostView && w > 0 && h > 0) host.widgets().size((AppWidgetHostView) content, w, h);
        // Made wider, taller or shorter while its keys are out: they take the new room.
        if (arranging) post(this::layoutKeys);
    }

    @Override
    protected void onFocusChanged(boolean gain, int direction, android.graphics.Rect previous) {
        super.onFocusChanged(gain, direction, previous);
        // The trackpad on a card: it grows a little, as an icon of the home does.
        animate().scaleX(gain ? 1.02f : 1f).scaleY(gain ? 1.02f : 1f).setDuration(Motion.MOVE)
                .setInterpolator(Motion.OUT).start();
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU && !arranging) {
            setArranging(true);
            return true;
        }
        if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) && !arranging) {
            // Into the widget: its own keys and rows take the focus, or it is pressed as a whole.
            if (!content.requestFocus()) content.performClick();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    void setArranging(boolean on) {
        if (arranging == on) return;
        arranging = on;
        if (on) {
            Haptics.lift(this);
            if (keys == null) buildKeys();
            layoutKeys();
            keys.setVisibility(VISIBLE);
            keys.setAlpha(0f);
            keys.animate().alpha(1f).setDuration(Motion.QUICK).start();
            animate().scaleX(1.03f).scaleY(1.03f).translationZ(Ui.uf(14)).setDuration(Motion.SETTLE)
                    .setInterpolator(Motion.SPRING).start();
        } else {
            Haptics.drop(this);
            if (keys != null) keys.setVisibility(GONE);
            animate().scaleX(1f).scaleY(1f).translationX(0f).translationY(0f).translationZ(0f)
                    .setDuration(Motion.SETTLE).setInterpolator(Motion.SPRING).start();
        }
        host.arranging(this, on);
    }

    private void buildKeys() {
        Context c = getContext();
        keys = new FrameLayout(c);
        keys.setBackgroundColor(Ui.withAlpha(look.base, 0.72f));
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        all.add(key(Glyph.UP, R.string.hub_rule_up, false, () -> host.move(this, -1)));
        all.add(key(Glyph.DOWN, R.string.hub_rule_down, false, () -> host.move(this, 1)));
        all.add(key(Glyph.FRAMES, R.string.widget_width, false, () -> host.resize(this, true, 0)));
        all.add(key(Glyph.PLUS, R.string.widget_taller, false, () -> host.resize(this, false, 1)));
        all.add(key(Glyph.MINUS, R.string.widget_shorter, false, () -> host.resize(this, false, -1)));
        if (settings != null) all.add(key(Glyph.GEAR, R.string.sec_settings, false, settings));
        all.add(key(Glyph.TRASH, R.string.widget_remove, true, () -> host.remove(this)));
        KeyButton done = new KeyButton(c, look, Glyph.CHECK).round().primary();
        done.setContentDescription(c.getString(R.string.hub_done));
        done.setOnClickListener(v -> setArranging(false));
        all.add(done);
        keys.addView(box, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        addView(keys, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private KeyButton key(String glyph, int name, boolean danger, final Runnable run) {
        Context c = getContext();
        KeyButton k = new KeyButton(c, look, glyph).round();
        if (danger) k.tone(look.dangerTonal, look.danger);
        k.setContentDescription(c.getString(name));
        k.setOnClickListener(v -> run.run());
        return k;
    }

    /**
     * Lays the keys in the room the card has: two rows, or one on a card one row high. A card too
     * small for all of them (half the width, one row) keeps the keys that make it larger and those
     * that end the arranging; made larger, it shows the rest.
     */
    private void layoutKeys() {
        if (keys == null || getWidth() == 0) return;
        View focused = keys.findFocus();
        for (int i = 0; i < box.getChildCount(); i++) ((ViewGroup) box.getChildAt(i)).removeAllViews();
        box.removeAllViews();
        int gap = Ui.u(8);
        int full = Ui.u(58);
        int w = getWidth() - gap;
        int h = getHeight() - gap;
        ArrayList<KeyButton> show = new ArrayList<>(all);
        int rows = h >= full * 2 + gap ? 2 : 1;
        if (rows == 1 && show.size() * (full + gap) - gap > w) {
            show.clear();
            show.add(all.get(2));
            show.add(all.get(3));
            show.add(all.get(all.size() - 2));
            show.add(all.get(all.size() - 1));
        }
        int perRow = rows == 1 ? show.size() : (show.size() + 1) / 2;
        int side = Math.min(full, Math.min((w - gap * (perRow - 1)) / perRow, (h - gap * (rows - 1)) / rows));
        LinearLayout row = null;
        for (int i = 0; i < show.size(); i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(getContext());
                row.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                if (i > 0) rlp.topMargin = gap;
                box.addView(row, rlp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(side, side);
            if (i % perRow != 0) lp.leftMargin = gap;
            row.addView(show.get(i), lp);
        }
        if (focused != null && show.contains(focused)) focused.requestFocus();
        else if (focused != null || !isInTouchMode()) show.get(0).requestFocus();
    }

    // While it is being arranged the card follows the finger, to be dropped on another's place.
    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (!arranging) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getRawX();
            downY = e.getRawY();
            dragging = false;
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && !dragging) {
            float slop = Ui.uf(16);
            if (Math.abs(e.getRawX() - downX) > slop || Math.abs(e.getRawY() - downY) > slop) {
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!arranging) return super.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    setTranslationX(e.getRawX() - downX);
                    setTranslationY(e.getRawY() - downY);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    host.dropped(this, getX() + getWidth() / 2f, getY() + getHeight() / 2f);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                animate().translationX(0f).translationY(0f).setDuration(Motion.SETTLE).setInterpolator(Motion.SPRING).start();
                return true;
            default:
                return true;
        }
    }
}
