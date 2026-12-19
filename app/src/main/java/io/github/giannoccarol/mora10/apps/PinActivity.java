/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.app.Activity;
import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.widget.Toast;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;

/**
 * An app asks to have one of its shortcuts on the home: "Add to Home screen" in a browser, a web
 * app of Hermit. Android brings the request to the home app, which must have this screen to be
 * asked at all. It shows what would be added and from where, and adds it when told to.
 *
 * Saying yes is all there is to do: the system then counts the shortcut among the ones this home
 * has pinned, and {@link AppModel} finds it there and gives it a place after the apps.
 */
public final class PinActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.init(this);
        final LauncherApps la = (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        LauncherApps.PinItemRequest asked = null;
        try {
            asked = la == null ? null : la.getPinItemRequest(getIntent());
        } catch (RuntimeException e) {
            // Not a request the system made.
        }
        final LauncherApps.PinItemRequest request = asked;
        // A widget is asked for the same way; the page of widgets has its own way of adding them.
        if (request == null || !request.isValid()
                || request.getRequestType() != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT
                || request.getShortcutInfo() == null) {
            finish();
            return;
        }
        final ShortcutInfo info = request.getShortcutInfo();
        CharSequence name = info.getShortLabel();
        if (name == null || name.length() == 0) name = info.getLongLabel();
        if (name == null) name = "";
        Bitmap icon = null;
        try {
            Drawable d = la.getShortcutIconDrawable(info, DisplayMetrics.DENSITY_XXHIGH);
            if (d != null) icon = AppModel.render(d, AppModel.iconSize());
        } catch (RuntimeException e) {
            // Shown without a picture.
        }
        CharSequence from = null;
        try {
            PackageManager pm = getPackageManager();
            from = pm.getApplicationLabel(pm.getApplicationInfo(info.getPackage(), 0));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            // Shown without where it comes from.
        }
        final Runnable add = () -> {
            boolean done = false;
            try {
                done = request.isValid() && request.accept();
            } catch (RuntimeException e) {
                // The app went away meanwhile.
            }
            if (done) App.get().apps().reload();
            Toast.makeText(this, done ? R.string.pin_added : R.string.app_not_found, Toast.LENGTH_SHORT).show();
        };
        Sheet s = new Sheet(this, getString(R.string.pin_title));
        s.choice(null, icon, name, from == null ? null : getString(R.string.pin_from, from), false, add);
        s.key(getString(android.R.string.cancel), false, false, null);
        s.key(getString(R.string.pin_add), true, false, add);
        s.onClosed(this::finish);
        s.show();
    }
}
