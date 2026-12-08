/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.ten;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * The strip above the dock: a mark for the Hub, one for Active Frames and a dot per page of apps.
 */
public final class PageIndicator extends View {
    public interface Listener {
        /** -1 is the Hub, 0 is Active Frames, 1 and up are pages of apps. */
        void onIndicatorTap(int position);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private int pages = 1;
    private float position;
    private int unread;
    private Listener listener;

    public PageIndicator(Context context) {
        super(context);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    /** @param pageCount number of pager pages, Active Frames included */
    public void setPages(int pageCount) {
        if (pages != pageCount) {
            pages = Math.max(1, pageCount);
            invalidate();
        }
    }

    /** @param pos fractional pager position; negative values lead to the Hub */
    public void setPosition(float pos) {
        position = pos;
        invalidate();
    }

    public void setUnread(int count) {
        if (unread != count) {
            unread = count;
            invalidate();
        }
    }

    private float step() {
        return Ui.uf(pages > 9 ? 26 : 34);
    }

    private float startX() {
        return (getWidth() - step() * pages) / 2f;
    }

    @Override
    protected void onDraw(Canvas c) {
        float step = step();
        float cy = getHeight() / 2f;
        float x0 = startX();
        // Slots: 0 = Hub, 1 = Active Frames, 2.. = app pages.
        for (int slot = 0; slot <= pages; slot++) {
            float cx = x0 + slot * step;
            float dist = Math.abs((position + 1f) - slot);
            float on = Math.max(0f, 1f - dist);
            paint.setColor(Ui.blend(0x99FFFFFF, Ui.ACCENT, on));
            if (slot == 0) {
                float s = Ui.uf(22);
                Glyph.draw(c, Glyph.HUB, cx - s / 2, cy - s / 2, s, paint, 2.6f, scratch);
                if (unread > 0) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Ui.DANGER);
                    c.drawCircle(cx + s / 2, cy - s / 2 + Ui.uf(2), Ui.uf(5), paint);
                }
            } else if (slot == 1) {
                float s = Ui.uf(20);
                Glyph.draw(c, Glyph.FRAMES, cx - s / 2, cy - s / 2, s, paint, 2.8f, scratch);
            } else {
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, Ui.uf(4.5f) + Ui.uf(1.5f) * on, paint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP && listener != null) {
            int slot = Math.round((e.getX() - startX()) / step());
            if (slot >= 0 && slot <= pages) listener.onIndicatorTap(slot - 1);
        }
        return true;
    }
}
