/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import android.Manifest;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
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
import android.view.ViewTreeObserver;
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
    private boolean leaving;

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

    /**
     * Opens out of the search field that the page indicator has turned into: the bar starts over
     * it, as wide as it is, and widens to its own size where it stands.
     *
     * @param wait milliseconds before it sets off, while that field is still growing
     */
    public void flyFrom(final Rect from, final long wait, final int millis) {
        final LayoutParams lp = (LayoutParams) bar.getLayoutParams();
        final int restLeft = lp.leftMargin;
        final int restRight = lp.rightMargin;
        getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                if (getWidth() == 0) return true;
                int[] at = new int[2];
                getLocationOnScreen(at);
                final int startLeft = Math.max(0, from.left - at[0]);
                final int startRight = Math.max(0, at[0] + getWidth() - from.right);
                ValueAnimator widen = ValueAnimator.ofFloat(0f, 1f);
                widen.setStartDelay(wait);
                widen.setDuration(millis);
                widen.setInterpolator(Motion.OUT);
                widen.addUpdateListener(a -> {
                    float t = (float) a.getAnimatedValue();
                    lp.leftMargin = Math.round(startLeft + (restLeft - startLeft) * t);
                    lp.rightMargin = Math.round(startRight + (restRight - startRight) * t);
                    bar.setLayoutParams(lp);
                });
                lp.leftMargin = startLeft;
                lp.rightMargin = startRight;
                bar.setLayoutParams(lp);
                widen.start();
                // Not this frame: the bar is drawn once it has been laid out where it starts.
                return false;
            }
        });
    }

    /**
     * Leaves the way it came. What it found clears away; the bar closes into a ball where it
     * stands, and the ball drops onto the page marks it once grew out of, taking their size and
     * their white as it lands.
     *
     * @param mark where the marks are gathered, on the screen
     * @param arrived run as the ball comes down on the marks: they spread out again from there
     * @param gone run when there is nothing left to show
     */
    public void leave(final Rect mark, final Runnable arrived, final Runnable gone) {
        leaving = true;
        setOnClickListener(null);
        setClickable(false);
        field.clearFocus();
        field.setCursorVisible(false);
        scroll.animate().cancel();
        scroll.animate().alpha(0f).translationYBy(Ui.uf(26)).setDuration(Motion.QUICK).setInterpolator(Motion.IN).start();
        for (int i = 0; i < bar.getChildCount(); i++) {
            bar.getChildAt(i).animate().alpha(0f).setDuration(Motion.TAP).start();
        }
        bar.animate().cancel();
        final LayoutParams lp = (LayoutParams) bar.getLayoutParams();
        final int fromLeft = lp.leftMargin;
        final int fromRight = lp.rightMargin;
        final int[] at = new int[2];
        getLocationOnScreen(at);
        final float h = Math.max(1, bar.getHeight());
        final float tx = mark.exactCenterX() - at[0];
        final int toLeft = Math.round(tx - h / 2f);
        final int toRight = Math.round(getWidth() - (tx + h / 2f));
        final float startY = at[1] + bar.getTop() + bar.getTranslationY() + h / 2f;
        final float endY = mark.exactCenterY();
        final float endScale = mark.width() / h;
        final android.graphics.drawable.GradientDrawable cap = look.keycap(look.key, BAR_H / 2f);
        bar.setBackground(cap);
        final boolean[] told = {false};
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Motion.SETTLE + 40);
        a.setInterpolator(new android.view.animation.LinearInterpolator());
        a.addUpdateListener(v -> {
            float t = (float) v.getAnimatedValue();
            // First it closes into a ball, then (a little before it has) the ball drops.
            float close = Motion.MOVE_CURVE.getInterpolation(Math.min(1f, t / 0.58f));
            float drop = Motion.MOVE_CURVE.getInterpolation(Math.max(0f, (t - 0.32f) / 0.68f));
            lp.leftMargin = Math.round(fromLeft + (toLeft - fromLeft) * close);
            lp.rightMargin = Math.round(fromRight + (toRight - fromRight) * close);
            bar.setLayoutParams(lp);
            // The window grows back as the keyboard goes: the ball keeps to its own way down.
            int[] now = new int[2];
            getLocationOnScreen(now);
            float want = startY + (endY - startY) * drop;
            bar.setTranslationY(want - (now[1] + bar.getTop() + h / 2f));
            float size = 1f + (endScale - 1f) * drop;
            bar.setScaleX(size);
            bar.setScaleY(size);
            cap.setColor(Ui.blend(look.key, 0xFFFFFFFF, drop));
            if (!told[0] && drop > 0.8f) {
                told[0] = true;
                arrived.run();
            }
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!told[0]) arrived.run();
                gone.run();
            }
        });
        a.start();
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

    // The on-screen keyboard resizes the window in one step while it slides in over a few frames:
    // the bar and the cards ride up with it instead of jumping.
    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int height = bottom - top;
        if (lastHeight != 0 && height != lastHeight && !leaving) {
            float shift = lastHeight - height;
            for (View v : new View[] {bar, scroll}) {
                v.setTranslationY(v.getTranslationY() + shift);
                v.animate().translationY(0f).setDuration(Motion.MOVE).setInterpolator(Motion.OUT).start();
            }
            // More or less room above the bar: other results fit now.
            if (!found.isEmpty()) post(this::fit);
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
            if (!everything && last && left - inSection > 1 && kind != SearchEngine.ACTION && kind != SearchEngine.WEB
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
     * above the ones before it, with a line where another kind begins.
     */
    private void rebuild() {
        Context c = getContext();
        cards.removeAllViews();
        rowViews.clear();
        LinearLayout card = null;
        String group = null;
        for (int i = 0; i < rows.size(); i++) {
            if (card == null) {
                card = new LinearLayout(c);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(look.sheet());
                card.setElevation(Ui.uf(14));
                card.setClickable(true);
                card.setPadding(0, Ui.u(LIT_INSET - 1), 0, Ui.u(LIT_INSET - 1));
            } else if (headers.get(i) != null) {
                int gap = Ui.u(GROUP_GAP);
                int line = Math.max(1, Ui.u(1.5f));
                View rule = new View(c);
                rule.setBackground(new android.graphics.drawable.InsetDrawable(
                        new android.graphics.drawable.ColorDrawable(look.line), Ui.u(26), (gap - line) / 2, Ui.u(26),
                        gap - line - (gap - line) / 2));
                card.addView(rule, 0, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, gap));
            }
            if (headers.get(i) != null) group = headers.get(i);
            // A kind is named on its topmost row, the last of it that was found.
            boolean top = i == rows.size() - 1 || headers.get(i + 1) != null;
            final SearchEngine.Result result = rows.get(i);
            // The kinds to choose from were listed from the last to the first.
            final int pick = picking ? SCOPES[SCOPES.length - 1 - i] : SearchEngine.ALL;
            Row row = new Row(c);
            row.bind(result, i == 0 && !picking, top && !picking ? group : null, picking && pick == scope);
            if (picking) {
                row.setOnClickListener(v -> setScope(pick));
            } else {
                row.setOnClickListener(v -> run(result));
                row.setOnLongClickListener(v -> {
                    if (result.more.isEmpty()) return false;
                    Haptics.hold(v);
                    showMore(result);
                    return true;
                });
            }
            card.addView(row, 0, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(picking ? PICK_H : ROW_H)));
            rowViews.add(row);
        }
        if (!rowViews.isEmpty()) rowViews.get(0).setNextFocusDownId(field.getId());
        if (card != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.u(12);
            cards.addView(card, lp);
            // The first time something is found the card rises into place; while typing goes on
            // it is simply replaced.
            if (!cardsShown) {
                card.setAlpha(0f);
                card.setTranslationY(Ui.uf(36));
                card.animate().alpha(1f).translationY(0f).setDuration(Motion.ENTER).setInterpolator(Motion.OUT).start();
            }
        }
        if (cardsShown != (card != null)) home.onSearchCards(card != null);
        cardsShown = card != null;
        // Keep the foot of the card, the best match, in view.
        scroll.post(() -> scroll.scrollTo(0, cards.getHeight()));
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
    private final class Row extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private SearchEngine.Result result;
        private boolean first;
        private String kind;
        private boolean chosen;

        Row(Context c) {
            super(c);
            setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
        }

        void bind(SearchEngine.Result r, boolean isFirst, String kindName, boolean isChosen) {
            result = r;
            first = isFirst;
            kind = kindName;
            chosen = isChosen;
            invalidate();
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
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (result == null) return;
            int w = getWidth();
            int h = getHeight();
            boolean active = isFocused() || isPressed();
            // Enter runs the first result for as long as the typing goes on.
            boolean enterRunsThis = first && field.hasFocus();
            boolean quiet = (enterRunsThis || chosen) && !active;
            paint.setStyle(Paint.Style.FILL);
            if (active || quiet) {
                rect.set(Ui.uf(LIT_INSET), Ui.uf(1), w - Ui.uf(LIT_INSET), h - Ui.uf(1));
                paint.setColor(active ? look.accentFill : look.tonal);
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
            }
            int ink = active ? look.onAccent : look.text;
            int inkDim = active ? look.onAccent : quiet ? look.tonalText : look.textDim;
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
                paint.setColor(active ? Ui.blend(look.accentFill, 0xFF000000, 0.16f)
                        : lit ? look.accentFill : chosen ? look.surface : look.key);
                c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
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
                paint.setColor(active ? Ui.blend(look.accentFill, 0xFF000000, 0.16f) : look.accentFill);
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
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
        private final Motion.Level glow = Motion.Level.glow(this);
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
