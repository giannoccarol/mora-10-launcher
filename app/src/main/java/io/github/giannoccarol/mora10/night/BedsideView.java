/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.night;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.text.TextPaint;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.View;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.Agenda;

/**
 * The bedside clock: the time as large as the screen allows, the day, the next alarm and, on the
 * charger, how full the battery is. Grey on black, and never twice in quite the same place, for a
 * screen that is left on all night. It says when the phone rings, so that whoever shows it can go.
 */
final class BedsideView extends View {
    private static final int TIME = 0xB3FFFFFF;
    private static final int REST = 0x80FFFFFF;
    /** How often it looks whether the phone is ringing. */
    private static final long LISTEN_MS = 1500;

    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final AudioManager audio;
    private final Runnable ringing;
    private final Runnable minute = new Runnable() {
        @Override
        public void run() {
            invalidate();
            setContentDescription(DateFormat.getTimeFormat(getContext()).format(System.currentTimeMillis()));
            postDelayed(this, 60000 - System.currentTimeMillis() % 60000 + 30);
        }
    };
    private final Runnable listen = new Runnable() {
        @Override
        public void run() {
            int mode = audio == null ? AudioManager.MODE_NORMAL : audio.getMode();
            if (mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_IN_CALL) ringing.run();
            else postDelayed(this, LISTEN_MS);
        }
    };

    /** @param ringing run when a call comes in */
    BedsideView(Context context, Runnable ringing) {
        super(context);
        Ui.init(context);
        this.ringing = ringing;
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        setBackgroundColor(0xFF000000);
        // Opened with a key it has the focus, which would lighten the black.
        setDefaultFocusHighlightEnabled(false);
        text.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        minute.run();
        listen.run();
        if (Motion.on()) {
            setAlpha(0f);
            animate().alpha(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(minute);
        removeCallbacks(listen);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        Context ctx = getContext();
        int w = getWidth();
        int h = getHeight();
        long now = System.currentTimeMillis();
        // A step to the side with every minute, round a small loop that takes most of an hour.
        double turn = (now / 60000) % 48 / 48.0 * 2 * Math.PI;
        float cx = w / 2f + (float) Math.sin(turn) * Ui.uf(16);
        float cy = h / 2f + (float) Math.cos(turn * 3) * Ui.uf(16);

        // "9:41" without the AM or PM of a twelve-hour clock, which would only make it smaller.
        String time = DateFormat.format(DateFormat.is24HourFormat(ctx) ? "HH:mm" : "h:mm", now).toString();
        text.setTypeface(Ui.light);
        text.setTextSize(100f);
        float size = Math.min(100f * w * 0.78f / Math.max(1f, text.measureText("00:00")), h * 0.5f);
        text.setTextSize(size);
        text.setColor(TIME);
        c.drawText(time, cx, cy + size * 0.2f, text);

        text.setTypeface(Ui.regular);
        text.setColor(REST);
        text.setTextSize(Ui.uf(30));
        String day = DateUtils.formatDateTime(ctx, now, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_NO_YEAR);
        if (!day.isEmpty()) day = day.substring(0, 1).toUpperCase(java.util.Locale.getDefault()) + day.substring(1);
        float y = cy + size * 0.2f + Ui.uf(62);
        c.drawText(day, cx, y, text);

        long alarm = Agenda.nextAlarm(ctx);
        if (alarm > 0) {
            String at = (DateUtils.isToday(alarm) ? "" : DateUtils.formatDateTime(ctx, alarm,
                    DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY) + " ")
                    + DateFormat.getTimeFormat(ctx).format(alarm);
            y += Ui.uf(48);
            text.setTextSize(Ui.uf(26));
            float s = Ui.uf(26);
            float all = s + Ui.uf(10) + text.measureText(at);
            paint.setColor(REST);
            Glyph.draw(c, Glyph.CLOCK, cx - all / 2f, y - s * 0.86f, s, paint, 1.8f, scratch);
            c.drawText(at, cx + (s + Ui.uf(10)) / 2f, y, text);
        }

        int full = charged(ctx);
        if (full >= 0) {
            text.setTextSize(Ui.uf(24));
            float above = cy - size * 0.72f - Ui.uf(18);
            if (above > Ui.uf(40)) c.drawText(full + "%", cx, above, text);
        }
    }

    /** How full the battery is while the phone is on its charger, or -1. */
    private static int charged(Context c) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null || b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0) return -1;
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return level < 0 || scale <= 0 ? -1 : Math.round(level * 100f / scale);
    }
}
