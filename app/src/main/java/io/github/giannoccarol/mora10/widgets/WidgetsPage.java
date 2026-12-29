/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.EmptyState;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.PageScroll;
import io.github.giannoccarol.mora10.Picture;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * The page of widgets, the last one, to the right of the apps: a column that scrolls, four cells
 * wide, where each widget takes half the width or all of it and as many rows as it was given. The
 * launcher's own widgets and those of other apps stand in the same frames, in the order the user
 * put them. The page is there while it is turned on in the settings (Prefs.WIDGETS_PAGE), empty
 * too: it then shows a picture and the key that puts the first widget on it. Turned off, it
 * keeps its widgets.
 *
 * A widget is arranged as on Android's own home. Held, it lifts and follows the finger: the
 * others make room where it passes, and a place to take it off the page comes down from the top.
 * Let go, it stands in an outline with handles on its edges that change its size, and two keys
 * in its corner (what it can be set to, and off the page); a touch anywhere else ends that. A
 * widget taken off can be put back for a few seconds.
 */
public final class WidgetsPage extends FrameLayout implements WidgetCard.Host, WidgetFrame.Host {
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
    private static final int MAX_ROWS = 8;
    /** The keys in the corner of the widget being arranged. */
    private static final int KEY = 56;
    /** How long a widget taken off the page can still be put back. */
    private static final long UNDO_MS = 8000;

    private final HomeActivity home;
    private final WidgetHost host;
    private final Look look;
    private final Listener listener;
    private final WidgetModel model;
    private final ScrollView scroll;
    private final Flow flow;
    private final ArrayList<WidgetCard> cards = new ArrayList<>();
    private final WidgetFrame frame;
    private final LinearLayout keys;
    private final KeyButton removeTarget;
    private final LinearLayout undoBar;
    private final EmptyState empty;
    private final int[] at = new int[2];
    private boolean shown;

    /** The widget in the outline, or null. */
    private WidgetCard chosen;
    private int resizeFromH;
    private float resizeFromY;

    /** The widget in the hand, or null. */
    private WidgetCard dragCard;
    private boolean dragMoved;
    private boolean overRemove;
    /** A drag that begins under the place that removes has to leave it once before it counts. */
    private boolean removeArmed;
    private float grabX;
    private float grabY;
    private float lastRawX;
    private float lastRawY;
    private long reorderAt;
    /** Where the widget in the hand stood when it was lifted. */
    private int liftedFrom;

    /** The widget just taken off, while it can still come back. */
    private WidgetCard removed;
    private int removedAt;
    private final Runnable forget = this::forgetRemoved;

    public WidgetsPage(HomeActivity home, WidgetHost host, Listener listener) {
        super(home);
        this.home = home;
        this.host = host;
        this.listener = listener;
        look = Look.get(home);
        model = WidgetModel.load(home);
        flow = new Flow(home);
        // A hold on the empty part of the page brings the home's menu, as on the pages of apps.
        flow.setOnLongClickListener(v -> {
            home.showHomeMenu();
            return true;
        });
        scroll = new PageScroll(home);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setFocusable(false);
        scroll.setClipToPadding(false);
        scroll.setClipChildren(false);
        // The column is as tall as the page at least: its empty part is there to be held.
        scroll.setFillViewport(true);
        scroll.addView(flow, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setClipChildren(false);

        // What the page shows while it holds nothing. It lies over the column and takes no
        // touch but on its key: a hold beside it still brings the home's menu.
        empty = new EmptyState(home, null);
        empty.set(Picture.SPOT_WIDGETS, home.getString(R.string.widgets_empty), home.getString(R.string.widgets_empty_text));
        empty.action(home.getString(R.string.widget_add), home::addWidget);
        empty.setVisibility(GONE);
        addView(empty, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Over the cards, whatever they are lifted to.
        frame = new WidgetFrame(home, look, this);
        frame.setTranslationZ(Ui.uf(24));
        frame.setVisibility(GONE);
        keys = new LinearLayout(home);
        keys.setClipChildren(false);
        keys.setTranslationZ(Ui.uf(24));
        keys.setVisibility(GONE);

        removeTarget = new KeyButton(home, look, Glyph.TRASH).label(home.getString(R.string.widget_remove_short)).raised();
        removeTarget.tone(look.dangerTonal, look.danger);
        removeTarget.setFocusable(false);
        removeTarget.setClickable(false);
        removeTarget.setVisibility(GONE);
        LayoutParams tlp = new LayoutParams(Ui.u(260), Ui.u(64), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tlp.topMargin = Ui.u(14);
        addView(removeTarget, tlp);

        undoBar = new LinearLayout(home);
        undoBar.setOrientation(LinearLayout.HORIZONTAL);
        undoBar.setGravity(Gravity.CENTER_VERTICAL);
        undoBar.setBackground(look.sheet());
        undoBar.setElevation(Ui.uf(12));
        undoBar.setClickable(true);
        Ui.pad(undoBar, 26, 8, 8, 8);
        TextView gone = Ui.line(home, 25, look.text, Ui.regular);
        gone.setText(R.string.widget_removed);
        undoBar.addView(gone, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton undo = new KeyButton(home, look, Glyph.UNDO).label(home.getString(R.string.hub_undo));
        undo.setContentDescription(home.getString(R.string.hub_undo));
        undo.setOnClickListener(v -> undoRemove());
        undoBar.addView(undo, new LinearLayout.LayoutParams(Ui.u(190), Ui.u(58)));
        undoBar.setVisibility(GONE);
        LayoutParams ulp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        ulp.leftMargin = ulp.rightMargin = ulp.bottomMargin = Ui.u(SIDE);
        addView(undoBar, ulp);

        build();
    }

    /** Empty once its last widget can no longer be put back. */
    public boolean isEmpty() {
        return model.items.isEmpty() && removed == null;
    }

    /** The picture and the key of the empty page come and go with the first and the last widget. */
    private void showEmpty() {
        boolean on = cards.isEmpty();
        if (on == (empty.getVisibility() == VISIBLE)) return;
        empty.animate().cancel();
        if (on) {
            empty.setVisibility(VISIBLE);
            empty.setAlpha(0f);
            empty.animate().alpha(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
        } else {
            empty.setVisibility(GONE);
        }
    }

    @Override
    public boolean canScrollVertically(int direction) {
        return scroll.canScrollVertically(direction);
    }

    /** The page comes into sight or leaves it: the launcher's own widgets wake and rest with it. */
    public void setShown(boolean on) {
        shown = on;
        for (WidgetCard card : cards) wake(card, on);
        if (!on) {
            if (dragCard != null) released(dragCard, false);
            choose(null);
            // Out of sight, nothing is left to put back: the page may go with its last widget.
            if (removed != null) App.MAIN.post(forget);
        }
    }

    private static void wake(WidgetCard card, boolean on) {
        View v = card.getChildAt(0);
        if (v instanceof MoraWidget) ((MoraWidget) v).setShown(on);
    }

    /** Something the widgets read was just allowed (the calendar, the contacts): they read it. */
    public void refresh() {
        if (!shown) return;
        for (WidgetCard card : cards) wake(card, false);
        for (WidgetCard card : cards) wake(card, true);
    }

    /** Back: the widget being arranged is left as it is. False when there was nothing to end. */
    public boolean onBack() {
        if (chosen == null) return false;
        choose(null);
        return true;
    }

    /** The Menu key on a widget that has the focus: it is arranged, or left as it is. */
    public boolean onMenuKey(View focus) {
        for (View v = focus; v != null && v != this; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (v instanceof WidgetCard) {
                choose(chosen == v ? null : (WidgetCard) v);
                return true;
            }
        }
        return false;
    }

    /** Where the trackpad lands on the page: its first widget, or the key of the empty page. */
    public View firstCard() {
        return cards.isEmpty() ? empty.key() : cards.get(0);
    }

    private void build() {
        for (WidgetCard card : cards) flow.removeView(card);
        cards.clear();
        if (frame.getParent() == null) {
            flow.addView(frame);
            flow.addView(keys);
        }
        for (WidgetModel.Item it : new ArrayList<>(model.items)) {
            WidgetCard card = card(it);
            if (card == null) continue;
            flow.addView(card, cards.size());
            cards.add(card);
        }
        showEmpty();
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
        final WidgetCard card = card(it);
        if (card != null) {
            flow.addView(card, cards.size());
            cards.add(card);
            showEmpty();
            wake(card, shown);
            if (Motion.on()) Motion.rise(card);
            // It comes in sight in its outline, ready to be given another size, as a widget
            // just set down on Android's home.
            scroll.post(() -> {
                if (!cards.contains(card)) return;
                choose(card);
                scroll.smoothScrollTo(0, flow.getHeight());
            });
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

    // ---- the outline ---------------------------------------------------------------------

    // A touch anywhere but on the handles and the keys of the widget in the outline ends it, and
    // then does what it would have done.
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && chosen != null && !onControls(e.getRawX(), e.getRawY())) {
            choose(null);
        }
        return super.dispatchTouchEvent(e);
    }

    private boolean onControls(float rawX, float rawY) {
        frame.getLocationOnScreen(at);
        if (frame.handleAt(rawX - at[0], rawY - at[1]) != 0) return true;
        keys.getLocationOnScreen(at);
        return rawX >= at[0] && rawX < at[0] + keys.getWidth() && rawY >= at[1] && rawY < at[1] + keys.getHeight();
    }

    @Override
    public void choose(WidgetCard card) {
        if (chosen == card) return;
        if (chosen != null) chosen.setChosen(false);
        chosen = card;
        if (card == null) {
            frame.setVisibility(GONE);
            keys.setVisibility(GONE);
        } else {
            card.setChosen(true);
            keys.removeAllViews();
            if (card.settings != null) keys.addView(cornerKey(Glyph.GEAR, R.string.sec_settings, false, card.settings));
            keys.addView(cornerKey(Glyph.TRASH, R.string.widget_remove, true, () -> remove(card)));
            for (View v : new View[] {frame, keys}) {
                v.animate().cancel();
                v.setTranslationX(0f);
                v.setTranslationY(0f);
                v.setVisibility(VISIBLE);
                v.setAlpha(0f);
                v.animate().alpha(1f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE).start();
            }
            reveal(card);
        }
        flow.requestLayout();
    }

    private KeyButton cornerKey(String glyph, int name, boolean danger, final Runnable run) {
        KeyButton k = new KeyButton(home, look, glyph).round().raised().glyphSize(26);
        if (danger) k.tone(look.dangerTonal, look.danger);
        k.setContentDescription(home.getString(name));
        // The arrows move the widget while it is arranged: these are for the finger.
        k.setFocusable(false);
        k.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.u(KEY), Ui.u(KEY));
        lp.leftMargin = keys.getChildCount() > 0 ? Ui.u(8) : 0;
        k.setLayoutParams(lp);
        return k;
    }

    /** Brings a card in sight, with the room its outline takes. */
    private void reveal(final WidgetCard card) {
        scroll.post(() -> {
            if (!cards.contains(card) || card.getHeight() == 0) return;
            int out = Ui.u(WidgetFrame.OUT);
            card.requestRectangleOnScreen(new Rect(0, -out, card.getWidth(), card.getHeight() + out), false);
        });
    }

    @Override
    public void resizeStarted(int handle, float rawX, float rawY) {
        if (chosen == null) return;
        resizeFromH = chosen.item.h;
        resizeFromY = rawY;
        Haptics.lift(chosen);
    }

    @Override
    public void resizeTo(int handle, float rawX, float rawY) {
        WidgetCard c = chosen;
        if (c == null) return;
        int w = c.item.w;
        int h = c.item.h;
        if (handle == WidgetFrame.BOTTOM) {
            float row = flow.row(flow.getWidth()) + Ui.u(GAP);
            h = resizeFromH + Math.round((rawY - resizeFromY) / row);
        } else {
            // The edge goes to the nearer of the two places it can stand in: the middle of the
            // page or its far side.
            flow.getLocationOnScreen(at);
            float x = (rawX - at[0]) / Math.max(1f, flow.getWidth());
            if (handle == WidgetFrame.RIGHT) w = x > 0.75f ? WidgetModel.COLS : WidgetModel.COLS / 2;
            else w = x < 0.25f ? WidgetModel.COLS : WidgetModel.COLS / 2;
        }
        h = Math.max(1, Math.min(MAX_ROWS, h));
        if (w != c.item.w || h != c.item.h) {
            Haptics.tick(c);
            resize(c, w, h);
        }
    }

    @Override
    public void resizeEnded() {
        if (chosen != null) Haptics.drop(chosen);
    }

    @Override
    public void resize(WidgetCard card, int w, int h) {
        w = w >= WidgetModel.COLS ? WidgetModel.COLS : WidgetModel.COLS / 2;
        h = Math.max(1, Math.min(MAX_ROWS, h));
        if (w == card.item.w && h == card.item.h) return;
        final HashMap<View, float[]> from = positions();
        card.item.w = w;
        card.item.h = h;
        model.save(home);
        flow.requestLayout();
        settle(from);
        if (!isInTouchMode()) reveal(card);
    }

    // ---- the hand ------------------------------------------------------------------------

    @Override
    public WidgetHost widgets() {
        return host;
    }

    @Override
    public void lifted(WidgetCard card, float rawX, float rawY) {
        choose(null);
        dragCard = card;
        liftedFrom = cards.indexOf(card);
        dragMoved = false;
        overRemove = false;
        flow.getLocationOnScreen(at);
        grabX = rawX - at[0] - card.getLeft();
        grabY = rawY - at[1] - card.getTop();
        lastRawX = rawX;
        lastRawY = rawY;
        card.setLifted(true);
        Haptics.lift(card);
    }

    @Override
    public void dragged(WidgetCard card, float rawX, float rawY) {
        if (card != dragCard) return;
        lastRawX = rawX;
        lastRawY = rawY;
        if (!dragMoved) {
            dragMoved = true;
            removeArmed = false;
            showRemoveTarget(true);
            postOnAnimation(autoScroll);
        }
        follow();
        boolean over = overRemoveTarget();
        if (!over) removeArmed = true;
        setOverRemove(over && removeArmed);
        if (!overRemove) reorder();
    }

    /** Keeps the card under the finger, wherever the page has laid it out meanwhile. */
    private void follow() {
        if (dragCard == null || !dragMoved) return;
        flow.getLocationOnScreen(at);
        dragCard.setTranslationX(lastRawX - at[0] - grabX - dragCard.getLeft());
        dragCard.setTranslationY(lastRawY - at[1] - grabY - dragCard.getTop());
    }

    private boolean overRemoveTarget() {
        removeTarget.getLocationOnScreen(at);
        float reach = Ui.uf(40);
        return lastRawY < at[1] + removeTarget.getHeight() + Ui.uf(24)
                && lastRawX > at[0] - reach && lastRawX < at[0] + removeTarget.getWidth() + reach;
    }

    private void setOverRemove(boolean over) {
        if (over == overRemove) return;
        overRemove = over;
        Haptics.threshold(removeTarget, over);
        removeTarget.tone(over ? look.danger : look.dangerTonal, over ? 0xFFFFFFFF : look.danger);
        removeTarget.invalidate();
        removeTarget.animate().scaleX(over ? 1.08f : 1f).scaleY(over ? 1.08f : 1f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE).start();
        if (dragCard != null) dragCard.setLeaving(over);
    }

    private void showRemoveTarget(boolean on) {
        removeTarget.animate().cancel();
        if (on) {
            removeTarget.tone(look.dangerTonal, look.danger);
            removeTarget.setScaleX(1f);
            removeTarget.setScaleY(1f);
            removeTarget.setVisibility(VISIBLE);
            removeTarget.setAlpha(0f);
            removeTarget.setTranslationY(-Ui.uf(40));
            removeTarget.animate().alpha(1f).translationY(0f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
        } else if (removeTarget.getVisibility() == VISIBLE) {
            removeTarget.animate().alpha(0f).translationY(-Ui.uf(40)).setDuration(Motion.CLOSE).setInterpolator(Motion.CURVE)
                    .withEndAction(() -> removeTarget.setVisibility(GONE)).start();
        }
    }

    /**
     * The card in the hand takes the place of the one it is carried over, once its middle is
     * past the middle of that one: the others close up behind it and make room in front.
     */
    private void reorder() {
        long now = SystemClock.uptimeMillis();
        if (dragCard == null || now - reorderAt < 200) return;
        float cx = dragCard.getLeft() + dragCard.getTranslationX() + dragCard.getWidth() / 2f;
        float cy = dragCard.getTop() + dragCard.getTranslationY() + dragCard.getHeight() / 2f;
        int from = cards.indexOf(dragCard);
        for (int i = 0; i < cards.size(); i++) {
            WidgetCard other = cards.get(i);
            if (other == dragCard) continue;
            if (cx < other.getLeft() || cx > other.getRight() || cy < other.getTop() || cy > other.getBottom()) continue;
            // Side by side they change places along the row, otherwise down the page.
            int shared = Math.min(other.getBottom(), dragCard.getBottom()) - Math.max(other.getTop(), dragCard.getTop());
            boolean sameRow = shared > Math.min(other.getHeight(), dragCard.getHeight()) / 2;
            float mid = sameRow ? (other.getLeft() + other.getRight()) / 2f : (other.getTop() + other.getBottom()) / 2f;
            float mine = sameRow ? cx : cy;
            if (i > from ? mine > mid : mine < mid) {
                reorderAt = now;
                Haptics.tick(dragCard);
                place(dragCard, i);
            }
            return;
        }
        // Over no widget: the empty half of a row, where it goes after the widget on its left,
        // or the end of the page, where it goes after the last one.
        WidgetCard before = null;
        WidgetCard last = null;
        for (WidgetCard other : cards) {
            if (other == dragCard) continue;
            last = other;
            if (cy >= other.getTop() && cy <= other.getBottom() && cx > other.getRight()) before = other;
        }
        if (before == null && last != null && cy > last.getBottom()) before = last;
        if (before == null) return;
        int to = cards.indexOf(before) + 1;
        if (from < to) to--;
        if (to != from) {
            reorderAt = now;
            Haptics.tick(dragCard);
            place(dragCard, to);
        }
    }

    // Near the top and the bottom of the page the column moves under the card in the hand.
    private final Runnable autoScroll = new Runnable() {
        @Override
        public void run() {
            if (dragCard == null || !dragMoved) return;
            getLocationOnScreen(at);
            float y = lastRawY - at[1];
            float band = Ui.uf(110);
            float top = removeTarget.getBottom() + Ui.uf(24);
            int by = 0;
            if (y > getHeight() - band) {
                by = Math.round(Ui.uf(18) * Math.min(1f, (y - (getHeight() - band)) / band));
            } else if (!overRemove && y < top + band) {
                by = -Math.round(Ui.uf(18) * Math.min(1f, (top + band - y) / band));
            }
            if (by != 0 && scroll.canScrollVertically(by)) {
                scroll.scrollBy(0, by);
                follow();
                if (!overRemove) reorder();
            }
            postOnAnimation(this);
        }
    };

    @Override
    public void released(WidgetCard card, boolean moved) {
        if (card != dragCard) return;
        boolean take = moved && overRemove;
        dragCard = null;
        dragMoved = false;
        if (overRemove) setOverRemove(false);
        showRemoveTarget(false);
        if (take) {
            Haptics.done(card);
            remove(card);
            // On its way up it took the places it passed over: put back, it returns to the one
            // it was lifted from.
            if (liftedFrom >= 0) removedAt = liftedFrom;
            return;
        }
        float dx = card.getTranslationX();
        float dy = card.getTranslationY();
        card.setLifted(false);
        Haptics.drop(card);
        choose(card);
        if (Motion.on()) {
            // Its outline and its keys land with it.
            slide(frame, dx, dy);
            slide(keys, dx, dy);
        }
    }

    @Override
    public void move(WidgetCard card, int by) {
        int from = cards.indexOf(card);
        int to = from + by;
        if (from < 0 || to < 0 || to >= cards.size()) {
            Haptics.refuse(card);
            return;
        }
        place(card, to);
        reveal(card);
    }

    private void place(WidgetCard card, int to) {
        final HashMap<View, float[]> from = positions();
        cards.remove(card);
        cards.add(to, card);
        model.items.remove(card.item);
        model.items.add(to, card.item);
        model.save(home);
        // The card stays the child it was: taking it out of the column would end the touch
        // that carries it. The column is laid out in the order of the list.
        flow.requestLayout();
        settle(from);
    }

    @Override
    public void remove(WidgetCard card) {
        // One at a time: the one taken off before is gone for good.
        forgetRemoved();
        final HashMap<View, float[]> from = positions();
        if (chosen == card) choose(null);
        clearAway(card);
        boolean focused = card.hasFocus();
        wake(card, false);
        removedAt = cards.indexOf(card);
        removed = card;
        cards.remove(card);
        model.items.remove(card.item);
        model.save(home);
        flow.removeView(card);
        settle(from);
        if (focused && !cards.isEmpty()) cards.get(Math.min(removedAt, cards.size() - 1)).requestFocus();
        showEmpty();
        showUndo(true);
        App.MAIN.removeCallbacks(forget);
        App.MAIN.postDelayed(forget, UNDO_MS);
    }

    /** Its picture clears where it was, or where the finger left it, while the others close over it. */
    private void clearAway(WidgetCard card) {
        if (!Motion.on() || !card.isShown() || card.getWidth() == 0 || card.getHeight() == 0) return;
        try {
            Bitmap picture = Bitmap.createBitmap(card.getWidth(), card.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(picture);
            Path round = new Path();
            float r = Ui.uf(Look.R_PANEL);
            round.addRoundRect(0f, 0f, card.getWidth(), card.getHeight(), r, r, Path.Direction.CW);
            c.clipPath(round);
            c.saveLayerAlpha(null, Math.round(255 * card.getAlpha()));
            card.draw(c);
            c.restore();
            int[] place = new int[2];
            card.getLocationOnScreen(place);
            Rect where = new Rect(place[0], place[1], place[0] + Math.round(card.getWidth() * card.getScaleX()),
                    place[1] + Math.round(card.getHeight() * card.getScaleY()));
            home.root().leave(picture, where, Motion.CLOSE);
        } catch (RuntimeException | OutOfMemoryError e) {
            // A widget that only the graphics card can draw: it goes without a picture.
        }
    }

    private void undoRemove() {
        final WidgetCard card = removed;
        if (card == null) return;
        App.MAIN.removeCallbacks(forget);
        removed = null;
        final HashMap<View, float[]> from = positions();
        int to = Math.max(0, Math.min(removedAt, cards.size()));
        card.animate().cancel();
        card.setTranslationX(0f);
        card.setTranslationY(0f);
        card.setTranslationZ(0f);
        card.setScaleX(1f);
        card.setScaleY(1f);
        card.setAlpha(1f);
        cards.add(to, card);
        model.items.add(to, card.item);
        model.save(home);
        flow.addView(card, to);
        showEmpty();
        wake(card, shown);
        showUndo(false);
        settle(from);
        if (Motion.on()) Motion.rise(card);
        reveal(card);
    }

    /** The time to put it back is over: a widget of another app is given back to the system. */
    private void forgetRemoved() {
        App.MAIN.removeCallbacks(forget);
        WidgetCard card = removed;
        if (card == null) return;
        removed = null;
        if (!card.item.own()) host.remove(card.item.id);
        if (MoraWidget.DEVICE.equals(card.item.kind)) {
            boolean another = false;
            for (WidgetModel.Item it : model.items) another |= MoraWidget.DEVICE.equals(it.kind);
            if (!another) App.IO.execute(() -> BatteryLog.end(home.getApplicationContext()));
        }
        showUndo(false);
        if (model.items.isEmpty()) listener.onWidgetsChanged(false);
    }

    private void showUndo(boolean on) {
        if (on == (undoBar.getVisibility() == VISIBLE)) return;
        undoBar.animate().cancel();
        if (on) {
            undoBar.setVisibility(VISIBLE);
            undoBar.setAlpha(0f);
            undoBar.setTranslationY(Ui.uf(30));
            undoBar.animate().alpha(1f).translationY(0f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
        } else {
            undoBar.animate().alpha(0f).translationY(Ui.uf(30)).setDuration(Motion.CLOSE).setInterpolator(Motion.CURVE)
                    .withEndAction(() -> undoBar.setVisibility(GONE)).start();
        }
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
                // The one in the hand is where the finger is.
                if (was == null || c == dragCard) continue;
                float dx = was[0] - c.getLeft();
                float dy = was[1] - c.getTop();
                if (dx == 0 && dy == 0) continue;
                slide(c, dx, dy);
                if (c == chosen) {
                    // Its outline and its keys go with it.
                    slide(frame, dx, dy);
                    slide(keys, dx, dy);
                }
            }
        });
    }

    private static void slide(View v, float dx, float dy) {
        v.setTranslationX(dx);
        v.setTranslationY(dy);
        v.animate().translationX(0f).translationY(0f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
    }

    /** Lays the cards out row by row in their order, each in the first place where it fits. */
    private final class Flow extends ViewGroup {
        Flow(Context c) {
            super(c);
            setClipChildren(false);
        }

        private int cell(int width) {
            return (width - Ui.u(SIDE * 2) - Ui.u(GAP) * (WidgetModel.COLS - 1)) / WidgetModel.COLS;
        }

        int row(int width) {
            return Math.round(cell(width) * 0.62f);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int bottom = arrange(width, false);
            // Under the widget in the outline there is room for the handle of its lower edge.
            int height = bottom + Ui.u(SIDE) + (chosen != null ? Ui.u(WidgetFrame.OUT) : 0);
            if (MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY) height = Math.max(height, MeasureSpec.getSize(heightSpec));
            setMeasuredDimension(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            arrange(r - l, true);
            follow();
        }

        private int arrange(int width, boolean lay) {
            int cell = cell(width);
            int rowH = row(width);
            int gap = Ui.u(GAP);
            // How far down each column is taken.
            int[] filled = new int[WidgetModel.COLS];
            int bottom = Ui.u(SIDE);
            for (WidgetCard card : cards) {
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
                card.col = bestCol;
                if (lay) {
                    card.layout(left, top, left + w, top + h);
                } else {
                    card.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                }
                if (card == chosen) around(left, top, w, h, lay);
                for (int k = bestCol; k < bestCol + cols; k++) filled[k] = bestRow + card.item.h;
                bottom = Math.max(bottom, top + h);
            }
            return bottom;
        }

        /** The outline goes around the chosen card, and its keys in the card's lower corner. */
        private void around(int left, int top, int w, int h, boolean lay) {
            int out = Ui.u(WidgetFrame.OUT);
            if (!lay) {
                frame.measure(MeasureSpec.makeMeasureSpec(w + 2 * out, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(h + 2 * out, MeasureSpec.EXACTLY));
                keys.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                return;
            }
            frame.layout(left - out, top - out, left + w + out, top + h + out);
            // A half-width widget shows the edge that has somewhere to go: the one towards the
            // middle of the page. A full one can only be made narrower from the right.
            boolean right = chosen.item.w >= WidgetModel.COLS || chosen.col == 0;
            frame.setHandles((right ? WidgetFrame.RIGHT : WidgetFrame.LEFT) | WidgetFrame.BOTTOM);
            int in = Ui.u(10);
            int kw = keys.getMeasuredWidth();
            int kh = keys.getMeasuredHeight();
            int kTop = top + Math.max((h - kh) / 2, h - in - kh);
            // On a low widget the keys stand at the height of the right handle: they keep clear of it.
            boolean beside = right && kTop < top + h / 2 + Ui.u(16) && kTop + kh > top + h / 2 - Ui.u(16);
            int kRight = left + w - (beside ? Ui.u(30) : in);
            keys.layout(kRight - kw, kTop, kRight, kTop + kh);
        }
    }
}
