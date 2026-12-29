/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.Context;
import android.graphics.Rect;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

/** An open folder: its name, which can be edited in place, and its apps, which can be put in order. */
public final class FolderOverlay extends FrameLayout {
    private final HomeActivity home;
    private final LinearLayout panel;
    private final EditText name;
    private final Cells cells;
    private final ScrollView scroll;
    private final android.graphics.drawable.ColorDrawable scrim;
    private Layout.Item folder;

    public FolderOverlay(Context c) {
        super(c);
        home = (HomeActivity) c;
        scrim = new android.graphics.drawable.ColorDrawable(0xB8000000);
        setBackground(scrim);
        setOnClickListener(v -> home.closeFolder());

        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable sheet = Ui.rect(0xF5141822, Look.R_PANEL);
        sheet.setStroke(Math.max(1, Ui.u(1.5f)), 0x1FFFFFFF);
        panel.setBackground(sheet);
        panel.setElevation(Ui.uf(20));
        panel.setClickable(true);
        panel.setFocusable(false);
        name = new EditText(c);
        name.setSingleLine(true);
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(34));
        name.setTypeface(Ui.light);
        name.setTextColor(Ui.TEXT);
        name.setHintTextColor(Ui.TEXT_FAINT);
        Look.markOnHome(name);
        name.setHint(R.string.folder_name_hint);
        name.setBackground(null);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        name.setSelectAllOnFocus(true);
        Ui.pad(name, 30, 22, 26, 8);
        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (folder != null && !s.toString().equals(folder.title)) {
                    folder.title = s.toString();
                    // A name given by hand is an arrangement like any other.
                    home.layout().edited();
                }
            }
        });
        name.setOnEditorActionListener((v, actionId, event) -> {
            home.hideKeyboard(name);
            focusFirstApp();
            return true;
        });
        panel.addView(name, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        View line = new View(c);
        line.setBackgroundColor(0x00000000);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(3));
        llp.setMargins(Ui.u(26), 0, Ui.u(26), 0);
        panel.addView(line, llp);
        cells = new Cells(c);
        scroll = new ScrollView(c);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        // Room for an icon of the first row that is picked up, and grows past its cell.
        scroll.setPadding(0, Ui.u(8), 0, 0);
        scroll.setClipToPadding(false);
        scroll.addView(cells);
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.setMargins(Ui.u(36), Ui.u(30), Ui.u(36), Ui.u(30));
        addView(panel, lp);
    }

    public Layout.Item folder() {
        return folder;
    }

    /** The size of the panel as it comes and goes, against its own. */
    private static final float SMALL = 0.86f;

    private final Motion.Slide slide = new Motion.Slide(this::place);
    private boolean leaving;

    /** Sets the panel's pivot on the centre of the folder's icon, given in the root's coordinates. */
    private void pivotOn(Rect icon) {
        if (icon == null) {
            panel.setPivotX(panel.getWidth() / 2f);
            panel.setPivotY(panel.getHeight() / 2f);
        } else {
            panel.setPivotX(icon.centerX() - panel.getLeft());
            panel.setPivotY(icon.centerY() - panel.getTop());
        }
    }

    /** The panel and the veil, with the folder this far open. */
    private void place(float in) {
        float s = SMALL + (1f - SMALL) * in;
        panel.setScaleX(s);
        panel.setScaleY(s);
        panel.setAlpha(in);
        Motion.hold(panel, in > 0f && in < 1f);
        scrim.setAlpha(Math.round(255 * in));
    }

    /** The folder opens over its icon, with all it holds: it grows from there while the home dims. */
    public void enter(final Rect icon) {
        if (!Motion.on()) return;
        slide.hold(0f);
        post(() -> {
            if (leaving) return;
            pivotOn(icon);
            slide.open();
        });
    }

    /** The folder goes back the way it came; {@code then} runs when it is gone. */
    public void leave(Rect icon, Runnable then) {
        if (!Motion.on()) {
            then.run();
            return;
        }
        leaving = true;
        // With no icon in sight to go back to (its app is opening) it steps back where it is.
        pivotOn(icon);
        setOnClickListener(null);
        slide.close(then);
    }

    private void focusFirstApp() {
        if (cells.getChildCount() > 0) cells.getChildAt(0).requestFocus();
    }

    /** Brings the focus into the folder; false when it is there already. */
    public boolean takeFocus() {
        if (hasFocus()) return false;
        focusFirstApp();
        return hasFocus();
    }

    public void bind(Layout.Item f, AppModel model, boolean edit, boolean focusName) {
        folder = f;
        if (!name.getText().toString().equals(f.title == null ? "" : f.title)) name.setText(f.title);
        // Bound again while it is open, the icon that has the focus keeps it.
        IconView had = cells.getFocusedChild() instanceof IconView ? (IconView) cells.getFocusedChild() : null;
        IconView focused = null;
        String carried = home.drag().folderApp();
        cells.removeAllViews();
        for (String key : f.apps) {
            AppInfo app = model.get(key);
            if (app == null) continue;
            IconView v = new IconView(getContext());
            v.parentFolder = f;
            v.bindApp(app);
            v.setEdit(edit);
            v.setHole(key.equals(carried));
            v.setBadge(home.badgeFor(app));
            cells.addView(v);
            if (had != null && had.app != null && key.equals(had.app.key)) {
                focused = v;
                if (edit && had.isPicked()) v.setPicked(true);
            }
        }
        if (focusName) {
            name.requestFocus();
            home.showKeyboard(name);
        } else if (focused != null) {
            focused.requestFocus();
        } else if (cells.getChildCount() > 0) {
            cells.getChildAt(0).requestFocus();
        }
    }

    /** Something in the folder that is being installed or updated went further. */
    public void showProgress() {
        for (int i = 0; i < cells.getChildCount(); i++) ((IconView) cells.getChildAt(i)).showProgress();
    }

    // ---- putting the apps in order -------------------------------------------------------

    /** The icon of an app of this folder, or null. */
    public IconView iconFor(String key) {
        for (int i = 0; i < cells.getChildCount(); i++) {
            IconView v = (IconView) cells.getChildAt(i);
            if (v.app != null && v.app.key.equals(key)) return v;
        }
        return null;
    }

    /** The app that has the place under a point of the root, the last one past the end; null over the name. */
    String appAt(float x, float y) {
        float in = y - panel.getTop() - scroll.getTop();
        if (in < 0 || in > scroll.getHeight() || cells.getChildCount() == 0) return null;
        IconView v = (IconView) cells.getChildAt(cells.at(x - panel.getLeft() - scroll.getLeft(),
                in - scroll.getPaddingTop() + scroll.getScrollY()));
        return v.app == null ? null : v.app.key;
    }

    /** Puts an app where another one is, and shows it. */
    boolean move(String key, String placeOf) {
        View v = iconFor(key);
        View place = iconFor(placeOf);
        if (v == null || place == null || !home.layout().moveInside(folder, key, placeOf)) return false;
        cells.move(v, cells.indexOfChild(place));
        return true;
    }

    /** An icon picked up with the trackpad goes where the arrow says, as far as the folder goes. */
    public boolean moveWithKeys(IconView v, int keyCode) {
        int from = cells.indexOfChild(v);
        if (from < 0) return false;
        int to;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                to = from - 1;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                to = from + 1;
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                to = from < COLS ? from : from - COLS;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                to = from + COLS;
                break;
            default:
                return false;
        }
        to = Math.max(0, Math.min(cells.getChildCount() - 1, to));
        if (to == from) return true;
        IconView place = (IconView) cells.getChildAt(to);
        if (v.app != null && place.app != null && move(v.app.key, place.app.key)) {
            v.requestRectangleOnScreen(new Rect(0, 0, v.getWidth(), v.getHeight()));
        }
        return true;
    }

    /** How far the apps move on at every frame under an icon that is carried; 0 for not at all. */
    private int pace;

    private final Runnable moveOn = new Runnable() {
        @Override
        public void run() {
            if (pace == 0 || !home.drag().inFolder() || !scroll.canScrollVertically(pace)) {
                pace = 0;
                return;
            }
            scroll.scrollBy(0, pace);
            postOnAnimation(this);
        }
    };

    /** An icon is carried at this height of the root: at the two ends of a long folder its apps move on under it. */
    void carriedAt(float y) {
        float band = Ui.uf(56);
        float in = y - panel.getTop() - scroll.getTop();
        float end = scroll.getHeight() - band;
        float past = in < band ? in - band : in > end ? in - end : 0f;
        boolean still = pace == 0;
        pace = Math.round(Ui.uf(12) * Math.max(-1f, Math.min(1f, past / band)));
        if (still && pace != 0) postOnAnimation(moveOn);
    }

    public boolean typing() {
        return name.hasFocus();
    }

    /** True when the point (in root coordinates) is inside the folder panel. */
    public boolean contains(float x, float y) {
        return x >= panel.getLeft() && x <= panel.getRight() && y >= panel.getTop() && y <= panel.getBottom();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) {
            if (event.getAction() == KeyEvent.ACTION_UP) home.closeFolder();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public View focusSearch(View focused, int direction) {
        View next = super.focusSearch(focused, direction);
        for (View v = next; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (v == panel) return next;
        }
        return focused;
    }

    private static final int COLS = 4;

    private static final class Cells extends ViewGroup {
        Cells(Context c) {
            super(c);
            // An icon with the focus grows past its cell.
            setClipChildren(false);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int cw = w / COLS;
            int ch = cellH();
            int rows = (getChildCount() + COLS - 1) / COLS;
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(w, Math.max(1, rows) * ch + Ui.u(10));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            place(r - l);
        }

        private static int cellH() {
            return Ui.u(176);
        }

        private void place(int w) {
            int cw = w / COLS;
            int ch = cellH();
            for (int i = 0; i < getChildCount(); i++) {
                int col = i % COLS;
                int row = i / COLS;
                getChildAt(i).layout(col * cw, row * ch, col * cw + cw, row * ch + ch);
            }
        }

        /** The place under a point, or the last one that is taken. */
        int at(float x, float y) {
            int col = Math.max(0, Math.min(COLS - 1, (int) (x / Math.max(1, getWidth() / COLS))));
            int row = Math.max(0, (int) (y / cellH()));
            return Math.min(getChildCount() - 1, row * COLS + col);
        }

        /** An icon goes to another place, and those in between slide over as they do on a page. */
        void move(View v, int to) {
            int n = getChildCount();
            View[] all = new View[n];
            float[] x = new float[n];
            float[] y = new float[n];
            for (int i = 0; i < n; i++) {
                all[i] = getChildAt(i);
                x[i] = all[i].getX();
                y[i] = all[i].getY();
            }
            // Not taken out and put in again: the icon would lose the focus.
            detachViewFromParent(v);
            attachViewToParent(v, to, v.getLayoutParams());
            place(getWidth());
            for (int i = 0; i < n; i++) {
                View a = all[i];
                if (x[i] == a.getLeft() && y[i] == a.getTop()) continue;
                a.setTranslationX(x[i] - a.getLeft());
                a.setTranslationY(y[i] - a.getTop());
                a.animate().translationX(0).translationY(0).setDuration(Motion.OPEN)
                        .setInterpolator(Motion.CURVE).start();
            }
            invalidate();
        }
    }
}
