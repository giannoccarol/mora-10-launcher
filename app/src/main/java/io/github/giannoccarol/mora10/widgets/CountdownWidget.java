/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.text.InputType;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.widget.EditText;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.search.When;

import java.util.TimeZone;

/**
 * The days left to a day that matters. It is set by typing what it is and when, the way the
 * search reads a new appointment: "holiday 14 august", "exam 3/2/2027".
 */
final class CountdownWidget extends MoraWidget {
    private final TextPaint tp = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private Runnable edit;
    private final Runnable midnight = new Runnable() {
        @Override
        public void run() {
            invalidate();
            if (isShownNow()) postDelayed(this, 60 * 60 * 1000);
        }
    };

    CountdownWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_countdown));
    }

    @Override
    protected void onShown() {
        removeCallbacks(midnight);
        midnight.run();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(midnight);
    }

    @Override
    public Runnable settings(final Context c, final Runnable changed) {
        edit = () -> {
            Sheet s = new Sheet(c, c.getString(R.string.widget_countdown));
            s.note(c.getString(R.string.widget_countdown_note));
            final Sheet.Typed done = text -> {
                When.Moment m = When.moment(text, System.currentTimeMillis(), TimeZone.getDefault());
                if (m == null) return;
                // What it is, and its day: kept as the day's time and the name.
                item.conf = m.at + "|" + m.title;
                changed.run();
                invalidate();
            };
            final EditText field = s.field(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                    c.getString(R.string.widget_countdown_hint), done);
            s.key(c.getString(R.string.set_hub_quick_save), true, false, () -> done.onTyped(field.getText().toString().trim()));
            s.show();
        };
        setOnClickListener(v -> edit.run());
        return edit;
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        Context ctx = getContext();
        float pad = Ui.uf(26);
        int bar = item.conf.indexOf('|');
        long at = 0;
        try {
            if (bar > 0) at = Long.parseLong(item.conf.substring(0, bar));
        } catch (NumberFormatException ignored) {
            // Not set yet.
        }
        if (at == 0) {
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(25));
            tp.setColor(look.textFaint);
            c.drawText(Ui.fit(ctx.getString(R.string.widget_countdown_unset), tp, w - pad * 2, 0.7f), pad, h / 2f + Ui.uf(8), tp);
            return;
        }
        String name = item.conf.substring(bar + 1);
        java.util.Calendar today = java.util.Calendar.getInstance();
        today.set(java.util.Calendar.HOUR_OF_DAY, 12);
        today.set(java.util.Calendar.MINUTE, 0);
        today.set(java.util.Calendar.SECOND, 0);
        long days = Math.round((at - today.getTimeInMillis()) / 86400000.0);
        String big = String.valueOf(Math.abs(days));
        float size = Math.min(h * 0.5f, Ui.uf(110));
        tp.setTypeface(Ui.light);
        tp.setTextSize(size);
        tp.setColor(look.text);
        float bw = tp.measureText(big);
        c.drawText(big, pad, h / 2f + size * 0.34f, tp);
        float left = pad + bw + Ui.uf(20);
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(24));
        tp.setColor(look.textDim);
        String what = ctx.getString(days == 0 ? R.string.widget_countdown_today
                : days > 0 ? (days == 1 ? R.string.widget_countdown_day : R.string.widget_countdown_days)
                : R.string.widget_countdown_since);
        c.drawText(TextUtils.ellipsize(what, tp, w - left - Ui.uf(14), TextUtils.TruncateAt.END).toString(), left,
                h / 2f - Ui.uf(8), tp);
        tp.setTypeface(Ui.semibold);
        tp.setTextSize(Ui.uf(27));
        tp.setColor(look.text);
        c.drawText(TextUtils.ellipsize(name, tp, w - left - Ui.uf(14), TextUtils.TruncateAt.END).toString(), left,
                h / 2f + Ui.uf(26), tp);
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(20));
        tp.setColor(look.textFaint);
        // The day with its year, then without, then without the weekday: the longest that fits.
        String day = null;
        for (int flags : new int[] {DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_YEAR,
                DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_NO_YEAR, DateUtils.FORMAT_NO_YEAR}) {
            day = DateUtils.formatDateTime(ctx, at, flags | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_ALL);
            if (tp.measureText(day) <= w - left - Ui.uf(14)) break;
        }
        c.drawText(TextUtils.ellipsize(day, tp, w - left - Ui.uf(14), TextUtils.TruncateAt.END).toString(), left,
                h / 2f + Ui.uf(56), tp);
    }
}
