/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.text.TextPaint;
import android.view.KeyEvent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.search.History;

import java.util.Calendar;
import java.util.List;

/**
 * What stands under the Hub's search field: three keys that narrow the search (where the words are
 * looked for, only entries with pictures, how far back) and, while nothing is typed, the last
 * searches, to do one again at a touch.
 */
final class SearchKeys extends LinearLayout {
    interface Host {
        /** One of the keys was changed. */
        void narrowed();

        /** One of the last searches was chosen. */
        void again(String words);

        /** The row of the last searches comes or goes: the list below moves with it. */
        void resizing();

        /** The trackpad goes on past the keys: up to the field, down to the list. */
        void leave(boolean down);
    }

    private static final int KEY = 54;

    private final Look look;
    private final Host host;
    private final HubStore.Filter filter = new HubStore.Filter();
    private final KeyButton where;
    private final KeyButton pictures;
    private final KeyButton when;
    private final LinearLayout keys;
    private final HorizontalScrollView recentBox;
    private final LinearLayout recent;
    /** 0 any time, 1 today, or the last so many days. */
    private int days;

    SearchKeys(Context c, Look look, Host host) {
        super(c);
        this.look = look;
        this.host = host;
        setOrientation(VERTICAL);
        keys = new LinearLayout(c);
        keys.setOrientation(HORIZONTAL);
        where = key(Glyph.SEARCH);
        where.setOnClickListener(v -> chooseWhere());
        pictures = key(Glyph.IMAGE).label(c.getString(R.string.hub_with_picture));
        pictures.setContentDescription(pictures.getLabel());
        pictures.setOnClickListener(v -> {
            filter.pictures = !filter.pictures;
            changed();
        });
        when = key(Glyph.CLOCK);
        when.setOnClickListener(v -> chooseWhen());
        addView(keys, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(KEY)));

        recent = new LinearLayout(c);
        recent.setOrientation(HORIZONTAL);
        recentBox = new HorizontalScrollView(c);
        recentBox.setHorizontalScrollBarEnabled(false);
        recentBox.setOverScrollMode(OVER_SCROLL_NEVER);
        recentBox.setFocusable(false);
        recentBox.addView(recent, new HorizontalScrollView.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.u(KEY)));
        LayoutParams rlp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(KEY));
        rlp.topMargin = Ui.u(8);
        recentBox.setVisibility(GONE);
        addView(recentBox, rlp);
        show();
    }

    private KeyButton key(String glyph) {
        KeyButton k = new KeyButton(getContext(), look, glyph).glyphSize(26);
        LayoutParams lp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        if (keys.getChildCount() > 0) lp.leftMargin = Ui.u(8);
        keys.addView(k, lp);
        return k;
    }

    HubStore.Filter filter() {
        return filter;
    }

    /** Back to looking everywhere, for the next search. */
    void reset() {
        filter.where = HubStore.Filter.ANYWHERE;
        filter.pictures = false;
        filter.since = 0;
        days = 0;
        show();
    }

    /** The last searches are for an empty field. */
    void typed(boolean empty) {
        List<String> last = History.inHub(getContext());
        boolean on = empty && !last.isEmpty();
        if (on) fill(last);
        if (on == (recentBox.getVisibility() == VISIBLE)) return;
        host.resizing();
        recentBox.setVisibility(on ? VISIBLE : GONE);
    }

    private void fill(List<String> last) {
        final Context c = getContext();
        recent.removeAllViews();
        TextPaint p = new TextPaint();
        p.setTypeface(Ui.semibold);
        p.setTextSize(Ui.uf(23));
        for (final String words : last) {
            KeyButton k = new KeyButton(c, look, null).label(words);
            k.setContentDescription(words);
            k.setOnClickListener(v -> host.again(words));
            LayoutParams lp = new LayoutParams(Math.min(Ui.u(330), Math.round(p.measureText(words)) + Ui.u(46)),
                    LayoutParams.MATCH_PARENT);
            lp.rightMargin = Ui.u(8);
            recent.addView(k, lp);
        }
        KeyButton forget = new KeyButton(c, look, Glyph.CLOSE).round().bare().glyphSize(24);
        forget.setContentDescription(c.getString(R.string.hub_search_forget));
        forget.setOnClickListener(v -> {
            History.clearHub(c);
            typed(true);
            host.leave(false);
        });
        recent.addView(forget, new LayoutParams(Ui.u(KEY), LayoutParams.MATCH_PARENT));
        recentBox.scrollTo(0, 0);
    }

    // ---- choosing ------------------------------------------------------------------------

    private static final int[] WHERE = {R.string.hub_in_all, R.string.hub_in_sender, R.string.hub_in_words};
    private static final String[] WHERE_GLYPHS = {Glyph.SEARCH, Glyph.PERSON, Glyph.NOTE};
    private static final int[] DAYS = {0, 1, 7, 30};

    private void chooseWhere() {
        Sheet s = new Sheet(getContext(), getContext().getString(R.string.hub_in));
        for (int i = 0; i < WHERE.length; i++) {
            final int at = i;
            s.choice(WHERE_GLYPHS[i], null, getContext().getString(WHERE[i]), null, filter.where == i, () -> {
                filter.where = at;
                changed();
            });
        }
        s.show();
    }

    private void chooseWhen() {
        Sheet s = new Sheet(getContext(), getContext().getString(R.string.hub_when));
        for (final int d : DAYS) {
            s.choice(Glyph.CLOCK, null, name(d), null, days == d, () -> {
                days = d;
                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                // Whole days, today being one of them.
                cal.add(Calendar.DAY_OF_YEAR, 1 - d);
                filter.since = d == 0 ? 0 : cal.getTimeInMillis();
                changed();
            });
        }
        s.show();
    }

    private String name(int d) {
        return d == 0 ? getContext().getString(R.string.hub_when_any)
                : d == 1 ? getContext().getString(R.string.today) : getContext().getString(R.string.hub_when_days, d);
    }

    private void changed() {
        show();
        host.narrowed();
    }

    private void show() {
        String w = getContext().getString(WHERE[filter.where]);
        where.label(w).setGlyph(WHERE_GLYPHS[filter.where]);
        where.setContentDescription(getContext().getString(R.string.hub_in) + ", " + w);
        where.setSelected(filter.where != HubStore.Filter.ANYWHERE);
        pictures.setSelected(filter.pictures);
        // Under the focus a key that is on looks like one that is not: the tick tells them apart.
        pictures.setGlyph(filter.pictures ? Glyph.CHECK : Glyph.IMAGE);
        when.label(name(days)).invalidate();
        when.setContentDescription(getContext().getString(R.string.hub_when) + ", " + name(days));
        when.setSelected(days != 0);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        // Between the two rows the focus moves by itself; past them it is the Hub's to place.
        int code = e.getKeyCode();
        View on = getFocusedChild();
        if (e.getAction() == KeyEvent.ACTION_DOWN && on != null) {
            boolean two = recentBox.getVisibility() == VISIBLE;
            if (code == KeyEvent.KEYCODE_DPAD_DOWN && (on == recentBox || !two)) {
                host.leave(true);
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_UP && on == keys) {
                host.leave(false);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
}
