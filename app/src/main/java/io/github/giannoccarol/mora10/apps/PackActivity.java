/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Bars;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Touchpad;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * All the icons of a pack, to choose the one of an app: what the pack has for it and what is
 * called like it come first, and a word typed narrows them. A pack may have thousands: only the
 * ones in sight are drawn, off the main thread, the last asked for before the others.
 */
public final class PackActivity extends Activity {
    /** Room of an icon in the grid, in design units. */
    private static final int CELL = 116;

    private AppInfo app;
    private IconStyle pack;
    private Look look;
    private EditText field;
    private GridView grid;
    private TextView empty;
    private int size;
    private String chosen;
    private List<String> all = Collections.emptyList();
    private List<String> shown = Collections.emptyList();
    private final Icons icons = new Icons();
    private LruCache<String, Bitmap> drawn;
    private ThreadPoolExecutor artist;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.init(this);
        look = Look.get(this);
        app = App.get().apps().get(getIntent().getStringExtra(IconActivity.EXTRA_KEY));
        final String pkg = getIntent().getStringExtra(IconActivity.EXTRA_PACK);
        AppInfo from = App.get().apps().forPackage(pkg);
        if (app == null || from == null) {
            finish();
            return;
        }
        pack = IconStyle.of(getApplicationContext(), pkg);
        size = AppModel.iconSize();
        String now = IconPicks.get(this, app.key);
        chosen = pkg.equals(IconPicks.packOf(now)) ? now.substring(now.indexOf('/') + 1) : null;
        drawn = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
            @Override
            protected int sizeOf(String name, Bitmap b) {
                return b.getByteCount();
            }
        };
        // The last asked for is the one being looked at.
        artist = new ThreadPoolExecutor(2, 2, 1, TimeUnit.SECONDS, new LinkedBlockingDeque<Runnable>() {
            @Override
            public boolean offer(Runnable r) {
                return offerFirst(r);
            }
        });
        artist.allowCoreThreadTimeOut(true);
        setUp(from.label);
        new Thread(() -> {
            final List<String> names = pack.names(app);
            App.MAIN.post(() -> {
                if (isDestroyed()) return;
                all = names;
                filter(field.getText().toString());
                Motion.rise(grid);
            });
        }, "icon names").start();
    }

    private void setUp(String title) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(look.base);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(top, 12, 6, 14, 0);
        KeyButton back = new KeyButton(this, look, Glyph.BACK).round().bare();
        back.setContentDescription(getString(R.string.back));
        back.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.u(60), Ui.u(60));
        blp.rightMargin = Ui.u(6);
        top.addView(back, blp);
        TextView name = Ui.line(this, 34, look.text, Ui.light);
        name.setText(title);
        top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setHint(R.string.dock_search);
        field.setHintTextColor(look.textFaint);
        field.setTextColor(look.text);
        field.setTypeface(Ui.regular);
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.uf(26));
        field.setBackground(look.keycap(look.surface, Look.R_KEY));
        look.mark(field);
        Ui.pad(field, 20, 0, 20, 0);
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                filter(s.toString());
            }
        });
        top.addView(field, new LinearLayout.LayoutParams(Ui.u(230), Ui.u(62)));
        column.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(88)));

        empty = Ui.label(this, 25, look.textDim, Ui.regular);
        empty.setText(R.string.set_icon_packs_looking);
        empty.setGravity(Gravity.CENTER);
        Ui.pad(empty, 40, 60, 40, 0);
        column.addView(empty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        grid = new GridView(this);
        grid.setNumColumns(Math.max(3, (Ui.screenW - Ui.u(28)) / Ui.u(CELL)));
        grid.setSelector(new android.graphics.drawable.ColorDrawable(0));
        grid.setVerticalScrollBarEnabled(false);
        grid.setOverScrollMode(View.OVER_SCROLL_NEVER);
        grid.setClipToPadding(false);
        Ui.pad(grid, 14, 6, 14, 24);
        grid.setAdapter(icons);
        grid.setOnItemClickListener((parent, v, at, id) -> choose(shown.get(at)));
        column.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setContentView(Bars.wrap(this, column));
        Bars.set(this, look.base, !look.dark);
        grid.requestFocus();
    }

    private void filter(String typed) {
        String[] words = AppInfo.fold(typed).trim().split("\\s+");
        ArrayList<String> out = new ArrayList<>();
        for (String name : all) {
            String folded = AppInfo.fold(name).replace('_', ' ');
            boolean every = true;
            for (String w : words) every &= folded.contains(w);
            if (every) out.add(name);
        }
        shown = out;
        icons.notifyDataSetChanged();
        grid.setSelection(0);
        empty.setText(R.string.icon_pack_none);
        empty.setVisibility(out.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void choose(String name) {
        Haptics.tick(grid);
        IconPicks.set(this, app.key, IconPicks.pack(getIntent().getStringExtra(IconActivity.EXTRA_PACK), name));
        App.get().apps().reload();
        finish();
    }

    @Override
    protected void onDestroy() {
        if (artist != null) artist.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.stay, R.anim.page_close_exit);
    }

    // A keyboard that feels the finger moves the focus here too (see Touchpad).
    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        return Touchpad.onMotion(e, getWindow(), this) || super.onGenericMotionEvent(e);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        Touchpad.onKey(e);
        // A letter typed anywhere is the search's.
        if (field != null && !field.hasFocus() && e.getAction() == KeyEvent.ACTION_DOWN
                && !Character.isISOControl(e.getUnicodeChar()) && e.getUnicodeChar() > ' ') {
            field.requestFocus();
        }
        return super.dispatchKeyEvent(e);
    }

    private final class Icons extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int at) {
            return shown.get(at);
        }

        @Override
        public long getItemId(int at) {
            return at;
        }

        @Override
        public View getView(int at, View old, ViewGroup parent) {
            Cell v = old instanceof Cell ? (Cell) old : new Cell(PackActivity.this);
            v.set(shown.get(at));
            return v;
        }
    }

    /** One icon of the pack: lit while it has the focus or is pressed, ringed when it is the present one. */
    private final class Cell extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rect = new RectF();
        private volatile String name = "";
        private Bitmap icon;

        Cell(Context c) {
            super(c);
        }

        void set(final String name) {
            this.name = name;
            setContentDescription(name.replace('_', ' '));
            icon = drawn.get(name);
            invalidate();
            if (icon != null) return;
            artist.execute(() -> {
                // Scrolled past before its turn came.
                if (!name.equals(Cell.this.name)) return;
                Bitmap b = null;
                try {
                    b = pack.named(name, size);
                } catch (RuntimeException | OutOfMemoryError e) {
                    // It stays empty.
                }
                final Bitmap made = b;
                if (made == null) return;
                App.MAIN.post(() -> {
                    drawn.put(name, made);
                    if (!name.equals(Cell.this.name)) return;
                    icon = made;
                    invalidate();
                });
            });
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Ui.u(CELL));
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float side = Ui.uf(CELL - 8);
            rect.set((w - side) / 2f, (h - side) / 2f, (w + side) / 2f, (h + side) / 2f);
            float r = Ui.uf(Look.R_KEY);
            if (isPressed() || isSelected() && grid.isFocused() && !isInTouchMode()) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(look.tonal);
                c.drawRoundRect(rect, r, r, paint);
            }
            if (name.equals(chosen)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Ui.uf(3));
                paint.setColor(look.accent);
                rect.inset(Ui.uf(1.5f), Ui.uf(1.5f));
                c.drawRoundRect(rect, r, r, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            if (icon == null) return;
            float s = Ui.uf(80);
            rect.set((w - s) / 2f, (h - s) / 2f, (w + s) / 2f, (h + s) / 2f);
            paint.setColor(0xFFFFFFFF);
            c.drawBitmap(icon, null, rect, paint);
        }
    }
}
