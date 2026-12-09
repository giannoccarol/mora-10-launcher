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
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * The search screen that opens as soon as a key is typed on the home. The first line is what
 * Enter runs, so it is marked; the trackpad moves through the rest.
 */
public final class SearchOverlay extends LinearLayout {
    private static final int ROW_H = 84;
    private static final int SECTION_H = 52;

    private final HomeActivity home;
    private final Look look;
    private final EditText field;
    private final LinearLayout bar;
    private final ListView list;
    private final Rows adapter = new Rows();
    private final ArrayList<SearchEngine.Result> rows = new ArrayList<>();
    private final ArrayList<String> headers = new ArrayList<>();
    private int generation;

    public SearchOverlay(Context c) {
        super(c);
        home = (HomeActivity) c;
        look = Look.get(c);
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.withAlpha(look.base, 0.97f));
        setClickable(true);

        // The field is one long key: search mark, text, close.
        LinearLayout top = new LinearLayout(c);
        bar = top;
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackground(look.keycap(look.key, 38));
        View icon = new View(c);
        icon.setBackground(new Glyph(Glyph.SEARCH, look.textDim));
        LayoutParams ilp = new LayoutParams(Ui.u(34), Ui.u(34));
        ilp.setMargins(Ui.u(26), 0, Ui.u(4), 0);
        top.addView(icon, ilp);
        field = new EditText(c);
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
        top.addView(field, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton close = new KeyButton(c, look, Glyph.CLOSE).round().bare().glyphSize(26);
        close.setContentDescription(c.getString(R.string.close));
        close.setFocusable(false);
        close.setOnClickListener(v -> home.closeSearch());
        LayoutParams clp = new LayoutParams(Ui.u(60), Ui.u(60));
        clp.rightMargin = Ui.u(8);
        top.addView(close, clp);
        LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(76));
        tlp.setMargins(Ui.u(14), Ui.u(14), Ui.u(14), Ui.u(4));
        addView(top, tlp);

        list = new ListView(c);
        list.setDivider(null);
        list.setSelector(new ColorDrawable(0));
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setCacheColorHint(0);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> run(rows.get(position)));
        addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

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
        field.setOnFocusChangeListener((v, has) -> adapter.notifyDataSetChanged());
        field.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                runFirst();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (!rows.isEmpty()) {
                    list.requestFocus();
                    list.setSelection(Math.min(1, rows.size() - 1));
                }
                return true;
            }
            return false;
        });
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
        if (initial.isEmpty()) search("");
    }

    /**
     * Opens out of a search field drawn elsewhere on the screen, the one the page indicator turns
     * into: the bar starts over it, as wide as it is, and flies up to its own place.
     *
     * @param wait milliseconds before it sets off, while that field is still growing
     */
    public void flyFrom(final Rect from, final long wait) {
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
                final float startY = from.centerY() - (at[1] + bar.getTop() + bar.getHeight() / 2f);
                ValueAnimator fly = ValueAnimator.ofFloat(0f, 1f);
                fly.setStartDelay(wait);
                fly.setDuration(360);
                fly.setInterpolator(new DecelerateInterpolator(2.2f));
                fly.addUpdateListener(a -> {
                    float t = (float) a.getAnimatedValue();
                    lp.leftMargin = Math.round(startLeft + (restLeft - startLeft) * t);
                    lp.rightMargin = Math.round(startRight + (restRight - startRight) * t);
                    bar.setLayoutParams(lp);
                    bar.setTranslationY(startY * (1f - t));
                });
                lp.leftMargin = startLeft;
                lp.rightMargin = startRight;
                bar.setLayoutParams(lp);
                bar.setTranslationY(startY);
                fly.start();
                list.setAlpha(0f);
                list.animate().alpha(1f).setStartDelay(wait + 170).setDuration(200).start();
                // Not this frame: the bar is drawn once it has been laid out where it starts.
                return false;
            }
        });
    }

    /** Sends a key typed while the result list has the focus back to the text field. */
    public void type(KeyEvent event) {
        field.requestFocus();
        field.dispatchKeyEvent(event);
    }

    public View field() {
        return field;
    }

    private void search(final String q) {
        final int gen = ++generation;
        if (q.trim().isEmpty()) {
            rows.clear();
            headers.clear();
            adapter.notifyDataSetChanged();
            return;
        }
        App.IO.execute(() -> {
            final List<SearchEngine.Result> results = SearchEngine.query(getContext(), q);
            App.MAIN.post(() -> {
                if (gen != generation) return;
                rows.clear();
                headers.clear();
                int lastType = -1;
                for (SearchEngine.Result r : results) {
                    int section = r.type == SearchEngine.GRANT ? SearchEngine.CONTACT : r.type;
                    headers.add(section != lastType ? sectionTitle(section) : null);
                    lastType = section;
                    rows.add(r);
                }
                adapter.notifyDataSetChanged();
                list.setSelectionFromTop(0, 0);
            });
        });
    }

    private String sectionTitle(int type) {
        Context c = getContext();
        switch (type) {
            case SearchEngine.ACTION:
                return c.getString(R.string.sec_actions);
            case SearchEngine.APP:
                return c.getString(R.string.sec_apps);
            case SearchEngine.CONTACT:
                return c.getString(R.string.sec_contacts);
            case SearchEngine.SETTING:
                return c.getString(R.string.sec_settings);
            case SearchEngine.HUB:
                return c.getString(R.string.hub_title);
            default:
                return c.getString(R.string.sec_web);
        }
    }

    private void runFirst() {
        if (!rows.isEmpty()) run(rows.get(0));
    }

    private void run(SearchEngine.Result r) {
        if (r.type == SearchEngine.GRANT) {
            home.requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, HomeActivity.REQ_CONTACTS);
            return;
        }
        home.closeSearch();
        if (r.app != null) home.launchApp(r.app, null);
        else if (r.hubItem != null) home.openHubItem(r.hubItem);
        else if (r.intent != null) home.startSafely(r.intent, null);
    }

    /** Runs the query again, for instance after the contacts permission was granted. */
    public void rerun() {
        search(field.getText().toString());
    }

    private final class Rows extends BaseAdapter {
        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row r = convertView instanceof Row ? (Row) convertView : new Row(parent.getContext());
            r.bind(rows.get(position), headers.get(position), position == 0 && field.hasFocus());
            return r;
        }
    }

    /** One result: its icon (or a line icon on a key), a name and, when there is one, a detail. */
    private final class Row extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private SearchEngine.Result result;
        private String header;
        private boolean enterRunsThis;

        Row(Context c) {
            super(c);
            setLayoutParams(new ListView.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(ROW_H)));
        }

        void bind(SearchEngine.Result r, String sectionTitle, boolean first) {
            result = r;
            header = sectionTitle;
            enterRunsThis = first;
            int height = Ui.u(ROW_H) + (header != null ? Ui.u(SECTION_H) : 0);
            if (getLayoutParams().height != height) {
                getLayoutParams().height = height;
                requestLayout();
            }
            invalidate();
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
            int band = header != null ? Ui.u(SECTION_H) : 0;
            if (header != null) {
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(22));
                tp.setColor(look.textDim);
                c.drawText(header, Ui.uf(30), band - Ui.uf(14), tp);
            }
            c.save();
            c.translate(0, band);
            int h = getHeight() - band;
            boolean active = isSelected() || isPressed();
            paint.setStyle(Paint.Style.FILL);
            if (active || enterRunsThis) {
                rect.set(Ui.uf(14), Ui.uf(3), w - Ui.uf(14), h - Ui.uf(3));
                paint.setColor(active ? look.accentFill : look.tonal);
                c.drawRoundRect(rect, Ui.uf(22), Ui.uf(22), paint);
            }
            int ink = active ? look.onAccent : look.text;
            int inkDim = active ? look.onAccent : look.textDim;
            float s = Ui.uf(54);
            float left = Ui.uf(28);
            float top = (h - s) / 2f;
            if (result.icon != null) {
                rect.set(left, top, left + s, top + s);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(result.icon, null, rect, paint);
            } else if (result.glyph != null) {
                rect.set(left, top, left + s, top + s);
                paint.setColor(active ? Ui.blend(look.accentFill, 0xFF000000, 0.16f)
                        : enterRunsThis ? look.surface : look.key);
                c.drawRoundRect(rect, Ui.uf(17), Ui.uf(17), paint);
                float g = Ui.uf(30);
                paint.setColor(active ? look.onAccent : result.type == SearchEngine.ACTION ? look.accent : look.text);
                Glyph.draw(c, result.glyph, left + (s - g) / 2f, top + (s - g) / 2f, g, paint, 1.9f, scratch);
                paint.setStyle(Paint.Style.FILL);
            }
            float x = left + s + Ui.uf(20);
            float width = w - x - Ui.uf(30);
            boolean two = !TextUtils.isEmpty(result.subtitle);
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(28));
            tp.setColor(ink);
            c.drawText(TextUtils.ellipsize(result.title, tp, width, TextUtils.TruncateAt.END).toString(), x,
                    two ? Ui.uf(38) : h / 2f + Ui.uf(10), tp);
            if (two) {
                tp.setTextSize(Ui.uf(22));
                tp.setColor(inkDim);
                c.drawText(TextUtils.ellipsize(result.subtitle.replace('\n', ' '), tp, width, TextUtils.TruncateAt.END)
                        .toString(), x, Ui.uf(67), tp);
            }
            c.restore();
        }
    }
}
