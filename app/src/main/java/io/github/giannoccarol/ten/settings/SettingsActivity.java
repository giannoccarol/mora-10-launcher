/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.ten.settings;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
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

import io.github.giannoccarol.ten.App;
import io.github.giannoccarol.ten.Prefs;
import io.github.giannoccarol.ten.R;
import io.github.giannoccarol.ten.Ui;
import io.github.giannoccarol.ten.apps.AppInfo;
import io.github.giannoccarol.ten.hub.Accounts;
import io.github.giannoccarol.ten.hub.HubService;
import io.github.giannoccarol.ten.hub.HubStore;
import io.github.giannoccarol.ten.priv.Priv;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The launcher's own settings, as one scrolling list of flat rows. */
public final class SettingsActivity extends Activity {
    public static final String EXTRA_SECTION = "section";
    private static final String SECTION_KEYS = "keys";

    private LinearLayout list;
    private String section;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        section = getIntent().getStringExtra(EXTRA_SECTION);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(Ui.BG);
        TextView title = Ui.line(this, 32, Ui.TEXT, Ui.semibold);
        title.setText(SECTION_KEYS.equals(section) ? R.string.set_key_shortcuts : R.string.settings_title);
        title.setBackgroundColor(Ui.PANEL);
        title.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(title, 24, 0, 24, 0);
        column.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(78)));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(column);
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
        int focused = -1;
        for (int i = 0; i < list.getChildCount(); i++) if (list.getChildAt(i).isFocused()) focused = i;
        list.removeAllViews();
        if (SECTION_KEYS.equals(section)) buildKeys();
        else buildMain();
        if (focused >= 0 && focused < list.getChildCount()) list.getChildAt(focused).requestFocus();
    }

    // ---- rows ----------------------------------------------------------------------------

    private void header(int text) {
        TextView t = Ui.line(this, 21, Ui.ACCENT, Ui.semibold);
        t.setText(text);
        t.setBackgroundColor(0xFF000000);
        Ui.pad(t, 24, 12, 24, 10);
        list.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void row(CharSequence title, CharSequence summary, CharSequence value, final Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.selector(Ui.BG, Ui.ACCENT_DARK));
        Ui.pad(row, 24, 16, 24, 16);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.label(this, 27, Ui.TEXT, Ui.regular);
        t.setText(title);
        texts.addView(t);
        if (summary != null && summary.length() > 0) {
            TextView s = Ui.label(this, 21, Ui.TEXT_DIM, Ui.regular);
            s.setText(summary);
            s.setPadding(0, Ui.u(4), 0, 0);
            texts.addView(s);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null) {
            TextView v = Ui.line(this, 24, Ui.ACCENT, Ui.semibold);
            v.setText(value);
            v.setPadding(Ui.u(16), 0, 0, 0);
            v.setMaxWidth(Ui.u(300));
            row.addView(v);
        }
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
        list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        View line = new View(this);
        line.setBackgroundColor(Ui.LINE);
        list.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.u(1))));
    }

    private void toggle(int title, int summary, final String key, final boolean def) {
        final boolean on = Prefs.bool(this, key, def);
        row(getString(title), summary == 0 ? null : getString(summary), getString(on ? R.string.on : R.string.off),
                () -> {
                    Prefs.put(this, key, !on);
                    build();
                });
    }

    private String yesNo(boolean b) {
        return getString(b ? R.string.yes : R.string.no);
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
        header(R.string.set_sec_home);
        final int cols = Prefs.cols(c);
        final int rows = Prefs.rows(c);
        row(getString(R.string.set_grid), getString(R.string.set_grid_sum), cols + " × " + rows, () -> {
            final int[][] sizes = {{4, 3}, {4, 4}, {5, 4}, {4, 5}, {5, 5}, {3, 3}};
            String[] names = new String[sizes.length];
            for (int i = 0; i < sizes.length; i++) names[i] = sizes[i][0] + " × " + sizes[i][1];
            new AlertDialog.Builder(c).setTitle(R.string.set_grid).setItems(names, (d, which) -> {
                Prefs.put(c, Prefs.COLS, sizes[which][0]);
                Prefs.put(c, Prefs.ROWS, sizes[which][1]);
                build();
            }).show();
        });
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
        final Set<String> hidden = Prefs.get(c).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>());
        row(getString(R.string.set_hidden_apps), getString(R.string.set_hidden_apps_sum),
                String.valueOf(hidden.size()), this::chooseHiddenApps);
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
        row(getString(R.string.hub_access), getString(R.string.set_hub_access_sum), yesNo(HubService.granted(c)),
                () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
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
        row(getString(R.string.about_source), "github.com/giannoccarol/ten-launcher", null,
                () -> open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/giannoccarol/ten-launcher"))));
        row(getString(R.string.about_licences), getString(R.string.about_licences_text), null, null);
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
        final Context c = this;
        final ArrayList<String> values = new ArrayList<>();
        final ArrayList<String> names = new ArrayList<>();
        values.add(null);
        names.add(getString(R.string.shortcut_none));
        values.add("app");
        names.add(getString(R.string.shortcut_app));
        values.add("tel");
        names.add(getString(R.string.shortcut_dial));
        for (String a : Shortcuts.ACTIONS) {
            values.add(a);
            names.add(Shortcuts.describe(c, a));
        }
        new AlertDialog.Builder(c).setTitle(String.valueOf(Character.toUpperCase(letter)))
                .setItems(names.toArray(new String[0]), (d, which) -> {
                    String v = values.get(which);
                    if ("app".equals(v)) {
                        final List<AppInfo> all = App.get().apps().all();
                        String[] labels = new String[all.size()];
                        for (int i = 0; i < all.size(); i++) labels[i] = all.get(i).label;
                        new AlertDialog.Builder(c).setTitle(R.string.shortcut_app).setItems(labels, (d2, w2) -> {
                            Shortcuts.set(c, letter, "app:" + all.get(w2).key);
                            build();
                        }).show();
                    } else if ("tel".equals(v)) {
                        final EditText input = new EditText(c);
                        input.setInputType(InputType.TYPE_CLASS_PHONE);
                        new AlertDialog.Builder(c).setTitle(R.string.shortcut_dial).setView(input)
                                .setPositiveButton(android.R.string.ok, (d2, w2) -> {
                                    String number = input.getText().toString().trim();
                                    if (!number.isEmpty()) Shortcuts.set(c, letter, "tel:" + number);
                                    build();
                                }).setNegativeButton(android.R.string.cancel, null).show();
                    } else {
                        Shortcuts.set(c, letter, v);
                        build();
                    }
                }).show();
    }
}
