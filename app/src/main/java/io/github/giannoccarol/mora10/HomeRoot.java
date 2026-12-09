/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import io.github.giannoccarol.mora10.hub.Accounts;

import java.util.ArrayList;
import java.util.List;

/**
 * The launcher's root view. It owns the gestures that span the whole screen: dragging the Hub in
 * from the left (with the "peek" strip of unread counts while the finger is still down), the
 * swipe down for the system panel, and the icon being moved in edit mode.
 */
public final class HomeRoot extends FrameLayout {
    private static final int NONE = 0;
    private static final int HUB = 1;
    private static final int CONSUMED = 2;

    private final HomeActivity home;
    private final int slop;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private VelocityTracker velocity;
    private List<Accounts.Account> peek = new ArrayList<>();
    private int mode = NONE;
    private float downX;
    private float downY;
    private float startProgress;

    public HomeRoot(Context context) {
        super(context);
        home = (HomeActivity) context;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        // On phones with gesture navigation the system takes swipes from the screen edges for
        // "back". Keep a band of the left edge for the Hub (the system allows 200 dp per edge).
        int h = bottom - top;
        int band = Math.round(196 * getResources().getDisplayMetrics().density);
        int from = Math.max(0, (h - band) / 2);
        setSystemGestureExclusionRects(java.util.Collections.singletonList(
                new android.graphics.Rect(0, from, Ui.u(40), Math.min(h, from + band))));
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (home.drag().active()) {
            if (action == MotionEvent.ACTION_UP) {
                home.drag().drop();
                return false;
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                home.drag().cancel();
                return false;
            }
            return true;
        }
        if (home.overlayOpen()) return false;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                mode = NONE;
                startProgress = home.hubProgress();
                track(e);
                // A touch while the Hub is half way takes hold of it.
                if (startProgress > 0f && startProgress < 1f) {
                    home.cancelHubAnimation();
                    mode = HUB;
                    return true;
                }
                break;
            case MotionEvent.ACTION_MOVE: {
                track(e);
                if (mode != NONE) return true;
                return detect(e);
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                release();
                mode = NONE;
                break;
            default:
                break;
        }
        return false;
    }

    /** Decides whether the movement so far is one of the root's own gestures. */
    private boolean detect(MotionEvent e) {
        {
            {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                boolean horizontal = Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.3f;
                if (!home.hubOpen()) {
                    boolean fromEdge = downX < Ui.u(30);
                    if (horizontal && dx > 0 && (fromEdge || home.pagerAtFirstPage())) {
                        mode = HUB;
                        peek = home.peekAccounts();
                        downX = e.getX();
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    if (dy > slop * 2f && Math.abs(dy) > Math.abs(dx) * 1.6f && downY < getHeight() * 0.55f
                            && !home.currentPageCanScrollUp() && !home.editMode()) {
                        mode = CONSUMED;
                        home.onSwipeDown();
                        return true;
                    }
                } else if (horizontal && home.hubListShowing()) {
                    if (dx < 0) {
                        mode = HUB;
                        downX = e.getX();
                        return true;
                    }
                    mode = CONSUMED;
                    home.onHubSwipeRight();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (home.drag().active()) {
            if (action == MotionEvent.ACTION_MOVE) home.drag().move(e.getX(), e.getY());
            else if (action == MotionEvent.ACTION_UP) home.drag().drop();
            else if (action == MotionEvent.ACTION_CANCEL) home.drag().cancel();
            return true;
        }
        track(e);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                // Nothing under the finger took the touch: the root follows it alone.
                if (mode == NONE) {
                    downX = e.getX();
                    downY = e.getY();
                    startProgress = home.hubProgress();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mode == NONE && !home.overlayOpen()) detect(e);
                if (mode == HUB) {
                    float p = startProgress + (e.getX() - downX) / Math.max(1, getWidth());
                    home.setHubProgress(Math.max(0f, Math.min(1f, p)));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mode == HUB) {
                    float v = 0;
                    if (velocity != null) {
                        velocity.computeCurrentVelocity(1000);
                        v = velocity.getXVelocity();
                    }
                    float p = home.hubProgress();
                    boolean open;
                    if (action == MotionEvent.ACTION_CANCEL) open = startProgress > 0.5f;
                    else if (Math.abs(v) > Ui.u(500)) open = v > 0;
                    else open = p > (startProgress > 0.5f ? 0.72f : 0.28f);
                    home.settleHub(open, false);
                }
                release();
                mode = NONE;
                return true;
            default:
                return true;
        }
    }

    private void track(MotionEvent e) {
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
    }

    private void release() {
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        drawPeek(canvas);
        home.drag().draw(canvas, this);
    }

    /**
     * While the Hub is only part of the way in, a strip on its leading edge shows which accounts
     * have something new: the BB10 "peek".
     */
    private void drawPeek(Canvas c) {
        float p = home.hubProgress();
        if (p <= 0f || p >= 1f || mode != HUB || startProgress > 0.5f || peek.isEmpty()) return;
        float alpha = Math.max(0f, Math.min(1f, 1f - (p - 0.30f) / 0.25f));
        if (alpha <= 0f) return;
        float edge = p * getWidth();
        float w = Ui.uf(92);
        float left = edge - w;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.withAlpha(0xFF101010, 0.97f * alpha));
        c.drawRect(left, 0, edge, getHeight(), paint);
        float step = Ui.uf(104);
        int n = Math.min(peek.size(), Math.max(1, (int) (getHeight() / step)));
        float top = (getHeight() - n * step) / 2f;
        for (int i = 0; i < n; i++) {
            Accounts.Account a = peek.get(i);
            float cy = top + i * step + step / 2f;
            float s = Ui.uf(46);
            float cx = left + w / 2f;
            paint.setAlpha(Math.round(255 * alpha));
            if (a.icon != null) {
                rect.set(cx - s / 2, cy - s / 2 - Ui.uf(10), cx + s / 2, cy + s / 2 - Ui.uf(10));
                paint.setColor(Ui.withAlpha(0xFFFFFFFF, alpha));
                c.drawBitmap(a.icon, null, rect, paint);
            } else if (a.glyph != null) {
                paint.setColor(Ui.withAlpha(Ui.TEXT, alpha));
                Glyph.draw(c, a.glyph, cx - s / 2, cy - s / 2 - Ui.uf(10), s, paint, 1.8f, scratch);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.withAlpha(Ui.ACCENT, alpha));
            paint.setTypeface(Ui.semibold);
            paint.setTextSize(Ui.uf(23));
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(a.unread), cx, cy + s / 2 + Ui.uf(16), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        paint.setAlpha(255);
    }
}
