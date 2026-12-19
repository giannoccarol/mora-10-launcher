/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.People;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * The favourite contacts, each with its picture: a touch opens the person's card, with the ways
 * to reach them and their conversations in the Hub. The contacts are read while the page is in
 * sight, when the user allowed them.
 */
final class PeopleWidget extends MoraWidget {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private List<People.Person> people = new ArrayList<>();
    private final HashMap<Long, Bitmap> photos = new HashMap<>();
    private boolean read;
    private float touchX;
    private float touchY;
    private int cols = 4;
    private float cellW;
    private float cellH;

    PeopleWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_people));
        setOnClickListener(v -> {
            if (!People.allowed(home)) {
                home.requestPermissions(new String[] {android.Manifest.permission.READ_CONTACTS}, HomeActivity.REQ_CONTACTS);
                return;
            }
            if (cellW <= 0 || cellH <= 0) return;
            int i = (int) (touchY / cellH) * cols + (int) (touchX / cellW);
            if (i >= 0 && i < people.size()) home.showPerson(people.get(i).name, people.get(i));
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchX = e.getX();
        touchY = e.getY();
        return super.onTouchEvent(e);
    }

    @Override
    protected void onShown() {
        final Context c = getContext();
        if (!People.allowed(c)) {
            invalidate();
            return;
        }
        App.IO.execute(() -> {
            final List<People.Person> found = App.get().hub().people().favourites(12);
            final HashMap<Long, Bitmap> pics = new HashMap<>();
            for (People.Person p : found) {
                if (p.photo == null) continue;
                try (InputStream in = c.getContentResolver().openInputStream(p.photo)) {
                    Bitmap b = BitmapFactory.decodeStream(in);
                    if (b != null) pics.put(p.id, b);
                } catch (java.io.IOException | RuntimeException ignored) {
                    // The initial stands in.
                }
            }
            App.MAIN.post(() -> {
                people = found;
                photos.clear();
                photos.putAll(pics);
                read = true;
                invalidate();
            });
        });
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        Context ctx = getContext();
        float pad = Ui.uf(24);
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(24));
        if (!People.allowed(ctx)) {
            tp.setColor(look.accent);
            c.drawText(ctx.getString(R.string.hub_card_lookup), pad, h / 2f + Ui.uf(8), tp);
            return;
        }
        if (people.isEmpty()) {
            tp.setColor(look.textDim);
            if (read) c.drawText(ctx.getString(R.string.widget_people_none), pad, h / 2f + Ui.uf(8), tp);
            return;
        }
        // As many in a row as stand comfortably, in as many rows as the widget is tall.
        cols = Math.max(2, Math.min(people.size(), (int) (w / Ui.uf(150))));
        int rows = Math.max(1, (int) (h / Ui.uf(150)));
        cellW = w / (float) cols;
        cellH = h / (float) rows;
        float disc = Math.min(Ui.uf(84), Math.min(cellW - Ui.uf(30), cellH - Ui.uf(52)));
        for (int i = 0; i < people.size() && i < cols * rows; i++) {
            People.Person p = people.get(i);
            float cx = (i % cols + 0.5f) * cellW;
            float top = (i / cols) * cellH + (cellH - disc - Ui.uf(34)) / 2f;
            float cy = top + disc / 2f;
            Bitmap photo = photos.get(p.id);
            String name = p.name == null ? "" : p.name;
            if (photo != null) {
                BitmapShader shader = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                float scale = disc / Math.min(photo.getWidth(), photo.getHeight());
                matrix.setScale(scale, scale);
                matrix.postTranslate(cx - photo.getWidth() * scale / 2f, cy - photo.getHeight() * scale / 2f);
                shader.setLocalMatrix(matrix);
                paint.setColor(0xFFFFFFFF);
                paint.setShader(shader);
                c.drawCircle(cx, cy, disc / 2f, paint);
                paint.setShader(null);
            } else {
                paint.setColor(look.avatar(name));
                c.drawCircle(cx, cy, disc / 2f, paint);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(disc * 0.44f);
                tp.setColor(0xFFFFFFFF);
                String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.getDefault());
                c.drawText(initial, cx - tp.measureText(initial) / 2f, cy + disc * 0.16f, tp);
            }
            // The first name is enough under a picture.
            String first = name.contains(" ") ? name.substring(0, name.indexOf(' ')) : name;
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(21));
            tp.setColor(look.text);
            String shown = TextUtils.ellipsize(first, tp, cellW - Ui.uf(10), TextUtils.TruncateAt.END).toString();
            c.drawText(shown, cx - tp.measureText(shown) / 2f, top + disc + Ui.uf(28), tp);
        }
    }
}
