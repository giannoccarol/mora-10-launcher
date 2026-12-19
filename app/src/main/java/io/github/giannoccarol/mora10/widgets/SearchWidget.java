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

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

/** The search as a field to touch, for a phone without a keyboard to type on. */
final class SearchWidget extends MoraWidget {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();

    SearchWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.dock_search));
        setOnClickListener(v -> home.openSearch(""));
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        float m = Ui.uf(14);
        float bar = Math.min(h - m * 2, Ui.uf(76));
        rect.set(m, (h - bar) / 2f, w - m, (h + bar) / 2f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(look.key);
        c.drawRoundRect(rect, bar / 2f, bar / 2f, paint);
        float g = Ui.uf(30);
        paint.setColor(look.textDim);
        Glyph.draw(c, Glyph.SEARCH, rect.left + Ui.uf(24), h / 2f - g / 2f, g, paint, 2f, scratch);
        paint.setStyle(Paint.Style.FILL);
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(27));
        tp.setColor(look.textFaint);
        c.drawText(getContext().getString(R.string.search_hint), rect.left + Ui.uf(24) + g + Ui.uf(14), h / 2f + Ui.uf(9), tp);
    }
}
