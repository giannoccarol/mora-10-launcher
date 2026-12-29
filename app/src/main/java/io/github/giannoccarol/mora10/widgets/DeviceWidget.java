/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.text.format.Formatter;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

/**
 * The battery: how full it is, until when it lasts, and the last day hour by hour in columns of
 * grains with the hours to come beside them ({@link BatteryLog}). A touch on a column says how
 * full it was then. Under it, where there is room, its temperature and what it gives, and what is
 * free on the phone.
 */
final class DeviceWidget extends SpotWidget {
    /** Hours shown before this one, this one among them, and after it. */
    private static final int PAST = 18;
    private static final int AHEAD = 6;
    private static final int ALL = PAST + AHEAD;
    private static final int LEVEL = 100;
    private static final int FOOT = 101;

    private int level = -1;
    private boolean charging;
    private boolean full;
    private int temperature = Integer.MIN_VALUE;
    private int millivolts;
    /** The column that was touched, or -1. */
    private int chosen = -1;
    private long until;

    private final BroadcastReceiver battery = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            read(i);
        }
    };
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            removeCallbacks(this);
            if (!isShownNow()) return;
            change();
            postDelayed(this, 60000 - System.currentTimeMillis() % 60000 + 50);
        }
    };

    // Worked out in place().
    private boolean small;
    private float pad;
    private float gap;
    private float leftW;
    private float numberSize;
    private String number;
    private String when;
    private String what;
    private int first;
    private int rows;
    private float dot;
    private float gridLeft;
    private float gridTop;
    private float stepX;
    private float stepY;
    private float labelTop;
    private float footTop;
    private final int[] levels = new int[ALL];
    private final boolean[] up = new boolean[ALL];
    private final ArrayList<String[]> foot = new ArrayList<>();
    private String[] labels;
    private final float[][] dots = new float[4][ALL * 10 * 2];
    private final int[] counts = new int[4];

    DeviceWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_device));
    }

    private void read(Intent i) {
        if (i == null) return;
        level = BatteryLog.level(i);
        charging = BatteryLog.charging(i);
        full = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_FULL || charging && level >= 100;
        temperature = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        millivolts = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        final Context c = getContext().getApplicationContext();
        App.IO.execute(() -> {
            // Asked each time: the job is gone after a widget taken off and put back.
            BatteryLog.begin(c);
            BatteryLog.write(c, i);
            final long at = charging ? BatteryLog.full(c) : BatteryLog.lasts(c, level);
            App.MAIN.post(() -> {
                until = at;
                change();
            });
        });
        change();
    }

    @Override
    protected void onShown() {
        chosen = -1;
        read(getContext().registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
        tick.run();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(tick);
        try {
            getContext().unregisterReceiver(battery);
        } catch (RuntimeException ignored) {
            // Never registered.
        }
    }

    // ---- what there is to say ------------------------------------------------------------------

    /** The time a column stands for: the turn of its hour, and for the present one now. */
    private static long hour(int column, long now) {
        if (column == PAST - 1) return now;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.HOUR_OF_DAY, column - (PAST - 1));
        return c.getTimeInMillis();
    }

    private void measure(long now) {
        Context c = getContext();
        for (int i = 0; i < ALL; i++) {
            long at = hour(i, now);
            if (i < PAST - 1) {
                levels[i] = BatteryLog.at(c, at);
                up[i] = levels[i] >= 0 && BatteryLog.charged(c, at, at + DateUtils.HOUR_IN_MILLIS);
            } else if (i == PAST - 1) {
                levels[i] = level;
                up[i] = charging;
            } else {
                // Going on as now, in a straight line; not said when it is not known.
                levels[i] = level < 0 || until <= now ? full ? 100 : -1
                        : charging ? Math.min(100, Math.round(level + (100 - level) * (at - now) / (float) (until - now)))
                        : Math.max(0, Math.round(level * (1f - (at - now) / (float) (until - now))));
                up[i] = false;
            }
        }
    }

    /** "8:30", "tomorrow, 8:30", "Thu, 8:30". */
    private String moment(long at) {
        Context c = getContext();
        String time = DateFormat.getTimeFormat(c).format(at);
        if (DateUtils.isToday(at)) return time;
        String day = DateUtils.isToday(at - DateUtils.DAY_IN_MILLIS) ? lower(c.getString(R.string.tomorrow))
                : DateUtils.isToday(at + DateUtils.DAY_IN_MILLIS) ? lower(c.getString(R.string.yesterday))
                : DateUtils.formatDateTime(c, at, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY);
        return day + ", " + time;
    }

    private String state(int column) {
        return getContext().getString(levels[column] < 0 ? R.string.power_unknown : column >= PAST ? R.string.power_ahead
                : up[column] ? R.string.power_charging : R.string.power_battery);
    }

    private void say(long now) {
        Context c = getContext();
        if (chosen >= 0) {
            number = levels[chosen] < 0 ? "–" : String.valueOf(levels[chosen]);
            when = moment(hour(chosen, now));
            what = state(chosen);
            return;
        }
        number = level < 0 ? "–" : String.valueOf(level);
        boolean known = until > now && !full;
        when = c.getString(full ? R.string.power_full : charging ? known ? R.string.power_full_at : R.string.power_charging
                : known ? R.string.power_lasts : R.string.power_battery);
        what = known ? moment(until) : null;
    }

    /** An hour in the fewest letters the language writes one with: "22", "10 PM", "22 h". */
    private String brief(long at) {
        return DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(),
                DateFormat.is24HourFormat(getContext()) ? "H" : "h"), at).toString();
    }

    private void stats() {
        foot.clear();
        Context c = getContext();
        if (temperature != Integer.MIN_VALUE) {
            foot.add(new String[] {Glyph.THERMOMETER, String.format(Locale.getDefault(), "%d °C", Math.round(temperature / 10f)),
                    c.getString(R.string.power_cell)});
        }
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        int now = bm == null ? 0 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        int ma = now == Integer.MIN_VALUE ? 0 : Math.abs(now);
        // In millionths of an ampere; some phones say thousandths, and with the screen on none gives so few.
        if (ma >= 10000 || full) ma = Math.round(ma / 1000f);
        if (ma > 0) {
            foot.add(new String[] {Glyph.BOLT, String.format(Locale.getDefault(), "%d mA", ma),
                    c.getString(charging ? R.string.power_charging : R.string.power_use)});
        } else if (millivolts > 0) {
            foot.add(new String[] {Glyph.BOLT, String.format(Locale.getDefault(), "%.2f V", millivolts / 1000f),
                    c.getString(R.string.power_volts)});
        }
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            foot.add(new String[] {Glyph.STORAGE, Formatter.formatShortFileSize(c, fs.getAvailableBytes()),
                    c.getString(R.string.power_space)});
        } catch (RuntimeException ignored) {
            // The rest alone.
        }
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        foot.add(new String[] {Glyph.CHIP, Formatter.formatShortFileSize(c, m.availMem), c.getString(R.string.power_memory)});
    }

    // ---- where it goes -------------------------------------------------------------------------

    @Override
    protected void place(int w, int h) {
        long now = System.currentTimeMillis();
        float uw = w / Ui.uf(1);
        small = uw < 440;
        boolean tight = small ? uw < 320 : uw < 640;
        pad = Ui.uf(small ? (tight ? 16 : 18) : tight ? 22 : 26);
        measure(now);
        say(now);

        float bottom = h - pad;
        boolean stats = !small && h - pad * 2 > Ui.uf(220);
        float vg = Ui.uf(tight ? 12 : 16);
        if (stats) {
            stats();
            footTop = bottom - Ui.uf(49);
            bottom = footTop - vg * 2 - 1;
        }
        first = small ? 6 : 0;
        int n = ALL - first;
        float gridW;
        boolean grid;
        if (small) {
            gap = 0;
            leftW = w - pad * 2;
            numberSize = Ui.uf(tight ? 46 : 54);
            gridLeft = pad;
            gridW = w - pad * 2;
            gridTop = pad + numberSize + Ui.uf(12);
            grid = bottom - gridTop > Ui.uf(40);
            if (!grid) gridTop = bottom;
        } else {
            gap = Ui.uf(tight ? 20 : 26);
            leftW = Ui.uf(tight ? 158 : 184);
            numberSize = Math.min(Ui.uf(tight ? 74 : 90), (bottom - pad - Ui.uf(66)) / 0.92f);
            boolean low = numberSize < Ui.uf(40);
            if (low) numberSize = Ui.uf(48);
            gridLeft = pad + leftW + gap;
            gridW = w - pad - gridLeft;
            gridTop = pad;
            grid = true;
        }
        labels = null;
        if (!small && bottom - gridTop > Ui.uf(100)) {
            labelTop = bottom - Ui.uf(22);
            bottom = labelTop - Ui.uf(6);
            labels = new String[ALL];
            String far = brief(hour(0, now));
            labels[0] = DateUtils.isToday(hour(0, now)) ? far : lower(getContext().getString(R.string.yesterday)) + ", " + far;
            labels[6] = brief(hour(6, now));
            labels[12] = brief(hour(12, now));
            labels[PAST - 1] = getContext().getString(R.string.power_now);
            labels[ALL - 1] = brief(hour(ALL - 1, now));
        }
        rows = 0;
        if (grid) {
            float tall = bottom - gridTop;
            float wide = gridW / n;
            rows = tall / 10 >= wide * 0.82f ? 10 : tall / 5 >= wide * 0.82f ? 5 : 3;
            dot = Math.min(wide * 0.65f, tall / rows * 0.7f);
            stepX = (gridW - dot) / (n - 1);
            stepY = (tall - dot) / (rows - 1);
            fill();
            for (int i = first; i < ALL; i++) {
                final int at = i;
                float x = gridLeft + dot / 2f + (i - first) * stepX;
                spot(i, moment(hour(i, now)) + ", " + (levels[i] < 0 ? "" : levels[i] + " %, ") + state(i), x - stepX / 2f, gridTop,
                        x + stepX / 2f, bottom, () -> {
                            Haptics.tick(this);
                            chosen = chosen == at ? -1 : at;
                            change();
                        }).on = chosen == i;
            }
        }
        spot(LEVEL, number + " %, " + when + (what == null ? "" : " " + what), pad, pad, pad + leftW,
                small ? pad + numberSize : bottom, () -> {
                    if (chosen >= 0) {
                        chosen = -1;
                        change();
                    } else {
                        home.startSafely(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY), null);
                    }
                });
        if (stats) {
            float each = (w - pad * 2) / foot.size();
            for (int i = 0; i < foot.size(); i++) {
                String[] f = foot.get(i);
                final boolean room = f[0].equals(Glyph.STORAGE);
                spot(FOOT + i, f[1] + ", " + f[2], pad + each * i, footTop - Ui.uf(4), pad + each * (i + 1), h - pad + Ui.uf(4),
                        () -> home.startSafely(new Intent(room ? android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS
                                : Intent.ACTION_POWER_USAGE_SUMMARY), null));
            }
        } else {
            foot.clear();
        }
    }

    /** The grains by colour: empty, past, now or charging, to come. */
    private void fill() {
        java.util.Arrays.fill(counts, 0);
        for (int i = first; i < ALL; i++) {
            int on = levels[i] < 0 ? 0 : Math.max(1, Math.round(levels[i] * rows / 100f));
            int kind = i >= PAST ? 3 : chosen == i || (chosen < 0 && i == PAST - 1) || up[i] ? 2 : 1;
            float x = gridLeft + dot / 2f + (i - first) * stepX;
            for (int r = 0; r < rows; r++) {
                int k = r >= rows - on ? kind : 0;
                dots[k][counts[k] * 2] = x;
                dots[k][counts[k] * 2 + 1] = gridTop + dot / 2f + r * stepY;
                counts[k]++;
            }
        }
    }

    // ---- the drawing ---------------------------------------------------------------------------

    @Override
    protected void paint(Canvas c, int w, int h) {
        // How full, large, with its sign smaller after it.
        face(Ui.light, numberSize, look.text);
        tp.setLetterSpacing(-0.02f);
        float sign = numberSize * 0.45f;
        float wide = tp.measureText(number);
        float most = (small ? leftW * 0.5f : leftW) - sign * 1.05f;
        float size = wide > most ? numberSize * most / wide : numberSize;
        boolean low = !small && h - pad * 2 < Ui.uf(110);
        tp.setTextSize(size);
        wide = tp.measureText(number);
        float base = low ? h / 2f + size * 0.36f : base(pad, numberSize * (small ? 1f : 0.92f), size);
        tp.setColor(level >= 0 && level <= 15 && !charging && chosen < 0 ? look.danger : look.text);
        c.drawText(number, pad - size * 0.04f, base, tp);
        face(Ui.light, sign, look.textDim);
        c.drawText("%", pad + wide + sign * 0.2f, base, tp);

        if (small) {
            float room = w - pad * 2 - wide - sign * 1.4f;
            float y = pad + (numberSize - Ui.uf(what == null ? 24 : 48)) / 2f;
            face(Ui.regular, Ui.uf(19), look.textDim);
            if (what == null) face(Ui.semibold, Ui.uf(19), look.brightWords);
            String s = Ui.fit(when, tp, room, 0.8f);
            c.drawText(s, w - pad - tp.measureText(s), base(y, Ui.uf(24), Ui.uf(19)), tp);
            if (what != null) {
                face(Ui.semibold, Ui.uf(19), look.brightWords);
                s = Ui.fit(what, tp, room, 0.8f);
                c.drawText(s, w - pad - tp.measureText(s), base(y + Ui.uf(24), Ui.uf(24), Ui.uf(19)), tp);
            }
        } else if (!low) {
            float end = foot.isEmpty() ? h - pad : footTop - Ui.uf(w / Ui.uf(1) < 640 ? 24 : 32) - 1;
            float y = end - Ui.uf(what == null ? 31 : 59);
            face(Ui.semibold, Ui.uf(what == null ? 24 : 21), look.brightWords);
            c.drawText(Ui.fit(when, tp, leftW, 0.8f), pad, base(y, Ui.uf(28), Ui.uf(21)), tp);
            if (what != null) {
                face(Ui.semibold, Ui.uf(24), look.text);
                c.drawText(Ui.fit(what, tp, leftW, 0.8f), pad, base(y + Ui.uf(28), Ui.uf(31), Ui.uf(24)), tp);
            }
        }

        if (rows > 0) {
            int[] colours = {look.grain, look.accentLine, look.bright, Ui.blend(look.surface, look.text, 0.36f)};
            for (int k = 0; k < 4; k++) grains(c, dots[k], counts[k], dot, colours[k]);
            if (chosen >= PAST && levels[chosen] >= 0) {
                // The one that was touched among those to come: in the colour of the words.
                int on = Math.max(1, Math.round(levels[chosen] * rows / 100f));
                float[] p = new float[on * 2];
                for (int r = 0; r < on; r++) {
                    p[r * 2] = gridLeft + dot / 2f + (chosen - first) * stepX;
                    p[r * 2 + 1] = gridTop + dot / 2f + (rows - 1 - r) * stepY;
                }
                grains(c, p, on, dot, look.text);
            }
        }
        if (labels != null) {
            face(Ui.regular, Ui.uf(18), look.textDim);
            float by = base(labelTop, Ui.uf(22), Ui.uf(18));
            float right = w - pad;
            float from = 0;
            String last = labels[ALL - 1];
            float lastLeft = right - tp.measureText(last);
            for (int i = 0; i < ALL - 1; i++) {
                if (labels[i] == null) continue;
                float tw = tp.measureText(labels[i]);
                float x = i == 0 ? gridLeft : gridLeft + dot / 2f + i * stepX - tw / 2f;
                // One that would run into its neighbour is left out.
                if (x < from || x + tw > lastLeft - Ui.uf(10)) continue;
                c.drawText(labels[i], x, by, tp);
                from = x + tw + Ui.uf(10);
            }
            c.drawText(last, lastLeft, by, tp);
        }
        if (!foot.isEmpty()) {
            float line = footTop - Ui.uf(w / Ui.uf(1) < 640 ? 12 : 16) - 1;
            paint.setColor(look.line);
            c.drawRect(pad, line, w - pad, line + Math.max(1f, Ui.uf(1)), paint);
            // As far apart as their words leave them.
            float ic = Ui.uf(36);
            float[] wides = new float[foot.size()];
            float total = 0;
            for (int i = 0; i < wides.length; i++) {
                face(Ui.semibold, Ui.uf(22), look.text);
                float a = tp.measureText(foot.get(i)[1]);
                face(Ui.regular, Ui.uf(18), look.textDim);
                wides[i] = Math.max(a, tp.measureText(foot.get(i)[2])) + 1;
                total += wides[i];
            }
            // All of them in one size, the one that leaves some air between a figure and the next.
            float gap = Ui.uf(12);
            float words = w - pad * 2 - ic * wides.length - gap * (wides.length - 1);
            float fit = Math.max(0.74f, Math.min(1f, words / total));
            float share = Math.min(1f, words / (total * fit));
            float space = wides.length < 2 ? 0 : (w - pad * 2 - ic * wides.length - total * fit * share) / (wides.length - 1);
            float x = pad;
            for (int i = 0; i < wides.length; i++) {
                String[] f = foot.get(i);
                icon(c, f[0], x + Ui.uf(13), footTop + Ui.uf(25), Ui.uf(26), look.textDim);
                float most2 = wides[i] * fit * share + 1;
                face(Ui.semibold, Ui.uf(22) * Math.max(0.86f, fit), look.text);
                c.drawText(cut(f[1], most2 + gap / 2f), x + ic, base(footTop, Ui.uf(27), Ui.uf(22)), tp);
                face(Ui.regular, Ui.uf(18) * fit, look.textDim);
                c.drawText(cut(f[2], most2), x + ic, base(footTop + Ui.uf(27), Ui.uf(22), Ui.uf(18)), tp);
                x += ic + wides[i] * fit * share + space;
            }
        }
    }
}
