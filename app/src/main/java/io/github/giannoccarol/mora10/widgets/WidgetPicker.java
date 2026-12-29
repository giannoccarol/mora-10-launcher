/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.appwidget.AppWidgetProviderInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.widget.LinearLayout;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.AppModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Choosing a widget to put on the page: the launcher's own first, then those the installed apps offer, app by app. */
public final class WidgetPicker {
    private WidgetPicker() {}

    /** One widget of an app, on its way from the thread that asks about it to the panel. */
    private static final class Offer {
        final AppWidgetProviderInfo info;
        final AppInfo app;
        final String appName;
        String label;
        /** Its entry in the panel, for the main thread alone. */
        Consumer<Bitmap> row;

        Offer(AppWidgetProviderInfo info) {
            this.info = info;
            app = App.get().apps().forPackage(info.provider.getPackageName());
            appName = app == null ? info.provider.getPackageName() : app.label;
        }
    }

    /** Entries put in the panel at a time: few enough not to hold up its way in. */
    private static final int BATCH = 10;

    /**
     * The panel comes up at once, with the launcher's own widgets. What the apps offer takes seconds
     * on a phone full of them (each app's files are opened, and every preview is a picture to read):
     * another thread does it, and the entries come in as they are known, with their app's icon until
     * the preview is drawn.
     */
    public static Sheet show(final HomeActivity home, final WidgetsPage page, final WidgetHost host) {
        final Sheet s = new Sheet(home, home.getString(R.string.widget_add));
        s.section("Mora 10");
        for (final String kind : MoraWidget.KINDS) {
            s.choice(glyph(kind), null, home.getString(MoraWidget.name(kind)), home.getString(MoraWidget.about(kind)), false,
                    () -> page.add(kind));
        }
        final LinearLayout column = s.column();
        // As tall from the start as it will be, so that the panel does not grow under the finger.
        column.setMinimumHeight(Ui.screenH);
        final AtomicBoolean gone = new AtomicBoolean();
        s.onClosed(() -> gone.set(true));
        s.show();
        new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT + Process.THREAD_PRIORITY_LESS_FAVORABLE);
            List<Offer> all = new ArrayList<>();
            for (AppWidgetProviderInfo info : host.providers()) all.add(new Offer(info));
            Collections.sort(all, (a, b) -> a.appName.compareToIgnoreCase(b.appName));
            PackageManager pm = home.getPackageManager();
            for (int i = 0; i < all.size() && !gone.get(); i++) {
                Offer o = all.get(i);
                try {
                    o.label = o.info.loadLabel(pm);
                } catch (RuntimeException e) {
                    o.label = o.appName;
                }
                if ((i + 1) % BATCH != 0 && i + 1 < all.size()) continue;
                final List<Offer> some = all.subList(i - i % BATCH, i + 1);
                final String before = i - i % BATCH == 0 ? null : all.get(i - i % BATCH - 1).appName;
                App.MAIN.post(() -> {
                    if (!gone.get()) add(s, column, some, before, page, host);
                });
            }
            App.MAIN.post(() -> column.setMinimumHeight(0));
            for (final Offer o : all) {
                if (gone.get()) return;
                final Bitmap b = preview(home, o.info);
                if (b == null) continue;
                App.MAIN.post(() -> {
                    if (!gone.get()) o.row.accept(b);
                });
            }
        }, "widget choices").start();
        return s;
    }

    /** @param before the app the entry above these belongs to, or null */
    private static void add(Sheet s, LinearLayout column, List<Offer> some, String before, WidgetsPage page,
            WidgetHost host) {
        s.into(column);
        for (final Offer o : some) {
            if (!o.appName.equals(before)) s.section(o.appName);
            before = o.appName;
            Bitmap icon = o.app == null ? null : o.app.icon;
            s.choice(Glyph.FRAMES, icon, o.label, null, false, () -> host.add(o.info, page::addAndroid));
            o.row = s.picture();
        }
        s.into(null);
    }

    /** What the widget looks like, or its icon; null when it has neither. Off the main thread. */
    private static Bitmap preview(HomeActivity home, AppWidgetProviderInfo info) {
        try {
            Drawable d = info.loadPreviewImage(home, 0);
            if (d == null) d = info.loadIcon(home, 0);
            return d == null ? null : AppModel.render(d, AppModel.iconSize());
        } catch (RuntimeException e) {
            // The app's icon stands in.
            return null;
        }
    }

    private static String glyph(String kind) {
        switch (kind) {
            case MoraWidget.AGENDA:
                return Glyph.CALENDAR;
            case MoraWidget.DAY:
                return Glyph.BERRY;
            case MoraWidget.TODO:
                return Glyph.SELECT;
            case MoraWidget.MUSIC:
                return Glyph.MUSIC;
            case MoraWidget.PEOPLE:
                return Glyph.PERSON;
            case MoraWidget.ACTIONS:
                return Glyph.FRAMES;
            case MoraWidget.SEARCH:
                return Glyph.SEARCH;
            case MoraWidget.DEVICE:
                return Glyph.BOLT;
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
