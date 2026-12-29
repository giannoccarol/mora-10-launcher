/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import io.github.giannoccarol.mora10.apps.AppModel;
import io.github.giannoccarol.mora10.frames.TaskSource;
import io.github.giannoccarol.mora10.hub.HubStore;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Process-wide singletons: the app list, the Hub store and the source of Active Frames. */
public final class App extends Application {
    private static App instance;

    public static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** One worker thread: database writes, icon loading and task queries stay in order. */
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private AppModel apps;
    private HubStore hub;
    private TaskSource tasks;

    public static App get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        Ui.init(this);
        Look.readAccent(this);
        apps = new AppModel(this);
        hub = new HubStore(this);
        tasks = TaskSource.create(this);
    }

    public AppModel apps() {
        return apps;
    }

    public HubStore hub() {
        return hub;
    }

    public TaskSource tasks() {
        return tasks;
    }
}
