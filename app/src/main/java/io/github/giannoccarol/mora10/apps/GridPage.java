/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** One page of the home grid. Icons fill the cells row by row, as on BB10. */
public final class GridPage extends ViewGroup {
    /**
     * Units left free around the grid, as BB10 left them: 27 at the sides and above, 18 below,
     * with 18 between two icons and 9 between two rows. The cells here touch, so each takes half
     * of what lies between two of them, and that much less is left at the edges.
     */
    private static final float SIDE = 27 - 18 / 2f;
    private static final float ABOVE = 27 - 9 / 2f;
    private static final float BELOW = 18 - 9 / 2f;

    private final HomeActivity home;
    private int cols;
    private int rows;
    private List<Layout.Item> items = new ArrayList<>();
    /** This is the page of the most used apps: its icons are told so. */
    private boolean frequent;

    public GridPage(Context context, int cols, int rows) {
        super(context);
        home = (HomeActivity) context;
        this.cols = cols;
        this.rows = rows;
        setClipChildren(false);
        setFocusable(false);
    }

    public int capacity() {
        return cols * rows;
    }

    public GridPage frequent() {
        frequent = true;
        return this;
    }

    public List<Layout.Item> items() {
        return items;
    }

    /** Shows the given entries; with animate, icons slide from where they were. */
    public void bind(List<Layout.Item> list, AppModel model, boolean edit, boolean animate, Layout.Item hole) {
        HashMap<Layout.Item, float[]> old = new HashMap<>();
        HashMap<Layout.Item, IconView> before = new HashMap<>();
        Layout.Item focused = null;
        for (int i = 0; i < getChildCount(); i++) {
            IconView v = (IconView) getChildAt(i);
            if (animate) old.put(v.item, new float[] {v.getX(), v.getY()});
            if (v.isFocused()) focused = v.item;
            before.put(v.item, v);
        }
        removeAllViewsInLayout();
        items = list;
        int w = getWidth();
        int h = getHeight();
        for (int i = 0; i < list.size() && i < capacity(); i++) {
            Layout.Item it = list.get(i);
            IconView v = new IconView(getContext());
            v.item = it;
            v.frequent = frequent;
            if (frequent) v.setPinned(home.frequentPinned(it.key));
            if (it.isFolder()) v.bindFolder(it, model);
            else v.bindApp(model.get(it.key));
            v.setEdit(edit);
            v.setHole(it == hole);
            v.setBadge(home.badgeFor(it));
            addViewInLayout(v, -1, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT), true);
            v.goOn(before.get(it));
            if (w > 0 && h > 0) {
                place(v, i, w, h);
                float[] from = old.get(it);
                if (from != null && (from[0] != v.getLeft() || from[1] != v.getTop())) {
                    v.setTranslationX(from[0] - v.getLeft());
                    v.setTranslationY(from[1] - v.getTop());
                    v.animate().translationX(0).translationY(0).setDuration(Motion.OPEN)
                            .setInterpolator(Motion.CURVE).start();
                }
            }
            if (it == focused) v.requestFocus();
        }
        requestLayout();
        invalidate();
    }

    /**
     * Width of a column. A strip at the two sides is left free, so that the outer icons and their
     * names keep clear of the screen edge on narrow, dense screens too.
     */
    private int cellW(int w) {
        return Math.max(1, (w - 2 * Ui.u(SIDE)) / cols);
    }

    private int originX(int w) {
        return (w - cellW(w) * cols) / 2;
    }

    private int cellH(int h) {
        return Math.max(1, (h - Ui.u(ABOVE) - Ui.u(BELOW)) / rows);
    }

    private void place(View v, int index, int w, int h) {
        int cw = cellW(w);
        int ch = cellH(h);
        int x = originX(w) + (index % cols) * cw;
        int y = Ui.u(ABOVE) + (index / cols) * ch;
        v.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
        v.layout(x, y, x + cw, y + ch);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) place(getChildAt(i), i, r - l, b - t);
    }

    /**
     * Gets a few icons ready to be drawn, while nothing else is going on: a page seen for the first
     * time would otherwise make all it needs in the one frame it comes in with.
     *
     * @return true while there may be more to do
     */
    public boolean warm() {
        int done = 0;
        for (int i = 0; i < getChildCount() && done < 4; i++) if (((IconView) getChildAt(i)).warm()) done++;
        return done > 0;
    }

    public IconView viewFor(Layout.Item it) {
        for (int i = 0; i < getChildCount(); i++) {
            IconView v = (IconView) getChildAt(i);
            if (v.item == it) return v;
        }
        return null;
    }

    public IconView viewAt(int index) {
        return index >= 0 && index < getChildCount() ? (IconView) getChildAt(index) : null;
    }

    /** Cell index under a point given in this page's coordinates. */
    public int cellAt(float x, float y) {
        int cw = cellW(getWidth());
        int ch = cellH(getHeight());
        int col = Math.max(0, Math.min(cols - 1, (int) Math.floor((x - originX(getWidth())) / cw)));
        int row = Math.max(0, Math.min(rows - 1, (int) ((y - Ui.u(ABOVE)) / ch)));
        return row * cols + col;
    }

    public void cellRect(int index, Rect out) {
        int cw = cellW(getWidth());
        int ch = cellH(getHeight());
        int x = originX(getWidth()) + (index % cols) * cw;
        int y = Ui.u(ABOVE) + (index / cols) * ch;
        out.set(x, y, x + cw, y + ch);
    }

    public int cols() {
        return cols;
    }

    @Override
    public View focusSearch(View focused, int direction) {
        int i = indexOfChild(focused);
        int n = getChildCount();
        if (i < 0) return super.focusSearch(focused, direction);
        int col = i % cols;
        int row = i / cols;
        switch (direction) {
            case FOCUS_LEFT:
                if (col > 0) return getChildAt(i - 1);
                return home.focusFromPageEdge(this, row, -1, focused);
            case FOCUS_RIGHT:
                if (col < cols - 1 && i + 1 < n) return getChildAt(i + 1);
                return home.focusFromPageEdge(this, row, 1, focused);
            case FOCUS_UP:
                if (row > 0) return getChildAt(i - cols);
                return focused;
            case FOCUS_DOWN:
                if (i + cols < n) return getChildAt(i + cols);
                if ((n - 1) / cols > row) return getChildAt(n - 1);
                return home.focusDock(col, cols, focused);
            default:
                return super.focusSearch(focused, direction);
        }
    }

    /** The icon to focus when the trackpad enters this page from a neighbour. */
    public View entryFocus(int row, int fromDirection) {
        int n = getChildCount();
        if (n == 0) return null;
        int maxRow = (n - 1) / cols;
        int r = Math.min(row, maxRow);
        if (fromDirection > 0) return getChildAt(r * cols);
        return getChildAt(Math.min(n - 1, r * cols + cols - 1));
    }
}
