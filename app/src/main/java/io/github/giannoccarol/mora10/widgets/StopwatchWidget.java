/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.MotionEvent;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.Locale;

/**
 * A stopwatch on the page: a touch starts and stops it, a key sets it back to nothing. It counts
 * from the time it was started, so it goes on while the page is out of sight and after the
 * launcher is started again.
 */
final class StopwatchWidget extends MoraWidget {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF go = new RectF();
    private final RectF back = new RectF();
    private float touchX;
    private float touchY;
    /** When it was started, by the wall clock; 0 while it stands still. */
    private long since;
    /** What it had counted before that. */
    private long before;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            if (isShownNow() && since > 0) postDelayed(this, 100);
        }
    };

    StopwatchWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_stopwatch));
        for (String part : item.conf.split(";")) {
            try {
                if (part.startsWith("since=")) since = Long.parseLong(part.substring(6));
                else if (part.startsWith("before=")) before = Long.parseLong(part.substring(7));
            } catch (NumberFormatException ignored) {
                // It starts from nothing.
            }
        }
        setOnClickListener(v -> tapped());
    }

    private long counted() {
        return before + (since > 0 ? Math.max(0, System.currentTimeMillis() - since) : 0);
    }

    private void keep() {
        item.conf = "since=" + since + ";before=" + before;
        saved();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchX = e.getX();
        touchY = e.getY();
        return super.onTouchEvent(e);
    }

    private void tapped() {
        Haptics.tap(this);
        if (back.contains(touchX, touchY)) {
            since = 0;
            before = 0;
        } else if (since > 0) {
            before = counted();
            since = 0;
        } else {
            since = System.currentTimeMillis();
        }
        keep();
        removeCallbacks(tick);
        tick.run();
    }

    @Override
    protected void onShown() {
        removeCallbacks(tick);
        tick.run();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(tick);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        float pad = Ui.uf(22);
        long ms = counted();
        long s = ms / 1000;
        String time = s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
        String tenth = s >= 3600 ? "" : "." + ms / 100 % 10;

        // Side by side when the widget is wide, the keys under the time when it is not.
        boolean wide = w > h * 2.2f;
        float key = Math.min(Ui.uf(72), wide ? h - pad * 2 : h * 0.34f);
        float keysW = key * 2 + Ui.uf(12);
        float room = wide ? w - pad * 3 - keysW : w - pad * 2;
        float size = Math.min(wide ? h * 0.56f : h * 0.36f, Ui.uf(96));
        tp.setTypeface(Ui.light);
        tp.setTextSize(size);
        // Figures of one width, so that the time does not shake as it runs.
        tp.setFontFeatureSettings("tnum");
        float tw = tp.measureText(time) + (tenth.isEmpty() ? 0 : tp.measureText(tenth) * 0.62f);
        if (tw > room) {
            size *= room / tw;
            tp.setTextSize(size);
        }
        float timeW = tp.measureText(time);
        float left = wide ? pad : (w - timeW - (tenth.isEmpty() ? 0 : tp.measureText(tenth) * 0.62f)) / 2f;
        float base = wide ? h / 2f + size * 0.35f : (h - key - Ui.uf(14)) / 2f + size * 0.35f + Ui.uf(4);
        tp.setColor(since > 0 || ms == 0 ? look.text : look.textDim);
        c.drawText(time, left, base, tp);
        if (!tenth.isEmpty()) {
            tp.setTextSize(size * 0.62f);
            tp.setColor(look.textFaint);
            c.drawText(tenth, left + timeW, base, tp);
        }

        float top = wide ? (h - key) / 2f : h - pad - key + Ui.uf(4);
        float x = wide ? w - pad - keysW : (w - keysW) / 2f;
        go.set(x, top, x + key, top + key);
        back.set(x + key + Ui.uf(12), top, x + keysW, top + key);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(since > 0 ? look.key : look.accentFill);
        c.drawRoundRect(go, key * 0.36f, key * 0.36f, paint);
        if (since <= 0) look.rim(c, go, key * 0.36f, paint, 1f);
        paint.setColor(look.key);
        c.drawRoundRect(back, key * 0.36f, key * 0.36f, paint);
        float g = key * 0.42f;
        paint.setColor(since > 0 ? look.text : look.onAccent);
        Glyph.draw(c, Glyph.solid(since > 0 ? Glyph.PAUSE : Glyph.PLAY), go.centerX() - g / 2f, go.centerY() - g / 2f, g, paint,
                2f, scratch);
        paint.setColor(ms == 0 ? look.textFaint : look.text);
        Glyph.draw(c, Glyph.UNDO, back.centerX() - g / 2f, back.centerY() - g / 2f, g, paint, 2f, scratch);
        paint.setStyle(Paint.Style.FILL);
    }
}
