/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.content.Context;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.EmptyState;
import io.github.giannoccarol.mora10.Haptics;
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

/**
 * The Active Frames page: open apps as a grid of two or three in a row, newest first, up to eight.
 * A frame that is held can be carried to another place, and the others make room for it; the
 * pinned ones stay before the rest, each kind in the order it was given.
 */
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
        // A new list, whatever was being done with the one before.
        order = null;
        lifted = null;
        landing = false;
        removeCallbacks(edge);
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
            v.setTranslationZ(0);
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

    // ---- arranging -------------------------------------------------------------------------

    /** How much a frame grows as it is lifted. */
    private static final float LIFTED = 1.05f;
    /** So close to the top or the bottom of the page a carried frame scrolls it. */
    private static final int EDGE = 56;

    /** The frames in the order they have while one is carried; null when they stand as they are listed. */
    private ArrayList<FrameView> order;
    /** The frame that is held, by a finger or with the trackpad. */
    private FrameView lifted;
    private boolean carried;
    private boolean byKeys;
    private boolean landing;
    private float holdX;
    private float holdY;
    private float fingerX;
    private float fingerY;
    private float startX;
    private float startY;
    private int startScroll;
    private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
    private final Runnable edge = this::scrollAtEdge;

    /** A frame is in the air, or on its way down: the list must not be put in order under it. */
    public boolean arranging() {
        return lifted != null || landing;
    }

    /** A finger has been held on a frame, at this point of the screen: it is lifted, and goes where the finger goes. */
    void hold(FrameView v, float x, float y) {
        if (arranging()) return;
        lift(v, false);
        holdX = fingerX = x;
        holdY = fingerY = y;
        startX = v.getLeft();
        startY = v.getTop();
        startScroll = scroll.getScrollY();
        // From here on the touch is the frame's: no scrolling, no page, no Hub.
        v.getParent().requestDisallowInterceptTouchEvent(true);
    }

    private void lift(FrameView v, boolean keys) {
        lifted = v;
        carried = false;
        byKeys = keys;
        order = new ArrayList<>();
        for (int i = 0; i < grid.getChildCount(); i++) order.add((FrameView) grid.getChildAt(i));
        Haptics.lift(v);
        v.animate().cancel();
        v.setAlpha(1f);
        v.setPivotX(v.getWidth() / 2f);
        v.setPivotY(v.getHeight() / 2f);
        // Over the others, which do not change place in the list while it is carried.
        v.setTranslationZ(Ui.u(12));
        v.animate().scaleX(LIFTED).scaleY(LIFTED).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE).start();
    }

    void carry(float x, float y) {
        if (lifted == null || byKeys) return;
        fingerX = x;
        fingerY = y;
        if (!carried && Math.hypot(x - holdX, y - holdY) > slop) carried = true;
        follow();
        removeCallbacks(edge);
        if (carried) postOnAnimation(edge);
    }

    /** The frame is under the finger; where its middle is, it takes the place of the one there. */
    private void follow() {
        FrameView v = lifted;
        float left = startX + fingerX - holdX;
        float top = startY + fingerY - holdY + scroll.getScrollY() - startScroll;
        if (carried) {
            int at = order.indexOf(v);
            int to = grid.placeAt(left + v.getWidth() / 2f, top + v.getHeight() / 2f, order.size());
            if (to >= 0) to = within(v, to);
            if (to >= 0 && to != at) {
                moveTo(to);
                Haptics.tick(v);
            }
        }
        v.setTranslationX(left - v.getLeft());
        v.setTranslationY(top - v.getTop());
    }

    /** The pinned frames stay before the others: the nearest place a frame can have among its own. */
    private int within(FrameView v, int to) {
        int pinned = 0;
        for (FrameView f : order) if (f.info.pinned) pinned++;
        return v.info.pinned ? Math.min(to, pinned - 1) : Math.max(to, pinned);
    }

    /** The lifted frame takes a place, and the ones between slide by one. */
    private void moveTo(int to) {
        order.remove(lifted);
        order.add(to, lifted);
        grid.settle(lifted);
    }

    private void scrollAtEdge() {
        if (lifted == null || !carried) return;
        int[] at = new int[2];
        getLocationOnScreen(at);
        float y = fingerY - at[1];
        int way = y < Ui.u(EDGE) ? -1 : y > getHeight() - Ui.u(EDGE) ? 1 : 0;
        if (way == 0 || !scroll.canScrollVertically(way)) return;
        scroll.scrollBy(0, way * Ui.u(7));
        follow();
        postOnAnimation(edge);
    }

    /**
     * The finger has left.
     *
     * @param lost the touch was taken away: everything goes back where it was
     */
    void letGo(boolean lost) {
        if (lifted == null || byKeys) return;
        removeCallbacks(edge);
        FrameView v = lifted;
        if (lost && carried) {
            order.clear();
            for (int i = 0; i < grid.getChildCount(); i++) order.add((FrameView) grid.getChildAt(i));
            float x = v.getX();
            float y = v.getY();
            grid.settle(v);
            v.setTranslationX(x - v.getLeft());
            v.setTranslationY(y - v.getTop());
        }
        boolean menu = !lost && !carried;
        land();
        // Held and let go where it was: what is wanted is what can be done with it.
        if (menu) home.showFrameMenu(v);
    }

    /** The frame comes down into its place; then the order is kept, if it is another. */
    private void land() {
        final FrameView v = lifted;
        lifted = null;
        landing = true;
        if (carried || byKeys) Haptics.drop(v);
        final Runnable down = () -> {
            landing = false;
            v.setTranslationZ(0);
            ArrayList<FrameInfo> now = new ArrayList<>();
            boolean changed = false;
            for (int i = 0; order != null && i < order.size(); i++) {
                now.add(order.get(i).info);
                changed |= order.get(i) != grid.getChildAt(i);
            }
            // What came meanwhile was not shown: the list is read again in either case.
            if (changed) home.tasks().arrange(now);
            else home.tasks().refresh();
        };
        if (!Motion.on()) {
            v.animate().cancel();
            v.setTranslationX(0);
            v.setTranslationY(0);
            v.setScaleX(1f);
            v.setScaleY(1f);
            down.run();
            return;
        }
        v.animate().translationX(0).translationY(0).scaleX(1f).scaleY(1f).setDuration(carried ? Motion.OPEN : Motion.TOUCH)
                .setInterpolator(Motion.CURVE).withEndAction(down).start();
    }

    /** Starts moving a frame with the trackpad: arrows move it, Enter or Back puts it down. */
    public void pickUp(FrameView v) {
        if (arranging()) return;
        v.requestFocus();
        lift(v, true);
    }

    /** Puts down the frame picked up with the trackpad. */
    public void putDown() {
        if (lifted != null && byKeys) land();
    }

    /** A key while a frame is picked up; false when none is, or it is not this one. */
    boolean moveKey(FrameView v, int keyCode) {
        if (lifted != v || !byKeys) return false;
        int at = order.indexOf(v);
        int to;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                to = at - 1;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                to = at + 1;
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                to = at - grid.cols();
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                to = at + grid.cols();
                break;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BACK:
                putDown();
                return true;
            default:
                return false;
        }
        to = within(v, Math.max(0, Math.min(order.size() - 1, to)));
        if (to != at) {
            float x = v.getX();
            float y = v.getY();
            moveTo(to);
            v.setTranslationX(x - v.getLeft());
            v.setTranslationY(y - v.getTop());
            v.animate().translationX(0).translationY(0).scaleX(LIFTED).scaleY(LIFTED).setDuration(Motion.OPEN)
                    .setInterpolator(Motion.CURVE).start();
            Rect r = new Rect(0, 0, v.getWidth(), v.getHeight());
            v.requestRectangleOnScreen(r);
        }
        return true;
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
     * Two in a row are as large as BB10's, up to a quarter higher than they are wide, where two
     * rows of them fit. On a square screen they do not: there the frames are lower, so that two
     * rows are whole. The settings have BB10's size there too, where the second row goes on below
     * the edge, and two whole rows on any screen.
     * With three rows chosen (Prefs.FRAME_ROWS) the page holds a third row of smaller frames: six
     * with two in a row, nine with three, and with three in a row the halving starts after nine.
     */
    private final class Grid extends ViewGroup {
        Grid(Context context) {
            super(context);
            setClipChildren(false);
        }

        /** Height of a frame for its width where the screen is tall: BB10's 604 for 492. */
        private static final float UPRIGHT = 604f / 492f;

        private int cols() {
            return Prefs.frameCols(getContext());
        }

        /** The place a frame of the list stands in: its own, or the one it has while one is carried. */
        private int placeOf(int i) {
            return order == null ? i : order.indexOf(getChildAt(i));
        }

        /** The place a point of the grid falls in, or -1. */
        int placeAt(float x, float y, int count) {
            Rect rc = new Rect();
            for (int i = 0; i < count; i++) {
                slot(i, count, rc);
                if (rc.contains(Math.round(x), Math.round(y))) return i;
            }
            return -1;
        }

        /** Puts every frame in its place; all but one slide there from where they are. */
        void settle(FrameView but) {
            Rect rc = new Rect();
            int count = getChildCount();
            for (int i = 0; i < count; i++) {
                View v = getChildAt(i);
                float x = v.getX();
                float y = v.getY();
                slot(placeOf(i), count, rc);
                if (v.getLeft() == rc.left && v.getTop() == rc.top) continue;
                v.measure(MeasureSpec.makeMeasureSpec(rc.width(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(rc.height(), MeasureSpec.EXACTLY));
                v.layout(rc.left, rc.top, rc.right, rc.bottom);
                if (v == but) continue;
                v.setTranslationX(x - v.getLeft());
                v.setTranslationY(y - v.getTop());
                v.animate().translationX(0).translationY(0).setDuration(Motion.OPEN)
                        .setInterpolator(Motion.CURVE).start();
            }
        }

        private int rows() {
            return Prefs.frameRows(getContext());
        }

        private int gap() {
            return Ui.u(cols() == 3 ? 12 : 18);
        }

        private int side() {
            if (cols() == 3) return Ui.u(Ui.widthUnits() < 620 ? 12 : 18);
            return Ui.widthUnits() < 620 ? Ui.u(18) : Ui.u(41);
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
            if (cols() == 2 && Prefs.frameFull(getContext())) {
                int wide = tileW(getWidthOrScreen());
                int two = (page - 2 * top() - gap()) / 2;
                int full = Math.max(wide, Math.min(two, Math.round(wide * UPRIGHT)));
                // On a page lower than one of them (a phone on its side) it is as high as the page.
                return Math.min(full, Math.max(Ui.u(120), page - 2 * top()));
            }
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
                slot(placeOf(i), count, rc);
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
                slot(placeOf(i), count, rc);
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
