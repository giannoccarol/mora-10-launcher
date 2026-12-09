/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.content.Context;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** The Active Frames page: open apps as a two-column grid, newest first, up to eight. */
public final class FramesPage extends FrameLayout {
    private final HomeActivity home;
    private final ScrollView scroll;
    private final Grid grid;
    private final TextView empty;
    private List<FrameInfo> frames = new ArrayList<>();
    private int viewport;

    public FramesPage(Context context) {
        super(context);
        home = (HomeActivity) context;
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        grid = new Grid(context);
        scroll.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        empty = Ui.label(context, 26, 0xB3FFFFFF, Ui.light);
        empty.setText(R.string.frames_empty);
        empty.setGravity(Gravity.CENTER);
        empty.setShadowLayer(Ui.uf(4), 0, Ui.uf(1), 0xCC000000);
        Ui.pad(empty, 60, 0, 60, 0);
        addView(empty, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
    }

    public List<FrameInfo> frames() {
        return frames;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Tile height follows the page height (two rows per page): lay the grid out again when the
        // page is resized, for instance while a soft keyboard comes and goes.
        viewport = h;
        post(grid::requestLayout);
    }

    @Override
    public boolean canScrollVertically(int direction) {
        return scroll.canScrollVertically(direction);
    }

    public void scrollToTop() {
        scroll.scrollTo(0, 0);
    }

    public void bind(List<FrameInfo> list, boolean animate) {
        HashMap<String, FrameView> old = new HashMap<>();
        HashMap<String, float[]> oldPos = new HashMap<>();
        String focusedKey = null;
        for (int i = 0; i < grid.getChildCount(); i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            old.put(v.info.key(), v);
            oldPos.put(v.info.key(), new float[] {v.getX(), v.getY()});
            if (v.isFocused()) focusedKey = v.info.key();
        }
        boolean hadFocus = focusedKey != null;
        grid.removeAllViewsInLayout();
        frames = list;
        for (int i = 0; i < list.size(); i++) {
            FrameInfo f = list.get(i);
            FrameView v = old.remove(f.key());
            boolean fresh = v == null;
            if (fresh) v = new FrameView(getContext());
            else {
                v.animate().cancel();
                if (f.thumb == null && v.info.thumb != null) {
                    f.thumb = v.info.thumb;
                    f.thumbTop = v.info.thumbTop;
                }
            }
            v.bind(f);
            v.setAlpha(1f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.setTranslationX(0);
            v.setTranslationY(0);
            v.setBadge(home.hubUnreadFor(f.pkg));
            v.setSnippet(f.thumb == null ? home.hubSnippetFor(f.pkg) : null);
            grid.put(v);
            final FrameView view = v;
            if (f.thumb == null || fresh) home.tasks().loadThumb(f, view::invalidate);
        }
        empty.setVisibility(list.isEmpty() ? VISIBLE : GONE);
        grid.requestLayout();
        grid.invalidate();
        if (grid.getWidth() > 0) {
            grid.measure(MeasureSpec.makeMeasureSpec(grid.getWidth(), MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
            grid.layout(grid.getLeft(), grid.getTop(), grid.getRight(), grid.getTop() + grid.getMeasuredHeight());
            for (int i = 0; i < grid.getChildCount() && animate; i++) {
                FrameView v = (FrameView) grid.getChildAt(i);
                float[] from = oldPos.get(v.info.key());
                if (from == null) {
                    // A new frame arrives with a small pop.
                    v.setPivotX(v.getWidth() / 2f);
                    v.setPivotY(v.getHeight() / 2f);
                    v.setAlpha(0f);
                    v.setScaleX(0.82f);
                    v.setScaleY(0.82f);
                    v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(190)
                            .setInterpolator(new DecelerateInterpolator(1.6f)).start();
                } else if (from[0] != v.getLeft() || from[1] != v.getTop()) {
                    v.setTranslationX(from[0] - v.getLeft());
                    v.setTranslationY(from[1] - v.getTop());
                    v.animate().translationX(0).translationY(0).setDuration(220)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }
            }
        }
        if (hadFocus) {
            FrameView v = viewFor(focusedKey);
            if (v == null && grid.getChildCount() > 0) v = (FrameView) grid.getChildAt(0);
            if (v != null) v.requestFocus();
            else home.focusAfterFramesEmpty();
        }
    }

    public void refreshHubInfo() {
        for (int i = 0; i < grid.getChildCount(); i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            v.setBadge(home.hubUnreadFor(v.info.pkg));
            v.setSnippet(v.info.thumb == null ? home.hubSnippetFor(v.info.pkg) : null);
        }
    }

    public FrameView viewFor(String key) {
        for (int i = 0; i < grid.getChildCount(); i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            if (v.info.key().equals(key)) return v;
        }
        return null;
    }

    public FrameView viewForTask(int taskId, String pkg) {
        for (int i = 0; i < grid.getChildCount(); i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            if (taskId >= 0 && v.info.taskId == taskId) return v;
        }
        for (int i = 0; i < grid.getChildCount() && pkg != null; i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            if (pkg.equals(v.info.pkg)) return v;
        }
        return null;
    }

    public View firstFrame() {
        return grid.getChildCount() > 0 ? grid.getChildAt(0) : null;
    }

    public int count() {
        return grid.getChildCount();
    }

    /** Screen rectangle of a grid slot, whether or not a frame is in it yet. */
    public void slotOnScreen(int index, Rect out) {
        int[] loc = new int[2];
        grid.getLocationOnScreen(loc);
        grid.slot(index, out);
        out.offset(loc[0], loc[1]);
    }

    private final class Grid extends ViewGroup {
        Grid(Context context) {
            super(context);
            setClipChildren(false);
        }

        private int gap() {
            return Ui.u(18);
        }

        private int side() {
            return Ui.widthUnits() < 620 ? Ui.u(18) : Ui.u(40);
        }

        private int top() {
            return Ui.u(10);
        }

        void put(View v) {
            addViewInLayout(v, -1, new LayoutParams(1, 1), true);
        }

        private int tileW(int w) {
            return (w - 2 * side() - gap()) / 2;
        }

        private int tileH() {
            int page = viewport > 0 ? viewport : Ui.u(580);
            // Two rows fill the page; on tall screens tiles stay close to the square device's shape.
            int h = Math.max(Ui.u(120), (page - 2 * top() - gap()) / 2);
            int max = Math.round(tileW(getWidthOrScreen()) * 0.83f);
            return Math.min(h, max);
        }

        private int getWidthOrScreen() {
            return getWidth() > 0 ? getWidth() : Ui.screenW;
        }

        void slot(int index, Rect out) {
            int w = getWidthOrScreen();
            int tw = tileW(w);
            int th = tileH();
            int col = index % 2;
            int row = index / 2;
            int left = side() + col * (tw + gap());
            int top = top() + row * (th + gap());
            out.set(left, top, left + tw, top + th);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int rows = (getChildCount() + 1) / 2;
            int th = tileH();
            int tw = tileW(w);
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(tw, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(th, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(w, rows == 0 ? 0 : 2 * top() + rows * th + (rows - 1) * gap());
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            Rect rc = new Rect();
            for (int i = 0; i < getChildCount(); i++) {
                slot(i, rc);
                View v = getChildAt(i);
                v.measure(MeasureSpec.makeMeasureSpec(rc.width(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(rc.height(), MeasureSpec.EXACTLY));
                v.layout(rc.left, rc.top, rc.right, rc.bottom);
            }
        }

        @Override
        public View focusSearch(View focused, int direction) {
            int i = indexOfChild(focused);
            int n = getChildCount();
            if (i < 0) return super.focusSearch(focused, direction);
            switch (direction) {
                case FOCUS_LEFT:
                    if (i % 2 == 1) return getChildAt(i - 1);
                    home.openHub(true);
                    return focused;
                case FOCUS_RIGHT:
                    if (i % 2 == 0 && i + 1 < n) return getChildAt(i + 1);
                    return home.focusFromFramesEdge(focused);
                case FOCUS_UP:
                    return i >= 2 ? getChildAt(i - 2) : focused;
                case FOCUS_DOWN:
                    if (i + 2 < n) return getChildAt(i + 2);
                    if ((n - 1) / 2 > i / 2) return getChildAt(n - 1);
                    return home.focusDock(i % 2, 2, focused);
                default:
                    return super.focusSearch(focused, direction);
            }
        }
    }
}
