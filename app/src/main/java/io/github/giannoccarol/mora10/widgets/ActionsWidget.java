/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Torch;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.settings.Shortcuts;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * A row or two of keys for what is done most: the torch, and whatever the user puts there among
 * apps, numbers to call and the launcher's own actions (the same that a letter of the keyboard
 * can be given).
 */
final class ActionsWidget extends MoraWidget {
    private static final String TORCH = "torch";
    private static final String START = TORCH + ",act:search,act:compose,act:clock,act:calculator,act:camera";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private float touchX;
    private float touchY;
    private int cols = 3;
    private float cellW;
    private float cellH;
    private int pressed = -1;

    ActionsWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_actions));
        setOnClickListener(v -> {
            ArrayList<String> a = actions();
            int i = at(touchX, touchY);
            if (i < 0 || i >= a.size()) return;
            String action = a.get(i);
            if (TORCH.equals(action)) {
                Haptics.toggle(this, Torch.toggle(home) && Torch.isOn());
                invalidate();
            } else {
                Shortcuts.run(home, action);
            }
        });
    }

    private ArrayList<String> actions() {
        String conf = item.conf.isEmpty() ? START : item.conf;
        ArrayList<String> out = new ArrayList<>();
        for (String a : conf.split(",")) if (!a.trim().isEmpty()) out.add(a.trim());
        return out;
    }

    private int at(float x, float y) {
        if (cellW <= 0 || cellH <= 0) return -1;
        return (int) (y / cellH) * cols + (int) (x / cellW);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchX = e.getX();
        touchY = e.getY();
        int now = e.getActionMasked() == MotionEvent.ACTION_DOWN || e.getActionMasked() == MotionEvent.ACTION_MOVE
                ? at(touchX, touchY) : -1;
        if (now != pressed) {
            pressed = now;
            invalidate();
        }
        return super.onTouchEvent(e);
    }

    @Override
    public Runnable settings(final Context c, final Runnable changed) {
        return () -> edit(c, changed);
    }

    /** The keys, one a line: a touch takes one off, and a line at the end adds one. */
    private void edit(final Context c, final Runnable changed) {
        final ArrayList<String> a = actions();
        Sheet s = new Sheet(c, c.getString(R.string.widget_actions));
        s.note(c.getString(R.string.widget_actions_note));
        for (int i = 0; i < a.size(); i++) {
            final int at = i;
            s.choice(glyph(a.get(i)), null, label(c, a.get(i)), null, false, () -> {
                a.remove(at);
                save(a, changed);
                edit(c, changed);
            });
        }
        if (a.size() < 12) {
            if (!a.contains(TORCH)) {
                s.choice(Glyph.PLUS, null, c.getString(R.string.cmd_torch_on), null, false, () -> {
                    a.add(TORCH);
                    save(a, changed);
                    edit(c, changed);
                });
            }
            s.choice(Glyph.PLUS, null, c.getString(R.string.widget_actions_add), null, false,
                    () -> Shortcuts.choose(c, c.getString(R.string.widget_actions_add), false, null, action -> {
                        if (action != null) {
                            a.add(action);
                            save(a, changed);
                        }
                        edit(c, changed);
                    }));
        }
        s.show();
    }

    private void save(ArrayList<String> a, Runnable changed) {
        item.conf = a.isEmpty() ? "," : TextUtils.join(",", a);
        changed.run();
        invalidate();
    }

    private static String glyph(String action) {
        return TORCH.equals(action) ? Glyph.TORCH : Glyph.solid(Shortcuts.glyph(action));
    }

    private static String label(Context c, String action) {
        if (TORCH.equals(action)) return c.getString(R.string.widget_torch);
        return Shortcuts.describe(c, action);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        Context ctx = getContext();
        ArrayList<String> a = actions();
        if (a.isEmpty()) {
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(24));
            tp.setColor(look.textDim);
            c.drawText(ctx.getString(R.string.widget_actions_none), Ui.uf(24), h / 2f + Ui.uf(8), tp);
            return;
        }
        // Two rows once there is the height for them: keys about as tall as they are wide.
        int rows = Math.max(1, Math.min((int) (h / Ui.uf(84)), (a.size() + 1) / 2));
        cols = (int) Math.ceil(a.size() / (float) rows);
        cellW = w / (float) cols;
        cellH = h / (float) rows;
        for (int i = 0; i < a.size() && i < cols * rows; i++) {
            String action = a.get(i);
            float l = (i % cols) * cellW;
            float t = (i / cols) * cellH;
            boolean lit = TORCH.equals(action) && Torch.isOn();
            float m = Ui.uf(7);
            rect.set(l + m, t + m, l + cellW - m, t + cellH - m);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(lit ? look.accentFill : i == pressed ? look.tonal : look.key);
            c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
            if (lit) look.rim(c, rect, Ui.uf(Look.R_KEY), paint, 1f);
            int ink = lit ? look.onAccent : look.text;
            boolean named = cellH > Ui.uf(120) && cellW > Ui.uf(110);
            float g = Ui.uf(34);
            paint.setColor(ink);
            Glyph.draw(c, glyph(action), rect.centerX() - g / 2f, rect.centerY() - g / 2f - (named ? Ui.uf(14) : 0), g, paint,
                    2f, scratch);
            paint.setStyle(Paint.Style.FILL);
            if (named) {
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(19));
                tp.setColor(lit ? look.onAccent : look.textDim);
                String name = TextUtils.ellipsize(label(ctx, action), tp, rect.width() - Ui.uf(14), TextUtils.TruncateAt.END)
                        .toString();
                c.drawText(name, rect.centerX() - tp.measureText(name) / 2f, rect.centerY() + Ui.uf(34), tp);
            }
        }
    }
}
