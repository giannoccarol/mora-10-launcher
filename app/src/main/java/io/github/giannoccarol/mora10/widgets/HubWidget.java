/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.MotionEvent;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.Accounts;
import io.github.giannoccarol.mora10.hub.HubItem;
import io.github.giannoccarol.mora10.hub.HubStore;

import java.util.ArrayList;
import java.util.Locale;

/**
 * The Hub at a glance: how much is unread, and the newest entries, the unread ones first. A touch
 * on an entry opens it in the Hub; a touch on the top opens the Hub.
 */
final class HubWidget extends MoraWidget {
    private static final int HEAD = 62;
    private static final int ROW = 76;

    private final HubStore store = App.get().hub();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private final Matrix matrix = new Matrix();
    private final ArrayList<HubItem> rows = new ArrayList<>();
    private final Runnable changed = this::invalidate;
    private float touchY;

    HubWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.hub_title));
        setOnClickListener(v -> {
            int i = (int) ((touchY - Ui.uf(HEAD)) / Ui.uf(ROW));
            if (touchY >= Ui.uf(HEAD) && i >= 0 && i < rows.size()) home.openHubItem(rows.get(i));
            else home.openHub(false);
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchY = e.getY();
        return super.onTouchEvent(e);
    }

    @Override
    protected void onShown() {
        store.addListener(changed);
        store.faces().addListener(changed);
        invalidate();
    }

    @Override
    protected void onHidden() {
        store.removeListener(changed);
        store.faces().removeListener(changed);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        Context ctx = getContext();
        float pad = Ui.uf(24);
        // What fits: the unread first, then the newest of the rest.
        int fit = Math.max(1, (int) ((h - Ui.uf(HEAD) - Ui.uf(6)) / Ui.uf(ROW)));
        rows.clear();
        int unread = 0;
        for (HubItem it : store.items()) {
            if (it.later > 0) continue;
            if (it.unread) {
                unread++;
                if (rows.size() < fit) rows.add(it);
            }
        }
        for (HubItem it : store.items()) {
            if (rows.size() >= fit) break;
            if (it.later == 0 && !it.unread) rows.add(it);
        }

        tp.setTypeface(Ui.light);
        tp.setTextSize(Ui.uf(32));
        tp.setColor(look.text);
        c.drawText(ctx.getString(R.string.hub_title), pad, Ui.uf(44), tp);
        if (unread > 0) {
            String n = String.valueOf(unread);
            tp.setTypeface(Ui.semibold);
            tp.setTextSize(Ui.uf(22));
            float pw = tp.measureText(n) + Ui.uf(28);
            rect.set(w - pad - pw, Ui.uf(17), w - pad, Ui.uf(51));
            paint.setColor(look.tonal);
            c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
            tp.setColor(look.tonalText);
            c.drawText(n, w - pad - pw + Ui.uf(14), Ui.uf(42), tp);
        }
        if (rows.isEmpty()) {
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(24));
            tp.setColor(look.textDim);
            c.drawText(ctx.getString(R.string.hub_empty), pad, Ui.uf(HEAD) + Ui.uf(40), tp);
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            HubItem it = rows.get(i);
            float top = Ui.uf(HEAD) + i * Ui.uf(ROW);
            float disc = Ui.uf(48);
            float ax = pad;
            float ay = top + (Ui.uf(ROW) - disc) / 2f;
            String name = TextUtils.isEmpty(it.title) ? Accounts.label(ctx, it.pkg) : it.title;
            Bitmap face = it.kind == HubItem.KIND_NOTIFICATION ? null : store.faces().get(it.face);
            Bitmap icon = Accounts.icon(ctx, it.pkg);
            if (face != null) {
                BitmapShader shader = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                matrix.setScale(disc / face.getWidth(), disc / face.getHeight());
                matrix.postTranslate(ax, ay);
                shader.setLocalMatrix(matrix);
                paint.setColor(0xFFFFFFFF);
                paint.setShader(shader);
                c.drawCircle(ax + disc / 2f, ay + disc / 2f, disc / 2f, paint);
                paint.setShader(null);
            } else if (it.kind == HubItem.KIND_NOTIFICATION && icon != null) {
                rect.set(ax + Ui.uf(2), ay + Ui.uf(2), ax + disc - Ui.uf(2), ay + disc - Ui.uf(2));
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, null, rect, paint);
            } else {
                paint.setColor(look.avatar(it.conv != null ? it.conv : name));
                c.drawCircle(ax + disc / 2f, ay + disc / 2f, disc / 2f, paint);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(23));
                tp.setColor(0xFFFFFFFF);
                String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.getDefault());
                c.drawText(initial, ax + disc / 2f - tp.measureText(initial) / 2f, ay + disc / 2f + Ui.uf(8), tp);
            }
            String when = DateUtils.isToday(it.time) ? DateFormat.getTimeFormat(ctx).format(it.time)
                    : DateUtils.formatDateTime(ctx, it.time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_NUMERIC_DATE
                            | DateUtils.FORMAT_NO_YEAR);
            tp.setTypeface(it.unread ? Ui.semibold : Ui.regular);
            tp.setTextSize(Ui.uf(19));
            tp.setColor(it.unread ? look.accent : look.textFaint);
            float tw = tp.measureText(when);
            c.drawText(when, w - pad - tw, top + Ui.uf(32), tp);
            float left = ax + disc + Ui.uf(16);
            tp.setTextSize(Ui.uf(25));
            tp.setColor(look.text);
            c.drawText(TextUtils.ellipsize(name, tp, w - pad - tw - Ui.uf(12) - left, TextUtils.TruncateAt.END).toString(),
                    left, top + Ui.uf(33), tp);
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(21));
            tp.setColor(look.textDim);
            String body = it.text == null ? "" : it.text.replace('\n', ' ');
            if (body.isEmpty() && it.pic != null) body = ctx.getString(R.string.hub_picture);
            c.drawText(TextUtils.ellipsize(body, tp, w - pad - left, TextUtils.TruncateAt.END).toString(), left,
                    top + Ui.uf(60), tp);
            if (i < rows.size() - 1) {
                paint.setColor(look.line);
                c.drawRect(left, top + Ui.uf(ROW) - Math.max(1, Ui.u(1.5f)), w - pad, top + Ui.uf(ROW), paint);
            }
        }
    }
}
