/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.appwidget.AppWidgetProviderInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.AppModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Choosing a widget to put on the page: the launcher's own first, then those the installed apps offer, app by app. */
public final class WidgetPicker {
    private WidgetPicker() {}

    public static void show(final HomeActivity home, final WidgetsPage page, final WidgetHost host) {
        Sheet s = new Sheet(home, home.getString(R.string.widget_add));
        s.section("Mora 10");
        for (final String kind : MoraWidget.KINDS) {
            s.choice(glyph(kind), null, home.getString(MoraWidget.name(kind)), home.getString(MoraWidget.about(kind)), false,
                    () -> page.add(kind));
        }
        final PackageManager pm = home.getPackageManager();
        List<AppWidgetProviderInfo> all = new ArrayList<>(host.providers());
        Collections.sort(all, (a, b) -> appName(a).compareToIgnoreCase(appName(b)));
        String last = null;
        for (final AppWidgetProviderInfo info : all) {
            String app = appName(info);
            if (!app.equals(last)) {
                s.section(app);
                last = app;
            }
            Bitmap icon = null;
            try {
                Drawable preview = info.loadPreviewImage(home, 0);
                if (preview == null) preview = info.loadIcon(home, 0);
                if (preview != null) icon = AppModel.render(preview, AppModel.iconSize());
            } catch (RuntimeException ignored) {
                // The app's icon stands in.
            }
            if (icon == null) {
                AppInfo a = App.get().apps().forPackage(info.provider.getPackageName());
                icon = a == null ? null : a.icon;
            }
            String label;
            try {
                label = info.loadLabel(pm);
            } catch (RuntimeException e) {
                label = app;
            }
            s.choice(icon == null ? Glyph.FRAMES : null, icon, label, null, false,
                    () -> host.add(info, page::addAndroid));
        }
        s.show();
    }

    private static String appName(AppWidgetProviderInfo info) {
        AppInfo a = App.get().apps().forPackage(info.provider.getPackageName());
        return a == null ? info.provider.getPackageName() : a.label;
    }

    private static String glyph(String kind) {
        switch (kind) {
            case MoraWidget.HUB:
                return Glyph.HUB;
            case MoraWidget.AGENDA:
                return Glyph.CALENDAR;
            case MoraWidget.MUSIC:
                return Glyph.SEND;
            case MoraWidget.PEOPLE:
                return Glyph.PERSON;
            case MoraWidget.ACTIONS:
                return Glyph.FRAMES;
            case MoraWidget.SEARCH:
                return Glyph.SEARCH;
            case MoraWidget.DEVICE:
                return Glyph.INFO;
            case MoraWidget.NOTE:
                return Glyph.NOTE;
            case MoraWidget.COUNTDOWN:
                return Glyph.CALENDAR;
            case MoraWidget.STOPWATCH:
                return Glyph.CLOCK;
            default:
                return Glyph.CLOCK;
        }
    }
}
