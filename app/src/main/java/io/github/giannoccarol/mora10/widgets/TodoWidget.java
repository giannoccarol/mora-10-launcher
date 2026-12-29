/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.InputType;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.widget.EditText;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.search.When;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.TimeZone;

/**
 * Things to do. The mark of each is pressed once it is done: it stays struck through until the
 * day is over, and then it leaves by itself. One that comes every day starts again instead, and
 * shows how its last seven days went. The words open it, to change it or take it away; the time
 * at the end of them ("call Anna 18:00") is shown apart.
 *
 * <p>They are kept with the widget, on the phone. Nothing rings: for that there are the alarms.
 */
final class TodoWidget extends SpotWidget {
    private static final int HEAD = 1;
    private static final int FIELD = 2;
    private static final int MORE = 3;
    private static final int MARK = 1000;
    private static final int WORDS = 2000;
    private static final int WEEK = 7;

    private static final class Thing {
        /** As it was typed, and without the time that was at its end. */
        String typed = "";
        String name = "";
        /** The time or day that was at its end; 0 for none. */
        long at;
        boolean timed;
        boolean daily;
        /** The days it was done, counted from 1970: for one that comes every day the last seven, else one. */
        final HashSet<Long> done = new HashSet<>();

        boolean done(long today) {
            return done.contains(today);
        }
    }

    private final ArrayList<Thing> things = new ArrayList<>();
    private long today;
    /** The one whose mark was just pressed, while it fills or empties. */
    private Thing turning;
    private final Motion.Level turn = Motion.Level.state(this);
    private final Runnable midnight = new Runnable() {
        @Override
        public void run() {
            removeCallbacks(this);
            if (!isShownNow()) return;
            tidy();
            change();
            long now = System.currentTimeMillis();
            long next = LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            postDelayed(this, next - now + 1000);
        }
    };

    // Worked out in place().
    private boolean small;
    private boolean tight;
    private float pad;
    private float headTop;
    private float headTall;
    private float top;
    private float row;
    private float mark;
    private float fieldTop;
    private float fieldTall;
    private boolean field;
    private final ArrayList<Thing> rows = new ArrayList<>();
    private int more;

    TodoWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_todo));
        load();
    }

    // ---- what is kept --------------------------------------------------------------------------

    private void load() {
        today = LocalDate.now().toEpochDay();
        things.clear();
        if (item.conf.isEmpty()) return;
        try {
            JSONArray all = new JSONArray(item.conf);
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.getJSONObject(i);
                Thing t = new Thing();
                t.typed = o.getString("typed");
                t.name = o.optString("name", t.typed);
                t.at = o.optLong("at");
                t.timed = o.optBoolean("timed");
                t.daily = o.optBoolean("daily");
                JSONArray d = o.optJSONArray("done");
                for (int k = 0; d != null && k < d.length(); k++) t.done.add(d.getLong(k));
                things.add(t);
            }
        } catch (JSONException e) {
            // A file changed by hand: what could be read stays.
        }
    }

    private void keep() {
        JSONArray all = new JSONArray();
        try {
            for (Thing t : things) {
                JSONObject o = new JSONObject();
                o.put("typed", t.typed);
                if (!t.name.equals(t.typed)) o.put("name", t.name);
                if (t.at != 0) o.put("at", t.at).put("timed", t.timed);
                if (t.daily) o.put("daily", true);
                if (!t.done.isEmpty()) o.put("done", new JSONArray(t.done));
                all.put(o);
            }
        } catch (JSONException e) {
            return;
        }
        item.conf = things.isEmpty() ? "" : all.toString();
        saved();
    }

    /** A new day: what was done leaves, what comes every day keeps its week. */
    private void tidy() {
        today = LocalDate.now().toEpochDay();
        boolean gone = things.removeIf(t -> !t.daily && !t.done.isEmpty() && !t.done(today));
        for (Thing t : things) gone |= t.done.removeIf(d -> d <= today - WEEK || d > today);
        if (gone) keep();
    }

    @Override
    protected void onShown() {
        midnight.run();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(midnight);
    }

    private void tick(Thing t) {
        boolean on = !t.done(today);
        if (on) t.done.add(today);
        else t.done.remove(today);
        turning = t;
        turn.jump(!on);
        turn.set(on);
        Haptics.toggle(this, on);
        keep();
        change();
    }

    // ---- the sheets ----------------------------------------------------------------------------

    @Override
    public Runnable settings(final Context c, final Runnable changed) {
        return this::list;
    }

    /** All of them, those there is no room for on the page too. */
    private void list() {
        Sheet s = new Sheet(home, home.getString(R.string.widget_todo));
        s.choice(Glyph.PLUS, null, home.getString(R.string.todo_add), null, false, () -> edit(null));
        for (Thing t : things) {
            String under = t.daily ? home.getString(R.string.todo_daily) + (t.at == 0 ? "" : ", " + moment(t)) : t.at == 0 ? null : moment(t);
            s.choice(null, null, t.name, under, t.done(today), () -> edit(t));
        }
        s.show();
    }

    private void edit(final Thing old) {
        Sheet s = new Sheet(home, home.getString(old == null ? R.string.todo_add : R.string.widget_todo));
        final boolean[] daily = {old != null && old.daily};
        final Sheet.Typed typed = text -> {
            if (text.isEmpty()) return;
            Thing t = old == null ? new Thing() : old;
            if (!text.equals(t.typed)) {
                t.typed = t.name = text;
                t.at = 0;
                t.timed = false;
                When.Moment m = When.moment(text, System.currentTimeMillis(), TimeZone.getDefault());
                // Only words with a time or a day after them: "18:00" alone is what is to be done.
                if (m != null && !m.title.trim().isEmpty() && !m.title.equals(text)) {
                    t.name = m.title;
                    t.at = m.at;
                    t.timed = m.timed;
                }
            }
            t.daily = daily[0];
            // No longer of every day: the days it was done on would make it look finished.
            if (!t.daily) t.done.removeIf(d -> d != today);
            if (old == null) things.add(t);
            keep();
            change();
        };
        final EditText e = s.field(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                home.getString(R.string.todo_hint), typed);
        if (old != null) {
            e.setText(old.typed);
            e.setSelection(old.typed.length());
        }
        s.toggle(null, home.getString(R.string.todo_daily), daily[0], on -> daily[0] = on);
        if (old != null) {
            s.key(home.getString(R.string.delete), false, true, () -> {
                things.remove(old);
                keep();
                change();
            });
        }
        s.key(home.getString(R.string.set_hub_quick_save), true, false, () -> typed.onTyped(e.getText().toString().trim()));
        s.show();
    }

    /** "18:00" for today, "Thu 18:00", "2 Jan". */
    private String moment(Thing t) {
        String time = t.timed ? DateFormat.getTimeFormat(home).format(t.at) : "";
        if (t.daily) return time;
        if (DateUtils.isToday(t.at)) return t.timed ? time : home.getString(R.string.today);
        long days = Math.abs(t.at - System.currentTimeMillis()) / DateUtils.DAY_IN_MILLIS;
        String day = DateUtils.formatDateTime(home, t.at, days < 6 ? DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY
                : DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_NO_YEAR | DateUtils.FORMAT_ABBREV_ALL);
        return t.timed && days < 6 ? day + " " + time : day;
    }

    private boolean late(Thing t) {
        return !t.daily && t.at != 0 && !t.done(today) && t.at < System.currentTimeMillis() && (t.timed || !DateUtils.isToday(t.at));
    }

    // ---- where it goes -------------------------------------------------------------------------

    private int doneNow() {
        int n = 0;
        for (Thing t : things) if (t.done(today)) n++;
        return n;
    }

    @Override
    protected void place(int w, int h) {
        float uw = w / Ui.uf(1);
        small = uw < 440;
        tight = small ? uw < 320 : uw < 640;
        pad = Ui.uf(small ? (tight ? 16 : 18) : tight ? 22 : 26);
        row = Ui.uf(small ? (tight ? 37 : 44) : tight ? 44 : 52);
        mark = Ui.uf(small ? 28 : 32);
        fieldTall = Ui.uf(54);
        float tall = h - pad * 2;
        // One row of the page has no room for a head.
        boolean head = tall > Ui.uf(110);
        headTall = head ? Ui.uf(small ? 30 : 36) : 0;
        headTop = pad;
        float gap = Ui.uf(small ? 6 : 10);
        top = pad + (head ? headTall + gap : 0);
        field = !small && tall - headTall - gap * 2 - fieldTall >= row * 1.6f;
        fieldTop = h - pad - fieldTall;
        float bottom = field ? fieldTop - gap : h - pad;
        int fit = Math.max(1, (int) ((bottom - top + Ui.uf(6)) / row));
        rows.clear();
        more = 0;
        int undone = 0;
        for (Thing t : things) if (!t.done(today)) undone++;
        if (small || things.size() > fit) {
            // What is left to do comes first; the one just marked stays under the finger that did it.
            for (Thing t : things) if (!t.done(today) || t == turning) rows.add(t);
            if (!small) for (Thing t : things) if (!rows.contains(t)) rows.add(t);
            if (rows.size() > fit) {
                int show = small || fit < 3 ? fit : fit - 1;
                more = small || fit < 3 ? 0 : rows.size() - show;
                while (rows.size() > show) rows.remove(rows.size() - 1);
            }
        } else {
            rows.addAll(things);
        }
        if (!head) top = (h - row * Math.max(1, rows.size())) / 2f;

        // A little wider than what is written, for the frame of the arrows.
        float air = Ui.uf(8);
        if (head) {
            spot(HEAD, home.getString(R.string.widget_todo) + ", " + home.getString(R.string.todo_count, doneNow(), things.size()),
                    pad - air, headTop, w - pad + air, headTop + headTall, this::list);
        }
        for (int i = 0; i < rows.size(); i++) {
            final Thing t = rows.get(i);
            float y = top + i * row;
            float split = pad + mark + Ui.uf(small ? 10 : 14);
            // On the small one a touch anywhere on the row does it.
            spot(MARK + i, t.name, pad - air, y, small ? w - pad + air : split - air, y + row, () -> tick(t)).on = t.done(today);
            if (!small) spot(WORDS + i, home.getString(R.string.todo_change) + ", " + t.name, split - air, y, w - pad + air, y + row,
                    () -> edit(t));
        }
        if (more > 0) {
            float y = top + rows.size() * row;
            spot(MORE, home.getString(R.string.todo_more, more), pad - air, y, w - pad + air, y + row, this::list);
        }
        if (field) {
            spot(FIELD, home.getString(R.string.todo_add), pad, fieldTop, w - pad, fieldTop + fieldTall, () -> edit(null));
        } else if (rows.isEmpty()) {
            spot(FIELD, home.getString(R.string.todo_add), pad, top, w - pad, h - pad, () -> edit(null));
        }
    }

    // ---- the drawing ---------------------------------------------------------------------------

    @Override
    protected void paint(Canvas c, int w, int h) {
        float right = w - pad;
        if (headTall > 0) {
            float x = right;
            int all = things.size();
            if (!small && all > 0) {
                face(Ui.regular, Ui.uf(20), look.textDim);
                String s = home.getString(R.string.todo_count, doneNow(), all);
                x -= tp.measureText(s);
                c.drawText(s, x, base(headTop, headTall, Ui.uf(20)), tp);
                x -= Ui.uf(12);
            }
            // A grain for each, as many as there is room for beside the name.
            float d = Ui.uf(12);
            float step = d + Ui.uf(6);
            int n = Math.min(all, small ? 7 : 12);
            for (int i = n - 1; i >= 0; i--) {
                Thing t = things.get(i);
                paint.setColor(Ui.blend(look.grain, look.accentLine, amount(t)));
                c.drawCircle(x - d / 2f, headTop + headTall / 2f, d / 2f, paint);
                x -= step;
            }
            float size = Ui.uf(small ? 25 : 30);
            face(Ui.light, size, look.text);
            c.drawText(Ui.fit(home.getString(R.string.widget_todo), tp, x - pad - Ui.uf(6), 0.8f), pad, base(headTop, headTall, size), tp);
        }
        if (rows.isEmpty()) {
            face(Ui.regular, Ui.uf(small ? 20 : 24), look.textDim);
            String s = home.getString(things.isEmpty() ? field ? R.string.todo_none : R.string.todo_add : R.string.todo_all_done);
            c.drawText(Ui.fit(s, tp, right - pad, 0.8f), pad, base(top, row, Ui.uf(small ? 20 : 24)), tp);
        }
        for (int i = 0; i < rows.size(); i++) row(c, rows.get(i), i, top + i * row, right);
        if (more > 0) {
            face(Ui.regular, Ui.uf(21), look.accent);
            c.drawText(home.getString(R.string.todo_more, more), pad + mark + Ui.uf(16), base(top + rows.size() * row, row, Ui.uf(21)), tp);
        }
        if (field) {
            float r = Ui.uf(Look.R_KEY);
            float keyLeft = right - fieldTall;
            float on = pressed(FIELD);
            paint.setColor(on == 0f ? look.key : Ui.blend(look.key, look.tonal, on));
            c.drawRoundRect(pad, fieldTop, keyLeft - Ui.uf(10), fieldTop + fieldTall, r, r, paint);
            face(Ui.regular, Ui.uf(22), look.textDim);
            c.drawText(Ui.fit(home.getString(R.string.todo_write), tp, keyLeft - Ui.uf(50) - pad, 0.8f), pad + Ui.uf(20),
                    base(fieldTop, fieldTall, Ui.uf(22)), tp);
            rect.set(keyLeft, fieldTop, right, fieldTop + fieldTall);
            paint.setColor(look.accentFill);
            c.drawRoundRect(rect, r, r, paint);
            look.rim(c, rect, r, paint, 1f);
            icon(c, Glyph.PLUS, rect.centerX(), rect.centerY(), Ui.uf(26), look.onAccent);
        }
    }

    /** How done it is, 0 to 1: between the two only while its mark turns. */
    private float amount(Thing t) {
        return t == turning ? turn.get() : t.done(today) ? 1f : 0f;
    }

    private void row(Canvas c, Thing t, int i, float y, float right) {
        float on = amount(t);
        float cx = pad + mark / 2f;
        float cy = y + row / 2f;
        float line = Ui.uf(2);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line);
        paint.setColor(Ui.blend(look.textDim, look.accentLine, Math.max(on, pressed(MARK + i))));
        c.drawCircle(cx, cy, mark / 2f - line / 2f, paint);
        paint.setStyle(Paint.Style.FILL);
        if (on > 0f) {
            paint.setColor(look.accentFill);
            c.drawCircle(cx, cy, mark / 2f * on, paint);
            if (on == 1f) look.rim(c, cx, cy, mark / 2f, paint);
            if (on > 0.5f) {
                paint.setColor(look.onAccent);
                Glyph.draw(c, Glyph.CHECK, cx - mark * 0.31f, cy - mark * 0.31f, mark * 0.62f, paint, 3f, scratch);
                paint.setStyle(Paint.Style.FILL);
            }
        }
        float x = pad + mark + Ui.uf(small ? 12 : 16);
        float end = right;
        if (!small && t.daily) {
            // Its last seven days, today the last of them.
            float d = Ui.uf(tight ? 11 : 13);
            float step = d + Ui.uf(6);
            for (int k = 0; k < WEEK; k++) {
                float gx = end - d / 2f - k * step;
                if (k == 0 && on < 1f) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(line);
                    paint.setColor(look.bright);
                    c.drawCircle(gx, cy, d / 2f - line / 2f, paint);
                    paint.setStyle(Paint.Style.FILL);
                    if (on == 0f) continue;
                }
                paint.setColor(k == 0 ? look.accentLine : t.done(today - k) ? look.accentLine : look.grain);
                c.drawCircle(gx, cy, d / 2f * (k == 0 ? on : 1f), paint);
            }
            end -= step * WEEK - Ui.uf(6) + Ui.uf(14);
        }
        if (!small && t.at != 0 && (t.timed || !t.daily)) {
            face(Ui.regular, Ui.uf(20), late(t) ? look.danger : look.textDim);
            String s = moment(t);
            float wide = tp.measureText(s);
            c.drawText(s, end - wide, base(y, row, Ui.uf(20)), tp);
            end -= wide + Ui.uf(14);
        }
        float size = Ui.uf(small ? 21 : 24);
        face(Ui.regular, size, Ui.blend(look.text, look.textDim, on));
        String s = cut(t.name, end - x);
        c.drawText(s, x, base(y, row, size), tp);
        if (on > 0f) {
            paint.setColor(look.textDim);
            float wide = tp.measureText(s) * on;
            c.drawRect(x, cy - line / 2f + Ui.uf(1), x + wide, cy + line / 2f + Ui.uf(1), paint);
        }
    }
}
