/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.SwipeAway;
import io.github.giannoccarol.mora10.Ui;

/**
 * The Hub's accounts: a list that comes in from the left over the entries, on a scrim. Choosing
 * one narrows the Hub to it; a drag to the left, or a touch beside it, sends the list back. An
 * account held shows its rules when it is let go, or goes where it is dragged.
 */
final class AccountsDrawer extends FrameLayout implements SwipeAway.Panel {
    interface Host {
        /** The account the Hub shows now. */
        Accounts.Account account();

        void pick(Accounts.Account a);

        /** The list goes: the focus returns to the entries. */
        void drawerClosed();

        /** How far the list is in, 0 to 1: the Hub behind steps aside for it. */
        void drawerMoved(float in);

        /** An account was held and let go where it was: what the user decides for it. */
        void rules(Accounts.Account a);
    }

    private static final int SIDE = 14;

    private final Look look;
    private final HubStore store;
    private final Host host;
    private final ColorDrawable scrim;
    private final LinearLayout drawer;
    private final LinearLayout rows;
    private final SwipeAway swipe;
    private final Motion.Slide slide = new Motion.Slide(this::place);
    private boolean open;
    private final ScrollView scroll;
    // An account held: let go where it is, it shows its rules; moved, it takes another place.
    private AccountRow held;
    private boolean moving;
    /** Let go, it is on its way to its place: touches wait. */
    private boolean dropping;
    private float heldY;
    private float touchY;
    /** Where the account being moved would go, counted among the rows. */
    private int slot;
    private final int slop;

    AccountsDrawer(Context c, Look look, HubStore store, Host host) {
        super(c);
        this.look = look;
        this.store = store;
        this.host = host;
        slop = android.view.ViewConfiguration.get(c).getScaledTouchSlop();
        swipe = new SwipeAway(c, SwipeAway.TO_LEFT, this).feel(this);
        scrim = new ColorDrawable(look.scrim);
        setBackground(scrim);
        setOnClickListener(v -> set(false));
        setVisibility(GONE);
        drawer = new LinearLayout(c);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackground(look.sheet());
        drawer.setElevation(Ui.uf(20));
        drawer.setClickable(true);
        drawer.setFocusable(false);
        Ui.pad(drawer, 0, 10, 0, 6);
        TextView title = Ui.line(c, 30, look.text, Ui.light);
        title.setText(R.string.hub_accounts);
        Ui.pad(title, 28, 16, 24, 10);
        drawer.addView(title);
        rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll = new ScrollView(c);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.addView(rows);
        drawer.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        LayoutParams dlp = new LayoutParams(width(), LayoutParams.MATCH_PARENT, Gravity.START);
        dlp.setMargins(Ui.u(SIDE), Ui.u(SIDE), 0, Ui.u(SIDE));
        addView(drawer, dlp);
    }

    private static int width() {
        return Math.min(Ui.u(440), Math.round(Ui.screenW * 0.82f));
    }

    boolean isOpen() {
        return open;
    }

    void set(boolean show) {
        if (open == show) return;
        open = show;
        if (show) {
            rebuild();
            setVisibility(VISIBLE);
            if (slide.get() == 0f) slide.hold(0f);
            slide.open();
            post(() -> {
                if (!isInTouchMode()) takeFocus();
            });
        } else {
            close(0f);
        }
    }

    /** The focus goes to the account that is shown; false when one has it already. */
    boolean takeFocus() {
        if (drawer.hasFocus()) return false;
        for (int i = 0; i < rows.getChildCount(); i++) {
            AccountRow r = (AccountRow) rows.getChildAt(i);
            if (r.account.same(host.account())) return r.requestFocus();
        }
        return rows.getChildCount() > 0 && rows.getChildAt(0).requestFocus();
    }

    private void close(float speed) {
        open = false;
        slide.letGo(false, speed, travel(), () -> setVisibility(GONE));
        host.drawerClosed();
    }

    /** The whole way of the panel, from outside the left edge to its place, in pixels. */
    private static float travel() {
        return width() + Ui.u(SIDE + 20);
    }

    private void place(float in) {
        drawer.setTranslationX(Motion.px(-travel() * (1f - in)));
        scrim.setAlpha(Math.round(255 * in));
        host.drawerMoved(in);
    }

    /** Builds the rows again, for counts that changed while the list is in sight. */
    void rebuild() {
        // Not under the finger: once the account is let go the rows are built again anyway.
        if (held != null) return;
        Context c = getContext();
        int focused = -1;
        for (int i = 0; i < rows.getChildCount(); i++) {
            if (rows.getChildAt(i).isFocused()) focused = i;
        }
        rows.removeAllViews();
        for (final Accounts.Account acc : Accounts.build(c, store)) {
            AccountRow r = new AccountRow(c, acc, acc.same(host.account()), look);
            r.setOnClickListener(v -> host.pick(acc));
            if (acc.type != Accounts.ALL) {
                r.setOnLongClickListener(v -> {
                    Haptics.hold(v);
                    // Held with the keys there is nothing to drag: straight to its rules.
                    if (touching) hold((AccountRow) v);
                    else host.rules(acc);
                    return true;
                });
            }
            rows.addView(r, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(76)));
        }
        if (focused >= 0 && focused < rows.getChildCount()) rows.getChildAt(focused).requestFocus();
    }

    // ---- an account moved to another place ------------------------------------------------

    private boolean touching;

    private void hold(AccountRow r) {
        held = r;
        moving = false;
        heldY = touchY;
        scrolled = scroll.getScrollY();
        slot = rows.indexOfChild(r);
        r.lift(true);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        int what = e.getActionMasked();
        touchY = e.getY();
        if (what == MotionEvent.ACTION_DOWN) touching = true;
        boolean over = what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL;
        if (dropping) return true;
        if (held == null) {
            boolean taken = super.dispatchTouchEvent(e);
            if (over) touching = false;
            return taken;
        }
        if (what == MotionEvent.ACTION_MOVE) {
            if (!moving && Math.abs(touchY - heldY) > slop) {
                moving = true;
                // The row's own touch is over: it neither opens nor lets the list scroll.
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                removeCallbacks(edge);
                post(edge);
            }
            if (moving) follow();
        } else if (over || what == MotionEvent.ACTION_POINTER_DOWN) {
            touching = !over;
            if (!moving) {
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            drop(what == MotionEvent.ACTION_UP);
        }
        return true;
    }

    /** The row under the finger, and the others making room for it. */
    private void follow() {
        int from = rows.indexOfChild(held);
        if (from < 0) return;
        float h = held.getHeight();
        float first = rows.getChildAt(1).getTop();
        float last = rows.getChildAt(rows.getChildCount() - 1).getTop();
        // It follows the finger, with what the list has scrolled under it meanwhile.
        float top = Math.max(first, Math.min(last, held.getTop() + touchY - heldY + scroll.getScrollY() - scrolled));
        held.setTranslationY(top - held.getTop());
        int to = Math.max(1, Math.min(rows.getChildCount() - 1, Math.round((top - first) / h) + 1));
        if (to == slot) return;
        slot = to;
        Haptics.tick(held);
        for (int i = 1; i < rows.getChildCount(); i++) {
            if (i == from) continue;
            float aside = i > from && i <= to ? -h : i < from && i >= to ? h : 0f;
            View v = rows.getChildAt(i);
            v.animate().translationY(aside).setDuration(Motion.on() ? Motion.TOUCH : 0).setInterpolator(Motion.CURVE)
                    .start();
        }
    }

    /** How far the list was scrolled when the account was taken. */
    private int scrolled;

    /** Near the head or the foot of the list, it scrolls on under the account. */
    private final Runnable edge = new Runnable() {
        @Override
        public void run() {
            if (held == null || !moving) return;
            int[] mine = new int[2];
            int[] its = new int[2];
            getLocationInWindow(mine);
            scroll.getLocationInWindow(its);
            float y = touchY - (its[1] - mine[1]);
            float zone = Ui.uf(70);
            float by = y < zone ? y - zone : y > scroll.getHeight() - zone ? y - scroll.getHeight() + zone : 0f;
            int was = scroll.getScrollY();
            if (by != 0f) scroll.scrollBy(0, Math.round(by / zone * Ui.uf(12)));
            if (scroll.getScrollY() != was) follow();
            postOnAnimation(this);
        }
    };

    private void drop(boolean done) {
        final AccountRow r = held;
        final int from = rows.indexOfChild(r);
        final int to = done && moving ? slot : from;
        boolean moved = moving;
        removeCallbacks(edge);
        r.lift(false);
        if (!moved) {
            held = null;
            if (done) host.rules(r.account);
            return;
        }
        moving = false;
        dropping = true;
        // It goes the rest of the way to its place; then the rows are built in the new order.
        float way = (to - from) * (float) r.getHeight();
        if (to == from) {
            for (int i = 1; i < rows.getChildCount(); i++) {
                View v = rows.getChildAt(i);
                if (v != r) v.animate().translationY(0f).setDuration(Motion.on() ? Motion.TOUCH : 0).start();
            }
        }
        r.animate().translationY(way).setDuration(Motion.on() ? Motion.TOUCH : 0).setInterpolator(Motion.CURVE)
                .withEndAction(() -> {
                    held = null;
                    dropping = false;
                    if (to != from) {
                        Haptics.done(this);
                        java.util.ArrayList<Accounts.Account> order = new java.util.ArrayList<>();
                        for (int i = 1; i < rows.getChildCount(); i++) order.add(((AccountRow) rows.getChildAt(i)).account);
                        order.add(to - 1, order.remove(from - 1));
                        store.setAccountOrder(order);
                    }
                    rebuild();
                }).start();
    }

    @Override
    public void onDrag(float distance) {
        slide.hold(Math.max(0f, 1f - distance / travel()));
    }

    @Override
    public float extent() {
        return Math.max(1, drawer.getWidth());
    }

    @Override
    public void onRelease(boolean dismiss, float speed) {
        if (dismiss) close(speed);
        else slide.letGo(true, speed, travel(), null);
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
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.onTouchEvent(cancel);
                cancel.recycle();
            }
            return true;
        }
        return super.onTouchEvent(e);
    }

    /** One account in the list: icon on a key, name, and what is new as a small pill. */
    static final class AccountRow extends View {
        final Accounts.Account account;
        private final boolean current;
        private final Look look;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        /** How far it is lifted out of the list, to be moved. */
        private final Motion.Level up = Motion.Level.press(this);

        AccountRow(Context c, Accounts.Account a, boolean current, Look look) {
            super(c);
            account = a;
            this.current = current;
            this.look = look;
            setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
            setClickable(true);
            setContentDescription(a.label);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        void lift(boolean on) {
            up.set(on);
            setTranslationZ(on ? Ui.uf(8) : 0f);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            float lifted = Math.max(0f, Math.min(1f, up.get()));
            boolean active = (isFocused() || isPressed()) && lifted == 0f;
            paint.setStyle(Paint.Style.FILL);
            if (lifted > 0f) {
                // A key of its own under it, over the rows it passes.
                rect.set(Ui.uf(Look.LIT_INSET), Ui.uf(4), w - Ui.uf(Look.LIT_INSET), h - Ui.uf(4));
                paint.setColor(Ui.withAlpha(look.key, lifted));
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
            }
            if (active || current) {
                rect.set(Ui.uf(Look.LIT_INSET), Ui.uf(4), w - Ui.uf(Look.LIT_INSET), h - Ui.uf(4));
                paint.setColor(active ? look.accentFill : look.tonal);
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
                if (active) look.rim(c, rect, Ui.uf(Look.R_KEY), paint, 1f);
            }
            int ink = active ? look.onAccent : current ? look.tonalText : look.text;
            float chip = Ui.uf(50);
            float left = Ui.uf(22);
            float top = (h - chip) / 2f;
            if (account.icon != null) {
                rect.set(left + Ui.uf(3), top + Ui.uf(3), left + chip - Ui.uf(3), top + chip - Ui.uf(3));
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(account.icon, null, rect, paint);
            } else {
                rect.set(left, top, left + chip, top + chip);
                paint.setColor(active ? Ui.blend(look.accentFill, 0xFF000000, 0.16f)
                        : current ? look.surface : look.key);
                c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
                if (account.glyph != null) {
                    float g = Ui.uf(28);
                    paint.setColor(ink);
                    Glyph.draw(c, account.glyph, left + (chip - g) / 2f, top + (chip - g) / 2f, g, paint, 1.9f, scratch);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
            if (account.colour > 0) {
                // The same strip its entries carry in the list.
                rect.set(Ui.uf(12), h / 2f - Ui.uf(18), Ui.uf(17), h / 2f + Ui.uf(18));
                paint.setColor(active ? look.onAccent : Look.MARKS[account.colour - 1]);
                c.drawRoundRect(rect, Ui.uf(2.5f), Ui.uf(2.5f), paint);
            }
            String count = account.unread > 0 ? String.valueOf(account.unread) : "";
            float pillW = 0;
            if (!count.isEmpty()) {
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(21));
                float cw = tp.measureText(count);
                pillW = cw + Ui.uf(26);
                float px = w - Ui.uf(26) - pillW;
                rect.set(px, h / 2f - Ui.uf(17), px + pillW, h / 2f + Ui.uf(17));
                paint.setColor(active ? Ui.blend(look.accentFill, 0xFF000000, 0.16f) : current ? look.surface : look.tonal);
                c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
                tp.setColor(active ? look.onAccent : look.tonalText);
                c.drawText(count, px + Ui.uf(13), h / 2f + Ui.uf(7), tp);
            }
            tp.setTypeface(current ? Ui.semibold : Ui.regular);
            tp.setTextSize(Ui.uf(27));
            tp.setColor(ink);
            float x = left + chip + Ui.uf(18);
            c.drawText(TextUtils.ellipsize(account.label, tp, w - x - Ui.uf(40) - pillW, TextUtils.TruncateAt.END)
                    .toString(), x, h / 2f + Ui.uf(9), tp);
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
