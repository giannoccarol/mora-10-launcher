/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.content.ComponentName;
import android.graphics.Bitmap;

import io.github.giannoccarol.mora10.apps.AppInfo;

/** One open app shown as an Active Frame, or a pinned app waiting in its place to be opened. */
public final class FrameInfo {
    /** System task id in privileged mode, -1 otherwise. */
    public int taskId = -1;
    public String pkg;
    /** The package in its profile ({@link AppInfo#owner}): the app of work is another than the user's own. */
    public String owner;
    /** Pinned: it keeps its place before the other frames, and the limit of open apps never closes it. */
    public boolean pinned;
    /** Pinned and not open: the frame is there to open the app from. */
    public boolean resting;
    public ComponentName component;
    public String label;
    public long time;
    public AppInfo app;
    /** Last screenshot of the task; only available in privileged mode. */
    public Bitmap thumb;
    /** Rows at the top of the screenshot that belong to the status bar and are not shown. */
    public int thumbTop;

    /** A pinned frame is the same frame whether its app is open or not. */
    public String key() {
        if (pinned) return "p" + owner;
        return taskId >= 0 ? "t" + taskId : owner != null ? owner : pkg;
    }
}
