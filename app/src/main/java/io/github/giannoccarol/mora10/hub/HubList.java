/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.service.notification.StatusBarNotification;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ListView;

import io.github.giannoccarol.mora10.FingerSpeed;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;

/**
 * The Hub's entries: newest first, grouped by day, each day one soft-cornered block of rows. It
 * is told which entries to show; what is done with a row is up to its host.
 *
 * A row dragged to the left shows what can be done with it (put it off, flag it, delete it, and
 * the app's own first action); dragged all the way, it does the one the user chose. A pinch
 * narrows the list. While picking, a touch marks rows instead of opening them. An app's plain
 * notifications of one day are gathered in one row, which opens out at a touch. The name of a day
 * held offers what can be done with that day and with everything before it.
 */
final class HubList extends ListView {
    interface Host {
        void open(HubItem it);

        void menu(HubItem it);

        /** One of the ACT_ actions was chosen for a row, by its keys or by dragging it all the way. */
        void act(int action, List<HubItem> items);

        /** Fingers closed on the list (true) or opened on it. */
        void pinch(boolean in);

        /** The name of a day was held: what can be done with that day and with what is before it. */
        void day(HubItem first, String name);

        /** The rows picked changed. */
        void picked();

        /** The list, at its top, is being pulled down by this much: the agenda comes with it. */
        void agendaPull(float distance);

        /** The pull was let go at this distance. */
        void agendaRelease(float distance);
    }

    static final int ACT_DELETE = 0;
    static final int ACT_LATER = 1;
    static final int ACT_FLAG = 2;
    static final int ACT_APP = 3;
    static final int ACT_NONE = 4;
    static final int ACT_READ = 5;

    /** What the two keys of a row can be while tidying up, the first of each being the usual one. */
    public static final int[] TIDY_1 = {ACT_FLAG, ACT_READ, ACT_LATER, ACT_APP, ACT_DELETE, ACT_NONE};
    public static final int[] TIDY_2 = {ACT_DELETE, ACT_READ, ACT_LATER, ACT_APP, ACT_FLAG, ACT_NONE};

    private static final int ROW_H = 104;
    /** With room for it (a tall screen), a row shows two lines of what was said. */
    private static final int ROW_H2 = 134;
    /** As high as BB10's: the lines are the same, closer to the edges and to each other. */
    private static final int ROW_H0 = 88;
    private static final int DAY_H = 58;
    /** A row's key while tidying up. */
    private static final int TIDY_W = 72;
    /** The strip in an account's colour, at the left end of its rows. */
    private static final int STRIP_W = 6;
    private static final int KEY_W = 96;
    /** A row's notifications are gathered from this many on. */
    private static final int PILE_FROM = 3;
    static final int SIDE = 14;

    /** One row: an entry, or an app's notifications of a day gathered together. */
    private static final class Entry {
        HubItem item;
        ArrayList<HubItem> pile;
        String pileKey;
        String header;
        boolean last;

        List<HubItem> all() {
            if (pile != null) return pile;
            ArrayList<HubItem> one = new ArrayList<>();
            one.add(item);
            return one;
        }

        boolean unread() {
            if (pile == null) return item.unread;
            for (HubItem it : pile) if (it.unread) return true;
            return false;
        }

        /**
         * The entry whose words the row shows. A pile is marked unread while any of its entries
         * is, so it shows its newest unread one: the mark never stands by words already read.
         */
        HubItem face() {
            if (pile != null) for (HubItem it : pile) if (it.unread) return it;
            return item;
        }
    }

    private final Look look;
    private final HubStore store;
    private final Host host;
    private final Rows adapter = new Rows();
    private final ArrayList<Entry> entries = new ArrayList<>();
    private final ArrayList<HubItem> shown = new ArrayList<>();
    private final HashSet<String> opened = new HashSet<>();
    private final LinkedHashSet<HubItem> picks = new LinkedHashSet<>();
    private HashMap<HubItem, String> found = new HashMap<>();
    private final WeakHashMap<Bitmap, BitmapShader> shaders = new WeakHashMap<>();
    private final Matrix matrix = new Matrix();
    private final ScaleGestureDetector pinch;
    private final int slop;
    private final Runnable facesChanged = this::redraw;
    /** Tidying up: every row shows two keys, chosen in the settings. Off unless asked for. */
    private boolean tidy;
    private int[] tidyKeys = {};
    private boolean picking;
    /** The rows are the large ones, with two lines of what was said; or the small ones. */
    private boolean twoLines;
    private boolean small;
    private float lastTouchX = -1;
    private float lastTouchY = -1;

    // A row being dragged, and the one left open with its keys showing.
    private ItemRow dragged;
    private ItemRow open;
    private float downX;
    private float downY;
    private boolean swallow;
    private boolean pinching;
    private float pinchStart;
    /** The list is being pulled down from its top, which brings the agenda. */
    private boolean pulling;

    HubList(Context c, Look look, HubStore store, final Host host) {
        super(c);
        this.look = look;
        this.store = store;
        this.host = host;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setDivider(null);
        // Rows draw their own highlight, so that it follows the rounded block.
        setSelector(new ColorDrawable(0));
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setCacheColorHint(0);
        setClipToPadding(false);
        setPadding(0, 0, 0, Ui.u(10));
        setAdapter(adapter);
        setOnItemClickListener((parent, view, position, id) -> {
            final Entry e = entries.get(position);
            // The name of the day is not the row under it.
            if (onDay(view)) return;
            if (picking) {
                togglePick(e.all());
            } else if (tidy && isInTouchMode() && lastTouchX > getWidth() - Ui.u(SIDE + TIDY_W * tidyKeys.length)) {
                // While tidying, the keys at the right end of a row act on it without opening it.
                // That waits for the touch to finish, so the list is not rebuilt under the finger.
                int key = (int) ((lastTouchX - getWidth() + Ui.u(SIDE + TIDY_W * tidyKeys.length)) / Ui.u(TIDY_W));
                final int action = ((ItemRow) view).tidyAction(Math.max(0, Math.min(tidyKeys.length - 1, key)));
                if (action != ACT_NONE) post(() -> host.act(action, e.all()));
            } else if (e.pile != null) {
                opened.add(e.pileKey);
                show(new ArrayList<>(shown), false, found);
            } else {
                host.open(e.item);
            }
        });
        setOnItemLongClickListener((parent, view, position, id) -> {
            Entry e = entries.get(position);
            if (onDay(view)) {
                Haptics.hold(view);
                host.day(e.item, e.header);
            } else if (picking) {
                togglePick(e.all());
            } else {
                host.menu(e.item);
            }
            return true;
        });
        setOnScrollListener(new OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int state) {
                if (state == SCROLL_STATE_TOUCH_SCROLL) closeOpen(true);
            }

            @Override
            public void onScroll(AbsListView view, int first, int count, int total) {}
        });
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector d) {
                pinchStart = d.getCurrentSpan();
                pinching = true;
                return true;
            }

            @Override
            public void onScaleEnd(ScaleGestureDetector d) {
                float ratio = pinchStart > 0 ? d.getCurrentSpan() / pinchStart : 1f;
                if (ratio < 0.78f) {
                    Haptics.tick(HubList.this);
                    host.pinch(true);
                } else if (ratio > 1.28f) {
                    Haptics.tick(HubList.this);
                    host.pinch(false);
                }
            }
        });
        pinch.setQuickScaleEnabled(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        store.faces().addListener(facesChanged);
    }

    @Override
    protected void onDetachedFromWindow() {
        store.faces().removeListener(facesChanged);
        finger.clear();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h != oldh && sizeRows()) post(adapter::notifyDataSetChanged);
    }

    /** The height of the rows: the user's choice, or what the list has room for. True when it is another. */
    private boolean sizeRows() {
        int chosen = Prefs.get(getContext()).getInt(Prefs.HUB_ROWS, 0);
        boolean two = chosen == 1 || (chosen == 0 && getHeight() / Math.max(0.01f, Ui.scale) >= 780);
        boolean low = chosen == 3;
        if (two == twoLines && low == small) return false;
        twoLines = two;
        small = low;
        return true;
    }

    // ---- what is shown -------------------------------------------------------------------

    /** Every entry the list stands for, those gathered in a row included. */
    List<HubItem> items() {
        return shown;
    }

    int count() {
        return entries.size();
    }

    boolean unreadAt(int position) {
        return position >= 0 && position < entries.size() && entries.get(position).unread();
    }

    int positionOf(HubItem it) {
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.item == it || (e.pile != null && e.pile.contains(it))) return i;
        }
        return -1;
    }

    boolean tidy() {
        return tidy;
    }

    void setTidy(boolean on) {
        if (tidy == on) return;
        tidy = on;
        if (on) {
            int one = TIDY_1[Math.max(0, Math.min(5, Prefs.get(getContext()).getInt(Prefs.HUB_TIDY_1, 0)))];
            int two = TIDY_2[Math.max(0, Math.min(5, Prefs.get(getContext()).getInt(Prefs.HUB_TIDY_2, 0)))];
            // One key where the other is none or the same; with none at all there would be nothing to tidy with.
            if (one == two) one = ACT_NONE;
            tidyKeys = one != ACT_NONE && two != ACT_NONE ? new int[] {one, two}
                    : new int[] {one != ACT_NONE ? one : two != ACT_NONE ? two : ACT_DELETE};
        }
        closeOpen(false);
        adapter.notifyDataSetChanged();
    }

    /**
     * Shows these entries. The same list changed moves its rows from where they were; another
     * list altogether (an account, a search) clears in.
     */
    void show(List<HubItem> items, boolean otherList) {
        show(items, otherList, null);
    }

    /**
     * @param lines for the entries found by a message inside them, that message's line, shown in
     * place of the entry's newest; null when nothing is being searched for
     */
    void show(List<HubItem> items, boolean otherList, HashMap<HubItem, String> lines) {
        found = lines == null ? new HashMap<>() : lines;
        // Chosen anew in the settings meanwhile. Before the list is laid out there is no height to go by.
        if (getHeight() > 0) sizeRows();
        closeOpen(false);
        shown.clear();
        shown.addAll(items);
        entries.clear();
        boolean stacks = Prefs.bool(getContext(), Prefs.HUB_STACKS, true) && !picking;
        Calendar cal = Calendar.getInstance();
        // How many plain notifications each app left on each day.
        HashMap<String, Integer> counts = new HashMap<>();
        long[] days = new long[items.size()];
        for (int i = 0; i < items.size(); i++) {
            HubItem it = items.get(i);
            cal.setTimeInMillis(it.time);
            days[i] = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR);
            if (stacks && it.kind == HubItem.KIND_NOTIFICATION) {
                String key = days[i] + "|" + it.pkg;
                Integer n = counts.get(key);
                counts.put(key, n == null ? 1 : n + 1);
            }
        }
        HashMap<String, Entry> piles = new HashMap<>();
        long lastDay = -1;
        for (int i = 0; i < items.size(); i++) {
            HubItem it = items.get(i);
            String key = days[i] + "|" + it.pkg;
            Integer n = it.kind == HubItem.KIND_NOTIFICATION ? counts.get(key) : null;
            if (n != null && n >= PILE_FROM && !opened.contains(key)) {
                Entry pile = piles.get(key);
                if (pile != null) {
                    pile.pile.add(it);
                    continue;
                }
                Entry e = new Entry();
                e.item = it;
                e.pile = new ArrayList<>();
                e.pile.add(it);
                e.pileKey = key;
                piles.put(key, e);
                e.header = days[i] != lastDay ? dayLabel(it.time) : null;
                entries.add(e);
            } else {
                Entry e = new Entry();
                e.item = it;
                e.header = days[i] != lastDay ? dayLabel(it.time) : null;
                entries.add(e);
            }
            lastDay = days[i];
        }
        for (int i = 0; i < entries.size(); i++) {
            entries.get(i).last = i == entries.size() - 1 || entries.get(i + 1).header != null;
        }
        picks.retainAll(shown);
        settleRows(otherList);
        adapter.notifyDataSetChanged();
    }

    /** Rows opened out of their pile close up again: for when the Hub goes out of sight. */
    void gatherPiles() {
        opened.clear();
    }

    /** Redraws the rows in sight, for something that changed in how they look and not in what they are. */
    void redraw() {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).invalidate();
    }

    void select(int position) {
        if (entries.isEmpty()) return;
        requestFocus();
        setSelection(Math.max(0, Math.min(entries.size() - 1, position)));
    }

    /** The entry under the trackpad's focus (for a pile, its newest), or null. */
    HubItem selectedItem() {
        Object o = getSelectedItem();
        return o instanceof HubItem ? (HubItem) o : null;
    }

    /** What the focused row stands for: one entry, or all those gathered in it. */
    List<HubItem> selectedItems() {
        int p = getSelectedItemPosition();
        return p >= 0 && p < entries.size() ? entries.get(p).all() : new ArrayList<>();
    }

    // ---- picking several -----------------------------------------------------------------

    boolean picking() {
        return picking;
    }

    void setPicking(boolean on) {
        if (picking == on) return;
        picking = on;
        picks.clear();
        closeOpen(false);
        // Piles open out while picking, so that every entry can be picked by itself.
        show(new ArrayList<>(shown), false, found);
        host.picked();
    }

    List<HubItem> picks() {
        return new ArrayList<>(picks);
    }

    void togglePick(List<HubItem> items) {
        boolean all = picks.containsAll(items);
        if (all) picks.removeAll(items);
        else picks.addAll(items);
        Haptics.tick(this);
        redraw();
        host.picked();
    }

    void pickAll() {
        picks.addAll(shown);
        redraw();
        host.picked();
    }

    // ---- touch: a row dragged aside, a pinch ---------------------------------------------

    /**
     * Whether a drag to the left that starts here belongs to a row. The strip along the right
     * edge is left to the gesture that sends the Hub away, and so is the foot of the list, where
     * the Hub's keys lie over it: the rows pass under the keys there, and a full list would
     * otherwise leave no place under the thumb to push the Hub away from.
     */
    boolean rowSwipeAt(float x, float y) {
        if (picking || tidy || !Prefs.bool(getContext(), Prefs.HUB_ROW_SWIPE, Prefs.HUB_ROW_SWIPE_DEFAULT)) {
            return false;
        }
        if (x > getWidth() - Ui.u(52)) return false;
        if (y > getHeight() - getPaddingBottom()) return false;
        return rowAt(x, y) != null;
    }

    /** Whether the finger is on the name of the day over this row, and not on the row. */
    private boolean onDay(View row) {
        return isInTouchMode() && row instanceof ItemRow && lastTouchY < ((ItemRow) row).entryTop();
    }

    private ItemRow rowAt(float x, float y) {
        int pos = pointToPosition((int) x, (int) y);
        if (pos == INVALID_POSITION) return null;
        View v = getChildAt(pos - getFirstVisiblePosition());
        if (!(v instanceof ItemRow)) return null;
        ItemRow r = (ItemRow) v;
        // The name of the day above the first row of a block is not the row.
        return y >= r.entryTop() ? r : null;
    }

    private void closeOpen(boolean animate) {
        if (open == null) return;
        ItemRow r = open;
        open = null;
        if (animate) r.settleTo(0f, 0f, null);
        else r.setPull(0f);
    }

    private final FingerSpeed finger = new FingerSpeed();

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        lastTouchX = e.getX();
        lastTouchY = e.getY();
        finger.add(e);
        pinch.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN && dragged != null) {
            dragged.settleTo(0f, 0f, null);
            dragged = null;
        }
        if (pinching) {
            // Two fingers on the list are a pinch: it neither scrolls nor opens a row.
            if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                pinching = false;
            }
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                swallow = false;
                if (open != null) {
                    // A touch on the open row's keys is for them; anywhere else it closes the row.
                    swallow = true;
                    return true;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (startsRowDrag(e) || startsPull(e)) return true;
                break;
            default:
                break;
        }
        return super.onInterceptTouchEvent(e);
    }

    /** Whether the touch, at the top of the list, has moved down far enough to pull the agenda. */
    private boolean startsPull(MotionEvent e) {
        if (pulling || dragged != null || pinching || picking || e.getPointerCount() > 1 || open != null) return false;
        if (canScrollVertically(-1)) return false;
        float dx = e.getX() - downX;
        float dy = e.getY() - downY;
        if (dy < slop * 1.5f || dy < Math.abs(dx) * 1.5f) return false;
        pulling = true;
        downY = e.getY();
        getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    /** Takes hold of the row under the finger once the touch has moved to the left far enough. */
    private boolean startsRowDrag(MotionEvent e) {
        if (dragged != null || pinching || e.getPointerCount() > 1) return false;
        float dx = e.getX() - downX;
        float dy = e.getY() - downY;
        if (dx > -slop || Math.abs(dx) < Math.abs(dy) * 1.3f || !rowSwipeAt(downX, downY)) return false;
        ItemRow r = rowAt(downX, downY);
        if (r == null) return false;
        dragged = r;
        r.beginDrag();
        downX = e.getX();
        getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        // With no child to take the touch the list gets the moves itself, without being asked
        // whether to intercept them: the row is taken hold of here too, and the list's own touch
        // (a press that would become a click) is called off.
        if (!swallow && dragged == null && !pulling && e.getActionMasked() == MotionEvent.ACTION_MOVE
                && (startsRowDrag(e) || startsPull(e))) {
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.onTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
        if (pulling) {
            float d = Math.max(0f, e.getY() - downY);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    host.agendaPull(d);
                    break;
                case MotionEvent.ACTION_UP:
                    pulling = false;
                    host.agendaRelease(d);
                    break;
                case MotionEvent.ACTION_CANCEL:
                    pulling = false;
                    host.agendaRelease(0f);
                    break;
                default:
                    break;
            }
            return true;
        }
        if (swallow) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP && open != null) {
                ItemRow r = open;
                float moved = Math.abs(e.getX() - downX) + Math.abs(e.getY() - downY);
                int key = moved < slop * 2 && rowAt(e.getX(), e.getY()) == r ? r.keyAt(e.getX()) : -1;
                closeOpen(true);
                if (key >= 0) {
                    final int action = key;
                    final List<HubItem> items = r.entry.all();
                    post(() -> host.act(action, items));
                }
            } else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                closeOpen(true);
            }
            if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                swallow = false;
            }
            return true;
        }
        if (dragged != null) {
            final ItemRow r = dragged;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    r.drag(downX - e.getX());
                    return true;
                case MotionEvent.ACTION_UP:
                    dragged = null;
                    r.release(-finger.x(e));
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragged = null;
                    r.settleTo(0f, 0f, null);
                    return true;
                default:
                    return true;
            }
        }
        return super.onTouchEvent(e);
    }

    // ---- moving the rows -----------------------------------------------------------------

    /**
     * Called before the list is told its content changed: once it is laid out again, every row
     * that stays slides from where it was to where it is, and a new row clears in the place that
     * opens for it. A removed row clears while the others close over it. Another list altogether
     * (an account, a search) simply clears in.
     */
    private void settleRows(boolean otherList) {
        leaving.clear();
        fade.stop();
        if (!Motion.on() || !isShown() || getWidth() == 0) return;
        if (otherList) {
            setAlpha(0f);
            animate().alpha(1f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE).start();
            return;
        }
        final HashSet<String> stay = new HashSet<>();
        for (Entry e : entries) stay.add(same(e.item));
        final HashMap<String, Integer> before = new HashMap<>();
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (!(v instanceof ItemRow) || ((ItemRow) v).item == null) continue;
            ItemRow row = (ItemRow) v;
            int top = row.entryTop() + Math.round(v.getTranslationY());
            String key = same(row.item);
            before.put(key, top);
            if (!stay.contains(key)) leaving.add(new Leaving(row, top));
        }
        if (before.isEmpty()) return;
        final boolean removed = !leaving.isEmpty();
        if (removed) {
            fade.hold(1f);
            fade.to(0f, Motion.CLOSE, 0f, leaving::clear);
        }
        Motion.beforeDraw(this, () -> {
            // Rows that only close over one that is gone take the time it takes to go.
            int millis = removed ? Motion.CLOSE : Motion.OPEN;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (!(v instanceof ItemRow) || ((ItemRow) v).item == null) continue;
                Integer was = before.get(same(((ItemRow) v).item));
                v.animate().cancel();
                v.setAlpha(1f);
                v.setTranslationZ(0f);
                if (was != null) {
                    int dy = was - ((ItemRow) v).entryTop();
                    v.setTranslationY(dy);
                    if (dy != 0) {
                        // A conversation that comes back to the top passes over the rows it overtakes.
                        final View row = v;
                        if (dy > v.getHeight() / 2 && !removed) v.setTranslationZ(Ui.uf(6));
                        v.animate().translationY(0f).setDuration(millis).setInterpolator(Motion.CURVE)
                                .withEndAction(() -> row.setTranslationZ(0f)).start();
                    }
                } else if (removed) {
                    // Come up from under the edge as the others closed: it moves with them.
                    v.setTranslationY(leaving.isEmpty() ? 0f : leaving.get(0).height);
                    v.animate().translationY(0f).setDuration(millis).setInterpolator(Motion.CURVE).start();
                } else {
                    v.setAlpha(0f);
                    v.setTranslationY(0f);
                    v.animate().alpha(1f).setDuration(millis).setInterpolator(Motion.CURVE).start();
                }
            }
        });
    }

    /** Rows that are gone, as they were, clearing in the place they had while the others close over them. */
    private final ArrayList<Leaving> leaving = new ArrayList<>();
    private final Motion.Slide fade = new Motion.Slide(a -> invalidate());

    private static final class Leaving {
        final RenderNode picture = new RenderNode("row");
        final int top;
        final int height;

        Leaving(ItemRow row, int top) {
            this.top = top;
            int head = row.entryTop() - row.getTop();
            height = Math.max(0, row.getHeight() - head);
            picture.setPosition(0, 0, row.getWidth(), height);
            Canvas c = picture.beginRecording();
            // Without the name of the day over it, which goes to the next row.
            c.translate(0f, -head);
            row.draw(c);
            picture.endRecording();
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (canvas.isHardwareAccelerated()) {
            for (Leaving l : leaving) {
                l.picture.setAlpha(fade.get());
                int saved = canvas.save();
                canvas.translate(0f, l.top);
                canvas.drawRenderNode(l.picture);
                canvas.restoreToCount(saved);
            }
        }
        super.dispatchDraw(canvas);
    }

    /** What makes two entries the same row across a change: the conversation, or else the entry. */
    private static String same(HubItem it) {
        return it.conv != null ? "c" + it.pkg + it.conv : "i" + it.id;
    }

    String dayLabel(long time) {
        if (DateUtils.isToday(time)) return getContext().getString(R.string.today);
        if (DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS)) return getContext().getString(R.string.yesterday);
        String s = DateUtils.formatDateTime(getContext(), time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY);
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
    }

    /** The action a row dragged all the way does, as the user set it. */
    private int fullAction() {
        switch (Prefs.get(getContext()).getInt(Prefs.HUB_SWIPE_ACTION, 0)) {
            case 1:
                return ACT_LATER;
            case 2:
                return ACT_FLAG;
            case 3:
                return ACT_NONE;
            default:
                return ACT_DELETE;
        }
    }

    // ---- rows ----------------------------------------------------------------------------

    private final class Rows extends BaseAdapter {
        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Object getItem(int position) {
            return entries.get(position).item;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ItemRow r = convertView instanceof ItemRow ? (ItemRow) convertView : new ItemRow(parent.getContext());
            // A row taken up again starts where it stands, whatever it was doing when it left.
            r.animate().cancel();
            r.setTranslationY(0f);
            r.setTranslationZ(0f);
            r.setAlpha(1f);
            if (r != dragged && r != open) r.setPull(0f);
            r.bind(entries.get(position));
            return r;
        }
    }

    /**
     * One row of the Hub. Rows of the same day join into one soft-cornered block: the first row
     * rounds the top, the last one the bottom. People show their picture, or a disc with their
     * initial, with the app's icon as a small mark; plain notifications show the app's icon.
     */
    private final class ItemRow extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path shape = new Path();
        private final Path scratch = new Path();
        private final float[] radii = new float[8];
        private Entry entry;
        private HubItem item;
        private Bitmap icon;
        private String when = "";
        private String name = "";
        private String body = "";
        private boolean person;
        private boolean unread;
        private boolean starred;
        private boolean muted;
        /** The colour of its account, or 0. */
        private int strip;
        /** Words typed in answer and not sent: the row says so in place of the last message. */
        private boolean draft;
        /** The app's own first action for this notification, offered among the row's keys. */
        private Notification.Action quick;
        private int[] keys = {};
        /** How far the row is dragged aside, and whether letting go now does the full action. */
        private float pull;
        private boolean armed;
        private final Motion.Slide settle = new Motion.Slide(x -> {
            pull = x;
            invalidate();
        });

        ItemRow(Context c) {
            super(c);
            setLayoutParams(new ListView.LayoutParams(LayoutParams.MATCH_PARENT, rowH()));
        }

        private int rowH() {
            return Ui.u(twoLines ? ROW_H2 : small ? ROW_H0 : ROW_H);
        }

        /**
         * Where the entry itself begins in the list: under the name of the day, when this row
         * carries it. A row that gains or loses that name keeps its entry where it was.
         */
        int entryTop() {
            return getTop() + (entry != null && entry.header != null ? Ui.u(DAY_H) : 0);
        }

        void bind(Entry e) {
            entry = e;
            item = e.item;
            int height = rowH() + (e.header != null ? Ui.u(DAY_H) : 0);
            if (getLayoutParams().height != height) {
                getLayoutParams().height = height;
                requestLayout();
            }
            Context c = getContext();
            icon = Accounts.icon(c, item.pkg);
            when = DateUtils.isToday(item.time) ? DateFormat.getTimeFormat(c).format(item.time)
                    : DateUtils.formatDateTime(c, item.time, DateUtils.FORMAT_SHOW_DATE
                            | DateUtils.FORMAT_NUMERIC_DATE | DateUtils.FORMAT_NO_YEAR);
            unread = e.unread();
            int mark = store.colourOf(item);
            strip = mark > 0 && mark <= Look.MARKS.length ? Look.MARKS[mark - 1] : 0;
            quick = null;
            if (e.pile != null) {
                person = false;
                draft = false;
                name = Accounts.label(c, item.pkg);
                HubItem face = e.face();
                String first = TextUtils.isEmpty(face.title) ? face.text : face.title;
                body = first == null ? "" : first.replace('\n', ' ');
                starred = false;
                muted = false;
            } else {
                person = item.kind != HubItem.KIND_NOTIFICATION;
                name = TextUtils.isEmpty(item.title) ? Accounts.label(c, item.pkg) : item.title;
                String line = found.get(item);
                String kept = line == null ? store.draftFor(item) : "";
                draft = !kept.isEmpty();
                body = draft ? kept : line != null ? line : item.text == null ? "" : item.text;
                body = body.replace('\n', ' ');
                // A picture sent without a word still says what it is.
                if (body.isEmpty() && item.pic != null) body = c.getString(R.string.hub_picture);
                starred = item.important || store.prioritySender(item) || store.byWords(item);
                muted = store.isMuted(item);
                StatusBarNotification sbn = store.lastFor(item);
                if (sbn != null && sbn.getNotification().actions != null) {
                    for (Notification.Action a : sbn.getNotification().actions) {
                        if (a == null || a.actionIntent == null || TextUtils.isEmpty(a.title)) continue;
                        if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) continue;
                        quick = a;
                        break;
                    }
                }
            }
            // A call or a text message read from the phone is the phone's record: it cannot be put off.
            keys = item != null && item.source != HubItem.SRC_NOTIFICATION ? new int[] {ACT_DELETE, ACT_FLAG}
                    : quick != null ? new int[] {ACT_DELETE, ACT_FLAG, ACT_LATER, ACT_APP}
                    : new int[] {ACT_DELETE, ACT_FLAG, ACT_LATER};
            setContentDescription(name + ". " + body);
            invalidate();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        // ---- dragged aside ---------------------------------------------------------------

        void setPull(float p) {
            settle.stop();
            pull = p;
            armed = false;
            invalidate();
        }

        void beginDrag() {
            settle.stop();
            if (open != null && open != this) closeOpen(true);
            open = null;
            setPressed(false);
        }

        private float keysWidth() {
            return keys.length * Ui.uf(KEY_W);
        }

        void drag(float distance) {
            float max = getWidth() - 2 * Ui.uf(SIDE);
            float p = Math.max(0f, Math.min(max, distance));
            // Past the keys the row follows the finger less, until it is far enough to let go.
            float open = keysWidth();
            if (p > open) p = open + (p - open) * 0.85f;
            pull = p;
            boolean now = fullAction() != ACT_NONE && pull > max * 0.58f;
            if (now != armed) {
                armed = now;
                Haptics.threshold(this, armed);
            }
            invalidate();
        }

        /** @param speed of the finger to the left, in pixels a second */
        void release(float speed) {
            if (armed) {
                final int action = fullAction();
                final List<HubItem> items = entry.all();
                Haptics.done(this);
                if (action == ACT_FLAG) {
                    settleTo(0f, speed, null);
                    host.act(action, items);
                } else {
                    // It leaves by the side it was pushed to; then the list closes over it.
                    settleTo(getWidth(), speed, () -> host.act(action, items));
                }
                return;
            }
            // One key's worth of drag is enough to mean it, however many keys there are.
            if (pull > Ui.uf(KEY_W) * 0.8f) {
                open = this;
                settleTo(keysWidth(), speed, null);
            } else {
                settleTo(0f, speed, null);
            }
        }

        /** Moves the row this far aside, on from the speed the finger left it with. */
        void settleTo(float to, float speed, Runnable then) {
            settle.stop();
            armed = armed && to > keysWidth();
            if (!Motion.on() || !isAttachedToWindow()) {
                pull = to;
                invalidate();
                if (then != null) then.run();
                return;
            }
            settle.hold(pull);
            settle.to(to, to > keysWidth() + 1 ? Motion.CLOSE : Motion.OPEN, speed, then);
        }

        /** The action of the key under x while the row is open, or -1. */
        int keyAt(float x) {
            float right = getWidth() - Ui.uf(SIDE);
            if (x > right || x < right - keysWidth()) return -1;
            int i = (int) ((right - x) / Ui.uf(KEY_W));
            return i >= 0 && i < keys.length ? keys[i] : -1;
        }

        /** What a key of this row does while tidying up: nothing where it does not apply to the row. */
        int tidyAction(int key) {
            int action = tidyKeys[key];
            if (action == ACT_APP && quick == null) return ACT_NONE;
            // The phone's own records cannot be put off.
            if (action == ACT_LATER && item.source != HubItem.SRC_NOTIFICATION) return ACT_NONE;
            return action;
        }

        /** The two keys, line drawings with a line before each. */
        private float drawTidy(Canvas c, float r, int h) {
            float left = r - tidyKeys.length * Ui.uf(TIDY_W);
            for (int i = 0; i < tidyKeys.length; i++) {
                float x = left + i * Ui.uf(TIDY_W);
                String glyph;
                int ink = look.textDim;
                switch (tidyAction(i)) {
                    case ACT_DELETE:
                        glyph = Glyph.TRASH;
                        ink = look.danger;
                        break;
                    case ACT_FLAG:
                        glyph = allFlagged() ? Glyph.FLAG_SOLID : Glyph.FLAG;
                        if (allFlagged()) ink = look.accent;
                        break;
                    case ACT_READ:
                        glyph = unread ? Glyph.UNREAD : Glyph.READ;
                        if (unread) ink = look.accent;
                        break;
                    case ACT_LATER:
                        glyph = Glyph.CLOCK;
                        break;
                    case ACT_APP:
                        glyph = Glyph.ARCHIVE;
                        break;
                    default:
                        continue;
                }
                paint.setColor(look.line);
                c.drawRect(x, Ui.uf(16), x + Math.max(1, Ui.u(1.5f)), h - Ui.uf(16), paint);
                float g = Ui.uf(30);
                paint.setColor(ink);
                Glyph.draw(c, glyph, x + (Ui.uf(TIDY_W) - g) / 2f, (h - g) / 2f, g, paint, 1.9f, scratch);
                paint.setStyle(Paint.Style.FILL);
            }
            return left - Ui.uf(14);
        }

        private String keyGlyph(int action) {
            switch (action) {
                case ACT_DELETE:
                    return Glyph.TRASH_SOLID;
                case ACT_FLAG:
                    return Glyph.FLAG_SOLID;
                case ACT_LATER:
                    return Glyph.CLOCK_SOLID;
                default:
                    return Glyph.ARCHIVE;
            }
        }

        private String keyLabel(int action) {
            Context c = getContext();
            switch (action) {
                case ACT_DELETE:
                    return c.getString(R.string.delete);
                case ACT_FLAG:
                    return c.getString(allFlagged() ? R.string.hub_unflag : R.string.hub_flag);
                case ACT_LATER:
                    return c.getString(R.string.hub_later);
                default:
                    return quick == null ? "" : quick.title.toString();
            }
        }

        private boolean allFlagged() {
            for (HubItem it : entry.all()) if (!it.flagged) return false;
            return true;
        }

        private void drawKeys(Canvas c, float right, int h) {
            float left = right - pull;
            int full = fullAction();
            if (armed) {
                // Let go now and it is done: the whole strip says which.
                boolean danger = full == ACT_DELETE;
                paint.setColor(danger ? look.danger : look.accentFill);
                c.drawRect(left, 0, right, h, paint);
                int ink = danger ? 0xFFFFFFFF : look.onAccent;
                float g = Ui.uf(34);
                float cx = left + Math.min(pull / 2f, Ui.uf(120));
                paint.setColor(ink);
                Glyph.draw(c, keyGlyph(full), cx - g / 2f, h / 2f - g / 2f - Ui.uf(12), g, paint, 2f, scratch);
                paint.setStyle(Paint.Style.FILL);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(19));
                tp.setColor(ink);
                String label = keyLabel(full);
                c.drawText(label, cx - tp.measureText(label) / 2f, h / 2f + Ui.uf(30), tp);
                return;
            }
            paint.setColor(look.key);
            c.drawRect(left, 0, right, h, paint);
            // The keys open out with the row: each as wide as its share of what shows.
            float each = Math.max(pull, 1f) / keys.length;
            float seen = Math.max(0f, Math.min(1f, pull / (keysWidth() * 0.7f)));
            for (int i = 0; i < keys.length; i++) {
                int action = keys[i];
                float cx = right - each * (i + 0.5f);
                int ink = action == ACT_DELETE ? look.danger : action == ACT_FLAG ? look.accent : look.text;
                float g = Ui.uf(30) * (0.6f + 0.4f * seen);
                if (action == ACT_APP && icon != null) {
                    rect.set(cx - g / 2f, h / 2f - g / 2f - Ui.uf(12), cx + g / 2f, h / 2f + g / 2f - Ui.uf(12));
                    paint.setColor(Ui.withAlpha(0xFFFFFFFF, seen));
                    c.drawBitmap(icon, null, rect, paint);
                } else {
                    paint.setColor(Ui.withAlpha(ink, seen));
                    Glyph.draw(c, keyGlyph(action), cx - g / 2f, h / 2f - g / 2f - Ui.uf(12), g, paint, 2f, scratch);
                    paint.setStyle(Paint.Style.FILL);
                }
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(17));
                tp.setColor(Ui.withAlpha(look.textDim, seen));
                String label = TextUtils.ellipsize(keyLabel(action), tp, Math.max(1f, each - Ui.uf(8)),
                        TextUtils.TruncateAt.END).toString();
                c.drawText(label, cx - tp.measureText(label) / 2f, h / 2f + Ui.uf(30), tp);
            }
        }

        // ---- drawing ---------------------------------------------------------------------

        @Override
        protected void onDraw(Canvas c) {
            if (item == null) return;
            int w = getWidth();
            String header = entry.header;
            boolean last = entry.last;
            int band = header != null ? Ui.u(DAY_H) : 0;
            if (header != null) {
                // On the ground of the page: while the rows move it passes over one that clears.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(look.base);
                c.drawRect(0, 0, w, band, paint);
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(23));
                tp.setColor(isPressed() && onDay(this) ? look.accent : look.textDim);
                c.drawText(header, Ui.uf(SIDE + 14), band - Ui.uf(16), tp);
            }
            c.save();
            c.translate(0, band);
            int h = getHeight() - band;
            float l = Ui.uf(SIDE);
            float r = w - Ui.uf(SIDE);

            // This row's part of the day's block.
            float corner = Ui.uf(Look.R_KEY);
            float topR = header != null ? corner : 0;
            float botR = last ? corner : 0;
            radii[0] = radii[1] = radii[2] = radii[3] = topR;
            radii[4] = radii[5] = radii[6] = radii[7] = botR;
            rect.set(l, 0, r, last ? h - Ui.uf(2) : h);
            // Only the ends of the block are round: for the rows between them a plain rectangle does,
            // which the graphics card fills and cuts to without a mask.
            boolean round = header != null || last;
            if (round) {
                shape.rewind();
                shape.addRoundRect(rect, radii, Path.Direction.CW);
            }
            paint.setStyle(Paint.Style.FILL);
            boolean picked = picking && picks.containsAll(entry.all());
            boolean active = isSelected() || (isPressed() && !onDay(this)) || picked;
            int fill = active ? look.tonal : look.surface;
            paint.setColor(fill);
            if (round) c.drawPath(shape, paint);
            else c.drawRect(rect, paint);

            c.save();
            // What a row says stands clear of its corners; its keys and the colour of its account do not.
            if (round && (pull > 0f || strip != 0)) c.clipPath(shape);
            else c.clipRect(rect);
            if (pull > 0f) drawKeys(c, r, h);
            // What the row says moves aside with the finger, over the keys it uncovers.
            c.clipRect(l, 0, r - pull, h);
            if (pull > 0f) {
                paint.setColor(fill);
                c.drawRect(l, 0, r - pull, h, paint);
            }
            c.translate(-pull, 0);
            drawContent(c, l, r, h, fill);
            c.restore();

            if (!last) {
                paint.setColor(look.line);
                c.drawRect(l + Ui.uf(96), h - Math.max(1, Ui.u(1.5f)), r - Ui.uf(22), h, paint);
            }
            c.restore();
        }

        private void drawContent(Canvas c, float l, float r, int h, int fill) {
            if (strip != 0) {
                paint.setColor(strip);
                c.drawRect(l, 0, l + Ui.uf(STRIP_W), h, paint);
            }
            // Who or what it is from.
            float disc = Ui.uf(60);
            float ax = l + Ui.uf(18);
            float ay = twoLines ? Ui.uf(24) : (h - disc) / 2f;
            float cx = ax + disc / 2f;
            float cy = ay + disc / 2f;
            if (picking) {
                boolean on = picks.containsAll(entry.all());
                if (on) {
                    paint.setColor(look.accentFill);
                    c.drawCircle(cx, cy, disc / 2f - Ui.uf(6), paint);
                    look.rim(c, cx, cy, disc / 2f - Ui.uf(6), paint);
                    paint.setColor(look.onAccent);
                    float g = Ui.uf(26);
                    Glyph.draw(c, Glyph.CHECK, cx - g / 2f, cy - g / 2f, g, paint, 2.6f, scratch);
                    paint.setStyle(Paint.Style.FILL);
                } else {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Ui.uf(2.5f));
                    paint.setColor(look.textFaint);
                    c.drawCircle(cx, cy, disc / 2f - Ui.uf(7), paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            } else if (person) {
                Bitmap face = store.faces().get(item.face);
                if (face != null) {
                    BitmapShader shader = shaders.get(face);
                    if (shader == null) {
                        shader = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                        shaders.put(face, shader);
                    }
                    matrix.setScale(disc / face.getWidth(), disc / face.getHeight());
                    matrix.postTranslate(ax, ay);
                    shader.setLocalMatrix(matrix);
                    paint.setColor(0xFFFFFFFF);
                    paint.setShader(shader);
                    c.drawCircle(cx, cy, disc / 2f, paint);
                    paint.setShader(null);
                } else if (item.kind == HubItem.KIND_CALL) {
                    // A call says "missed call" where others say who they are: a handset, not a letter.
                    paint.setColor(look.tonal);
                    c.drawCircle(cx, cy, disc / 2f, paint);
                    paint.setColor(look.tonalText);
                    float g = Ui.uf(30);
                    Glyph.draw(c, Glyph.PHONE_SOLID, cx - g / 2f, cy - g / 2f, g, paint, 1.8f, scratch);
                    paint.setStyle(Paint.Style.FILL);
                } else {
                    paint.setColor(look.avatar(item.conv != null ? item.conv : name));
                    c.drawCircle(cx, cy, disc / 2f, paint);
                    tp.setTypeface(Ui.semibold);
                    tp.setTextSize(Ui.uf(28));
                    tp.setColor(0xFFFFFFFF);
                    String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.getDefault());
                    c.drawText(initial, cx - tp.measureText(initial) / 2f, cy + Ui.uf(10), tp);
                }
                if (icon != null) {
                    float b = Ui.uf(27);
                    float bx = ax + disc - b + Ui.uf(4);
                    float by = ay + disc - b + Ui.uf(4);
                    paint.setColor(fill);
                    c.drawCircle(bx + b / 2f, by + b / 2f, b / 2f + Ui.uf(3), paint);
                    rect.set(bx, by, bx + b, by + b);
                    paint.setColor(0xFFFFFFFF);
                    c.drawBitmap(icon, null, rect, paint);
                }
            } else if (icon != null) {
                float s = Ui.uf(52);
                rect.set(ax + (disc - s) / 2f, ay + (disc - s) / 2f, ax + (disc + s) / 2f, ay + (disc + s) / 2f);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, null, rect, paint);
            } else {
                paint.setColor(look.textDim);
                Glyph.draw(c, Glyph.BELL_SOLID, ax + disc * 0.2f, ay + disc * 0.2f, disc * 0.6f, paint, 1.8f, scratch);
                paint.setStyle(Paint.Style.FILL);
            }

            float right = tidy ? drawTidy(c, r, h) : r - Ui.uf(22);
            // In a small row the line with the name, and the one under it, stand this much higher.
            float up = small ? Ui.uf(8) : 0f;
            float up2 = small ? Ui.uf(11) : 0f;

            float left = ax + disc + Ui.uf(18);
            tp.setTextSize(Ui.uf(20));
            tp.setTypeface(unread ? Ui.semibold : Ui.regular);
            tp.setColor(unread ? look.accent : look.textFaint);
            float tw = tp.measureText(when);
            c.drawText(when, right - tw, Ui.uf(43) - up, tp);

            // Small marks before the time: flagged, a priority sender, muted, a picture.
            float mark = right - tw - Ui.uf(10);
            float ms = Ui.uf(19);
            if (entry.pile == null) {
                float my = Ui.uf(27) - up;
                if (item.flagged) mark = drawMark(c, Glyph.FLAG_SOLID, look.accent, mark, my, ms);
                if (starred) mark = drawMark(c, Glyph.STAR_SOLID, look.textDim, mark, my, ms);
                if (muted) mark = drawMark(c, Glyph.MUTE, look.textFaint, mark, my, ms);
                if (item.pic != null) mark = drawMark(c, Glyph.IMAGE, look.textFaint, mark, my, ms);
            }

            tp.setTextSize(Ui.uf(28));
            tp.setTypeface(unread ? Ui.semibold : Ui.regular);
            tp.setColor(look.text);
            c.drawText(TextUtils.ellipsize(name, tp, mark - Ui.uf(6) - left, TextUtils.TruncateAt.END).toString(),
                    left, Ui.uf(46) - up, tp);

            float bodyLeft = left;
            float bodyRight = right;
            if (unread) {
                paint.setColor(look.accent);
                c.drawCircle(left + Ui.uf(6), Ui.uf(71) - up2, Ui.uf(6), paint);
                bodyLeft += Ui.uf(22);
            } else if (draft) {
                tp.setTextSize(Ui.uf(24));
                tp.setTypeface(Ui.semibold);
                tp.setColor(look.accent);
                String label = getContext().getString(R.string.hub_draft);
                c.drawText(label, left, Ui.uf(79) - up2, tp);
                bodyLeft += tp.measureText(label) + Ui.uf(10);
            } else if (entry.pile == null && item.lastOut) {
                // The last word was the user's own.
                paint.setColor(look.textFaint);
                float g = Ui.uf(20);
                Glyph.draw(c, Glyph.REPLY, left, Ui.uf(61) - up2, g, paint, 2f, scratch);
                paint.setStyle(Paint.Style.FILL);
                bodyLeft += Ui.uf(28);
            }
            if (entry.pile != null) {
                // How many are gathered here.
                String count = String.valueOf(entry.pile.size());
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(20));
                float cw = tp.measureText(count) + Ui.uf(22);
                rect.set(right - cw, Ui.uf(58) - up2, right, Ui.uf(90) - up2);
                paint.setColor(look.tonal);
                c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
                tp.setColor(look.tonalText);
                c.drawText(count, right - cw + Ui.uf(11), Ui.uf(81) - up2, tp);
                bodyRight = right - cw - Ui.uf(12);
            }
            tp.setTextSize(Ui.uf(24));
            tp.setTypeface(Ui.regular);
            tp.setColor(look.textDim);
            float room = Math.max(1f, bodyRight - bodyLeft);
            if (!twoLines) {
                c.drawText(TextUtils.ellipsize(body, tp, room, TextUtils.TruncateAt.END).toString(), bodyLeft,
                        Ui.uf(79) - up2, tp);
            } else {
                // Two lines: the first breaks at a word, the second runs out in an ellipsis.
                int n = tp.breakText(body, true, room, null);
                if (n >= body.length()) {
                    c.drawText(body, bodyLeft, Ui.uf(79), tp);
                } else {
                    int cut = body.lastIndexOf(' ', n);
                    if (cut < n / 2) cut = n;
                    c.drawText(body, 0, cut, bodyLeft, Ui.uf(79), tp);
                    String rest = body.substring(cut).trim();
                    c.drawText(TextUtils.ellipsize(rest, tp, Math.max(1f, bodyRight - left), TextUtils.TruncateAt.END)
                            .toString(), left, Ui.uf(110), tp);
                }
            }
        }

        private float drawMark(Canvas c, String glyph, int ink, float right, float top, float size) {
            paint.setColor(ink);
            Glyph.draw(c, glyph, right - size, top, size, paint, 1.9f, scratch);
            paint.setStyle(Paint.Style.FILL);
            return right - size - Ui.uf(8);
        }
    }
}
