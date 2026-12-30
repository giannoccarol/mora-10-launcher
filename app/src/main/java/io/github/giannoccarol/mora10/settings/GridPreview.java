/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.content.Context;
import android.graphics.Canvas;

import io.github.giannoccarol.mora10.Ui;

/** The home with the grid being chosen: so many columns and rows of icons of that size, with or without their names. */
final class GridPreview extends PhonePreview {
    private int cols;
    private int rows;
    private int percent;
    private boolean names;

    GridPreview(Context c) {
        super(c);
    }

    void set(int cols, int rows, int percent, boolean names) {
        boolean changed = this.cols != 0 && (cols != this.cols || rows != this.rows || percent != this.percent);
        this.cols = cols;
        this.rows = rows;
        this.percent = percent;
        this.names = names;
        if (changed) changed();
        invalidate();
    }

    @Override
    void drawScreen(Canvas c) {
        if (cols <= 0 || rows <= 0) return;
        float dock = sh * 0.13f;
        drawDock(c, dock);

        // The icons.
        float pad = sw * 0.05f;
        float gw = sw - 2 * pad;
        float gh = sh - dock - pad * 1.4f;
        float cw = gw / cols;
        float ch = gh / rows;
        float room = Math.min(cw, ch * (names ? 0.74f : 0.9f));
        float side = Math.min(room * 0.96f, room * 0.64f * percent / 100f);
        side *= 0.82f + 0.18f * moved();
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < cols; i++) {
                int n = j * cols + i;
                // The last page of a phone is rarely full: the last row stops half way.
                if (j == rows - 1 && rows > 1 && i > cols / 2) continue;
                float cx = sl + pad + cw * (i + 0.5f);
                float cy = st + pad * 0.9f + ch * (j + 0.5f) - (names ? ch * 0.08f : 0f);
                paint.setColor(COLOURS[(n * 4 + j) % COLOURS.length]);
                rect.set(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f);
                c.drawRoundRect(rect, side * 0.28f, side * 0.28f, paint);
                if (names) {
                    paint.setColor(0x99FFFFFF);
                    float lw = Math.min(cw * 0.56f, side * 0.9f);
                    float ly = cy + side / 2f + Math.max(Ui.uf(3), ch * 0.09f);
                    float lh = Math.max(Ui.uf(2), ch * 0.045f);
                    rect.set(cx - lw / 2f, ly, cx + lw / 2f, ly + lh);
                    c.drawRoundRect(rect, lh / 2f, lh / 2f, paint);
                }
            }
        }
    }
}
