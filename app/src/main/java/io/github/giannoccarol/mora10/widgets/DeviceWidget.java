/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.Formatter;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

/** The battery, as a ring that fills with it, and how much room is left on the phone. A touch opens the battery's page. */
final class DeviceWidget extends MoraWidget {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int level = -1;
    private boolean charging;
    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            read(i);
        }
    };

    DeviceWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_device));
        setOnClickListener(v -> home.startSafely(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY), null));
    }

    private void read(Intent i) {
        if (i == null) return;
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        level = scale <= 0 ? -1 : Math.round(100f * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / scale);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        invalidate();
    }

    @Override
    protected void onShown() {
        read(getContext().registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    @Override
    protected void onHidden() {
        try {
            getContext().unregisterReceiver(battery);
        } catch (RuntimeException ignored) {
            // Never registered.
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        Context ctx = getContext();
        float pad = Ui.uf(22);
        float gap = Ui.uf(20);
        String state = ctx.getString(charging ? R.string.widget_device_charging : R.string.widget_device_battery);
        String room = null;
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            room = ctx.getString(R.string.widget_device_free, Formatter.formatShortFileSize(ctx, fs.getAvailableBytes()));
        } catch (RuntimeException ignored) {
            // The battery alone.
        }
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(26));
        float words = tp.measureText(state);
        tp.setTextSize(Ui.uf(22));
        if (room != null) words = Math.max(words, tp.measureText(room));
        // The ring is as large as the words beside it allow.
        float r = Math.min(Math.min(h / 2f - Ui.uf(20), Ui.uf(70)), (w - pad * 2 - gap - words) / 2f);
        r = Math.max(r, Ui.uf(36));
        float cx = pad + r;
        float cy = h / 2f;
        rect.set(cx - r, cy - r, cx + r, cy + r);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Ui.uf(10));
        paint.setColor(look.line);
        c.drawCircle(cx, cy, r, paint);
        if (level >= 0) {
            paint.setColor(level <= 15 && !charging ? look.danger : look.accent);
            c.drawArc(rect, -90, 360f * level / 100f, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        String pct = level < 0 ? "–" : level + "%";
        tp.setTypeface(Ui.semibold);
        tp.setTextSize(r * 0.52f);
        tp.setColor(look.text);
        c.drawText(pct, cx - tp.measureText(pct) / 2f, cy + r * 0.18f, tp);

        float left = cx + r + gap;
        float fits = w - left - Ui.uf(14);
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(26));
        tp.setColor(look.text);
        c.drawText(TextUtils.ellipsize(state, tp, fits, TextUtils.TruncateAt.END).toString(), left,
                room == null ? cy + Ui.uf(9) : cy - Ui.uf(8), tp);
        if (room != null) {
            tp.setTextSize(Ui.uf(22));
            tp.setColor(look.textDim);
            c.drawText(TextUtils.ellipsize(room, tp, fits, TextUtils.TruncateAt.END).toString(), left, cy + Ui.uf(26), tp);
        }
    }
}
