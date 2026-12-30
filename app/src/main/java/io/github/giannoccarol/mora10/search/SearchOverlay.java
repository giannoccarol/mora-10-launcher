/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.Manifest;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.SideMenu;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.DropList;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Search over the home, with nothing drawn behind it: the home stays in view. The search bar sits
 * at the bottom, where the page indicator turns into it, and stays there; what is found floats
 * above it in one card. The best match is the lowest row, right above the bar, with the key that
 * Enter presses on it; the others stack upwards from it, kind by kind, each kind named at the end
 * of its topmost row. A key at the start of the bar narrows the search to one kind.
 */
public final class SearchOverlay extends FrameLayout {
    private static final int ROW_H = 76;
    private static final int BAR_H = 76;
    private static final int MARGIN = 14;
    /** What the card takes besides its rows: its padding and the gap above it. */
    private static final int CARD_PAD = 30;
    /** How far inside the card a lit row lies, at its sides and, for the first and the last row, above and below. */
    private static final int LIT_INSET = (int) Look.LIT_INSET;
    /** The line between one kind of result and the next. */
    private static final int GROUP_GAP = 13;
    /** A row among the kinds to choose from: lower than a result, so that the six stand above the keyboard. */
    private static final int PICK_H = 64;
    /** The most rows of apps the card shows, and of anything else. */
    private static final int MAX_APPS = 4;
    private static final int MAX_OTHER = 3;
    /** The web search and the apps chosen to take one. */
    private static final int MAX_WEB = 5;
    /** The ways to reach a person are few and all wanted: they are all shown. */
    private static final int MAX_REACH = 5;
    /** As many rows as stand above the bar on a square screen. */
    private static final int USUAL_ROWS = 6;

    private final HomeActivity home;
    private final Look look;
    private final EditText field;
    private final LinearLayout bar;
    private final ScrollView scroll;
    private final LinearLayout cards;
    private final ArrayList<SearchEngine.Result> rows = new ArrayList<>();
    private final ArrayList<String> headers = new ArrayList<>();
    /** The row views, in the order of {@link #rows}: the first is the lowest on the screen. */
    private final ArrayList<Row> rowViews = new ArrayList<>();
    /** All the rows made so far, whether the last results needed them or not. */
    private final ArrayList<Row> madeRows = new ArrayList<>();
    private final DropList card;
    /** How the card is laid out now: a sign for each row, and whether a line stands under it. */
    private String laidOut = "";
    /** Everything the last query found; {@link #rows} is the part of it that fits on the screen. */
    private List<SearchEngine.Result> found = new ArrayList<>();
    private int generation;
    /** The kind of result the search is narrowed to, or all of them. */
    private int scope = SearchEngine.ALL;
    private static final int[] SCOPES = {SearchEngine.ALL, SearchEngine.APP, SearchEngine.CONTACT, SearchEngine.HUB,
            SearchEngine.SETTING, SearchEngine.WEB};
    private static final int[] SCOPE_NAMES = {R.string.scope_all, R.string.sec_apps, R.string.scope_people,
            R.string.scope_messages, R.string.sec_settings, R.string.sec_web};
    private static final String[] SCOPE_GLYPHS = {Glyph.SEARCH, Glyph.WIDGETS, Glyph.PERSON, Glyph.MAIL, Glyph.GEAR,
            Glyph.GLOBE};
    /** The search mark at the start of the bar, and the key that takes its place once something is typed. */
    private final View mark;
    private final ScopeKey scopeKey;
    /** The card shows the kinds to narrow the search to, in place of what was found. */
    private boolean picking;
    private boolean cardsShown;
    private boolean enterDown;
    private int lastHeight;
    /** How long after its last step the keyboard is taken to be at rest. */
    private static final int REFIT_MS = 60;
    private final Runnable refit = this::refit;
    private boolean leaving;
    /** What it left from: how clear the cards were, and how far down all of it stood. */
    private float clearFrom;
    private float downFrom;

    public SearchOverlay(Context c) {
        super(c);
        home = (HomeActivity) c;
        look = Look.get(c);
        // No backdrop. A touch outside the bar and the cards closes the search.
        setOnClickListener(v -> home.closeSearch());

        cards = new LinearLayout(c);
        cards.setOrientation(LinearLayout.VERTICAL);
        cards.setGravity(Gravity.BOTTOM);
        cards.setClipChildren(false);
        cards.setClipToPadding(false);
        // Room all round for the cards' shadows.
        cards.setPadding(Ui.u(MARGIN), Ui.u(16), Ui.u(MARGIN), Ui.u(14));
        cards.setOnClickListener(v -> home.closeSearch());
        scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        scroll.addView(cards, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        slp.bottomMargin = Ui.u(BAR_H + MARGIN);
        addView(scroll, slp);
        // One light for all the rows, that runs along with the finger. While there is more than
        // the screen holds, a finger that slides scrolls it instead.
        card = new DropList(c, look, 1);
        card.setBackground(look.sheet());
        card.setElevation(Ui.uf(14));
        card.setClickable(true);
        card.setPadding(0, Ui.u(LIT_INSET - 1), 0, Ui.u(LIT_INSET - 1));
        // The rows it usually takes: made with the rest, not as the first letter is typed.
        for (int i = 0; i < USUAL_ROWS; i++) madeRows.add(new Row(c));

        // The field is one long key: search mark (or the key that narrows the search), text, close.
        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(look.keycap(look.key, BAR_H / 2f));
        bar.setElevation(Ui.uf(14));
        bar.setClickable(true);
        mark = new View(c);
        mark.setBackground(new Glyph(Glyph.SEARCH, look.textDim));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.u(34), Ui.u(34));
        ilp.setMargins(Ui.u(26), 0, Ui.u(4), 0);
        bar.addView(mark, ilp);
        scopeKey = new ScopeKey(c);
        scopeKey.show(c.getString(SCOPE_NAMES[0]), false);
        scopeKey.setVisibility(GONE);
        scopeKey.setOnClickListener(v -> {
            picking = !picking;
            Haptics.tick(v);
            fit();
        });
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.u(52));
        klp.setMargins(Ui.u(12), 0, 0, 0);
        bar.addView(scopeKey, klp);
        field = new EditText(c);
        field.setId(View.generateViewId());
        field.setSingleLine(true);
        field.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(30));
        field.setTypeface(Ui.regular);
        field.setTextColor(look.text);
        field.setHintTextColor(look.textFaint);
        look.mark(field);
        field.setHint(R.string.search_hint);
        field.setBackground(null);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        Ui.pad(field, 10, 14, 10, 14);
        bar.addView(field, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton close = new KeyButton(c, look, Glyph.CLOSE).round().bare().glyphSize(26);
        close.setContentDescription(c.getString(R.string.close));
        close.setFocusable(false);
        close.setOnClickListener(v -> home.closeSearch());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.u(60), Ui.u(60));
        clp.rightMargin = Ui.u(8);
        bar.addView(close, clp);
        // The bar lies exactly over the field the page indicator draws in the bottom row.
        LayoutParams blp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(BAR_H), Gravity.BOTTOM);
        blp.setMargins(Ui.u(MARGIN), 0, Ui.u(MARGIN), Ui.u(MARGIN));
        addView(bar, blp);

        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                search(s.toString());
            }
        });
        field.setOnEditorActionListener((v, actionId, event) -> {
            runFirst();
            return true;
        });
        field.setOnFocusChangeListener((v, has) -> {
            if (!rowViews.isEmpty()) rowViews.get(0).invalidate();
        });
        field.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                // The result runs when the key is let go, not when it goes down: running it closes
                // the search and moves the focus to the home, and a key still held would be let go
                // on whatever has the focus there, pressing that as well.
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    enterDown = true;
                } else if (event.getAction() == KeyEvent.ACTION_UP && enterDown) {
                    enterDown = false;
                    // With Shift, the other thing the first result can do (text instead of call).
                    if (event.isShiftPressed() && !picking && !rows.isEmpty() && !rows.get(0).more.isEmpty()) {
                        runExtra(rows.get(0), rows.get(0).more.get(0));
                    } else {
                        runFirst();
                    }
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_TAB) {
                // Tab goes through the kinds of result the search can be narrowed to.
                if (event.getAction() == KeyEvent.ACTION_DOWN && scopeKey.getVisibility() == VISIBLE) {
                    int at = 0;
                    for (int i = 0; i < SCOPES.length; i++) if (SCOPES[i] == scope) at = i;
                    setScope(SCOPES[(at + (event.isShiftPressed() ? SCOPES.length - 1 : 1)) % SCOPES.length]);
                }
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MENU) {
                if (event.getAction() == KeyEvent.ACTION_UP && !picking && !rows.isEmpty()) showMore(rows.get(0));
                return true;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                // Enter already runs the first result: going up lands on the one after it.
                if (!rowViews.isEmpty()) rowViews.get(Math.min(1, rowViews.size() - 1)).requestFocus();
                return true;
            }
            return keyCode == KeyEvent.KEYCODE_DPAD_DOWN;
        });
    }

    // Back closes the search in one go, keyboard and all. Left to itself the on-screen keyboard
    // takes the first Back for itself, even when it is not on the screen because a physical
    // keyboard is attached, and the bar would need a second one.
    @Override
    public boolean dispatchKeyEventPreIme(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                // Back first puts away the choice of kinds, then the search.
                if (picking) {
                    picking = false;
                    fit();
                } else {
                    home.closeSearch();
                }
            }
            return true;
        }
        return super.dispatchKeyEventPreIme(event);
    }

    /** Made with this look, so that it can still be shown. */
    public boolean madeWith(Look now) {
        return look == now;
    }

    public String query() {
        return field.getText().toString();
    }

    public boolean fieldFocused() {
        return field.hasFocus();
    }

    /** Opens with the first typed characters already in the field. */
    public void open(String initial) {
        field.setText(initial);
        field.setSelection(field.length());
        field.requestFocus();
        // With nothing typed yet, what is usually opened from here and the last searches.
        if (initial == null || initial.isEmpty()) search("");
    }

    /** Narrows the search to one kind of result, or widens it again. */
    private void setScope(int kind) {
        if (scope == kind) {
            if (picking) {
                picking = false;
                fit();
            }
            return;
        }
        scope = kind;
        for (int i = 0; i < SCOPES.length; i++) {
            if (SCOPES[i] == kind) scopeKey.show(getContext().getString(SCOPE_NAMES[i]), kind != SearchEngine.ALL);
        }
        Haptics.tick(scopeKey);
        search(field.getText().toString());
    }

    /**
     * The key that narrows the search stands at the start of the bar, in the place of the search
     * mark, while there is something to narrow.
     */
    private void showScope(boolean show) {
        if (show == (scopeKey.getVisibility() == VISIBLE)) return;
        scopeKey.setVisibility(show ? VISIBLE : GONE);
        mark.setVisibility(show ? GONE : VISIBLE);
        if (show && Motion.on()) Motion.pop(scopeKey);
    }

    /** How far down the bar is when it is just under the edge, in pixels. */
    private static float below() {
        return Ui.u(BAR_H + MARGIN * 2);
    }

    /**
     * The bar and what is found stand this many pixels under their place: they move as one, up
     * from under the edge as the search comes in, down again as it leaves.
     */
    private final Motion.Slide ride = new Motion.Slide(this::place);

    private void place(float down) {
        bar.setTranslationY(Motion.px(down));
        scroll.setTranslationY(Motion.px(down));
        // What was found is taller than the way down: it clears on it.
        if (leaving) scroll.setAlpha(clearFrom * Math.max(0f, Math.min(1f, 1f - (down - downFrom) / Math.max(1f, below() - downFrom))));
    }

    /** The bar rises from under the edge, with the keyboard if one comes. */
    public void enter() {
        ride.hold(below());
        ride.to(0f, Motion.OPEN, 0f, null);
    }

    /**
     * Goes back under the edge, bar and cards together.
     *
     * @param gone run when there is nothing left to show
     */
    public void leave(final Runnable gone) {
        leaving = true;
        Motion.hold(scroll, true);
        clearFrom = scroll.getAlpha();
        downFrom = ride.get();
        setOnClickListener(null);
        setClickable(false);
        field.clearFocus();
        field.setCursorVisible(false);
        ride.to(below(), Motion.CLOSE, 0f, gone);
    }

    /**
     * Tells the keyboard that the field is no longer one to write in, when the search closes.
     * After a touch no other view takes the focus from it, so nothing would tell the keyboard
     * otherwise: it would go on taking the keys typed next on the home for this field, and they
     * would never start a new search.
     */
    public void release() {
        field.setInputType(android.text.InputType.TYPE_NULL);
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        // On its way out it is no longer there for the finger.
        return !leaving && super.dispatchTouchEvent(e);
    }

    // The overlay's lower edge stands on the on-screen keyboard: see Keyboard. With more or less
    // room above the bar other results fit, once the keyboard has come to rest.
    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int height = bottom - top;
        if (lastHeight != 0 && height != lastHeight && !leaving) {
            removeCallbacks(refit);
            postDelayed(refit, REFIT_MS);
        }
        lastHeight = height;
    }

    /** Sends a key typed while a result has the focus back to the text field. */
    public void type(KeyEvent event) {
        field.requestFocus();
        field.dispatchKeyEvent(event);
    }

    public View field() {
        return field;
    }

    private void refit() {
        if (!leaving && !found.isEmpty()) fit();
    }

    /**
     * Chooses what is shown of the results: a few of each kind, kinds in the order they were
     * found, and no more than stands above the bar without scrolling. More typing narrows it.
     */
    private void fit() {
        // The room above the bar: worked out from the whole height, since the card's own box may
        // not have been laid out again yet.
        int whole = getHeight() > 0 ? getHeight() : home.root().getHeight();
        int room = whole - Ui.u(BAR_H + MARGIN + CARD_PAD);
        room -= cards.getPaddingTop() + cards.getPaddingBottom();
        // A square screen with the on-screen keyboard up has hardly any: the best answer is still shown.
        room = Math.max(room, Ui.u(ROW_H));
        rows.clear();
        headers.clear();
        if (picking) {
            // The kinds the search can be narrowed to, the first of them at the top.
            for (int i = SCOPES.length - 1; i >= 0; i--) {
                SearchEngine.Result r = new SearchEngine.Result();
                r.title = getContext().getString(SCOPE_NAMES[i]);
                r.glyph = SCOPE_GLYPHS[i];
                headers.add(null);
                rows.add(r);
            }
            rebuild();
            return;
        }
        // Narrowed to one kind, or asked what it can do, the search shows all there is: the card scrolls.
        boolean everything = scope != SearchEngine.ALL || SearchEngine.asksForHelp(query());
        int section = -1;
        int inSection = 0;
        int left = 0;
        boolean full = false;
        // The only person found and the ways to reach them stand together, whichever comes first
        // (the person, until a way is what is usually chosen): no name is needed beside the ways.
        // Found among others, a person's ways stand under their name.
        int people = 0;
        for (SearchEngine.Result other : found) if (SearchEngine.kindOf(other) == SearchEngine.CONTACT) people++;
        boolean joined = false;
        boolean personShown = false;
        for (int i = 0; i < found.size(); i++) {
            SearchEngine.Result r = found.get(i);
            int kind = SearchEngine.kindOf(r);
            if (kind != section) {
                joined = people == 1 && inSection > 0
                        && ((kind == SearchEngine.REACH && section == SearchEngine.CONTACT)
                        || (kind == SearchEngine.CONTACT && section == SearchEngine.REACH));
                // Another kind: it must fit with at least one row, and the line under it.
                int gap = joined || rows.isEmpty() ? 0 : Ui.u(GROUP_GAP);
                if (!joined && !everything && (full || room < gap + Ui.u(ROW_H))) {
                    full = true;
                    continue;
                }
                section = kind;
                inSection = 0;
                left = 0;
                for (SearchEngine.Result other : found) if (SearchEngine.kindOf(other) == kind) left++;
                room -= gap;
            }
            int most = everything ? 40 : kind == SearchEngine.APP ? MAX_APPS : kind == SearchEngine.WEB ? MAX_WEB
                    : kind == SearchEngine.REACH ? MAX_REACH : MAX_OTHER;
            // Ways that come before their person leave the person a row.
            int keep = !everything && kind == SearchEngine.REACH && people == 1 && !personShown ? Ui.u(ROW_H) : 0;
            if (inSection >= most || (!everything && room < Ui.u(ROW_H) + keep)) continue;
            // The last place of a kind that cannot be shown whole says how many more there are.
            boolean last = inSection == most - 1 || (!everything && room < Ui.u(ROW_H * 2));
            if (!everything && last && !rows.isEmpty() && left - inSection > 1 && kind != SearchEngine.ACTION && kind != SearchEngine.WEB
                    && kind != SearchEngine.REACH) {
                SearchEngine.Result more = new SearchEngine.Result();
                more.type = r.type;
                more.moreOf = kind;
                more.title = getContext().getString(R.string.search_more, left - inSection);
                more.glyph = Glyph.MORE;
                headers.add(inSection == 0 ? sectionTitle(kind) : null);
                rows.add(more);
                inSection = most;
                room -= Ui.u(ROW_H);
                continue;
            }
            headers.add(inSection != 0 || joined ? null
                    : kind == SearchEngine.REACH && people == 1 ? sectionTitle(SearchEngine.CONTACT)
                    : r.section != null ? r.section : sectionTitle(kind));
            rows.add(r);
            if (kind == SearchEngine.CONTACT) personShown = true;
            inSection++;
            room -= Ui.u(ROW_H);
        }
        rebuild();
    }

    /**
     * Lays the chosen results out in one card, the first result lowest: every later one goes
     * above the ones before it, with a line where another kind begins. The card and its rows are
     * the same from one letter to the next: only what they say changes, and they are laid out
     * again only when there are more of them, or fewer, or a line stands somewhere else.
     */
    private void rebuild() {
        if (rows.isEmpty()) {
            cards.removeAllViews();
            card.removeAllViews();
            rowViews.clear();
            laidOut = "";
            cardsShown = false;
            return;
        }
        StringBuilder now = new StringBuilder(picking ? "p" : "r");
        for (int i = 0; i < rows.size(); i++) now.append(i > 0 && headers.get(i) != null ? '|' : '.');
        if (!laidOut.contentEquals(now)) {
            laidOut = now.toString();
            layOut();
        }
        String group = null;
        for (int i = 0; i < rows.size(); i++) {
            if (headers.get(i) != null) group = headers.get(i);
            // A kind is named on its topmost row, the last of it that was found.
            boolean top = i == rows.size() - 1 || headers.get(i + 1) != null;
            // The kinds to choose from were listed from the last to the first.
            int pick = picking ? SCOPES[SCOPES.length - 1 - i] : SearchEngine.ALL;
            rowViews.get(i).bind(rows.get(i), i == 0 && !picking, top && !picking ? group : null, picking && pick == scope, pick);
        }
        if (!cardsShown) {
            cardsShown = true;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.u(12);
            cards.addView(card, lp);
            // The first time something is found the card rises into place; while typing goes on
            // only what it says changes.
            card.animate().cancel();
            card.setAlpha(0f);
            card.setTranslationY(Ui.uf(36));
            Motion.arrive(card);
        }
        // Keep the foot of the card, the best match, in view.
        scroll.post(() -> scroll.scrollTo(0, cards.getHeight()));
    }

    /** Puts as many rows in the card as there are results, with the lines between the kinds. */
    private void layOut() {
        Context c = getContext();
        card.removeAllViews();
        rowViews.clear();
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0 && headers.get(i) != null) {
                int gap = Ui.u(GROUP_GAP);
                int line = Math.max(1, Ui.u(1.5f));
                View rule = new View(c);
                rule.setBackground(new android.graphics.drawable.InsetDrawable(
                        new android.graphics.drawable.ColorDrawable(look.line), Ui.u(26), (gap - line) / 2, Ui.u(26),
                        gap - line - (gap - line) / 2));
                card.addView(rule, 0, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, gap));
            }
            if (madeRows.size() == i) madeRows.add(new Row(c));
            Row row = madeRows.get(i);
            card.addView(row, 0, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(picking ? PICK_H : ROW_H)));
            rowViews.add(row);
        }
        rowViews.get(0).setNextFocusDownId(field.getId());
    }

    private void search(final String q) {
        final int gen = ++generation;
        String typed = q.trim();
        // Typing again, or another kind chosen, puts the choice of kinds away.
        picking = false;
        showScope(!typed.isEmpty() && !SearchEngine.asksForHelp(typed));
        if (typed.isEmpty()) {
            found = SearchEngine.zero(getContext());
            fit();
            return;
        }
        SearchEngine.search(getContext(), q, scope, (results, complete) -> {
            if (gen != generation) return;
            found = results;
            fit();
        });
    }

    private String sectionTitle(int type) {
        Context c = getContext();
        switch (type) {
            case SearchEngine.ACTION:
                return c.getString(R.string.sec_actions);
            case SearchEngine.APP:
                return c.getString(query().trim().isEmpty() ? R.string.sec_often : R.string.sec_apps);
            case SearchEngine.CONTACT:
                return c.getString(R.string.sec_contacts);
            case SearchEngine.SETTING:
                return c.getString(R.string.sec_settings);
            case SearchEngine.HUB:
                return c.getString(R.string.hub_title);
            case SearchEngine.ANSWER:
                return c.getString(R.string.sec_answer);
            case SearchEngine.HELP:
                return c.getString(R.string.sec_help);
            case SearchEngine.RECENT:
                return c.getString(R.string.sec_recent);
            case SearchEngine.EVENT:
                return c.getString(R.string.sec_calendar);
            case SearchEngine.COMMAND:
                return c.getString(R.string.sec_commands);
            default:
                return c.getString(R.string.sec_web);
        }
    }

    private void runFirst() {
        if (picking) {
            // Enter keeps the kind there is.
            picking = false;
            fit();
            return;
        }
        if (!rows.isEmpty()) run(rows.get(0));
    }

    private void run(SearchEngine.Result r) {
        if (r.moreOf != SearchEngine.ALL) {
            setScope(r.moreOf);
            return;
        }
        if (r.fill != null) {
            // Something to type, not to open: an example from the help, an earlier search.
            field.setText(r.fill);
            field.setSelection(field.length());
            field.requestFocus();
            return;
        }
        if (r.type == SearchEngine.GRANT) {
            home.requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, HomeActivity.REQ_CONTACTS);
            return;
        }
        String typed = query().trim();
        History.picked(getContext(), r.key, AppInfo.fold(typed), typed);
        home.closeSearch();
        if (r.run != null) r.run.run();
        else if (r.app != null) home.launchApp(r.app, null);
        else if (r.hubItem != null) home.openHubItem(r.hubItem, r.hubTime);
        else if (r.intent != null) home.startSafely(r.intent, null);
    }

    /** What else can be done with a result, as a menu at the side. */
    private void showMore(final SearchEngine.Result r) {
        if (r.more.isEmpty()) return;
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.OPEN, getContext().getString(R.string.open), () -> run(r)));
        for (final SearchEngine.Extra e : r.more) {
            SideMenu.Action act = new SideMenu.Action(e.glyph, e.label, () -> runExtra(r, e));
            a.add(Glyph.TRASH.equals(e.glyph) ? act.danger() : act);
        }
        SideMenu.show(home.root(), r.title, a);
    }

    private void runExtra(SearchEngine.Result r, SearchEngine.Extra e) {
        String typed = query().trim();
        History.picked(getContext(), r.key, AppInfo.fold(typed), typed);
        home.closeSearch();
        if (e.run != null) e.run.run();
        else if (e.intent != null) home.startSafely(e.intent, null);
    }

    /** Runs the query again, for instance after the contacts permission was granted. */
    public void rerun() {
        search(field.getText().toString());
    }

    /**
     * One result: its icon (or a line icon on a key), a name and, when there is one, a detail. At
     * its end stands the key that Enter presses, on the first result while the typing goes on; or
     * the name of its kind, on the topmost row of a kind; or the mark of the kind the search is
     * narrowed to, among the kinds to choose from.
     */
    private final class Row extends View implements DropList.Row {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private SearchEngine.Result result;
        private boolean first;
        private String kind;
        private boolean chosen;
        /** Among the kinds to choose from, the one this row stands for. */
        private int pick;
        private boolean low;

        Row(Context c) {
            super(c);
            setFocusable(true);
            setOnClickListener(v -> {
                if (picking) setScope(pick);
                else if (result != null) run(result);
            });
            setOnLongClickListener(v -> {
                if (picking || result == null || result.more.isEmpty()) return false;
                Haptics.hold(v);
                showMore(result);
                return true;
            });
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
        }

        void bind(SearchEngine.Result r, boolean isFirst, String kindName, boolean isChosen, int standsFor) {
            SearchEngine.Result was = result;
            boolean same = was != null && was.type == r.type && was.icon == r.icon && pick == standsFor && low == picking
                    && was.moreOf == r.moreOf && TextUtils.equals(was.title, r.title)
                    && TextUtils.equals(was.subtitle, r.subtitle) && TextUtils.equals(was.glyph, r.glyph);
            if (!same) {
                // A finger that is on it came down on something else: letting go must not open this.
                card.changed(this);
            }
            boolean drawn = same && first == isFirst && chosen == isChosen && TextUtils.equals(kind, kindName)
                    && was.markAt == r.markAt && was.markLen == r.markLen;
            result = r;
            first = isFirst;
            kind = kindName;
            chosen = isChosen;
            pick = standsFor;
            low = picking;
            // The first answer to a letter and the whole one, which comes a moment later, are often alike.
            if (!drawn) invalidate();
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_MENU && result != null && !result.more.isEmpty()) {
                showMore(result);
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }

        @Override
        public boolean danger() {
            return false;
        }

        @Override
        protected void onDraw(Canvas c) {
            draw(c, getWidth(), false, look.accentFill, look.onAccent);
        }

        @Override
        public void drawLit(Canvas c, int width, int fill, int ink) {
            draw(c, width, true, fill, ink);
        }

        /** @param active on the drop, which is {@code fill}, in {@code litInk}; or at rest */
        private void draw(Canvas c, int w, boolean active, int fill, int litInk) {
            if (result == null) return;
            int h = getHeight();
            // Enter runs the first result for as long as the typing goes on.
            boolean enterRunsThis = first && field.hasFocus();
            boolean quiet = (enterRunsThis || chosen) && !active;
            paint.setStyle(Paint.Style.FILL);
            if (quiet) {
                rect.set(Ui.uf(LIT_INSET), Ui.uf(1), w - Ui.uf(LIT_INSET), h - Ui.uf(1));
                paint.setColor(look.tonal);
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
            }
            int ink = active ? litInk : look.text;
            int inkDim = active ? litInk : quiet ? look.tonalText : look.textDim;
            // A row among the kinds to choose from is lower: its mark is smaller, to keep its room in the light.
            float s = Ui.uf(picking ? 46 : 54);
            float left = Ui.uf(24);
            float top = (h - s) / 2f;
            if (result.icon != null) {
                rect.set(left, top, left + s, top + s);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(result.icon, null, rect, paint);
            } else if (result.glyph != null) {
                // The first result's key is in the accent, as the key at its end is.
                boolean lit = enterRunsThis && !active;
                rect.set(left, top, left + s, top + s);
                paint.setColor(active ? Ui.blend(fill, 0xFF000000, 0.16f)
                        : lit ? look.accentFill : chosen ? look.surface : look.key);
                c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
                if (lit) look.rim(c, rect, Ui.uf(Look.R_SMALL), paint, 1f);
                float g = Ui.uf(picking ? 26 : 30);
                paint.setColor(active || lit ? look.onAccent : chosen ? look.tonalText : picking ? look.text
                        : result.type == SearchEngine.ACTION || result.type == SearchEngine.REACH ? look.accent : look.text);
                Glyph.draw(c, result.glyph, left + (s - g) / 2f, top + (s - g) / 2f, g, paint, 1.9f, scratch);
                paint.setStyle(Paint.Style.FILL);
            }
            float x = left + s + Ui.uf(20);
            // What stands at the end of the row, and where the words must stop for it.
            float end = w - Ui.uf(24);
            if (enterRunsThis) {
                String go = getContext().getString(R.string.search_go);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(22));
                float g = Ui.uf(24);
                float kw = Ui.uf(16) + g + Ui.uf(8) + tp.measureText(go) + Ui.uf(18);
                float kh = Ui.uf(50);
                rect.set(w - Ui.uf(22) - kw, (h - kh) / 2f, w - Ui.uf(22), (h + kh) / 2f);
                paint.setColor(active ? Ui.blend(fill, 0xFF000000, 0.16f) : look.accentFill);
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
                look.rim(c, rect, Ui.uf(Look.R_KEY), paint, 1f);
                paint.setColor(look.onAccent);
                Glyph.draw(c, Glyph.ENTER, rect.left + Ui.uf(16), (h - g) / 2f, g, paint, 2.0f, scratch);
                paint.setStyle(Paint.Style.FILL);
                tp.setColor(look.onAccent);
                c.drawText(go, rect.left + Ui.uf(16) + g + Ui.uf(8), h / 2f + Ui.uf(8), tp);
                end = rect.left - Ui.uf(14);
            } else if (kind != null) {
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(21));
                tp.setColor(inkDim);
                // A long name (a person's, over the ways to reach them) leaves the result most of the row.
                String name = TextUtils.ellipsize(kind, tp, w * 0.36f, TextUtils.TruncateAt.END).toString();
                float tw = tp.measureText(name);
                c.drawText(name, w - Ui.uf(30) - tw, h / 2f + Ui.uf(7), tp);
                end = w - Ui.uf(30) - tw - Ui.uf(16);
            } else if (chosen) {
                float g = Ui.uf(28);
                paint.setColor(active ? look.onAccent : look.accent);
                Glyph.draw(c, Glyph.CHECK, w - Ui.uf(32) - g, (h - g) / 2f, g, paint, 2.2f, scratch);
                paint.setStyle(Paint.Style.FILL);
                end = w - Ui.uf(32) - g - Ui.uf(14);
            }
            float width = end - x;
            boolean two = !TextUtils.isEmpty(result.subtitle);
            Typeface face = enterRunsThis ? Ui.semibold : Ui.regular;
            tp.setTypeface(face);
            tp.setTextSize(Ui.uf(28));
            tp.setColor(ink);
            String name = TextUtils.ellipsize(result.title, tp, width, TextUtils.TruncateAt.END).toString();
            float baseline = two ? Ui.uf(36) : h / 2f + Ui.uf(10);
            int from = result.markAt;
            int to = from + result.markLen;
            if (from >= 0 && result.markLen > 0 && to <= name.length() && !active) {
                // The letters typed stand out in the name, in the weight and the colour of what is being written.
                float nx = x;
                c.drawText(name, 0, from, nx, baseline, tp);
                nx += tp.measureText(name, 0, from);
                tp.setTypeface(Ui.semibold);
                tp.setColor(quiet ? look.tonalText : look.accent);
                c.drawText(name, from, to, nx, baseline, tp);
                nx += tp.measureText(name, from, to);
                tp.setTypeface(face);
                tp.setColor(ink);
                c.drawText(name, to, name.length(), nx, baseline, tp);
            } else {
                c.drawText(name, x, baseline, tp);
            }
            if (two) {
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(22));
                tp.setColor(inkDim);
                c.drawText(TextUtils.ellipsize(result.subtitle.replace('\n', ' '), tp, width, TextUtils.TruncateAt.END)
                        .toString(), x, Ui.uf(65), tp);
            }
        }
    }

    /**
     * The key at the start of the bar: it names the kind the search is narrowed to (all of them,
     * at first) and opens the choice. It is a pill, as the bar it lies in is.
     */
    private final class ScopeKey extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private final Motion.Level press = Motion.Level.press(this);
        private final Motion.Level glow = Motion.Level.press(this);
        private String label = "";
        private boolean narrowed;

        ScopeKey(Context c) {
            super(c);
            setClickable(true);
            // The keys go on being typed in the field: Tab goes through the kinds from there.
            setFocusable(false);
        }

        /** @param on the search is narrowed: the key takes the quiet accent */
        void show(String text, boolean on) {
            label = text;
            narrowed = on;
            setContentDescription(text);
            requestLayout();
            invalidate();
        }

        private void font() {
            paint.setTypeface(Ui.semibold);
            paint.setTextSize(Ui.uf(23));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            font();
            int w = Math.round(paint.measureText(label)) + Ui.u(22 + 6 + 20 + 14);
            setMeasuredDimension(w, getDefaultSize(Ui.u(52), heightSpec));
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            press.set(isPressed());
            glow.set(isPressed());
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            float lit = Math.max(0f, Math.min(1f, glow.get()));
            float sink = 1f - 0.045f * press.get();
            c.save();
            c.scale(sink, sink, w / 2f, h / 2f);
            rect.set(0, 0, w, h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.blend(narrowed ? look.tonal : look.surface, look.accentFill, lit));
            c.drawRoundRect(rect, h / 2f, h / 2f, paint);
            look.rim(c, rect, h / 2f, paint, lit);
            paint.setColor(Ui.blend(narrowed ? look.tonalText : look.text, look.onAccent, lit));
            font();
            c.drawText(label, Ui.uf(22), h / 2f + Ui.uf(8), paint);
            float g = Ui.uf(20);
            Glyph.draw(c, Glyph.DOWN, w - Ui.uf(14) - g, (h - g) / 2f + Ui.uf(1), g, paint, 2.2f, scratch);
            paint.setStyle(Paint.Style.FILL);
            c.restore();
        }
    }
}
