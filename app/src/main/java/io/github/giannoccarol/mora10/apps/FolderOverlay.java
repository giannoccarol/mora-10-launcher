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

/** An open folder: its name, which can be edited in place, and its apps. */
public final class FolderOverlay extends FrameLayout {
    private final HomeActivity home;
    private final LinearLayout panel;
    private final EditText name;
    private final Cells cells;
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
        llp.setMargins(Ui.u(26), 0, Ui.u(26), Ui.u(8));
        panel.addView(line, llp);
        cells = new Cells(c);
        ScrollView sv = new ScrollView(c);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(cells);
        panel.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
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

    public void bind(Layout.Item f, AppModel model, boolean edit, boolean focusName) {
        folder = f;
        if (!name.getText().toString().equals(f.title == null ? "" : f.title)) name.setText(f.title);
        cells.removeAllViews();
        for (String key : f.apps) {
            AppInfo app = model.get(key);
            if (app == null) continue;
            IconView v = new IconView(getContext());
            v.parentFolder = f;
            v.bindApp(app);
            v.setEdit(edit);
            v.setBadge(home.badgeFor(app));
            cells.addView(v);
        }
        if (focusName) {
            name.requestFocus();
            home.showKeyboard(name);
        } else if (cells.getChildCount() > 0) {
            cells.getChildAt(0).requestFocus();
        }
    }

    /** Something in the folder that is being installed or updated went further. */
    public void showProgress() {
        for (int i = 0; i < cells.getChildCount(); i++) ((IconView) cells.getChildAt(i)).showProgress();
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

    private static final class Cells extends ViewGroup {
        Cells(Context c) {
            super(c);
            // An icon with the focus grows past its cell.
            setClipChildren(false);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int cw = w / 4;
            int ch = Ui.u(176);
            int rows = (getChildCount() + 3) / 4;
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(w, Math.max(1, rows) * ch + Ui.u(10));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int cw = (r - l) / 4;
            int ch = Ui.u(176);
            for (int i = 0; i < getChildCount(); i++) {
                int col = i % 4;
                int row = i / 4;
                getChildAt(i).layout(col * cw, row * ch, col * cw + cw, row * ch + ch);
            }
        }
    }
}
