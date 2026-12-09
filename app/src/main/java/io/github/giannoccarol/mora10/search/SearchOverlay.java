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
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Dock;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/** The search screen that opens as soon as a key is typed on the home. */
public final class SearchOverlay extends LinearLayout {
    private final HomeActivity home;
    private final EditText field;
    private final ListView list;
    private final Rows adapter = new Rows();
    private final ArrayList<SearchEngine.Result> rows = new ArrayList<>();
    private final ArrayList<String> headers = new ArrayList<>();
    private int generation;

    public SearchOverlay(Context c) {
        super(c);
        home = (HomeActivity) c;
        setOrientation(VERTICAL);
        setBackgroundColor(0xF50C0C0C);
        setClickable(true);

        LinearLayout top = new LinearLayout(c);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(Ui.PANEL);
        View icon = new View(c);
        icon.setBackground(new Glyph(Glyph.SEARCH, Ui.TEXT_DIM));
        LayoutParams ilp = new LayoutParams(Ui.u(36), Ui.u(36));
        ilp.setMargins(Ui.u(22), 0, Ui.u(6), 0);
        top.addView(icon, ilp);
        field = new EditText(c);
        field.setSingleLine(true);
        field.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(31));
        field.setTypeface(Ui.regular);
        field.setTextColor(Ui.TEXT);
        field.setHintTextColor(Ui.TEXT_FAINT);
        field.setHint(R.string.search_hint);
        field.setBackground(null);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        Ui.pad(field, 10, 18, 10, 18);
        top.addView(field, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        Dock.Button close = new Dock.Button(c, Glyph.CLOSE);
        close.setContentDescription(c.getString(R.string.close));
        close.setFocusable(false);
        close.setOnClickListener(v -> home.closeSearch());
        top.addView(close, new LayoutParams(Ui.u(84), LayoutParams.MATCH_PARENT));
        addView(top, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(84)));

        list = new ListView(c);
        list.setDivider(new ColorDrawable(Ui.LINE));
        list.setDividerHeight(Math.max(1, Ui.u(1)));
        list.setSelector(new ColorDrawable(Ui.withAlpha(Ui.ACCENT, 0.5f)));
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            run(rows.get(position), view);
        });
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
        if (!rows.isEmpty()) run(rows.get(0), null);
    }

    private void run(SearchEngine.Result r, View source) {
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
            r.bind(rows.get(position), headers.get(position));
            return r;
        }
    }

    private static final class Row extends View {
        SearchEngine.Result result;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF dst = new RectF();

        private String header;

        Row(Context c) {
            super(c);
            setLayoutParams(new ListView.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(88)));
        }

        void bind(SearchEngine.Result r, String sectionTitle) {
            result = r;
            header = sectionTitle;
            int height = Ui.u(88) + (header != null ? Ui.u(40) : 0);
            if (getLayoutParams().height != height) {
                getLayoutParams().height = height;
                requestLayout();
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (result == null) return;
            int band = header != null ? Ui.u(40) : 0;
            if (header != null) {
                // The section title sits on top of the first row of its section.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF000000);
                c.drawRect(0, 0, getWidth(), band, paint);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(20));
                tp.setColor(Ui.ACCENT);
                c.drawText(header, Ui.uf(22), Ui.uf(27), tp);
            }
            c.save();
            c.translate(0, band);
            int h = getHeight() - band;
            float s = Ui.uf(56);
            float left = Ui.uf(22);
            paint.setColor(0xFFFFFFFF);
            if (result.icon != null) {
                dst.set(left, (h - s) / 2f, left + s, (h + s) / 2f);
                c.drawBitmap(result.icon, null, dst, paint);
            } else if (result.glyph != null) {
                float g = Ui.uf(38);
                paint.setColor(result.type == SearchEngine.ACTION ? Ui.ACCENT : Ui.TEXT_DIM);
                Glyph.draw(c, result.glyph, left + (s - g) / 2, (h - g) / 2f, g, paint, 1.8f, scratch);
            }
            float x = left + s + Ui.uf(20);
            float width = getWidth() - x - Ui.uf(20);
            boolean two = !TextUtils.isEmpty(result.subtitle);
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(28));
            tp.setColor(Ui.TEXT);
            c.drawText(TextUtils.ellipsize(result.title, tp, width, TextUtils.TruncateAt.END).toString(), x,
                    two ? Ui.uf(38) : h / 2f + Ui.uf(10), tp);
            if (two) {
                tp.setTextSize(Ui.uf(22));
                tp.setColor(Ui.TEXT_DIM);
                c.drawText(TextUtils.ellipsize(result.subtitle.replace('\n', ' '), tp, width, TextUtils.TruncateAt.END)
                        .toString(), x, Ui.uf(68), tp);
            }
            c.restore();
        }
    }
}
