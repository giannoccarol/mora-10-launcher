/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.giannoccarol.mora10.AccentActivity;
import io.github.giannoccarol.mora10.Berry;
import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Bars;
import io.github.giannoccarol.mora10.Dock;
import io.github.giannoccarol.mora10.EdgePeek;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Picture;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.ScreenLock;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Touchpad;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.Wallpapers;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.AppModel;
import io.github.giannoccarol.mora10.apps.Frequent;
import io.github.giannoccarol.mora10.apps.IconPicks;
import io.github.giannoccarol.mora10.apps.IconStyle;
import io.github.giannoccarol.mora10.hub.Accounts;
import io.github.giannoccarol.mora10.hub.Diag;
import io.github.giannoccarol.mora10.hub.HubService;
import io.github.giannoccarol.mora10.hub.HubStore;
import io.github.giannoccarol.mora10.night.BedsideActivity;
import io.github.giannoccarol.mora10.priv.Priv;
import io.github.giannoccarol.mora10.search.SearchEngine;
import io.github.giannoccarol.mora10.setup.SetupActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The launcher's own settings. The first page is an index: the launcher's card, one tile for
 * each part of it (what it says under its name is how that part is set now) and the choice of
 * light or dark. A tile opens the page of its part, a list of flat rows grouped by what they are
 * about. What has to be chosen is asked in a {@link Sheet}.
 */
public final class SettingsActivity extends Activity {
    public static final String EXTRA_SECTION = "section";
    private static final String HOME = "home";
    private static final String KEYBOARD = "keyboard";
    private static final String FRAMES = "frames";
    private static final String HUB = "hub";
    private static final String ACCESS = "access";
    private static final String ABOUT = "about";
    private static final int REQ_HOME = 3;
    private static final int REQ_SAVE = 4;
    private static final int REQ_RESTORE = 5;
    /** The colours of the guide's cards (tools/setup_art.py), one for each part. */
    private static final int AZURE = 0xFFA9D4FF;
    private static final int YELLOW = 0xFFFFD95A;
    private static final int PINK = 0xFFF79AC0;
    private static final int MINT = 0xFF8FE3C0;
    private static final int LILAC = 0xFFC9BBFF;
    private static final int PEACH = 0xFFFFC08A;

    private LinearLayout list;
    private String section;
    private boolean wide;

    private Look look;
    private LinearLayout group;
    private final ArrayList<View> rows = new ArrayList<>();
    /** The value each row showed when the page was last built, by the row's name. */
    private final java.util.HashMap<String, String> shown = new java.util.HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        section = getIntent().getStringExtra(EXTRA_SECTION);
        // The name this page had when it was the only other one.
        if ("keys".equals(section)) section = KEYBOARD;
        setUp();
    }

    private int titleOf(String s) {
        if (s == null) return R.string.settings_title;
        switch (s) {
            case HOME:
                return R.string.set_sec_home;
            case KEYBOARD:
                return R.string.set_sec_keyboard;
            case FRAMES:
                return R.string.frames_title;
            case HUB:
                return R.string.hub_title;
            case ACCESS:
                return R.string.set_sec_permissions;
            default:
                return R.string.set_sec_about;
        }
    }

    /** Builds the screen's frame in the current look (light or dark). */
    private void setUp() {
        look = Look.get(this);
        wide = Ui.screenW >= Ui.screenH * 0.9f;
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(look.base);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(top, section == null ? 28 : 12, 6, 24, 0);
        if (section != null) {
            KeyButton back = new KeyButton(this, look, Glyph.BACK).round().bare();
            back.setContentDescription(getString(R.string.back));
            back.setOnClickListener(v -> finish());
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.u(60), Ui.u(60));
            blp.rightMargin = Ui.u(6);
            top.addView(back, blp);
        }
        TextView title = Ui.line(this, 44, look.text, Ui.light);
        title.setText(titleOf(section));
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        column.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(96)));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, Ui.u(24));
        scroll.addView(list);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(Bars.wrap(this, column));
        Bars.set(this, look.base, !look.dark);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Back from Android's settings, where it may just have been allowed.
        EdgePeek.follow();
        build();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        // Contacts may just have been allowed: the Hub looks its senders up.
        App.get().hub().peopleChanged();
        App.get().hub().sourcesChanged();
        build();
    }

    void build() {
        Look now = Look.get(this);
        if (now.dark != look.dark || now.black != look.black || now.accentFill != look.accentFill) {
            // Made again in the new colours, where it was.
            final int at = ((View) list.getParent()).getScrollY();
            setUp();
            list.post(() -> ((View) list.getParent()).scrollTo(0, at));
        }
        int focused = -1;
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).isFocused()) focused = i;
        list.removeAllViews();
        rows.clear();
        group = null;
        if (section == null) {
            buildIndex();
        } else {
            switch (section) {
                case HOME:
                    buildHome();
                    break;
                case KEYBOARD:
                    buildKeyboard();
                    break;
                case FRAMES:
                    buildFrames();
                    break;
                case HUB:
                    buildHub();
                    break;
                case ACCESS:
                    buildAccess();
                    break;
                default:
                    buildAbout();
                    break;
            }
        }
        if (focused >= 0 && focused < rows.size()) rows.get(focused).requestFocus();
    }

    // A keyboard that feels the finger moves the focus here too (see Touchpad).
    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        return Touchpad.onMotion(e, getWindow(), this) || super.onGenericMotionEvent(e);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        Touchpad.onKey(e);
        return super.dispatchKeyEvent(e);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        // On the page of the keyboard a letter of the real keyboard is the key to set.
        if (KEYBOARD.equals(section) && keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z
                && !event.isCanceled() && event.hasNoModifiers()) {
            chooseShortcut((char) ('a' + keyCode - KeyEvent.KEYCODE_A));
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    // ---- rows ----------------------------------------------------------------------------

    /** Starts a block of settings: a quiet name, then one soft-cornered surface for its rows. */
    void header(int text) {
        if (text != 0) {
            TextView t = Ui.line(this, 23, look.textDim, Ui.regular);
            t.setText(text);
            Ui.pad(t, 28, 22, 24, 12);
            list.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(look.keycap(look.surface, Look.R_PANEL));
        group.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.u(14), text == 0 ? Ui.u(6) : 0, Ui.u(14), 0);
        list.addView(group, lp);
    }

    private LinearLayout rowView(CharSequence title, CharSequence summary, final Runnable onClick) {
        if (group == null) header(0);
        if (group.getChildCount() > 0) {
            View line = new View(this);
            line.setBackgroundColor(look.line);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.max(1, Ui.u(1.5f)));
            llp.setMargins(Ui.u(24), 0, Ui.u(18), 0);
            group.addView(line, llp);
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(look.litRow());
        row.setMinimumHeight(Ui.u(84));
        Ui.pad(row, 24, 14, 20, 14);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.label(this, 27, look.text, Ui.regular);
        t.setText(title);
        texts.addView(t);
        if (summary != null && summary.length() > 0) {
            TextView s = Ui.label(this, 21, look.textDim, Ui.regular);
            s.setText(summary);
            s.setLineSpacing(Ui.uf(2), 1f);
            s.setPadding(0, Ui.u(4), 0, 0);
            texts.addView(s);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (onClick != null) {
            row.setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            row.setDefaultFocusHighlightEnabled(false);
            row.setClickable(true);
            row.setOnClickListener(v -> onClick.run());
            row.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_UP
                        && (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                    onClick.run();
                    return true;
                }
                return false;
            });
        }
        group.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        rows.add(row);
        return row;
    }

    void row(CharSequence title, CharSequence summary, CharSequence value, final Runnable onClick) {
        LinearLayout row = rowView(title, summary, onClick);
        if (value != null && value.length() > 0) {
            TextView v = Ui.line(this, 23, look.tonalText, Ui.semibold);
            v.setText(value);
            v.setBackground(look.keycap(look.tonal, Look.R_SMALL));
            Ui.pad(v, 16, 6, 16, 7);
            v.setMaxWidth(Ui.u(270));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Ui.u(14);
            row.addView(v, lp);
            // A value that is not what it was a moment ago shows it.
            String before = shown.put(title.toString(), value.toString());
            if (before != null && !before.equals(value.toString())) Motion.pop(v);
        }
    }

    /** A row for one gesture on the pages of the home: what it does now, and a touch to choose something else. */
    private void gesture(final int title, final String which) {
        final Context c = this;
        final String now = Prefs.gesture(c, which);
        row(getString(title), null, Shortcuts.describe(c, now), () ->
                Shortcuts.choose(c, getString(title), true, now, action -> {
                    Prefs.put(c, which, action == null ? "none" : action);
                    build();
                    // Locking needs something turned on once, on a phone where the launcher is an ordinary app.
                    if ("act:lock".equals(action) && !ScreenLock.ready(c)) ScreenLock.explain(c);
                }));
    }

    void toggle(final int title, int summary, final String key, final boolean def) {
        final boolean[] on = {Prefs.bool(this, key, def)};
        final Switch sw = new Switch(this, look, on[0]);
        final LinearLayout[] made = new LinearLayout[1];
        made[0] = rowView(getString(title), summary == 0 ? null : getString(summary), () -> {
            // Only the switch changes: it turns where it is, and the page stays as it was.
            on[0] = !on[0];
            Prefs.put(this, key, on[0]);
            sw.turn(on[0]);
            Haptics.toggle(sw, on[0]);
            made[0].setContentDescription(getString(title) + ", " + getString(on[0] ? R.string.on : R.string.off));
        });
        made[0].setContentDescription(getString(title) + ", " + getString(on[0] ? R.string.on : R.string.off));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.u(62), Ui.u(36));
        lp.leftMargin = Ui.u(14);
        made[0].addView(sw, lp);
    }

    /** A switch: the knob crosses and the track takes the accent as it goes. */
    private static final class Switch extends View {
        private final Look look;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Motion.Level knob = Motion.Level.press(this);
        private boolean on;

        Switch(Context c, Look look, boolean on) {
            super(c);
            this.look = look;
            this.on = on;
            knob.jump(on);
        }

        void turn(boolean to) {
            on = to;
            knob.set(to);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            knob.jump(on);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float k = knob.get();
            float fill = Math.max(0f, Math.min(1f, k));
            paint.setColor(Ui.blend(look.key, look.accentFill, fill));
            rect.set(0, 0, w, h);
            c.drawRoundRect(rect, h / 2f, h / 2f, paint);
            look.rim(c, rect, h / 2f, paint, fill);
            paint.setColor(Ui.blend(look.textFaint, look.onAccent, fill));
            c.drawCircle(h / 2f + (w - h) * k, h / 2f, h / 2f - Ui.uf(6), paint);
        }
    }

    /** A few quiet lines under a block, to say what it is for. */
    void hint(CharSequence words) {
        TextView t = Ui.label(this, 21, look.textDim, Ui.regular);
        t.setText(words);
        t.setLineSpacing(Ui.uf(3), 1f);
        Ui.pad(t, 28, 12, 28, 2);
        list.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    String yesNo(boolean b) {
        return getString(b ? R.string.yes : R.string.no);
    }

    /** True when the Home key opens this launcher. */
    private boolean isDefaultHome() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null && getPackageName().equals(ri.activityInfo.packageName);
    }

    /** The system's own "use as home app" question, or its list of home apps where that is missing. */
    private void askForHome() {
        RoleManager roles = (RoleManager) getSystemService(Context.ROLE_SERVICE);
        if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
            try {
                startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ_HOME);
                return;
            } catch (RuntimeException e) {
                // Fall back to the list below.
            }
        }
        open(new Intent(Settings.ACTION_HOME_SETTINGS));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SAVE || requestCode == REQ_RESTORE) {
            Uri file = resultCode == RESULT_OK && data != null ? data.getData() : null;
            if (file != null && requestCode == REQ_SAVE) save(file);
            else if (file != null) restore(file);
            return;
        }
        // Refused, or the system never asked: the list of home apps still lets the user choose.
        if (requestCode == REQ_HOME && !isDefaultHome()) open(new Intent(Settings.ACTION_HOME_SETTINGS));
        build();
    }

    void open(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            // The system has no screen for this setting.
        }
    }

    private void openSection(String s) {
        startActivity(new Intent(this, SettingsActivity.class).putExtra(EXTRA_SECTION, s));
        overridePendingTransition(R.anim.page_open_enter, R.anim.page_open_exit);
    }

    @Override
    public void finish() {
        super.finish();
        // A page goes back to the right, where it came from; the index sinks back to the home.
        if (section != null) overridePendingTransition(R.anim.page_close_enter, R.anim.page_close_exit);
        else overridePendingTransition(R.anim.stay, R.anim.rise_exit);
    }

    private String version() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    // ---- the index ---------------------------------------------------------------------------

    private void buildIndex() {
        final Context c = this;
        list.addView(card(), cardParams());

        // One tile for each part of the launcher, saying how it is set now.
        int shortcuts = 0;
        for (char ch = 'a'; ch <= 'z'; ch++) if (Shortcuts.forKey(c, ch) != null) shortcuts++;
        boolean privileged = Priv.canListTasks(c);
        boolean usage = Priv.usageAccess(c);
        boolean hub = HubService.declared(c) && HubService.granted(c);
        int granted = (isDefaultHome() ? 1 : 0) + (hub ? 1 : 0) + (privileged || usage ? 1 : 0)
                + (SearchEngine.contactsAllowed(c) ? 1 : 0)
                + (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED ? 1 : 0);
        Tile[] tiles = {
                new Tile(HOME, Glyph.HOME, YELLOW, getString(R.string.set_sec_home),
                        getString(R.string.set_sum_home, Prefs.cols(c), Prefs.rows(c), Prefs.iconPercent(c))),
                new Tile(KEYBOARD, Glyph.KEY, LILAC, getString(R.string.set_sec_keyboard),
                        getString(R.string.set_sum_keyboard, shortcuts)),
                new Tile(FRAMES, Glyph.FRAMES, MINT, getString(R.string.frames_title),
                        getString(privileged ? R.string.set_frames_priv : usage ? R.string.set_frames_usage
                                : R.string.set_frames_basic)),
                new Tile(HUB, Glyph.MAIL, PINK, getString(R.string.hub_title),
                        getString(hub ? R.string.set_sum_hub_on : R.string.set_sum_hub_off)),
                new Tile(ACCESS, Glyph.LOCK, AZURE, getString(R.string.set_sec_permissions),
                        getString(R.string.set_sum_access, granted, 5)),
                new Tile(ABOUT, Glyph.INFO, PEACH, getString(R.string.set_sec_about),
                        getString(R.string.set_sum_about, version())),
        };
        int columns = wide ? 3 : 2;
        LinearLayout line = null;
        for (int i = 0; i < tiles.length; i++) {
            if (i % columns == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                llp.setMargins(Ui.u(9), Ui.u(i == 0 ? 12 : 0), Ui.u(9), 0);
                list.addView(line, llp);
            }
            final Tile t = tiles[i];
            View v = tileView(t);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(Ui.u(5), Ui.u(5), Ui.u(5), Ui.u(5));
            line.addView(v, lp);
            rows.add(v);
        }

        // Light or dark, for everything the launcher draws over the home.
        header(R.string.set_hub_theme);
        final int theme = Prefs.get(c).getInt(Prefs.HUB_THEME, 0);
        final int[] names = {R.string.set_theme_system, R.string.set_theme_light, R.string.set_theme_dark};
        LinearLayout keys = new LinearLayout(this);
        keys.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(keys, 12, 14, 12, 14);
        for (int i = 0; i < names.length; i++) {
            final int value = i;
            KeyButton k = new KeyButton(this, look, null).label(getString(names[i]));
            k.setContentDescription(getString(names[i]));
            k.setSelected(i == theme);
            k.setOnClickListener(v -> {
                if (value == theme) return;
                Haptics.tick(v);
                Prefs.put(c, Prefs.HUB_THEME, value);
                build();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.u(64), i == 0 ? 1.5f : 1f);
            lp.leftMargin = lp.rightMargin = Ui.u(5);
            keys.addView(k, lp);
            rows.add(k);
        }
        group.addView(keys, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        accentRow();
        hint(getString(R.string.set_hub_theme_sum));

        // The phone's font, or the launcher's own.
        header(R.string.set_font);
        final boolean own = Prefs.bool(c, Prefs.OWN_FONT, false);
        final int[] fonts = {R.string.set_font_system, R.string.set_font_own};
        LinearLayout faces = new LinearLayout(this);
        faces.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(faces, 12, 14, 12, 14);
        for (int i = 0; i < fonts.length; i++) {
            final boolean value = i == 1;
            KeyButton k = new KeyButton(this, look, null).label(getString(fonts[i]));
            k.setContentDescription(getString(fonts[i]));
            k.setSelected(value == own);
            k.setOnClickListener(v -> {
                if (value == own) return;
                Haptics.tick(v);
                Prefs.put(c, Prefs.OWN_FONT, value);
                // This screen is made again in the new font, where it was; the home does the same
                // when it comes back.
                final int at = ((View) list.getParent()).getScrollY();
                Ui.fonts(c);
                setUp();
                build();
                list.post(() -> ((View) list.getParent()).scrollTo(0, at));
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.u(64), 1f);
            lp.leftMargin = lp.rightMargin = Ui.u(5);
            faces.addView(k, lp);
            rows.add(k);
        }
        group.addView(faces, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        hint(getString(R.string.set_font_sum));
    }

    /** The colour of what is new or lit, in the Hub first of all: it is asked for on the Hub's page too. */
    void accentRow() {
        row(getString(R.string.set_accent), getString(R.string.set_accent_sum), Berry.name(this), () -> {
            startActivity(new Intent(this, AccentActivity.class));
            overridePendingTransition(R.anim.page_open_enter, R.anim.page_open_exit);
        });
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.u(14), Ui.u(4), Ui.u(14), 0);
        return lp;
    }

    /**
     * The launcher's card, in the colour and with the picture of the guide's welcome: its name,
     * its version, and whether it is the home app (with the key to make it so when it is not).
     */
    private View card() {
        final int ink = Picture.INK;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(look.keycap(AZURE, Look.R_PANEL));
        card.setClipToOutline(true);
        Ui.pad(card, 8, 8, 24, 8);
        int side = Ui.u(wide ? 170 : 176);
        card.addView(new Picture(this, Picture.WELCOME).calm(), new LinearLayout.LayoutParams(side, side));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.u(8), 0, 0, 0);
        TextView name = Ui.label(this, 34, ink, Ui.regular);
        name.setText(R.string.app_name);
        col.addView(name);
        TextView ver = Ui.line(this, 22, Ui.withAlpha(ink, 0.72f), Ui.regular);
        ver.setText(getString(R.string.set_sum_about, version()));
        ver.setPadding(0, Ui.u(2), 0, 0);
        col.addView(ver);
        if (isDefaultHome()) {
            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setBackground(look.keycap(0x8CFFFFFF, Look.R_KEY));
            Ui.pad(chip, 12, 7, 16, 8);
            chip.addView(new Mark(this, Glyph.CHECK, ink), new LinearLayout.LayoutParams(Ui.u(24), Ui.u(24)));
            TextView t = Ui.line(this, 21, ink, Ui.semibold);
            t.setText(R.string.set_is_home);
            t.setPadding(Ui.u(7), 0, 0, 0);
            chip.addView(t);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.u(14);
            col.addView(chip, clp);
        } else {
            // Installed from the store and opened from the app list: the one thing still to do.
            KeyButton k = new KeyButton(this, look, Glyph.HOME).label(getString(R.string.setup_home_action))
                    .tone(ink, 0xFFFFFFFF);
            k.setContentDescription(getString(R.string.set_make_home));
            k.setOnClickListener(v -> askForHome());
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Ui.u(62));
            klp.topMargin = Ui.u(14);
            col.addView(k, klp);
            rows.add(k);
        }
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private static final class Tile {
        final String section;
        final String glyph;
        final int colour;
        final String name;
        final String state;

        Tile(String section, String glyph, int colour, String name, String state) {
            this.section = section;
            this.glyph = glyph;
            this.colour = colour;
            this.name = name;
            this.state = state;
        }
    }

    private StateListDrawable tileBackground() {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[] {android.R.attr.state_pressed}, look.keycap(look.tonal, Look.R_PANEL));
        d.addState(new int[] {android.R.attr.state_focused}, look.keycap(look.tonal, Look.R_PANEL));
        d.addState(new int[] {}, look.keycap(look.surface, Look.R_PANEL));
        return d;
    }

    private View tileView(final Tile t) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackground(tileBackground());
        v.setFocusable(true);
        // It shows the focus itself: none of Android's own grey rectangle over it.
        v.setDefaultFocusHighlightEnabled(false);
        v.setClickable(true);
        v.setContentDescription(t.name + ", " + t.state);
        Ui.pad(v, 20, 18, 16, 18);
        Motion.pressable(v, 0.965f);
        v.setOnClickListener(x -> openSection(t.section));
        v.setOnKeyListener((x, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_UP
                    && (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                openSection(t.section);
                return true;
            }
            return false;
        });
        v.addView(new Sticker(this, t.glyph, t.colour), new LinearLayout.LayoutParams(Ui.u(66), Ui.u(66)));
        // One line that does not scroll sideways, or the text would never be told it is too wide.
        TextView name = Ui.label(this, 28, look.text, Ui.regular);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setText(t.name);
        name.setPadding(0, Ui.u(12), 0, 0);
        // A long name on a narrow tile is set smaller rather than cut ("Active Fra…").
        name.setAutoSizeTextTypeUniformWithConfiguration(Ui.u(19), Ui.u(28), 1, android.util.TypedValue.COMPLEX_UNIT_PX);
        v.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView state = Ui.label(this, 21, look.textDim, Ui.regular);
        state.setText(t.state);
        state.setMaxLines(2);
        state.setEllipsize(android.text.TextUtils.TruncateAt.END);
        state.setLineSpacing(Ui.uf(2), 1f);
        state.setPadding(0, Ui.u(3), 0, 0);
        v.addView(state);
        return v;
    }

    /**
     * A line icon on a coloured key with the ink outline and the hard shadow of the launcher's
     * pictures: the mark of a part of the settings.
     */
    private static final class Sticker extends View {
        private final String glyph;
        private final int colour;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();

        Sticker(Context c, String glyph, int colour) {
            super(c);
            this.glyph = glyph;
            this.colour = colour;
        }

        @Override
        protected void onDraw(Canvas c) {
            float stroke = Ui.uf(2.8f);
            float drop = Ui.uf(4);
            float side = Math.min(getWidth(), getHeight()) - drop - stroke;
            float r = side * 0.3f;
            float o = stroke / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Picture.INK);
            rect.set(o + drop, o + drop, o + drop + side, o + drop + side);
            c.drawRoundRect(rect, r, r, paint);
            rect.set(o, o, o + side, o + side);
            paint.setColor(colour);
            c.drawRoundRect(rect, r, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(Picture.INK);
            c.drawRoundRect(rect, r, r, paint);
            paint.setStyle(Paint.Style.FILL);
            float g = side * 0.56f;
            Glyph.draw(c, glyph, o + (side - g) / 2f, o + (side - g) / 2f, g, paint, 2.1f, scratch);
        }
    }

    /** A line icon alone. */
    private static final class Mark extends View {
        private final String glyph;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();

        Mark(Context c, String glyph, int colour) {
            super(c);
            this.glyph = glyph;
            paint.setColor(colour);
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            Glyph.draw(c, glyph, (getWidth() - s) / 2f, (getHeight() - s) / 2f, s, paint, 2.6f, scratch);
        }
    }

    // ---- home --------------------------------------------------------------------------------

    private void buildHome() {
        final Context c = this;
        header(R.string.set_grp_grid);
        row(getString(R.string.set_grid), getString(R.string.set_grid_sum),
                getString(R.string.set_grid_value, Prefs.cols(c), Prefs.rows(c), Prefs.iconPercent(c)),
                this::chooseGrid);
        row(getString(R.string.set_icon_style), null, iconStyleName(), this::chooseIconStyle);
        final AppModel all = App.get().apps();
        final int picked = IconPicks.count(all, c);
        row(getString(R.string.set_icon_single), getString(R.string.set_icon_single_sum),
                picked == 0 ? null : String.valueOf(picked), () -> IconPicks.choose(c, all, this::build));
        toggle(R.string.set_icon_labels, R.string.set_icon_labels_sum, Prefs.ICON_LABELS, true);
        toggle(R.string.set_badges, R.string.set_badges_sum, Prefs.SHOW_BADGES, true);
        row(getString(R.string.set_count_colour), getString(R.string.set_count_colour_sum), countName(), this::chooseCounts);

        header(R.string.set_grp_frequent);
        toggle(R.string.set_frequent, R.string.set_frequent_sum, Prefs.FREQUENT_PAGE, true);
        final AppModel model = App.get().apps();
        final int holds = Prefs.cols(c) * Prefs.rows(c);
        row(getString(R.string.set_frequent_pinned), getString(R.string.set_frequent_pinned_sum),
                String.valueOf(Frequent.pins(c).size()), () -> Frequent.choosePinned(c, model, holds, this::build));
        int off = Frequent.removed(c).size();
        if (off > 0) {
            row(getString(R.string.set_frequent_removed), getString(R.string.set_frequent_removed_sum),
                    String.valueOf(off), () -> Frequent.chooseRemoved(c, model, this::build));
        }
        row(getString(R.string.set_frequent_forget), getString(R.string.set_frequent_forget_sum), null,
                () -> Sheet.confirm(c, getString(R.string.set_frequent_forget),
                        getString(R.string.set_frequent_forget_text), getString(R.string.set_frequent_forget_do),
                        true, () -> Frequent.forget(c)));

        header(R.string.set_grp_corners);
        row(getString(R.string.set_dock_left), null, Shortcuts.describe(c, Dock.action(c, Dock.LEFT)),
                () -> chooseDock(Dock.LEFT));
        row(getString(R.string.set_dock_right), null, Shortcuts.describe(c, Dock.action(c, Dock.RIGHT)),
                () -> chooseDock(Dock.RIGHT));
        hint(getString(R.string.set_dock_sum));

        header(R.string.set_wallpaper);
        row(getString(R.string.set_wallpaper_choose), null, null,
                () -> open(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), null)));
        row(getString(R.string.set_wallpaper_own), getString(R.string.set_wallpaper_own_sum), null,
                () -> Wallpapers.apply(c));
        toggle(R.string.set_dim, R.string.set_dim_sum, Prefs.WALL_DIM, Prefs.wallDimDefault(c));

        header(R.string.set_grp_screen);
        toggle(R.string.set_hide_status, R.string.set_hide_status_sum, Prefs.HIDE_STATUS_BAR, false);
        row(getString(R.string.bedside), getString(R.string.set_bedside_sum), null, () -> {
            Sheet s = new Sheet(c, getString(R.string.bedside));
            s.choice(Glyph.MOON, null, getString(R.string.set_bedside_try), null, false,
                    () -> open(new Intent(c, BedsideActivity.class)));
            s.choice(Glyph.GEAR, null, getString(R.string.set_bedside_dream), getString(R.string.set_bedside_dream_sum), false,
                    () -> open(new Intent(Settings.ACTION_DREAM_SETTINGS)));
            s.show();
        });

        header(R.string.set_grp_widgets);
        toggle(R.string.set_widgets_page, R.string.set_widgets_page_sum, Prefs.WIDGETS_PAGE, Prefs.WIDGETS_PAGE_DEFAULT);

        header(R.string.set_grp_apps);
        gesture(R.string.set_swipe_up, Prefs.GESTURE_UP);
        gesture(R.string.set_swipe_down, Prefs.GESTURE_DOWN);
        gesture(R.string.set_double_tap, Prefs.GESTURE_DOUBLE);
        toggle(R.string.set_hints, R.string.set_hints_sum, Prefs.HINTS, true);
        final Set<String> hidden = Prefs.get(c).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>());
        row(getString(R.string.set_hidden_apps), getString(R.string.set_hidden_apps_sum),
                String.valueOf(hidden.size()), this::chooseHiddenApps);
        toggle(R.string.set_search_hidden, R.string.set_search_hidden_sum, Prefs.SEARCH_HIDDEN, true);

        header(R.string.set_grp_search);
        final int engine = Math.max(0, Math.min(io.github.giannoccarol.mora10.search.Keywords.engines().length - 1,
                Prefs.get(c).getInt(Prefs.SEARCH_ENGINE, 0)));
        final String[] engines = io.github.giannoccarol.mora10.search.Keywords.engines();
        row(getString(R.string.set_search_engine), null,
                engine == 0 ? getString(R.string.set_search_engine_own) : engines[engine], () -> {
                    Sheet s = new Sheet(c, getString(R.string.set_search_engine));
                    for (int i = 0; i < engines.length; i++) {
                        final int value = i;
                        s.choice(Glyph.GLOBE, null, i == 0 ? getString(R.string.set_search_engine_own) : engines[i], null,
                                i == engine, () -> {
                                    Prefs.put(c, Prefs.SEARCH_ENGINE, value);
                                    build();
                                });
                    }
                    s.show();
                });
        row(getString(R.string.set_search_keywords), getString(R.string.set_search_keywords_sum), null,
                () -> io.github.giannoccarol.mora10.search.Keywords.edit(this, this::build));
        row(getString(R.string.set_search_apps), getString(R.string.set_search_apps_sum),
                String.valueOf(io.github.giannoccarol.mora10.search.AppSearch.count(c)),
                () -> io.github.giannoccarol.mora10.search.AppSearch.choose(this, this::build));
        toggle(R.string.set_search_shortcuts, 0, Prefs.SEARCH_SHORTCUTS, true);
        toggle(R.string.set_search_events, 0, Prefs.SEARCH_EVENTS, true);
        toggle(R.string.set_search_history, R.string.set_search_history_sum, Prefs.SEARCH_HISTORY, true);
        row(getString(R.string.set_search_clear), getString(R.string.set_search_clear_sum), null,
                () -> Sheet.confirm(c, getString(R.string.set_search_clear), getString(R.string.set_search_clear_confirm),
                        getString(R.string.delete), true, () -> io.github.giannoccarol.mora10.search.History.clear(c)));
        row(getString(R.string.set_default_home), getString(R.string.set_default_home_sum), null,
                () -> open(new Intent(Settings.ACTION_HOME_SETTINGS)));

        header(R.string.set_grp_backup);
        row(getString(R.string.set_backup_save), getString(R.string.set_backup_save_sum), null, () -> {
            String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
            pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE, "mora10-" + day + ".json"), REQ_SAVE);
        });
        // Any kind of file can be picked: where it was copied to may no longer know what it is.
        row(getString(R.string.set_backup_restore), getString(R.string.set_backup_restore_sum), null,
                () -> pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), REQ_RESTORE));
    }

    // ---- the look of the icons ---------------------------------------------------------------

    private String iconStyleName() {
        String now = IconStyle.chosen(this);
        if (IconStyle.OWN.equals(now)) return getString(R.string.set_icon_style_own);
        if (IconStyle.TONES.equals(now)) return getString(R.string.set_icon_style_tones);
        AppInfo pack = App.get().apps().forPackage(now);
        return pack == null ? now : pack.label;
    }

    private void setIconStyle(String style) {
        Prefs.put(this, Prefs.ICON_STYLE, style);
        App.get().apps().checkStyle();
        build();
    }

    private void chooseIconStyle() {
        final String now = IconStyle.chosen(this);
        final Sheet s = new Sheet(this, getString(R.string.set_icon_style));
        s.choice(Glyph.HOME, null, getString(R.string.set_icon_style_own), null, IconStyle.OWN.equals(now),
                () -> setIconStyle(IconStyle.OWN));
        s.choice(Glyph.IMAGE, null, getString(R.string.set_icon_style_tones),
                getString(R.string.set_icon_style_tones_sum), IconStyle.TONES.equals(now),
                () -> setIconStyle(IconStyle.TONES));
        s.section(getString(R.string.set_icon_packs));
        final LinearLayout packs = s.column();
        s.into(packs).note(getString(R.string.set_icon_packs_looking)).into(null);
        s.show();
        // Every app is looked into, to see whether it is one: not on this thread.
        final List<AppInfo> all = App.get().apps().all();
        new Thread(() -> {
            final List<IconStyle.Pack> found = IconStyle.packs(getApplicationContext(), all);
            App.MAIN.post(() -> {
                if (!s.isShowing()) return;
                packs.removeAllViews();
                s.into(packs);
                if (found.isEmpty()) s.note(getString(R.string.set_icon_packs_none));
                for (final IconStyle.Pack p : found) {
                    s.choice(null, p.app.icon, p.app.label, null, p.pkg.equals(now), () -> setIconStyle(p.pkg));
                }
                s.into(null);
                Motion.rise(packs);
            });
        }, "icon packs").start();
    }

    // ---- the arrangement as a file -----------------------------------------------------------

    private void pickFile(Intent what, int request) {
        try {
            startActivityForResult(what.addCategory(Intent.CATEGORY_OPENABLE), request);
        } catch (RuntimeException e) {
            // A phone without the system's file picker.
            Toast.makeText(this, R.string.app_not_found, Toast.LENGTH_SHORT).show();
        }
    }

    private void save(final Uri to) {
        final String text;
        try {
            text = Backup.make(this);
        } catch (org.json.JSONException e) {
            Toast.makeText(this, R.string.set_backup_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        // The file may be on a server or a card: not on this thread.
        new Thread(() -> {
            boolean done = false;
            // "wt": a file that was longer before is not left with its old end.
            try (java.io.OutputStream out = getContentResolver().openOutputStream(to, "wt")) {
                if (out != null) {
                    out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    done = true;
                }
            } catch (java.io.IOException | RuntimeException e) {
                done = false;
            }
            final int said = done ? R.string.set_backup_saved : R.string.set_backup_failed;
            App.MAIN.post(() -> Toast.makeText(getApplicationContext(), said, Toast.LENGTH_SHORT).show());
        }, "save").start();
    }

    private void restore(final Uri from) {
        new Thread(() -> {
            String text = null;
            try (java.io.InputStream in = getContentResolver().openInputStream(from)) {
                java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
                byte[] part = new byte[16384];
                int n;
                while (in != null && all.size() <= Backup.MOST && (n = in.read(part)) > 0) all.write(part, 0, n);
                if (all.size() <= Backup.MOST) text = new String(all.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (java.io.IOException | RuntimeException e) {
                // Said below, as a file that is not one of these.
            }
            final Backup.Saved saved = text == null ? null : Backup.read(text);
            App.MAIN.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (saved == null) {
                    Sheet.tell(this, getString(R.string.set_backup_bad), getString(R.string.set_backup_bad_text));
                    return;
                }
                String when = android.text.format.DateUtils.formatDateTime(this, saved.at,
                        android.text.format.DateUtils.FORMAT_SHOW_DATE | android.text.format.DateUtils.FORMAT_SHOW_YEAR
                                | android.text.format.DateUtils.FORMAT_SHOW_TIME);
                Sheet.confirm(this, getString(R.string.set_backup_ask), getString(R.string.set_backup_ask_text, when),
                        getString(R.string.set_backup_do), false, () -> {
                            Backup.restore(this, saved);
                            Toast.makeText(this, R.string.set_backup_done, Toast.LENGTH_SHORT).show();
                            Ui.fonts(this);
                            setUp();
                            build();
                        });
            });
        }, "restore").start();
    }

    /**
     * Columns, rows and the size of the icons in one panel, with a small phone that shows the
     * grid as it is being chosen. Every key takes effect at once.
     */
    private void chooseGrid() {
        final Context c = this;
        final Sheet s = new Sheet(c, getString(R.string.set_grid));
        final GridPreview preview = new GridPreview(c);
        final Runnable show = () -> preview.set(Prefs.cols(c), Prefs.rows(c), Prefs.iconPercent(c),
                Prefs.bool(c, Prefs.ICON_LABELS, true));
        show.run();
        beside(s, preview);

        final String[] cols = {"3", "4", "5", "6", "7"};
        s.keys(getString(R.string.set_grid_cols), cols, Prefs.cols(c) - 3, i -> {
            Prefs.put(c, Prefs.COLS, 3 + i);
            show.run();
        });
        final String[] rowNames = {getString(R.string.set_auto_short), "2", "3", "4", "5", "6", "7"};
        int chosenRows = Prefs.get(c).getInt(Prefs.ROWS, 0);
        s.keys(getString(R.string.set_grid_rows), rowNames, chosenRows <= 0 ? 0 : chosenRows - 1, i -> {
            // Zero means "as many as fit the screen".
            Prefs.put(c, Prefs.ROWS, i == 0 ? 0 : i + 1);
            show.run();
        });
        final String[] sizes = new String[Prefs.ICON_SIZES.length];
        int size = 0;
        for (int i = 0; i < sizes.length; i++) {
            sizes[i] = String.valueOf(Prefs.ICON_SIZES[i]);
            if (Prefs.ICON_SIZES[i] == Prefs.iconPercent(c)) size = i;
        }
        s.keys(getString(R.string.set_icon_size_percent), sizes, size, i -> {
            Prefs.put(c, Prefs.ICON_SIZE, Prefs.ICON_SIZES[i]);
            show.run();
        });
        s.into(null);
        s.key(getString(R.string.done), true, false, null);
        s.onClosed(this::build);
        s.show();
    }

    private void chooseHiddenApps() {
        final List<AppInfo> all = App.get().apps().all();
        final HashSet<String> hidden = new HashSet<>(Prefs.get(this).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>()));
        Sheet s = new Sheet(this, getString(R.string.set_hidden_apps));
        s.note(getString(R.string.set_hidden_apps_note));
        for (final AppInfo a : all) {
            // A shortcut is taken off the home from its own menu, not hidden.
            if (a.shortcut != null) continue;
            s.toggle(a.icon, a.label, hidden.contains(a.key), on -> {
                if (on) hidden.add(a.key);
                else hidden.remove(a.key);
            });
        }
        s.key(getString(R.string.done), true, false, null);
        s.onClosed(() -> {
            Prefs.get(this).edit().putStringSet(Prefs.HIDDEN_APPS, hidden).apply();
            App.get().apps().reload();
            build();
        });
        s.show();
    }

    private void chooseDock(final int which) {
        Shortcuts.choose(this, getString(which == Dock.LEFT ? R.string.set_dock_left : R.string.set_dock_right), false,
                Dock.action(this, which), action -> {
                    Prefs.put(this, which == Dock.LEFT ? Dock.PREF_LEFT : Dock.PREF_RIGHT, action);
                    build();
                });
    }

    // ---- keyboard ----------------------------------------------------------------------------

    private void buildKeyboard() {
        final Context c = this;
        header(0);
        final boolean type = Prefs.bool(c, Prefs.TYPE_TO_SEARCH, true);
        row(getString(R.string.set_typing), getString(R.string.set_typing_hold),
                getString(type ? R.string.dock_search : R.string.set_typing_shortcuts), () -> {
                    Sheet s = new Sheet(c, getString(R.string.set_typing));
                    s.note(getString(R.string.set_typing_hold));
                    s.choice(Glyph.SEARCH, null, getString(R.string.dock_search),
                            getString(R.string.set_typing_search_sum), type, () -> {
                                Prefs.put(c, Prefs.TYPE_TO_SEARCH, true);
                                build();
                            });
                    s.choice(Glyph.KEY, null, getString(R.string.set_typing_shortcuts),
                            getString(R.string.set_typing_shortcuts_sum), !type, () -> {
                                Prefs.put(c, Prefs.TYPE_TO_SEARCH, false);
                                build();
                            });
                    s.show();
                });

        // The shortcuts, on the keyboard they belong to.
        header(R.string.set_key_shortcuts);
        KeysView keys = new KeysView(this, look, this::chooseShortcut);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.setMargins(Ui.u(14), Ui.u(18), Ui.u(14), Ui.u(18));
        group.addView(keys, klp);
        rows.add(keys);
        hint(getString(R.string.set_keys_hint));

        // The same by name, for the keys that have one.
        boolean any = false;
        for (char ch = 'a'; ch <= 'z'; ch++) {
            final char letter = ch;
            String action = Shortcuts.forKey(this, letter);
            if (action == null) continue;
            if (!any) {
                header(R.string.set_keys_set);
                any = true;
            }
            row(String.valueOf(Character.toUpperCase(letter)), null, Shortcuts.describe(this, action),
                    () -> chooseShortcut(letter));
        }
    }

    private void chooseShortcut(final char letter) {
        Shortcuts.choose(this, getString(R.string.set_key_title, String.valueOf(Character.toUpperCase(letter))), true,
                Shortcuts.forKey(this, letter), action -> {
                    Shortcuts.set(this, letter, action);
                    build();
                });
    }

    // ---- Active Frames -----------------------------------------------------------------------

    private void buildFrames() {
        final Context c = this;
        header(0);
        toggle(R.string.set_launch_frames, R.string.set_launch_frames_sum, Prefs.LAUNCH_VIA_FRAMES, true);
        toggle(R.string.set_home_frames, R.string.set_home_frames_sum, Prefs.HOME_TO_FRAMES, false);
        final int rows = Prefs.frameFull(c) ? 0 : Prefs.frameRows(c);
        row(getString(R.string.set_frames_look), getString(R.string.set_frames_look_sum),
                rows == 0 ? getString(R.string.set_frames_rows_bb10) : Prefs.frameCols(c) + " × " + rows,
                this::chooseFrames);
        boolean privileged = Priv.canListTasks(c);
        boolean usage = Priv.usageAccess(c);
        header(R.string.set_grp_frames_show);
        row(getString(R.string.set_frames_mode),
                getString(privileged ? R.string.set_frames_priv_sum
                        : usage ? R.string.set_frames_usage_sum : R.string.set_frames_basic_sum),
                getString(privileged ? R.string.set_frames_priv : usage ? R.string.set_frames_usage
                        : R.string.set_frames_basic), null);
        if (!privileged) {
            row(getString(R.string.set_usage_access), getString(R.string.set_usage_access_sum), yesNo(usage),
                    () -> open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        } else {
            toggle(R.string.set_frames_limit, R.string.set_frames_limit_sum, Prefs.FRAME_LIMIT_CLOSE, true);
            row(getString(R.string.set_priv_details), privDetails(), null, null);
        }
    }

    /**
     * How many frames there are in a row and on a screen, their icon and their ground, in one panel
     * with a small phone that shows them as they are being chosen. Every key takes effect at once.
     */
    private void chooseFrames() {
        final Context c = this;
        final Sheet s = new Sheet(c, getString(R.string.set_frames_look));
        final FramesPreview preview = new FramesPreview(c);
        preview.update();
        beside(s, preview);

        final int[] cols = {0, 2, 3};
        s.keys(getString(R.string.set_frames_cols), new String[] {getString(R.string.set_auto_short), "2", "3"},
                place(cols, Prefs.get(c).getInt(Prefs.FRAME_COLS, 0)), i -> {
                    Prefs.put(c, Prefs.FRAME_COLS, cols[i]);
                    preview.update();
                });
        final int[] rows = {0, 2, 3};
        s.keys(getString(R.string.set_frames_rows), new String[] {getString(R.string.set_frames_rows_bb10), "2", "3"},
                Prefs.frameFull(c) ? 0 : place(rows, Prefs.frameRows(c)), i -> {
                    Prefs.put(c, Prefs.FRAME_ROWS, rows[i]);
                    preview.update();
                });
        s.keys(getString(R.string.set_frames_icon), new String[] {getString(R.string.set_frames_icon_0),
                getString(R.string.set_frames_icon_1), getString(R.string.set_frames_icon_2)},
                Math.max(0, Math.min(2, Prefs.get(c).getInt(Prefs.FRAME_ICON, 0))), i -> {
                    Prefs.put(c, Prefs.FRAME_ICON, i);
                    preview.update();
                });
        final int[] clear = {0, 25, 50, 75};
        s.keys(getString(R.string.set_frames_clear), new String[] {"0", "25", "50", "75"},
                place(clear, Prefs.get(c).getInt(Prefs.FRAME_CLEAR, 0)), i -> {
                    Prefs.put(c, Prefs.FRAME_CLEAR, clear[i]);
                    preview.update();
                });
        s.into(null);
        s.key(getString(R.string.done), true, false, null);
        s.onClosed(this::build);
        s.show();
    }

    private static int place(int[] values, int value) {
        for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
        return 0;
    }

    /** Puts the small phone in a panel, and what comes next under it, or beside it where the screen is no taller than wide. */
    private static void beside(Sheet s, View preview) {
        if (!s.wide()) {
            s.view(preview, Ui.u(250));
            return;
        }
        Context c = preview.getContext();
        LinearLayout both = new LinearLayout(c);
        both.setOrientation(LinearLayout.HORIZONTAL);
        both.setGravity(Gravity.CENTER_VERTICAL);
        both.addView(preview, new LinearLayout.LayoutParams(Ui.u(200), Ui.u(214)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.u(14), 0, 0, 0);
        both.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        s.view(both, ViewGroup.LayoutParams.WRAP_CONTENT);
        s.into(col);
    }

    /** The colour of the counts: the accent, as long as none is chosen for them. */
    private void chooseCounts() {
        final Context c = this;
        final int[] colours = Berry.counts();
        final String[] names = new String[colours.length + 1];
        names[0] = getString(R.string.set_count_colour_same);
        for (int i = 0; i < colours.length; i++) names[i + 1] = Berry.countName(c, i);
        final int now = Prefs.get(c).getInt(Prefs.COUNT_COLOUR, 0);
        Sheet s = new Sheet(c, getString(R.string.set_count_colour));
        s.choice(null, disc(Look.fill()), names[0], null, now == 0, () -> count(0));
        for (int i = 0; i < colours.length; i++) {
            final int colour = colours[i];
            s.choice(null, disc(colour), names[i + 1], null, now == colour, () -> count(colour));
        }
        s.show();
    }

    private String countName() {
        int now = Prefs.get(this).getInt(Prefs.COUNT_COLOUR, 0);
        int[] colours = Berry.counts();
        for (int i = 0; i < colours.length; i++) if (colours[i] == now) return Berry.countName(this, i);
        return getString(R.string.set_count_colour_same);
    }

    private void count(int colour) {
        if (colour == 0) Prefs.get(this).edit().remove(Prefs.COUNT_COLOUR).apply();
        else Prefs.put(this, Prefs.COUNT_COLOUR, colour);
        Look.readAccent(this);
        build();
    }

    private static Bitmap disc(int colour) {
        int s = Ui.u(48);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(colour);
        new Canvas(b).drawCircle(s / 2f, s / 2f, s * 0.4f, p);
        return b;
    }

    private String privDetails() {
        StringBuilder b = new StringBuilder();
        String[][] caps = {
                {getString(R.string.cap_tasks), Priv.REAL_GET_TASKS},
                {getString(R.string.cap_close), Priv.REMOVE_TASKS},
                {getString(R.string.cap_snapshot), Priv.READ_FRAME_BUFFER},
                {getString(R.string.cap_animation), Priv.REMOTE_ANIMATIONS},
                {getString(R.string.cap_resume), Priv.START_FROM_RECENTS},
        };
        for (String[] cap : caps) {
            if (b.length() > 0) b.append('\n');
            b.append(cap[0]).append(": ").append(yesNo(Priv.has(this, cap[1])));
        }
        return b.toString();
    }

    // ---- Hub ---------------------------------------------------------------------------------

    void hubAccessRow() {
        if (HubService.declared(this)) {
            row(getString(R.string.hub_access), getString(R.string.set_hub_access_sum),
                    yesNo(HubService.granted(this)),
                    () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        } else {
            row(getString(R.string.hub_access), getString(R.string.hub_not_in_build), yesNo(false), null);
        }
    }

    private void buildHub() {
        HubSettings.build(this);
    }

    /** A row for a setting that is one of a few: it shows the present one and asks in a sheet. */
    void pickOne(int title, String key, String glyph, int[] names) {
        pickOne(title, key, glyph, names, null);
    }

    /** @param sums a few words on each of them, or null */
    void pickOne(final int title, final String key, final String glyph, final int[] names, final int[] sums) {
        final int now = Math.max(0, Math.min(names.length - 1, Prefs.get(this).getInt(key, 0)));
        row(getString(title), sums == null ? null : getString(sums[now]), getString(names[now]), () -> {
            Sheet s = new Sheet(this, getString(title));
            for (int i = 0; i < names.length; i++) {
                final int value = i;
                s.choice(glyph, null, getString(names[i]), sums == null ? null : getString(sums[i]), i == now, () -> {
                    Prefs.put(this, key, value);
                    build();
                });
            }
            s.show();
        });
    }

    // ---- what the launcher may see -----------------------------------------------------------

    private void buildAccess() {
        final Context c = this;
        hint(getString(R.string.set_access_hint));
        header(0);
        row(getString(R.string.set_default_home), getString(R.string.set_default_home_sum), yesNo(isDefaultHome()),
                () -> {
                    if (isDefaultHome()) open(new Intent(Settings.ACTION_HOME_SETTINGS));
                    else askForHome();
                });
        hubAccessRow();
        if (!Priv.canListTasks(c)) {
            row(getString(R.string.set_usage_access), getString(R.string.set_usage_access_sum),
                    yesNo(Priv.usageAccess(c)), () -> open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        }
        final boolean contacts = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
        row(getString(R.string.sec_contacts), getString(R.string.set_contacts_sum), yesNo(contacts), () -> {
            if (!contacts) requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, 1);
            else appDetails();
        });
        final boolean call = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        row(getString(R.string.set_direct_call), getString(R.string.set_direct_call_sum), yesNo(call), () -> {
            if (!call) requestPermissions(new String[] {Manifest.permission.CALL_PHONE}, 2);
            else appDetails();
        });
    }

    /** The system's page of this app, where a permission that was given can be taken back. */
    private void appDetails() {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    // ---- about -------------------------------------------------------------------------------

    private void buildAbout() {
        header(0);
        row(getString(R.string.app_name), getString(R.string.about_text), version(), null);
        row(getString(R.string.about_guide), getString(R.string.about_guide_sum), null,
                () -> open(new Intent(this, SetupActivity.class)));
        header(R.string.set_grp_about_more);
        row(getString(R.string.about_source), "github.com/giannoccarol/mora-10-launcher", null,
                () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/giannoccarol/mora-10-launcher"))));
        row(getString(R.string.about_privacy), getString(R.string.about_privacy_sum), null,
                () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl()))));
        row(getString(R.string.about_licences), getString(R.string.about_licences_text), null, null);
    }

    /** The privacy policy on the project's site, in Italian when the phone is. */
    private String privacyUrl() {
        boolean it = "it".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        return "https://giannoccarol.github.io/mora-10-launcher/" + (it ? "it/" : "") + "privacy";
    }
}
