/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Moving icons with the finger: reorder inside a page, carry to another page by holding at the
 * screen edge, drop on another icon to make a folder, drag out of an open folder.
 *
 * The layout is changed while the icon is in the air, so the other icons make room as on BB10.
 */
public final class DragController {
    private static final long REORDER_DWELL = 380;
    private static final long FOLDER_DWELL = 220;
    private static final long EDGE_DWELL = 650;

    private final HomeActivity home;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect tmp = new Rect();
    private Layout.Item item;
    private Layout.Item fromFolder;
    private String folderAppKey;
    private Bitmap ghost;
    private boolean active;
    private float x;
    private float y;
    private Layout.Item dropTarget;
    private Layout.Item hoverItem;
    private boolean hoverCentre;
    private long hoverSince;
    private int edgeDir;
    private long edgeSince;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            evaluate();
            App.MAIN.postDelayed(this, 60);
        }
    };

    public DragController(HomeActivity home) {
        this.home = home;
    }

    public boolean active() {
        return active;
    }

    public Layout.Item item() {
        return item;
    }

    public void start(IconView v, float rootX, float rootY) {
        if (active) return;
        if (v.parentFolder != null) {
            if (v.app == null) return;
            fromFolder = v.parentFolder;
            folderAppKey = v.app.key;
            item = null;
        } else {
            item = v.item;
            fromFolder = null;
        }
        ghost = v.snapshot();
        active = true;
        x = rootX;
        y = rootY;
        dropTarget = null;
        hoverItem = null;
        edgeDir = 0;
        home.setEditMode(true);
        home.syncPages(false);
        home.root().invalidate();
        App.MAIN.postDelayed(tick, 60);
    }

    public void move(float rootX, float rootY) {
        x = rootX;
        y = rootY;
        home.root().invalidate();
        evaluate();
    }

    private void evaluate() {
        Layout layout = home.layout();
        int capacity = home.capacity();
        long now = SystemClock.uptimeMillis();

        if (fromFolder != null) {
            if (home.folderContains(x, y)) return;
            // Dragged outside the folder panel: the app lands on the page behind it.
            int page = Math.max(0, home.currentGridIndex());
            while (page >= layout.pages.size()) layout.pages.add(new ArrayList<>());
            item = layout.takeOut(fromFolder, folderAppKey, page, layout.pages.get(page).size());
            fromFolder = null;
            home.closeFolder();
            layout.normalize(capacity);
            home.syncPages(true);
            if (item == null) {
                cancel();
                return;
            }
        }

        int w = home.root().getWidth();
        int edge = Ui.u(44);
        int dir = x < edge ? -1 : x > w - edge ? 1 : 0;
        if (dir != 0) {
            clearTarget();
            if (edgeDir != dir) {
                edgeDir = dir;
                edgeSince = now;
            } else if (now - edgeSince > EDGE_DWELL) {
                edgeSince = now;
                home.flipPageForDrag(dir, item);
            }
            return;
        }
        edgeDir = 0;

        GridPage page = home.currentGrid();
        int pageIndex = home.currentGridIndex();
        if (page == null || pageIndex < 0 || !home.pager().settled()) return;
        int[] a = new int[2];
        int[] b = new int[2];
        page.getLocationOnScreen(a);
        home.root().getLocationOnScreen(b);
        float px = x - (a[0] - b[0]);
        float py = y - (a[1] - b[1]);
        if (py < 0 || py > page.getHeight()) {
            clearTarget();
            hoverItem = null;
            return;
        }
        List<Layout.Item> items = layout.pages.get(pageIndex);
        if (layout.pageOf(item) != pageIndex) {
            layout.move(item, pageIndex, items.size());
            layout.normalize(capacity);
            home.syncPages(true);
            return;
        }
        int cell = page.cellAt(px, py);
        int mine = items.indexOf(item);
        if (cell >= items.size()) {
            clearTarget();
            hoverItem = null;
            if (mine != items.size() - 1) {
                layout.move(item, pageIndex, items.size());
                home.syncPages(true);
            }
            return;
        }
        if (cell == mine) {
            clearTarget();
            hoverItem = null;
            return;
        }
        Layout.Item over = items.get(cell);
        page.cellRect(cell, tmp);
        float fx = (px - tmp.left) / Math.max(1f, tmp.width());
        boolean centre = fx > 0.18f && fx < 0.82f && !item.isFolder();
        if (over != hoverItem || centre != hoverCentre) {
            hoverItem = over;
            hoverCentre = centre;
            hoverSince = now;
            if (!centre) clearTarget();
            return;
        }
        long held = now - hoverSince;
        if (centre) {
            if (held > FOLDER_DWELL && dropTarget != over) {
                clearTarget();
                dropTarget = over;
                IconView v = page.viewFor(over);
                if (v != null) v.setDropTarget(true);
            }
        } else if (held > REORDER_DWELL) {
            clearTarget();
            hoverItem = null;
            layout.move(item, pageIndex, cell);
            home.syncPages(true);
        }
    }

    private void clearTarget() {
        if (dropTarget == null) return;
        GridPage page = home.currentGrid();
        if (page != null) {
            IconView v = page.viewFor(dropTarget);
            if (v != null) v.setDropTarget(false);
        }
        dropTarget = null;
    }

    public void drop() {
        if (!active) return;
        Layout layout = home.layout();
        if (fromFolder == null && item != null && dropTarget != null) {
            layout.combine(item, dropTarget, home.getString(R.string.folder_default));
        }
        finish();
    }

    public void cancel() {
        if (!active) return;
        finish();
    }

    private void finish() {
        active = false;
        App.MAIN.removeCallbacks(tick);
        dropTarget = null;
        hoverItem = null;
        item = null;
        fromFolder = null;
        ghost = null;
        home.layout().normalize(home.capacity());
        home.saveLayout();
        home.syncPages(true);
        home.root().invalidate();
    }

    /** Draws the icon under the finger; called by the root after its children. */
    public void draw(Canvas c, View root) {
        if (!active || ghost == null) return;
        float s = ghost.getWidth() * 1.12f;
        tmp.set(Math.round(x - s / 2), Math.round(y - s * 0.62f), Math.round(x + s / 2), Math.round(y + s * 0.38f));
        paint.setAlpha(235);
        c.drawBitmap(ghost, null, tmp, paint);
    }
}
