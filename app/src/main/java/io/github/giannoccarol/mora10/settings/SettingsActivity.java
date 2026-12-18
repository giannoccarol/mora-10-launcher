/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Bars;
import io.github.giannoccarol.mora10.Dock;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.Wallpapers;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.hub.Accounts;
import io.github.giannoccarol.mora10.hub.HubService;
import io.github.giannoccarol.mora10.hub.HubStore;
import io.github.giannoccarol.mora10.priv.Priv;
import io.github.giannoccarol.mora10.setup.SetupActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The launcher's own settings, as one scrolling list of flat rows. */
public final class SettingsActivity extends Activity {
    public static final String EXTRA_SECTION = "section";
    private static final String SECTION_KEYS = "keys";
    private static final int REQ_HOME = 3;

    private LinearLayout list;
    private String section;

    private Look look;
    private LinearLayout group;
    private final ArrayList<View> rows = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        section = getIntent().getStringExtra(EXTRA_SECTION);
        setUp();
    }

    /** Builds the screen's frame in the current look (light or dark). */
    private void setUp() {
        look = Look.get(this);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(look.base);
        TextView title = Ui.line(this, 44, look.text, Ui.light);
        title.setText(SECTION_KEYS.equals(section) ? R.string.set_key_shortcuts : R.string.settings_title);
        title.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(title, 28, 6, 24, 0);
        column.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(96)));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, Ui.u(20));
        scroll.addView(list);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(Bars.wrap(this, column));
        Bars.set(this, look.base, !look.dark);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        build();
    }

    private void build() {
        Look now = Look.get(this);
        if (now.dark != look.dark || now.black != look.black) setUp();
        int focused = -1;
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).isFocused()) focused = i;
        list.removeAllViews();
        rows.clear();
        group = null;
        if (SECTION_KEYS.equals(section)) {
            header(0);
            buildKeys();
        } else {
            buildMain();
        }
        if (focused >= 0 && focused < rows.size()) rows.get(focused).requestFocus();
    }

    // ---- rows ----------------------------------------------------------------------------

    /** Starts a block of settings: a quiet name, then one soft-cornered surface for its rows. */
    private void header(int text) {
        if (text != 0) {
            TextView t = Ui.line(this, 23, look.textDim, Ui.regular);
            t.setText(text);
            Ui.pad(t, 28, 22, 24, 12);
            list.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(look.keycap(look.surface, 24));
        group.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.u(14), 0, Ui.u(14), 0);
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
        row.setBackground(Ui.selector(0x00000000, look.tonal));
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

    private void row(CharSequence title, CharSequence summary, CharSequence value, final Runnable onClick) {
        LinearLayout row = rowView(title, summary, onClick);
        if (value != null && value.length() > 0) {
            TextView v = Ui.line(this, 23, look.tonalText, Ui.semibold);
            v.setText(value);
            v.setBackground(look.keycap(look.tonal, 30));
            Ui.pad(v, 16, 6, 16, 7);
            v.setMaxWidth(Ui.u(270));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Ui.u(14);
            row.addView(v, lp);
        }
    }

    private void toggle(int title, int summary, final String key, final boolean def) {
        final boolean on = Prefs.bool(this, key, def);
        LinearLayout row = rowView(getString(title), summary == 0 ? null : getString(summary), () -> {
            Prefs.put(this, key, !on);
            build();
        });
        row.setContentDescription(getString(title) + ", " + getString(on ? R.string.on : R.string.off));
        // A switch: the track takes the accent when on.
        final float w = Ui.uf(62);
        final float h = Ui.uf(36);
        View sw = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(android.graphics.Canvas c) {
                paint.setColor(on ? look.accentFill : look.key);
                c.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, paint);
                paint.setColor(on ? look.onAccent : look.textFaint);
                float r = h / 2f - Ui.uf(6);
                c.drawCircle(on ? w - h / 2f : h / 2f, h / 2f, r, paint);
            }
        };
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(w), Math.round(h));
        lp.leftMargin = Ui.u(14);
        row.addView(sw, lp);
    }

    private String yesNo(boolean b) {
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
        // Refused, or the system never asked: the list of home apps still lets the user choose.
        if (requestCode == REQ_HOME && !isDefaultHome()) open(new Intent(Settings.ACTION_HOME_SETTINGS));
        build();
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            // The system has no screen for this setting.
        }
    }

    // ---- main list -----------------------------------------------------------------------

    private void buildMain() {
        final Context c = this;
        if (!isDefaultHome()) {
            // Installed from the store and opened from the app list: the one thing still to do.
            header(R.string.set_sec_start);
            row(getString(R.string.set_make_home), getString(R.string.set_make_home_sum), null, this::askForHome);
        }
        header(R.string.set_sec_home);
        final int cols = Prefs.cols(c);
        final int rows = Prefs.rows(c);
        row(getString(R.string.set_grid_cols), getString(R.string.set_grid_sum), String.valueOf(cols),
                () -> chooseNumber(R.string.set_grid_cols, 3, 7, Prefs.COLS, false));
        boolean autoRows = Prefs.get(c).getInt(Prefs.ROWS, 0) <= 0;
        row(getString(R.string.set_grid_rows), getString(R.string.set_grid_sum),
                autoRows ? getString(R.string.set_auto, rows) : String.valueOf(rows),
                () -> chooseNumber(R.string.set_grid_rows, 2, 7, Prefs.ROWS, true));
        final int percent = Prefs.iconPercent(c);
        row(getString(R.string.set_icon_size), getString(R.string.set_icon_size_sum), percent + " %", () -> {
            String[] names = new String[Prefs.ICON_SIZES.length];
            for (int i = 0; i < names.length; i++) names[i] = Prefs.ICON_SIZES[i] + " %";
            new AlertDialog.Builder(c).setTitle(R.string.set_icon_size).setItems(names, (d, which) -> {
                Prefs.put(c, Prefs.ICON_SIZE, Prefs.ICON_SIZES[which]);
                build();
            }).show();
        });
        toggle(R.string.set_icon_labels, R.string.set_icon_labels_sum, Prefs.ICON_LABELS, true);
        row(getString(R.string.set_dock_left), getString(R.string.set_dock_sum),
                Shortcuts.describe(c, Dock.action(c, Dock.LEFT)), () -> chooseDock(Dock.LEFT));
        row(getString(R.string.set_dock_right), getString(R.string.set_dock_sum),
                Shortcuts.describe(c, Dock.action(c, Dock.RIGHT)), () -> chooseDock(Dock.RIGHT));
        toggle(R.string.set_dim, R.string.set_dim_sum, Prefs.WALL_DIM, true);
        toggle(R.string.set_badges, R.string.set_badges_sum, Prefs.SHOW_BADGES, true);
        final boolean qs = Prefs.bool(c, Prefs.SWIPE_DOWN_PANEL, false);
        row(getString(R.string.set_swipe_down), null,
                getString(qs ? R.string.set_swipe_quick : R.string.set_swipe_notifications), () -> {
                    Prefs.put(c, Prefs.SWIPE_DOWN_PANEL, !qs);
                    build();
                });
        row(getString(R.string.set_wallpaper), null, null,
                () -> open(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), null)));
        row(getString(R.string.set_wallpaper_own), getString(R.string.set_wallpaper_own_sum), null,
                () -> Wallpapers.apply(c));
        final Set<String> hidden = Prefs.get(c).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>());
        row(getString(R.string.set_hidden_apps), getString(R.string.set_hidden_apps_sum),
                String.valueOf(hidden.size()), this::chooseHiddenApps);
        toggle(R.string.set_search_hidden, R.string.set_search_hidden_sum, Prefs.SEARCH_HIDDEN, true);
        row(getString(R.string.set_default_home), getString(R.string.set_default_home_sum), null,
                () -> open(new Intent(Settings.ACTION_HOME_SETTINGS)));

        header(R.string.set_sec_keyboard);
        final boolean type = Prefs.bool(c, Prefs.TYPE_TO_SEARCH, true);
        row(getString(R.string.set_typing), getString(R.string.set_typing_sum),
                getString(type ? R.string.dock_search : R.string.set_typing_shortcuts), () -> {
                    Prefs.put(c, Prefs.TYPE_TO_SEARCH, !type);
                    build();
                });
        row(getString(R.string.set_key_shortcuts), getString(R.string.set_key_shortcuts_sum), null,
                () -> startActivity(new Intent(c, SettingsActivity.class).putExtra(EXTRA_SECTION, SECTION_KEYS)));

        header(R.string.frames_title);
        toggle(R.string.set_launch_frames, R.string.set_launch_frames_sum, Prefs.LAUNCH_VIA_FRAMES, true);
        boolean privileged = Priv.canListTasks(c);
        boolean usage = Priv.usageAccess(c);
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

        header(R.string.hub_title);
        if (HubService.declared(c)) {
            row(getString(R.string.hub_access), getString(R.string.set_hub_access_sum), yesNo(HubService.granted(c)),
                    () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        } else {
            row(getString(R.string.hub_access), getString(R.string.hub_not_in_build), yesNo(false), null);
        }
        final int hubTheme = Prefs.get(c).getInt(Prefs.HUB_THEME, 0);
        final int[] themeNames = {R.string.set_theme_system, R.string.set_theme_light, R.string.set_theme_dark};
        row(getString(R.string.set_hub_theme), getString(R.string.set_hub_theme_sum), getString(themeNames[hubTheme]),
                () -> {
                    Prefs.put(c, Prefs.HUB_THEME, (hubTheme + 1) % 3);
                    build();
                });
        toggle(R.string.set_hub_silent, R.string.set_hub_silent_sum, Prefs.HUB_SILENT, false);
        toggle(R.string.set_hub_mark, R.string.set_hub_mark_sum, Prefs.HUB_MARK_READ, true);
        final int days = Prefs.get(c).getInt(Prefs.HUB_KEEP_DAYS, 30);
        row(getString(R.string.set_hub_keep), null, getString(R.string.set_hub_days, days), () -> {
            int next = days == 7 ? 30 : days == 30 ? 90 : 7;
            Prefs.put(c, Prefs.HUB_KEEP_DAYS, next);
            build();
        });
        final HubStore store = App.get().hub();
        row(getString(R.string.set_hub_hidden), getString(R.string.set_hub_hidden_sum),
                String.valueOf(store.hiddenPackages().size()), this::chooseHubHidden);
        row(getString(R.string.set_hub_clear), getString(R.string.set_hub_clear_sum), null,
                () -> new AlertDialog.Builder(c).setMessage(R.string.set_hub_clear_confirm)
                        .setPositiveButton(R.string.delete, (d, w) -> store.deleteAll(store.items()))
                        .setNegativeButton(android.R.string.cancel, null).show());

        header(R.string.set_sec_permissions);
        final boolean contacts = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
        row(getString(R.string.sec_contacts), getString(R.string.set_contacts_sum), yesNo(contacts), () -> {
            if (!contacts) requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, 1);
        });
        final boolean call = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        row(getString(R.string.set_direct_call), getString(R.string.set_direct_call_sum), yesNo(call), () -> {
            if (!call) requestPermissions(new String[] {Manifest.permission.CALL_PHONE}, 2);
        });

        header(R.string.set_sec_about);
        String version = "";
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            version = pi.versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
            // Cannot happen for the running package.
        }
        row(getString(R.string.app_name), getString(R.string.about_text), version, null);
        row(getString(R.string.about_source), "github.com/giannoccarol/mora-10-launcher", null,
                () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/giannoccarol/mora-10-launcher"))));
        row(getString(R.string.about_guide), getString(R.string.about_guide_sum), null,
                () -> open(new Intent(this, SetupActivity.class)));
        row(getString(R.string.about_privacy), getString(R.string.about_privacy_sum), null,
                () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl()))));
        row(getString(R.string.about_licences), getString(R.string.about_licences_text), null, null);
    }

    /** The privacy policy on the project's site, in Italian when the phone is. */
    private String privacyUrl() {
        boolean it = "it".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        return "https://giannoccarol.github.io/mora-10-launcher/" + (it ? "it/" : "") + "privacy";
    }

    private void chooseNumber(int title, final int min, int max, final String key, final boolean auto) {
        final int first = auto ? 1 : 0;
        String[] names = new String[max - min + 1 + first];
        if (auto) names[0] = getString(R.string.set_auto, Prefs.autoRows());
        for (int i = first; i < names.length; i++) names[i] = String.valueOf(min + i - first);
        new AlertDialog.Builder(this).setTitle(title).setItems(names, (d, which) -> {
            // Zero means "fit the screen".
            Prefs.put(this, key, auto && which == 0 ? 0 : min + which - first);
            build();
        }).show();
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

    private void chooseHiddenApps() {
        final List<AppInfo> all = App.get().apps().all();
        final HashSet<String> hidden = new HashSet<>(Prefs.get(this).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>()));
        String[] names = new String[all.size()];
        boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            names[i] = all.get(i).label;
            checked[i] = hidden.contains(all.get(i).key);
        }
        new AlertDialog.Builder(this).setTitle(R.string.set_hidden_apps)
                .setMultiChoiceItems(names, checked, (d, which, isChecked) -> {
                    if (isChecked) hidden.add(all.get(which).key);
                    else hidden.remove(all.get(which).key);
                }).setPositiveButton(android.R.string.ok, (d, w) -> {
                    Prefs.get(this).edit().putStringSet(Prefs.HIDDEN_APPS, hidden).apply();
                    App.get().apps().reload();
                    build();
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void chooseHubHidden() {
        final HubStore store = App.get().hub();
        final ArrayList<String> pkgs = new ArrayList<>(store.hiddenPackages());
        if (pkgs.isEmpty()) {
            new AlertDialog.Builder(this).setMessage(R.string.set_hub_hidden_none)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        String[] names = new String[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) names[i] = Accounts.label(this, pkgs.get(i));
        new AlertDialog.Builder(this).setTitle(R.string.set_hub_hidden_show).setItems(names, (d, which) -> {
            store.setHidden(pkgs.get(which), false);
            build();
        }).show();
    }

    // ---- key shortcuts -------------------------------------------------------------------

    private void buildKeys() {
        for (char ch = 'a'; ch <= 'z'; ch++) {
            final char letter = ch;
            String action = Shortcuts.forKey(this, letter);
            row(String.valueOf(Character.toUpperCase(letter)), null, Shortcuts.describe(this, action),
                    () -> chooseShortcut(letter));
        }
    }

    private void chooseShortcut(final char letter) {
        Shortcuts.choose(this, String.valueOf(Character.toUpperCase(letter)), true, action -> {
            Shortcuts.set(this, letter, action);
            build();
        });
    }

    private void chooseDock(final int which) {
        Shortcuts.choose(this, getString(which == Dock.LEFT ? R.string.set_dock_left : R.string.set_dock_right), false,
                action -> {
                    Prefs.put(this, which == Dock.LEFT ? Dock.PREF_LEFT : Dock.PREF_RIGHT, action);
                    build();
                });
    }
}
