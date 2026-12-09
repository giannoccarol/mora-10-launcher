/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * Shows where the user is: a mark for the Hub, one for Active Frames, then the pages of apps. The
 * current page of apps is a disc with its number; the others are dots.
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
        float want = Ui.uf(50);
        float max = getWidth() / (float) (pages + 1);
        return Math.min(want, max);
    }

    private float startX() {
        return (getWidth() - step() * pages) / 2f;
    }

    @Override
    protected void onDraw(Canvas c) {
        float step = step();
        float cy = getHeight() / 2f;
        float x0 = startX();
        paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xA0000000);
        // Slots: 0 = Hub, 1 = Active Frames, 2.. = app pages.
        for (int slot = 0; slot <= pages; slot++) {
            float cx = x0 + slot * step;
            float on = Math.max(0f, 1f - Math.abs((position + 1f) - slot));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.withAlpha(0xFFFFFFFF, 0.78f + 0.22f * on));
            if (slot == 0) {
                float s = Ui.uf(24) + Ui.uf(8) * on;
                Glyph.draw(c, Glyph.MAIL_SOLID, cx - s / 2, cy - s / 2, s, paint, 0f, scratch);
                if (unread > 0) {
                    paint.clearShadowLayer();
                    paint.setColor(Ui.DANGER);
                    c.drawCircle(cx + s / 2, cy - s / 2 + Ui.uf(3), Ui.uf(6), paint);
                    paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xA0000000);
                }
            } else if (slot == 1) {
                float s = Ui.uf(24) + Ui.uf(12) * on;
                Glyph.draw(c, Glyph.HOME, cx - s / 2, cy - s / 2, s, paint, 0f, scratch);
            } else {
                float r = Ui.uf(6) + Ui.uf(9) * on;
                c.drawCircle(cx, cy, r, paint);
                if (on > 0.5f) {
                    paint.clearShadowLayer();
                    paint.setColor(Ui.withAlpha(0xFF101010, (on - 0.5f) * 2f));
                    paint.setTypeface(Ui.semibold);
                    paint.setTextSize(Ui.uf(21));
                    paint.setTextAlign(Paint.Align.CENTER);
                    c.drawText(String.valueOf(slot - 1), cx, cy + Ui.uf(7.5f), paint);
                    paint.setTextAlign(Paint.Align.LEFT);
                    paint.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xA0000000);
                }
            }
        }
        paint.clearShadowLayer();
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
