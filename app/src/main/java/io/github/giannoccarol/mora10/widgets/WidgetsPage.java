/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.PageScroll;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * The page of widgets, the last one, to the right of the apps: a column that scrolls, four cells
 * wide, where each widget takes half the width or all of it and as many rows as it was given. The
 * launcher's own widgets and those of other apps stand in the same frames, in the order the user
 * put them. The page is there only while it holds something and is turned on in the settings
 * (Prefs.WIDGETS_PAGE): turned off, it keeps its widgets.
 */
public final class WidgetsPage extends FrameLayout implements WidgetCard.Host {
    public interface Listener {
        /**
         * A widget was put on the page, or its last one was taken away.
         *
         * @param added true for a widget more, to turn to the page and show it there
         */
        void onWidgetsChanged(boolean added);
    }

    private static final int SIDE = 14;
    private static final int GAP = 12;

    private final HomeActivity home;
    private final WidgetHost host;
    private final Look look;
    private final Listener listener;
    private final WidgetModel model;
    private final ScrollView scroll;
    private final Flow flow;
    private final ArrayList<WidgetCard> cards = new ArrayList<>();
    private WidgetCard arranging;
    private boolean shown;

    public WidgetsPage(HomeActivity home, WidgetHost host, Listener listener) {
        super(home);
        this.home = home;
        this.host = host;
        this.listener = listener;
        look = Look.get(home);
        model = WidgetModel.load(home);
        flow = new Flow(home);
        scroll = new PageScroll(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        scroll.setClipToPadding(false);
        scroll.setClipChildren(false);
        scroll.addView(flow, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setClipChildren(false);
        build();
    }

    public boolean isEmpty() {
        return model.items.isEmpty();
    }

    @Override
    public boolean canScrollVertically(int direction) {
        return scroll.canScrollVertically(direction);
    }

    /** The page comes into sight or leaves it: the launcher's own widgets wake and rest with it. */
    public void setShown(boolean on) {
        shown = on;
        for (WidgetCard card : cards) {
            View v = card.getChildAt(0);
            if (v instanceof MoraWidget) ((MoraWidget) v).setShown(on);
        }
        if (!on && arranging != null) arranging.setArranging(false);
    }

    /** Something the widgets read was just allowed (the calendar, the contacts): they read it. */
    public void refresh() {
        if (!shown) return;
        setShown(false);
        setShown(true);
    }

    /** Back: a card being arranged is set down. False when there was nothing to undo. */
    public boolean onBack() {
        if (arranging == null) return false;
        arranging.setArranging(false);
        return true;
    }

    public View firstCard() {
        return cards.isEmpty() ? null : cards.get(0);
    }

    private void build() {
        flow.removeAllViews();
        cards.clear();
        for (WidgetModel.Item it : new ArrayList<>(model.items)) {
            WidgetCard card = card(it);
            if (card == null) continue;
            cards.add(card);
            flow.addView(card);
        }
        setShown(shown);
    }

    private WidgetCard card(final WidgetModel.Item it) {
        View content;
        Runnable settings = null;
        if (it.own()) {
            MoraWidget w = MoraWidget.create(home, look, it);
            if (w == null) return null;
            content = w;
            w.setSaver(() -> model.save(home));
            settings = w.settings(home, () -> model.save(home));
        } else {
            AppWidgetHostView v = host.view(it.id);
            if (v != null) {
                content = v;
            } else {
                // Its app is gone, or the launcher's data came back from a backup: the place is kept, to be cleared.
                TextView t = Ui.label(home, 23, look.textDim, Ui.regular);
                t.setText(R.string.widget_gone);
                t.setGravity(Gravity.CENTER);
                Ui.pad(t, 24, 12, 24, 12);
                content = t;
            }
        }
        return new WidgetCard(home, look, it, content, settings, this);
    }

    /** Adds one of the launcher's own widgets at the end of the page. */
    public void add(String kind) {
        WidgetModel.Item it = new WidgetModel.Item();
        it.kind = kind;
        it.id = model.newId();
        int[] size = MoraWidget.size(kind);
        it.w = size[0];
        it.h = size[1];
        append(it);
    }

    /** Adds a widget of another app, once the system has bound it. */
    public void addAndroid(int id, AppWidgetProviderInfo info) {
        WidgetModel.Item it = new WidgetModel.Item();
        it.kind = "android";
        it.id = id;
        it.provider = info == null ? "" : info.provider.flattenToShortString();
        // As wide and as tall as it says it needs, in the page's cells.
        float cell = Math.max(1f, (Ui.screenW - Ui.u(SIDE * 2 + GAP * 3)) / 4f);
        it.w = info != null && info.minWidth > cell * 2 ? 4 : 2;
        it.h = info == null ? 2 : Math.max(1, Math.min(6, Math.round(info.minHeight / (cell * 0.62f) + 0.4f)));
        append(it);
    }

    private void append(WidgetModel.Item it) {
        model.items.add(it);
        model.save(home);
        WidgetCard card = card(it);
        if (card != null) {
            cards.add(card);
            flow.addView(card);
            View v = card.getChildAt(0);
            if (v instanceof MoraWidget) ((MoraWidget) v).setShown(shown);
            if (Motion.on()) Motion.rise(card, 0);
            scroll.post(() -> scroll.smoothScrollTo(0, flow.getHeight()));
        }
        listener.onWidgetsChanged(true);
    }

    // Past the left edge of the page the trackpad goes back to the apps; past the right one there
    // is nothing, and it stays where it is.
    @Override
    public View focusSearch(View focused, int direction) {
        View next = super.focusSearch(focused, direction);
        if (direction != FOCUS_LEFT && direction != FOCUS_RIGHT) return next;
        for (Object p = next; p instanceof View; p = ((View) p).getParent()) {
            if (p == this) return next;
        }
        return direction == FOCUS_LEFT ? home.focusFromWidgetsEdge(focused) : focused;
    }

    // ---- arranging -----------------------------------------------------------------------

    @Override
    public WidgetHost widgets() {
        return host;
    }

    @Override
    public void arranging(WidgetCard card, boolean on) {
        if (on) {
            if (arranging != null && arranging != card) arranging.setArranging(false);
            arranging = card;
        } else if (arranging == card) {
            arranging = null;
        }
    }

    @Override
    public void move(WidgetCard card, int by) {
        int at = cards.indexOf(card);
        int to = at + by;
        if (at < 0 || to < 0 || to >= cards.size()) return;
        place(card, to);
    }

    @Override
    public void dropped(WidgetCard card, float x, float y) {
        // It takes the place of the card it was let go over, or goes back to its own.
        int to = cards.indexOf(card);
        for (int i = 0; i < cards.size(); i++) {
            WidgetCard other = cards.get(i);
            if (other == card) continue;
            if (x >= other.getLeft() && x <= other.getRight() && y >= other.getTop() && y <= other.getBottom()) {
                to = i;
                break;
            }
        }
        card.animate().translationX(0f).translationY(0f).setDuration(Motion.SETTLE).setInterpolator(Motion.SPRING).start();
        if (to != cards.indexOf(card)) place(card, to);
    }

    private void place(WidgetCard card, int to) {
        final HashMap<View, float[]> from = positions();
        cards.remove(card);
        cards.add(to, card);
        model.items.remove(card.item);
        model.items.add(to, card.item);
        model.save(home);
        flow.removeView(card);
        flow.addView(card, to);
        settle(from);
    }

    @Override
    public void resize(WidgetCard card, boolean width, int by) {
        final HashMap<View, float[]> from = positions();
        if (width) card.item.w = card.item.w >= WidgetModel.COLS ? WidgetModel.COLS / 2 : WidgetModel.COLS;
        else card.item.h = Math.max(1, Math.min(8, card.item.h + by));
        model.save(home);
        flow.requestLayout();
        settle(from);
    }

    @Override
    public void remove(WidgetCard card) {
        final HashMap<View, float[]> from = positions();
        card.setArranging(false);
        if (!card.item.own()) host.remove(card.item.id);
        View v = card.getChildAt(0);
        if (v instanceof MoraWidget) ((MoraWidget) v).setShown(false);
        cards.remove(card);
        model.items.remove(card.item);
        model.save(home);
        flow.removeView(card);
        settle(from);
        if (model.items.isEmpty()) listener.onWidgetsChanged(false);
    }

    private HashMap<View, float[]> positions() {
        HashMap<View, float[]> out = new HashMap<>();
        for (WidgetCard c : cards) out.put(c, new float[] {c.getLeft(), c.getTop()});
        return out;
    }

    /** After a change of order or size the cards slide from where they stood to where they stand. */
    private void settle(final HashMap<View, float[]> from) {
        if (!Motion.on()) return;
        Motion.beforeDraw(flow, () -> {
            for (WidgetCard c : cards) {
                float[] was = from.get(c);
                if (was == null || c.arranging()) continue;
                float dx = was[0] - c.getLeft();
                float dy = was[1] - c.getTop();
                if (dx == 0 && dy == 0) continue;
                c.setTranslationX(dx);
                c.setTranslationY(dy);
                c.animate().translationX(0f).translationY(0f).setDuration(Motion.MOVE).setInterpolator(Motion.OUT).start();
            }
        });
    }

    /** Lays the cards out row by row, each in the first place where it fits. */
    private final class Flow extends ViewGroup {
        Flow(Context c) {
            super(c);
            setClipChildren(false);
        }

        private int cell(int width) {
            return (width - Ui.u(SIDE * 2) - Ui.u(GAP) * (WidgetModel.COLS - 1)) / WidgetModel.COLS;
        }

        private int row(int width) {
            return Math.round(cell(width) * 0.62f);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int bottom = arrange(width, false);
            setMeasuredDimension(width, bottom + Ui.u(SIDE));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            arrange(r - l, true);
        }

        private int arrange(int width, boolean lay) {
            int cell = cell(width);
            int rowH = row(width);
            int gap = Ui.u(GAP);
            // How far down each column is taken.
            int[] filled = new int[WidgetModel.COLS];
            int bottom = Ui.u(SIDE);
            for (int i = 0; i < getChildCount(); i++) {
                WidgetCard card = (WidgetCard) getChildAt(i);
                int cols = Math.min(WidgetModel.COLS, card.item.w);
                int bestCol = 0;
                int bestRow = Integer.MAX_VALUE;
                for (int col = 0; col + cols <= WidgetModel.COLS; col += cols) {
                    int from = 0;
                    for (int k = col; k < col + cols; k++) from = Math.max(from, filled[k]);
                    if (from < bestRow) {
                        bestRow = from;
                        bestCol = col;
                    }
                }
                int w = cols * cell + (cols - 1) * gap;
                int h = card.item.h * rowH + (card.item.h - 1) * gap;
                int left = Ui.u(SIDE) + bestCol * (cell + gap);
                int top = Ui.u(SIDE) + bestRow * (rowH + gap);
                if (lay) {
                    card.layout(left, top, left + w, top + h);
                } else {
                    card.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                }
                for (int k = bestCol; k < bestCol + cols; k++) filled[k] = bestRow + card.item.h;
                bottom = Math.max(bottom, top + h);
            }
            return bottom;
        }
    }
}
