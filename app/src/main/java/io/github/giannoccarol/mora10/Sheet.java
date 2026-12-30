/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/**
 * A question put to the user in the launcher's own look: a floating panel that rises from the
 * bottom of a tall screen, or sits in the middle of a square one, with a title, the things to
 * choose from and, when needed, a row of keys. It takes the place of the system's dialogs, which
 * are grey boxes that match nothing else here.
 *
 * It leaves like every other panel: by its keys, the Back key, a touch outside, or pushed down
 * by its top.
 */
public final class Sheet extends Dialog {
    /** Told which entry was picked. */
    public interface Picked {
        void onPicked(int index);
    }

    /** Told what was typed. */
    public interface Typed {
        void onTyped(String text);
    }

    /** Told that a switch was turned. */
    public interface Switched {
        void onSwitched(boolean on);
    }

    private final Look look;
    private final FrameLayout root;
    private final ColorDrawable scrim;
    private final Motion.Slide slide = new Motion.Slide(this::place);
    private final LinearLayout panel;
    private final LinearLayout head;
    private final LinearLayout body;
    private final ScrollView scroll;
    private LinearLayout keys;
    /** Where the entries go: the panel's own column, or a column of the caller's inside it. */
    private LinearLayout target;
    private View first;
    private View chosen;
    private Row last;
    private Runnable onClosed;
    private boolean closing;
    private final boolean wide;
    /** What it was opened from. */
    private final Context from;
    /** The panels in sight. Held weakly: an activity that goes away takes its own with it. */
    private static final Set<Sheet> OPEN = Collections.newSetFromMap(new WeakHashMap<>());

    /** Sends away the panels opened from here: for the Home key, which nothing on the home outlasts. */
    static void leave(Context c) {
        for (Sheet s : new ArrayList<>(OPEN)) if (s.from == c) s.dismiss();
    }

    public Sheet(Context c, CharSequence title) {
        super(c, R.style.Sheet);
        from = c;
        Ui.init(c);
        look = Look.get(c);
        wide = Ui.screenW >= Ui.screenH * 0.9f;
        scrim = new ColorDrawable(look.scrim);
        root = new FrameLayout(c);
        root.setBackground(scrim);
        root.setOnClickListener(v -> dismiss());
        // What takes a touch takes the focus too, unless told: the first arrow after a touch went to
        // this ground and stayed there.
        root.setFocusable(false);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = in.getInsets(WindowInsets.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsets.CONSUMED;
        });

        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(look.sheet());
        panel.setClipToOutline(true);
        panel.setElevation(Ui.uf(20));
        panel.setClickable(true);
        panel.setFocusable(false);

        // The top of the panel: a grip, the title. Pushing it down sends the panel away.
        head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        View grip = new View(c);
        grip.setBackground(look.keycap(look.line, 4));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.u(56), Ui.u(7));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        glp.topMargin = Ui.u(12);
        head.addView(grip, glp);
        if (wide) grip.setVisibility(View.INVISIBLE);
        TextView t = Ui.label(c, 32, look.text, Ui.light);
        t.setText(title);
        Ui.pad(t, 30, wide ? 8 : 12, 30, 14);
        head.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        head.setOnTouchListener(new Push());
        panel.addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(c);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, Ui.u(6));
        target = body;
        scroll.addView(body, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                wide ? Math.min(Ui.u(692), Ui.screenW - Ui.u(28)) : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, wide ? Gravity.CENTER : Gravity.BOTTOM);
        plp.setMargins(Ui.u(14), Ui.u(wide ? 14 : 40), Ui.u(14), Ui.u(14));
        root.addView(panel, plp);
        setContentView(root);

        Window w = getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDecorFitsSystemWindows(false);
            w.setStatusBarColor(0);
            w.setNavigationBarColor(0);
            w.setNavigationBarContrastEnforced(false);
            w.setStatusBarContrastEnforced(false);
            WindowInsetsController ic = w.getDecorView().getWindowInsetsController();
            if (ic != null) {
                ic.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
            // Over a home that hides its status bar the panel must not bring it back.
            if (Bars.hidesStatus(c)) Bars.hideStatus(w);
        }
    }

    public Look look() {
        return look;
    }

    /** True where the panel sits in the middle of a square or wide screen. */
    public boolean wide() {
        return wide;
    }

    /**
     * From here on the entries go into this column, which the caller has put (or will put) in the
     * panel with {@link #view}; null goes back to the panel's own column.
     */
    public Sheet into(LinearLayout column) {
        target = column == null ? body : column;
        return this;
    }

    /** A few quiet words under the title. */
    public Sheet note(CharSequence words) {
        TextView t = Ui.label(getContext(), 23, look.textDim, Ui.regular);
        t.setText(words);
        t.setLineSpacing(Ui.uf(3), 1f);
        Ui.pad(t, 30, 0, 30, 14);
        target.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return this;
    }

    /** The name of a group of entries. */
    public Sheet section(CharSequence name) {
        TextView t = Ui.line(getContext(), 21, look.textFaint, Ui.semibold);
        t.setText(name.toString().toUpperCase(java.util.Locale.getDefault()));
        t.setLetterSpacing(0.06f);
        Ui.pad(t, 30, 14, 30, 6);
        target.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return this;
    }

    /**
     * One thing to pick. Picking it closes the panel and runs what it stands for.
     *
     * @param glyph a line icon on a small key, or null
     * @param icon an app's icon instead of the line icon, or null
     * @param current true for the present choice, which carries a check
     */
    public Sheet choice(String glyph, Bitmap icon, CharSequence label, CharSequence sub, boolean current,
            final Runnable run) {
        Row r = new Row(getContext(), look, glyph, icon, label, sub);
        r.checked = current;
        r.setOnClickListener(v -> {
            // A second touch while the panel leaves would do it all again.
            if (closing) return;
            dismiss();
            if (run != null) run.run();
        });
        addRow(r, current);
        return this;
    }

    /** Changes the picture of the entry just added, for one that takes a while to draw. */
    public Consumer<Bitmap> picture() {
        final Row r = last;
        return b -> {
            r.icon = b;
            r.invalidate();
        };
    }

    /** One thing to turn on or off. The panel stays. */
    public Sheet toggle(Bitmap icon, CharSequence label, boolean on, final Switched turned) {
        final Row r = new Row(getContext(), look, null, icon, label, null);
        r.toggle = true;
        r.checked = on;
        r.setOnClickListener(v -> {
            r.turn(!r.checked);
            Haptics.toggle(r, r.checked);
            r.setContentDescription(r.label + ", " + getContext().getString(r.checked ? R.string.on : R.string.off));
            turned.onSwitched(r.checked);
        });
        r.setContentDescription(label + ", " + getContext().getString(on ? R.string.on : R.string.off));
        addRow(r, false);
        return this;
    }

    private void addRow(Row r, boolean current) {
        target.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.u(r.sub != null ? 88 : 74)));
        last = r;
        if (first == null) first = r;
        if (current) chosen = r;
    }

    /**
     * A row of keys under a name, one of them lit: a number, a size. Pressing one moves the light
     * and tells the listener; the panel stays, so the choice can be seen and changed again.
     */
    public Sheet keys(CharSequence name, final String[] labels, int current, final Picked picked) {
        final Context c = getContext();
        if (name != null) {
            TextView t = Ui.line(c, 23, look.textDim, Ui.regular);
            t.setText(name);
            Ui.pad(t, target == body ? 30 : 6, 6, target == body ? 30 : 6, 8);
            target.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        final LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(row, target == body ? 22 : 0, 0, target == body ? 22 : 0, 12);
        final ArrayList<KeyButton> all = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            final KeyButton k = new KeyButton(c, look, null).label(labels[i]);
            k.setContentDescription(name == null ? labels[i] : name + ", " + labels[i]);
            k.setSelected(i == current);
            k.setOnClickListener(v -> {
                if (k.isSelected()) return;
                Haptics.tick(k);
                for (KeyButton o : all) o.setSelected(o == k);
                picked.onPicked(index);
            });
            all.add(k);
            // A word needs more room than a number.
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.u(62),
                    labels[i].length() > 3 ? 1.7f : 1f);
            lp.leftMargin = lp.rightMargin = Ui.u(4);
            row.addView(k, lp);
            if (first == null) first = k;
            if (i == current && chosen == null) chosen = k;
        }
        target.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return this;
    }

    /**
     * A row of discs under a name, one of them ringed: a colour to choose, or none. The panel stays.
     *
     * @param names what each is called, the first being "none"
     * @param current 0 for none, 1 and up for a colour
     */
    public Sheet colours(CharSequence name, final int[] colours, final String[] names, int current, final Picked picked) {
        final Context c = getContext();
        TextView t = Ui.line(c, 23, look.textDim, Ui.regular);
        t.setText(name);
        Ui.pad(t, 30, 6, 30, 4);
        target.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        final LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(row, 18, 0, 18, 10);
        final ArrayList<Disc> all = new ArrayList<>();
        for (int i = 0; i <= colours.length; i++) {
            final int index = i;
            final Disc d = new Disc(c, look, i == 0 ? 0 : colours[i - 1]);
            d.setContentDescription(name + ", " + names[i]);
            d.setSelected(i == current);
            d.setOnClickListener(v -> {
                if (d.isSelected()) return;
                Haptics.tick(d);
                for (Disc o : all) o.setSelected(o == d);
                picked.onPicked(index);
            });
            all.add(d);
            row.addView(d, new LinearLayout.LayoutParams(0, Ui.u(68), 1f));
        }
        target.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return this;
    }

    /** One colour to choose, or none: an empty disc with a stroke through it. */
    private static final class Disc extends View {
        private final Look look;
        private final int colour;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Motion.Level lit = Motion.Level.press(this);
        private final Motion.Level chosen = Motion.Level.press(this);

        Disc(Context c, Look look, int colour) {
            super(c);
            this.look = look;
            this.colour = colour;
            setFocusable(true);
            setDefaultFocusHighlightEnabled(false);
            setClickable(true);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            lit.set(isPressed() || isFocused());
            chosen.set(isSelected());
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            lit.jump(isPressed() || isFocused());
            chosen.jump(isSelected());
        }

        @Override
        protected void onDraw(Canvas c) {
            float x = getWidth() / 2f;
            float y = getHeight() / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.withAlpha(look.tonal, Math.max(0f, Math.min(1f, lit.get()))));
            c.drawCircle(x, y, Ui.uf(32), paint);
            paint.setColor(colour);
            if (colour != 0) c.drawCircle(x, y, Ui.uf(17), paint);
            paint.setStyle(Paint.Style.STROKE);
            if (colour == 0) {
                paint.setColor(look.textFaint);
                paint.setStrokeWidth(Ui.uf(2.2f));
                c.drawCircle(x, y, Ui.uf(16), paint);
                float d = Ui.uf(11.3f);
                c.drawLine(x - d, y + d, x + d, y - d, paint);
            }
            float on = Math.max(0f, Math.min(1f, chosen.get()));
            if (on > 0f) {
                paint.setColor(Ui.withAlpha(look.text, on));
                paint.setStrokeWidth(Ui.uf(2.6f));
                c.drawCircle(x, y, Ui.uf(24), paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) && !event.isCanceled()) {
                performClick();
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }
    }

    /** With several fields, the one the panel opens on. */
    public Sheet begin(View v) {
        first = v;
        chosen = v;
        return this;
    }

    /**
     * A column of the caller's own, as wide as the panel, for entries that change while the panel
     * is up (what a search finds): empty it, call {@link #into} with it and add them again.
     */
    public LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        body.addView(column, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return column;
    }

    /** Anything else, between the title and the keys. */
    public Sheet view(View v, int heightPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        lp.setMargins(Ui.u(26), Ui.u(2), Ui.u(26), Ui.u(12));
        target.addView(v, lp);
        return this;
    }

    /** A field to type in; Enter, or the key given with {@link #key}, hands over what was typed. */
    public EditText field(int inputType, CharSequence hint, final Typed typed) {
        final EditText e = new EditText(getContext());
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setHintTextColor(look.textFaint);
        e.setTextColor(look.text);
        e.setTypeface(Ui.regular);
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.uf(30));
        e.setBackground(look.keycap(look.key, Look.R_KEY));
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        Ui.pad(e, 24, 0, 24, 0);
        e.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                            && event.getAction() == KeyEvent.ACTION_DOWN)) {
                dismiss();
                typed.onTyped(e.getText().toString().trim());
                return true;
            }
            return false;
        });
        look.mark(e);
        view(e, Ui.u(72));
        first = e;
        chosen = e;
        Window w = getWindow();
        if (w != null) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        return e;
    }

    /** A key in the row under everything. Pressing it closes the panel and runs it. */
    public Sheet key(String label, boolean main, boolean danger, final Runnable run) {
        final Context c = getContext();
        if (keys == null) {
            keys = new LinearLayout(c);
            keys.setOrientation(LinearLayout.HORIZONTAL);
            Ui.pad(keys, 18, 6, 18, 16);
            panel.addView(keys, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            body.setPadding(0, 0, 0, 0);
        }
        KeyButton k = new KeyButton(c, look, null).label(label);
        if (danger) k.tone(look.danger, look.dark ? 0xFF1F0605 : 0xFFFFFFFF);
        else if (main) k.primary();
        k.setContentDescription(label);
        k.setOnClickListener(v -> {
            if (closing) return;
            dismiss();
            if (run != null) run.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.u(68), 1f);
        lp.leftMargin = lp.rightMargin = Ui.u(6);
        keys.addView(k, lp);
        if (first == null) first = k;
        return this;
    }

    /** Runs once the panel has gone, however it went. */
    public Sheet onClosed(Runnable r) {
        onClosed = r;
        return this;
    }

    // ---- ready-made questions --------------------------------------------------------------

    /** Something to be sure about before it is done. */
    public static void confirm(Context c, CharSequence title, CharSequence words, String action, boolean danger,
            Runnable run) {
        new Sheet(c, title).note(words).key(c.getString(android.R.string.cancel), false, false, null)
                .key(action, true, danger, run).show();
    }

    /** Something to be told. */
    public static void tell(Context c, CharSequence title, CharSequence words) {
        new Sheet(c, title).note(words).key(c.getString(android.R.string.ok), true, false, null).show();
    }

    // ---- coming and going --------------------------------------------------------------------

    // A sheet is a window of its own: a keyboard that feels the finger moves the focus in it too
    // (see Touchpad).
    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        return Touchpad.onMotion(e, getWindow(), this) || super.onGenericMotionEvent(e);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        Touchpad.onKey(e);
        return super.dispatchKeyEvent(e);
    }

    /** The whole way of the panel, from under the edge of the screen to its place, in pixels. */
    private float travel() {
        return Math.max(1, root.getHeight() - panel.getTop() + Ui.u(20));
    }

    /** The panel and the veil, with the panel this far in. */
    private void place(float in) {
        panel.setTranslationY(Motion.px(travel() * (1f - in)));
        scrim.setAlpha(Math.round(255 * in));
    }

    @Override
    public void show() {
        super.show();
        OPEN.add(this);
        scrim.setAlpha(0);
        panel.setAlpha(0f);
        panel.post(() -> {
            panel.setAlpha(1f);
            if (!closing) {
                slide.hold(0f);
                slide.open();
            }
            if (chosen != null && chosen.getParent() == body) {
                scroll.scrollTo(0, Math.max(0, chosen.getTop() - scroll.getHeight() / 2 + chosen.getHeight() / 2));
            }
            View to = chosen != null ? chosen : first;
            if (to == null) return;
            // Where the first arrow goes when the panel was opened with a finger.
            to.setFocusedByDefault(true);
            if (to instanceof EditText || !root.isInTouchMode()) to.requestFocus();
        });
    }

    @Override
    public void dismiss() {
        dismiss(0f);
    }

    private void dismiss(float speed) {
        if (closing) return;
        closing = true;
        OPEN.remove(this);
        slide.letGo(false, speed, travel(), () -> {
            try {
                Sheet.super.dismiss();
            } catch (RuntimeException e) {
                // The activity behind went first and took the window with it.
            }
            if (onClosed != null) onClosed.run();
        });
    }

    /** The top of the panel under the finger: it follows down, and leaves when let go far enough. */
    private final class Push implements View.OnTouchListener {
        private float downY;
        /** How far down the panel was when the finger took hold of it. */
        private float from;
        private boolean armed;
        private final FingerSpeed finger = new FingerSpeed();

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downY = e.getRawY();
                    armed = false;
                    finger.add(e);
                    if (closing) return true;
                    from = panel.getTranslationY();
                    slide.hold(slide.get());
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    if (closing) return true;
                    finger.add(e);
                    float d = Math.max(0f, from + e.getRawY() - downY);
                    boolean far = d > panel.getHeight() * 0.28f;
                    if (far != armed) {
                        armed = far;
                        Haptics.threshold(panel, far);
                    }
                    slide.hold(Math.max(0f, 1f - d / travel()));
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    float d = Math.max(0f, from + e.getRawY() - downY);
                    float vy = finger.y(e);
                    finger.clear();
                    if (e.getActionMasked() == MotionEvent.ACTION_UP
                            && (d > panel.getHeight() * 0.28f || vy > Ui.uf(1400))) {
                        dismiss(vy);
                    } else if (!closing) {
                        slide.letGo(true, -vy, travel(), null);
                    }
                    return true;
                }
                default:
                    return false;
            }
        }
    }

    /** One entry: an icon, its name, a second line when there is one, and its mark on the right. */
    private static final class Row extends View {
        private final Look look;
        private final String glyph;
        private Bitmap icon;
        final CharSequence label;
        final CharSequence sub;
        boolean checked;
        boolean toggle;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private final Rect src = new Rect();
        private final Motion.Level glow = Motion.Level.press(this);
        private final Motion.Level knob = Motion.Level.press(this);

        Row(Context c, Look look, String glyph, Bitmap icon, CharSequence label, CharSequence sub) {
            super(c);
            this.look = look;
            this.glyph = glyph;
            this.icon = icon;
            this.label = label;
            this.sub = sub;
            setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
            setClickable(true);
            setContentDescription(label);
            tp.setTypeface(Ui.regular);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            glow.set(isFocused() || isPressed());
            invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            glow.jump(isFocused() || isPressed());
            knob.jump(checked);
        }

        /** Turns the switch, by degrees. */
        void turn(boolean on) {
            checked = on;
            knob.set(on);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            float lit = Math.max(0f, Math.min(1f, glow.get()));
            boolean mark = checked && !toggle;
            paint.setStyle(Paint.Style.FILL);
            rect.set(Ui.uf(Look.LIT_INSET), Ui.uf(4), w - Ui.uf(Look.LIT_INSET), h - Ui.uf(4));
            if (mark) {
                paint.setColor(look.tonal);
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
            }
            if (lit > 0f) {
                paint.setColor(Ui.withAlpha(look.accentFill, lit));
                c.drawRoundRect(rect, Ui.uf(Look.R_KEY), Ui.uf(Look.R_KEY), paint);
                look.rim(c, rect, Ui.uf(Look.R_KEY), paint, lit);
            }
            int ink = Ui.blend(mark ? look.tonalText : look.text, look.onAccent, lit);
            float x = Ui.uf(30);
            float chip = Ui.uf(50);
            float top = (h - chip) / 2f;
            if (icon != null) {
                src.set(0, 0, icon.getWidth(), icon.getHeight());
                rect.set(Ui.uf(24), top, Ui.uf(24) + chip, top + chip);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, src, rect, paint);
                x = Ui.uf(24) + chip + Ui.uf(18);
            } else if (glyph != null) {
                rect.set(Ui.uf(24), top, Ui.uf(24) + chip, top + chip);
                paint.setColor(Ui.blend(mark ? Ui.blend(look.tonal, look.tonalText, 0.14f) : look.key,
                        Ui.blend(look.accentFill, 0xFF000000, 0.16f), lit));
                c.drawRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), paint);
                paint.setColor(ink);
                float g = Ui.uf(28);
                Glyph.draw(c, glyph, Ui.uf(24) + (chip - g) / 2f, top + (chip - g) / 2f, g, paint, 1.9f, scratch);
                x = Ui.uf(24) + chip + Ui.uf(18);
            }
            float right = w - Ui.uf(28);
            if (toggle) {
                // The switch: its track fills with the accent as the knob crosses it.
                float k = Math.max(0f, Math.min(1f, knob.get()));
                float sw = Ui.uf(62);
                float sh = Ui.uf(36);
                float sx = w - Ui.uf(30) - sw;
                float sy = (h - sh) / 2f;
                int trackOff = Ui.blend(look.key, Ui.blend(look.accentFill, 0xFF000000, 0.16f), lit);
                int trackOn = Ui.blend(look.accentFill, look.onAccent, lit);
                paint.setColor(Ui.blend(trackOff, trackOn, k));
                rect.set(sx, sy, sx + sw, sy + sh);
                c.drawRoundRect(rect, sh / 2f, sh / 2f, paint);
                look.rim(c, rect, sh / 2f, paint, k);
                paint.setColor(Ui.blend(look.textFaint, Ui.blend(look.onAccent, look.accentFill, lit), k));
                float travel = sw - sh;
                c.drawCircle(sx + sh / 2f + travel * knob.get(), sy + sh / 2f, sh / 2f - Ui.uf(6), paint);
                right = sx - Ui.uf(14);
            } else if (checked) {
                float g = Ui.uf(30);
                paint.setColor(ink);
                Glyph.draw(c, Glyph.CHECK, w - Ui.uf(34) - g, (h - g) / 2f, g, paint, 2.4f, scratch);
                right = w - Ui.uf(34) - g - Ui.uf(10);
            }
            tp.setColor(ink);
            tp.setTextSize(Ui.uf(27));
            String name = TextUtils.ellipsize(label, tp, right - x, TextUtils.TruncateAt.END).toString();
            if (sub == null) {
                c.drawText(name, x, h / 2f + Ui.uf(9), tp);
            } else {
                c.drawText(name, x, h / 2f - Ui.uf(3), tp);
                tp.setTextSize(Ui.uf(21));
                tp.setColor(Ui.blend(look.textDim, look.onAccent, lit));
                c.drawText(TextUtils.ellipsize(sub, tp, right - x, TextUtils.TruncateAt.END).toString(), x,
                        h / 2f + Ui.uf(24), tp);
            }
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                performClick();
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }
    }

    /** The input type of a telephone number, for {@link #field}. */
    public static final int PHONE = InputType.TYPE_CLASS_PHONE;
}
