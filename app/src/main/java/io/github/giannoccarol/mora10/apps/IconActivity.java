/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.widget.LinearLayout;
import android.widget.Toast;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;

import java.io.IOException;
import java.util.List;

/**
 * Another icon for one app: like all the others, the app's own, two tones, one out of a pack
 * ({@link PackActivity}), or a picture of the user's. It is asked for from the menu of the icon and
 * from the settings; what is chosen is kept by {@link IconPicks}.
 */
public final class IconActivity extends Activity {
    static final String EXTRA_KEY = "app";
    static final String EXTRA_PACK = "pack";
    private static final int REQ_PICTURE = 1;

    private AppInfo app;
    private Sheet sheet;
    /** The system's picker is over this screen, or on its way: it stays, to hear from it. */
    private boolean asking;

    public static Intent of(Context c, AppInfo app) {
        return new Intent(c, IconActivity.class).putExtra(EXTRA_KEY, app.key);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.init(this);
        app = App.get().apps().get(getIntent().getStringExtra(EXTRA_KEY));
        asking = state != null && state.getBoolean("asking");
        // Started again by the system, before the apps were read again: nothing to ask about.
        if (app == null) {
            finish();
            return;
        }
        if (!asking) show();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("asking", asking);
    }

    @Override
    protected void onDestroy() {
        // Turned on its side: the new screen asks again.
        if (sheet != null) sheet.onClosed(null).dismiss();
        super.onDestroy();
    }

    private void show() {
        final String now = IconPicks.get(this, app.key);
        sheet = new Sheet(this, getString(R.string.icon_title, app.label));
        final LinearLayout plain = sheet.column();
        sheet.section(getString(R.string.set_icon_packs));
        final LinearLayout packs = sheet.column();
        fill(plain, now, null);
        sheet.into(packs).note(getString(R.string.set_icon_packs_looking)).into(null);
        sheet.onClosed(() -> {
            if (!asking) finish();
        });
        sheet.show();
        // Drawing them, and looking into every app for packs: not on this thread.
        final List<AppInfo> all = App.get().apps().all();
        new Thread(() -> {
            final Bitmap[] drawn = drawn();
            final List<IconStyle.Pack> found = IconStyle.packs(getApplicationContext(), all);
            final Bitmap[] theirs = new Bitmap[found.size()];
            final int size = AppModel.iconSize();
            for (int i = 0; i < theirs.length; i++) {
                IconStyle s = IconStyle.of(getApplicationContext(), found.get(i).pkg);
                String name = app.shortcut == null ? s.nameFor(app.component) : null;
                theirs[i] = name == null ? null : s.named(name, size);
            }
            App.MAIN.post(() -> {
                if (sheet == null || !sheet.isShowing()) return;
                fill(plain, now, drawn);
                packs.removeAllViews();
                sheet.into(packs);
                if (found.isEmpty()) sheet.note(getString(R.string.set_icon_packs_none));
                for (int i = 0; i < theirs.length; i++) {
                    final IconStyle.Pack p = found.get(i);
                    sheet.choice(null, theirs[i] != null ? theirs[i] : p.app.icon, p.app.label,
                            getString(theirs[i] != null ? R.string.icon_pack_has : R.string.icon_pack_without),
                            p.pkg.equals(IconPicks.packOf(now)), () -> openPack(p));
                }
                sheet.into(null);
                Motion.rise(packs);
            });
        }, "icon choices").start();
    }

    /** @param drawn the app's icon like all the others, its own and in two tones; null while they are being drawn */
    private void fill(LinearLayout into, String now, Bitmap[] drawn) {
        into.removeAllViews();
        sheet.into(into);
        sheet.choice(Glyph.HOME, drawn == null ? null : drawn[0], getString(R.string.icon_as_others),
                getString(R.string.icon_as_others_sum), now == null, () -> choose(null));
        sheet.choice(Glyph.HOME, drawn == null ? null : drawn[1], getString(R.string.icon_own), null,
                IconPicks.OWN.equals(now), () -> choose(IconPicks.OWN));
        if (app.shortcut == null) {
            sheet.choice(Glyph.IMAGE, drawn == null ? null : drawn[2], getString(R.string.set_icon_style_tones), null,
                    IconPicks.TONES.equals(now), () -> choose(IconPicks.TONES));
        }
        sheet.choice(Glyph.IMAGE, IconPicks.isPicture(now) ? app.icon : null, getString(R.string.icon_picture),
                getString(R.string.icon_picture_sum), IconPicks.isPicture(now), this::askPicture);
        sheet.into(null);
    }

    /** Off the main thread. */
    private Bitmap[] drawn() {
        Bitmap[] out = new Bitmap[3];
        if (app.shortcut != null) return out;
        try {
            LauncherActivityInfo info = App.get().apps().launcherApps()
                    .resolveActivity(new Intent(Intent.ACTION_MAIN).setComponent(app.component), app.user);
            if (info == null) return out;
            int size = AppModel.iconSize();
            ComponentName cn = app.component;
            Drawable d = info.getIcon(DisplayMetrics.DENSITY_XXHIGH);
            out[1] = AppModel.render(d, size);
            out[0] = IconStyle.now(getApplicationContext()).of(cn, d, out[1], size);
            out[2] = IconStyle.of(getApplicationContext(), IconStyle.TONES).of(cn, d, out[1], size);
        } catch (RuntimeException e) {
            // The entries keep their line icons.
        }
        return out;
    }

    private void choose(String pick) {
        IconPicks.set(this, app.key, pick);
        App.get().apps().reload();
    }

    private void openPack(IconStyle.Pack p) {
        startActivity(new Intent(this, PackActivity.class).putExtra(EXTRA_KEY, app.key).putExtra(EXTRA_PACK, p.pkg));
        overridePendingTransition(R.anim.page_open_enter, R.anim.stay);
    }

    private void askPicture() {
        asking = true;
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE), REQ_PICTURE);
        } catch (RuntimeException e) {
            // A phone without the system's file picker.
            asking = false;
            Toast.makeText(this, R.string.app_not_found, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICTURE) return;
        asking = false;
        final Uri from = resultCode == RESULT_OK && data != null ? data.getData() : null;
        if (from == null || app == null) {
            finish();
            return;
        }
        final Context c = getApplicationContext();
        final String key = app.key;
        // The right to read it lasts as long as this screen: it is closed when the copy is made.
        new Thread(() -> {
            String pick = null;
            try {
                pick = IconPicks.keep(c, from);
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                // Said below.
            }
            final String kept = pick;
            App.MAIN.post(() -> {
                if (kept != null) {
                    IconPicks.set(c, key, kept);
                    App.get().apps().reload();
                } else {
                    Toast.makeText(c, R.string.icon_picture_bad, Toast.LENGTH_SHORT).show();
                }
                finish();
            });
        }, "icon picture").start();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }
}
