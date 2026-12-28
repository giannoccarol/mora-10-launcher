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
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.EmptyState;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.PageScroll;
import io.github.giannoccarol.mora10.Picture;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** The Active Frames page: open apps as a grid of two or three in a row, newest first, up to eight. */
public final class FramesPage extends FrameLayout {
    private final HomeActivity home;
    private final ScrollView scroll;
    private final Grid grid;
    private final EmptyState empty;
    private List<FrameInfo> frames = new ArrayList<>();
    private int viewport;

    public FramesPage(Context context) {
        super(context);
        home = (HomeActivity) context;
        scroll = new PageScroll(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        // A frame on its way back from the size of the page is larger than the rows it returns to.
        scroll.setClipChildren(false);
        // Still seen by accessibility services, which scroll the frames as a finger does.
        scroll.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        grid = new Grid(context);
        scroll.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        empty = new EmptyState(context, null);
        empty.set(Picture.SPOT_FRAMES, context.getString(R.string.frames_empty),
                context.getString(R.string.frames_empty_text));
        addView(empty, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public List<FrameInfo> frames() {
        return frames;
    }

    /** The number of frames in a row may have been changed in the settings: lay them out again. */
    public void relayout() {
        grid.requestLayout();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Tile height follows the page height (two or three rows per page): lay the grid out
        // again when the page is resized, for instance while a soft keyboard comes and goes.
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
                // A pinned app that was closed has no picture to show: its frame is its icon again.
                if (f.thumb == null && v.info.thumb != null && !f.resting) {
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
            v.setBadge(home.hubUnreadFor(f));
            v.setSnippet(f.thumb == null ? home.hubSnippetFor(f) : null);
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
                    // A new frame grows a little into its place.
                    v.setPivotX(v.getWidth() / 2f);
                    v.setPivotY(v.getHeight() / 2f);
                    v.setAlpha(0f);
                    v.setScaleX(0.86f);
                    v.setScaleY(0.86f);
                    v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Motion.OPEN)
                            .setInterpolator(Motion.CURVE).start();
                } else if (from[0] != v.getLeft() || from[1] != v.getTop()) {
                    v.setTranslationX(from[0] - v.getLeft());
                    v.setTranslationY(from[1] - v.getTop());
                    v.animate().translationX(0).translationY(0).setDuration(Motion.OPEN)
                            .setInterpolator(Motion.CURVE).start();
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
            v.setBadge(home.hubUnreadFor(v.info));
            v.setSnippet(v.info.thumb == null ? home.hubSnippetFor(v.info) : null);
        }
    }

    /** One frame has just come back to its slot: the others light up around it. */
    public void lightAround(FrameView one) {
        if (!Motion.on()) return;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View v = grid.getChildAt(i);
            if (v == one) continue;
            v.setAlpha(0f);
            v.animate().alpha(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
        }
    }

    public FrameView viewFor(String key) {
        for (int i = 0; i < grid.getChildCount(); i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            if (v.info.key().equals(key)) return v;
        }
        return null;
    }

    /**
     * @param owner the app's package in its profile, for when no frame has that task
     */
    public FrameView viewForTask(int taskId, String owner) {
        for (int i = 0; i < grid.getChildCount(); i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            if (taskId >= 0 && v.info.taskId == taskId) return v;
        }
        for (int i = 0; i < grid.getChildCount() && owner != null; i++) {
            FrameView v = (FrameView) grid.getChildAt(i);
            if (owner.equals(v.info.owner)) return v;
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
        grid.slot(index, Math.max(index + 1, grid.getChildCount()), out);
        out.offset(loc[0], loc[1]);
    }

    /**
     * The frames, laid out as BB10 did. Two in a row: four fill a page and the rest is reached by
     * scrolling, as on its phones. Three in a row: everything stays on one page of two rows, as on
     * its wide square one; a seventh and an eighth frame are made room for by halving the height
     * of the last places, so that eight frames are four whole ones and four half ones.
     * With three rows chosen (Prefs.FRAME_ROWS) the page holds a third row of smaller frames: six
     * with two in a row, nine with three, and with three in a row the halving starts after nine.
     */
    private final class Grid extends ViewGroup {
        Grid(Context context) {
            super(context);
            setClipChildren(false);
        }

        private int cols() {
            return Prefs.frameCols(getContext());
        }

        private int rows() {
            return Prefs.frameRows(getContext());
        }

        private int gap() {
            return Ui.u(cols() == 3 ? 12 : 18);
        }

        private int side() {
            if (cols() == 3) return Ui.u(Ui.widthUnits() < 620 ? 12 : 18);
            return Ui.widthUnits() < 620 ? Ui.u(18) : Ui.u(40);
        }

        private int top() {
            return Ui.u(10);
        }

        void put(View v) {
            addViewInLayout(v, -1, new LayoutParams(1, 1), true);
        }

        private int tileW(int w) {
            int n = cols();
            return (w - 2 * side() - (n - 1) * gap()) / n;
        }

        private int tileH() {
            int page = viewport > 0 ? viewport : Ui.u(580);
            // Two rows fill the page, or three when chosen. With two in a row the tiles stay close
            // to the shape of the square device's; with three they are upright, as on the wide one.
            int r = rows();
            int h = Math.max(Ui.u(r == 3 ? 96 : 120), (page - 2 * top() - (r - 1) * gap()) / r);
            int max = Math.round(tileW(getWidthOrScreen()) * (cols() == 3 ? 1.35f : 0.83f));
            return Math.min(h, max);
        }

        private int getWidthOrScreen() {
            return getWidth() > 0 ? getWidth() : Ui.screenW;
        }

        /** Where frame {@code index} of {@code count} stands. */
        void slot(int index, int count, Rect out) {
            int n = cols();
            int w = getWidthOrScreen();
            int tw = tileW(w);
            int th = tileH();
            int place = index;
            int half = 0;
            if (n == 3) {
                int places = n * rows();
                // So many of the last places hold two frames, one above the other.
                int split = Math.max(0, Math.min(count, places * 2) - places);
                int whole = places - split;
                if (index >= whole + split) {
                    place = index - split;
                    half = 2;
                } else if (index >= whole) {
                    half = 1;
                }
                place = Math.min(place, places - 1);
            }
            int col = place % n;
            int row = place / n;
            int left = side() + col * (tw + gap());
            int top = top() + row * (th + gap());
            if (half == 0) {
                out.set(left, top, left + tw, top + th);
            } else {
                int hh = (th - gap()) / 2;
                if (half == 1) out.set(left, top, left + tw, top + hh);
                else out.set(left, top + th - hh, left + tw, top + th);
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int n = cols();
            int count = getChildCount();
            int rows = n == 3 ? Math.min(rows(), (count + n - 1) / n) : (count + 1) / 2;
            int th = tileH();
            Rect rc = new Rect();
            for (int i = 0; i < count; i++) {
                slot(i, count, rc);
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(rc.width(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(rc.height(), MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(w, rows == 0 ? 0 : 2 * top() + rows * th + (rows - 1) * gap());
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            Rect rc = new Rect();
            int count = getChildCount();
            for (int i = 0; i < count; i++) {
                slot(i, count, rc);
                View v = getChildAt(i);
                v.measure(MeasureSpec.makeMeasureSpec(rc.width(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(rc.height(), MeasureSpec.EXACTLY));
                v.layout(rc.left, rc.top, rc.right, rc.bottom);
            }
        }

        /** The frame nearest to {@code from} in a direction, by where the frames stand; null at the edge. */
        private View nearest(View from, int direction) {
            float fx = from.getLeft() + from.getWidth() / 2f;
            float fy = from.getTop() + from.getHeight() / 2f;
            View best = null;
            float bestCost = Float.MAX_VALUE;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (v == from) continue;
                float dx = v.getLeft() + v.getWidth() / 2f - fx;
                float dy = v.getTop() + v.getHeight() / 2f - fy;
                boolean sideways = direction == FOCUS_LEFT || direction == FOCUS_RIGHT;
                float along = direction == FOCUS_LEFT ? -dx : direction == FOCUS_RIGHT ? dx
                        : direction == FOCUS_UP ? -dy : dy;
                float across = Math.abs(sideways ? dy : dx);
                // It has to lie that way, and more that way than off to the side.
                if (along <= from.getWidth() * 0.2f || across > along * 1.6f) continue;
                float cost = along + across * 2.2f;
                if (cost < bestCost) {
                    bestCost = cost;
                    best = v;
                }
            }
            return best;
        }

        @Override
        public View focusSearch(View focused, int direction) {
            int i = indexOfChild(focused);
            int n = getChildCount();
            if (i < 0) return super.focusSearch(focused, direction);
            if (cols() == 3) {
                View next = nearest(focused, direction);
                if (next != null) return next;
                int col = Math.max(0, Math.min(2, focused.getLeft() / Math.max(1, tileW(getWidthOrScreen()) + gap())));
                switch (direction) {
                    case FOCUS_LEFT:
                        home.openHub(true);
                        return focused;
                    case FOCUS_RIGHT:
                        return home.focusFromFramesEdge(focused);
                    case FOCUS_DOWN:
                        return home.focusDock(col, 3, focused);
                    default:
                        return focused;
                }
            }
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
