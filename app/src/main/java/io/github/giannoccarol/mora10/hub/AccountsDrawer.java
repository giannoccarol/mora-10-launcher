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
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.SwipeAway;
import io.github.giannoccarol.mora10.Ui;

/**
 * The Hub's accounts: a list that comes in from the left over the entries, on a scrim. Choosing
 * one narrows the Hub to it; a drag to the left, or a touch beside it, sends the list back.
 */
final class AccountsDrawer extends FrameLayout implements SwipeAway.Panel {
    interface Host {
        /** The account the Hub shows now. */
        Accounts.Account account();

        void pick(Accounts.Account a);

        /** The list has gone: the focus returns to the entries. */
        void drawerClosed();

        /** An account was held: what the user decides for it. */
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
    private boolean open;

    AccountsDrawer(Context c, Look look, HubStore store, Host host) {
        super(c);
        this.look = look;
        this.store = store;
        this.host = host;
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
        Ui.pad(drawer, 0, 10, 0, 6);
        TextView title = Ui.line(c, 30, look.text, Ui.light);
        title.setText(R.string.hub_accounts);
        Ui.pad(title, 28, 16, 24, 10);
        drawer.addView(title);
        rows = new LinearLayout(c);
        rows.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(c);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(OVER_SCROLL_NEVER);
        sv.addView(rows);
        drawer.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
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
        int w = width() + Ui.u(40);
        if (show) {
            rebuild();
            scrim.setAlpha(255);
            setVisibility(VISIBLE);
            setAlpha(0f);
            animate().alpha(1f).setDuration(Motion.QUICK).withEndAction(null).start();
            drawer.setTranslationX(-w);
            drawer.animate().translationX(0).setDuration(Motion.ENTER).setInterpolator(Motion.OUT).start();
            // The accounts follow the panel in, one after the other.
            if (Motion.on()) {
                for (int i = 0; i < rows.getChildCount(); i++) {
                    View r = rows.getChildAt(i);
                    r.setAlpha(0f);
                    r.setTranslationX(-Ui.uf(34));
                    r.animate().alpha(1f).translationX(0f).setStartDelay(40 + (long) Motion.STEP * Math.min(i, 8))
                            .setDuration(Motion.ENTER).setInterpolator(Motion.OUT).start();
                }
            }
            post(() -> {
                if (isInTouchMode()) return;
                for (int i = 0; i < rows.getChildCount(); i++) {
                    AccountRow r = (AccountRow) rows.getChildAt(i);
                    if (r.account.same(host.account())) {
                        r.requestFocus();
                        return;
                    }
                }
            });
        } else {
            drawer.animate().translationX(-w).setDuration(Motion.EXIT).setInterpolator(Motion.IN).start();
            animate().alpha(0f).setDuration(Motion.EXIT).withEndAction(() -> setVisibility(GONE)).start();
            host.drawerClosed();
        }
    }

    /** Builds the rows again, for counts that changed while the list is in sight. */
    void rebuild() {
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
                    io.github.giannoccarol.mora10.Haptics.hold(v);
                    host.rules(acc);
                    return true;
                });
            }
            rows.addView(r, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(76)));
        }
        if (focused >= 0 && focused < rows.getChildCount()) rows.getChildAt(focused).requestFocus();
    }

    @Override
    public void onDrag(float distance) {
        drawer.animate().cancel();
        drawer.setTranslationX(-distance);
        scrim.setAlpha(Math.round(255 * Math.max(0f, 1f - distance / extent())));
    }

    @Override
    public float extent() {
        return Math.max(1, drawer.getWidth());
    }

    @Override
    public void onRelease(boolean dismiss) {
        if (dismiss) {
            set(false);
        } else {
            scrim.setAlpha(255);
            drawer.animate().translationX(0).setDuration(Motion.SETTLE).setInterpolator(Motion.SPRING).start();
        }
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

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            boolean active = isFocused() || isPressed();
            paint.setStyle(Paint.Style.FILL);
            if (active || current) {
                rect.set(Ui.uf(Look.LIT_INSET), Ui.uf(4), w - Ui.uf(Look.LIT_INSET), h - Ui.uf(4));
                paint.setColor(active ? look.accentFill : look.tonal);
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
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
