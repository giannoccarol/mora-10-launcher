/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;

import java.util.ArrayList;
import java.util.List;

/**
 * The launcher as a place where other apps' widgets live. Android asks the user once whether the
 * launcher may hold widgets (a ROM that ships it can grant that beforehand), and some widgets ask
 * to be set up before they show: both happen in screens of the system's, and come back through
 * {@link #onActivityResult}.
 */
public final class WidgetHost {
    public static final int REQ_BIND = 71;
    public static final int REQ_CONFIGURE = 72;
    private static final int HOST_ID = 0x4D31;

    public interface Added {
        /** The widget is bound, and set up if it wanted to be. */
        void onAdded(int id, AppWidgetProviderInfo info);
    }

    private final Activity activity;
    private final AppWidgetHost host;
    private final AppWidgetManager manager;
    private boolean listening;
    private int pendingId = -1;
    private AppWidgetProviderInfo pendingInfo;
    private Added pending;

    public WidgetHost(Activity activity) {
        this.activity = activity;
        Context app = activity.getApplicationContext();
        host = new AppWidgetHost(app, HOST_ID);
        manager = AppWidgetManager.getInstance(app);
    }

    /** Widgets are kept up to date only while the launcher is in sight. */
    public void start() {
        if (listening) return;
        try {
            host.startListening();
            listening = true;
        } catch (RuntimeException ignored) {
            // The system's widget service is not there (a build without it): the page keeps the launcher's own.
        }
    }

    public void stop() {
        if (!listening) return;
        try {
            host.stopListening();
        } catch (RuntimeException ignored) {
            // Already let go.
        }
        listening = false;
    }

    /** Every widget the installed apps offer. */
    public List<AppWidgetProviderInfo> providers() {
        try {
            List<AppWidgetProviderInfo> all = manager.getInstalledProvidersForProfile(Process.myUserHandle());
            return all == null ? new ArrayList<>() : all;
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    public AppWidgetProviderInfo info(int id) {
        try {
            return manager.getAppWidgetInfo(id);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Takes a widget on: binds it (asking the user if the system wants that), then lets it be set up. */
    public void add(AppWidgetProviderInfo info, Added done) {
        int id;
        try {
            id = host.allocateAppWidgetId();
        } catch (RuntimeException e) {
            return;
        }
        pendingId = id;
        pendingInfo = info;
        pending = done;
        boolean bound = false;
        try {
            bound = manager.bindAppWidgetIdIfAllowed(id, info.getProfile(), info.provider, null);
        } catch (RuntimeException ignored) {
            // Asked the long way round, below.
        }
        if (bound) {
            configure();
            return;
        }
        try {
            activity.startActivityForResult(new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.getProfile()), REQ_BIND);
        } catch (RuntimeException e) {
            drop();
        }
    }

    private void configure() {
        if (pendingInfo != null && pendingInfo.configure != null) {
            try {
                host.startAppWidgetConfigureActivityForResult(activity, pendingId, 0, REQ_CONFIGURE, null);
                return;
            } catch (RuntimeException ignored) {
                // A set-up screen that cannot be opened from here: the widget goes on as it is.
            }
        }
        finish();
    }

    private void finish() {
        Added done = pending;
        int id = pendingId;
        AppWidgetProviderInfo info = pendingInfo;
        pending = null;
        pendingId = -1;
        pendingInfo = null;
        if (done != null && id >= 0) done.onAdded(id, info);
    }

    private void drop() {
        if (pendingId >= 0) remove(pendingId);
        pending = null;
        pendingId = -1;
        pendingInfo = null;
    }

    /** True when the result was one of the widget screens, which is then dealt with. */
    public boolean onActivityResult(int request, int result, Intent data) {
        if (request != REQ_BIND && request != REQ_CONFIGURE) return false;
        if (pendingId < 0) return true;
        if (result != Activity.RESULT_OK) {
            drop();
        } else if (request == REQ_BIND) {
            configure();
        } else {
            finish();
        }
        return true;
    }

    /** The view that shows a widget, or null when its app is gone. */
    public AppWidgetHostView view(int id) {
        AppWidgetProviderInfo info = info(id);
        if (info == null) return null;
        try {
            AppWidgetHostView v = host.createView(activity, id, info);
            v.setPadding(0, 0, 0, 0);
            return v;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Tells a widget how much room it has, so that it can lay itself out for it. */
    public void size(AppWidgetHostView v, int widthPx, int heightPx) {
        float density = activity.getResources().getDisplayMetrics().density;
        int w = Math.round(widthPx / density);
        int h = Math.round(heightPx / density);
        try {
            v.updateAppWidgetSize(new Bundle(), w, h, w, h);
        } catch (RuntimeException ignored) {
            // A widget that takes no size.
        }
    }

    public void remove(int id) {
        try {
            host.deleteAppWidgetId(id);
        } catch (RuntimeException ignored) {
            // Already gone.
        }
    }
}
