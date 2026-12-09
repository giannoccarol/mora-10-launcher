/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.content.ComponentName;
import android.graphics.Bitmap;

import io.github.giannoccarol.mora10.apps.AppInfo;

/** One open app shown as an Active Frame. */
public final class FrameInfo {
    /** System task id in privileged mode, -1 otherwise. */
    public int taskId = -1;
    public String pkg;
    public ComponentName component;
    public String label;
    public long time;
    public AppInfo app;
    /** Last screenshot of the task; only available in privileged mode. */
    public Bitmap thumb;
    /** Rows at the top of the screenshot that belong to the status bar and are not shown. */
    public int thumbTop;

    public String key() {
        return taskId >= 0 ? "t" + taskId : pkg;
    }
}
