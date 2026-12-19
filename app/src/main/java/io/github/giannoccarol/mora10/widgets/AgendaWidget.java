/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.provider.CalendarContract;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.MotionEvent;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.Agenda;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What is coming up: today's date and the next appointments of the week, each with its hour and
 * the colour of its calendar. A touch on one opens it; a touch on the date opens the calendar on
 * a new appointment. The calendar is read while the page is in sight, and nothing of it is kept.
 */
final class AgendaWidget extends MoraWidget {
    private static final int HEAD = 62;
    private static final int ROW = 62;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private List<Agenda.Event> events = new ArrayList<>();
    private boolean read;
    private float touchY;
    private final Runnable again = this::reload;

    AgendaWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_agenda));
        setOnClickListener(v -> {
            if (!Agenda.allowed(home)) {
                home.requestPermissions(new String[] {android.Manifest.permission.READ_CALENDAR}, HomeActivity.REQ_CALENDAR);
                return;
            }
            int i = (int) ((touchY - Ui.uf(HEAD)) / Ui.uf(ROW));
            if (touchY >= Ui.uf(HEAD) && i >= 0 && i < events.size() && i < fit()) {
                Agenda.Event e = events.get(i);
                home.startSafely(new Intent(Intent.ACTION_VIEW, Agenda.uriOf(e))
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end), null);
            } else {
                home.startSafely(new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI), null);
            }
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchY = e.getY();
        return super.onTouchEvent(e);
    }

    private int fit() {
        return Math.max(1, (int) ((getHeight() - Ui.uf(HEAD) - Ui.uf(8)) / Ui.uf(ROW)));
    }

    private void reload() {
        removeCallbacks(again);
        if (!isShownNow()) return;
        Agenda.load(getContext(), 7, found -> {
            events = found;
            read = true;
            invalidate();
        });
        // The hours pass: what is over leaves the list.
        postDelayed(again, 5 * 60 * 1000);
    }

    @Override
    protected void onShown() {
        reload();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(again);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        Context ctx = getContext();
        float pad = Ui.uf(24);
        long now = System.currentTimeMillis();
        String day = DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_NO_YEAR);
        if (!day.isEmpty()) day = day.substring(0, 1).toUpperCase(Locale.getDefault()) + day.substring(1);
        tp.setTypeface(Ui.light);
        tp.setTextSize(Ui.uf(30));
        tp.setColor(look.text);
        c.drawText(TextUtils.ellipsize(day, tp, w - pad * 2, TextUtils.TruncateAt.END).toString(), pad, Ui.uf(44), tp);

        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(24));
        tp.setColor(look.textDim);
        if (!Agenda.allowed(ctx)) {
            tp.setColor(look.accent);
            c.drawText(ctx.getString(R.string.agenda_allow), pad, Ui.uf(HEAD) + Ui.uf(40), tp);
            return;
        }
        if (events.isEmpty()) {
            if (read) c.drawText(ctx.getString(R.string.agenda_empty), pad, Ui.uf(HEAD) + Ui.uf(40), tp);
            return;
        }
        long today = Agenda.today();
        int n = Math.min(fit(), events.size());
        for (int i = 0; i < n; i++) {
            Agenda.Event e = events.get(i);
            float top = Ui.uf(HEAD) + i * Ui.uf(ROW);
            rect.set(pad, top + Ui.uf(10), pad + Ui.uf(6), top + Ui.uf(ROW) - Ui.uf(10));
            paint.setColor(e.color);
            c.drawRoundRect(rect, Ui.uf(3), Ui.uf(3), paint);
            long days = Math.max(0, (Math.max(e.begin, today) - today) / DateUtils.DAY_IN_MILLIS);
            String when = e.allDay ? ctx.getString(R.string.agenda_all_day) : DateFormat.getTimeFormat(ctx).format(e.begin);
            String which = days == 0 ? "" : days == 1 ? ctx.getString(R.string.tomorrow)
                    : DateUtils.formatDateTime(ctx, e.begin, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY);
            float x = pad + Ui.uf(22);
            tp.setTypeface(Ui.semibold);
            tp.setTextSize(Ui.uf(21));
            tp.setColor(look.text);
            c.drawText(when, x, which.isEmpty() ? top + Ui.uf(38) : top + Ui.uf(28), tp);
            if (!which.isEmpty()) {
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(18));
                tp.setColor(look.textFaint);
                c.drawText(which, x, top + Ui.uf(50), tp);
            }
            float left = x + Ui.uf(124);
            String title = TextUtils.isEmpty(e.title) ? ctx.getString(R.string.agenda_untitled) : e.title;
            boolean where = !TextUtils.isEmpty(e.place);
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(25));
            tp.setColor(look.text);
            c.drawText(TextUtils.ellipsize(title, tp, w - pad - left, TextUtils.TruncateAt.END).toString(), left,
                    where ? top + Ui.uf(28) : top + Ui.uf(39), tp);
            if (where) {
                tp.setTextSize(Ui.uf(19));
                tp.setColor(look.textDim);
                c.drawText(TextUtils.ellipsize(e.place, tp, w - pad - left, TextUtils.TruncateAt.END).toString(), left,
                        top + Ui.uf(51), tp);
            }
        }
    }
}
