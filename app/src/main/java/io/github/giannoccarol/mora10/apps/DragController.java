/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Moving icons with the finger: reorder inside a page, carry to another page by holding at the
 * screen edge, drop on another icon to make a folder, change place in an open folder or leave it.
 *
 * The layout is changed while the icon is in the air, so the other icons make room as on BB10.
 *
 * On the page of the most used apps an icon only changes place within the page: it is not an
 * entry of the layout, makes no folder and goes to no other page. Where it is put down it is
 * pinned ({@link Frequent}).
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
    /** The app picked up in an open folder, until it is taken out of it or has landed in its place there. */
    private String folderAppKey;
    /** The app of the folder whose place the icon is over. */
    private String hoverKey;
    /** The icon in the air is one of the page of the most used apps, and whether it has changed place. */
    private boolean frequent;
    private boolean rearranged;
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

    /** Where the icon was when it was picked up, and how the carried icon gets from there to the finger. */
    private float homeX;
    private float homeY;
    private float offX;
    private float offY;
    private boolean carried;
    /** The icon that is held, when the home was not being arranged yet: let go in its place, it brings its menu. */
    private IconView held;
    /** Where the finger was first felt to move, and how far from there it has to go to carry the icon. */
    private boolean felt;
    private float feltX;
    private float feltY;
    private final int slop;
    private final ValueAnimator lift = ValueAnimator.ofFloat(0f, 1f);
    private final ValueAnimator carry = ValueAnimator.ofFloat(1f, 0f);
    private Landing landing;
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
        slop = android.view.ViewConfiguration.get(home).getScaledTouchSlop();
        lift.setDuration(Motion.TOUCH);
        lift.setInterpolator(Motion.CURVE);
        lift.addUpdateListener(a -> home.root().invalidate());
        carry.setDuration(Motion.TOUCH);
        carry.setInterpolator(Motion.CURVE);
        carry.addUpdateListener(a -> home.root().invalidate());
    }

    public boolean active() {
        return active;
    }

    public Layout.Item item() {
        return item;
    }

    /** The app of an open folder that is in the air, whose place there is kept empty; null for none. */
    public String folderApp() {
        return folderAppKey;
    }

    /** An icon is being carried over the folder it was picked up in. */
    public boolean inFolder() {
        return active && carried && fromFolder != null;
    }

    public void start(IconView v, float rootX, float rootY) {
        if (active) return;
        if (landing != null) landing.end();
        frequent = v.frequent;
        rearranged = false;
        if (v.parentFolder != null) {
            if (v.app == null) return;
            fromFolder = v.parentFolder;
            folderAppKey = v.app.key;
            item = null;
        } else {
            item = v.item;
            fromFolder = null;
            folderAppKey = null;
        }
        held = home.editMode() ? null : v;
        ghost = v.snapshot();
        active = true;
        // The icon leaves the page where it is and comes under the finger with the first move.
        x = homeX = rootX;
        y = homeY = rootY;
        carried = false;
        felt = false;
        dropTarget = null;
        hoverItem = null;
        hoverKey = null;
        edgeDir = 0;
        Haptics.lift(home.root());
        lift.cancel();
        lift.setFloatValues(0f, 1f);
        lift.start();
        home.setEditMode(true);
        IconView place = folderAppKey == null ? null : home.folderIcon(folderAppKey);
        if (place != null) place.setHole(true);
        home.syncPages(false);
        home.root().invalidate();
        App.MAIN.postDelayed(tick, 60);
    }

    public void move(float rootX, float rootY) {
        if (!carried) {
            // A finger is never quite still: until it has clearly set off, the icon stays put.
            if (!felt) {
                felt = true;
                feltX = rootX;
                feltY = rootY;
            }
            if (Math.hypot(rootX - feltX, rootY - feltY) < slop) return;
            // From where the icon was to where the finger is, without a jump.
            carried = true;
            offX = homeX - rootX;
            offY = homeY - (rootY - ghostRise());
            carry.cancel();
            carry.setFloatValues(1f, 0f);
            carry.start();
        }
        x = rootX;
        y = rootY;
        home.root().invalidate();
        evaluate();
    }

    /** How far above the finger the carried icon is held, so the finger does not hide it. */
    private float ghostRise() {
        return ghost == null ? 0f : ghost.getWidth() * 1.12f * 0.12f;
    }

    private void evaluate() {
        Layout layout = home.layout();
        int capacity = home.capacity();
        long now = SystemClock.uptimeMillis();

        if (frequent) {
            evaluateFrequent(now);
            return;
        }
        if (fromFolder != null) {
            if (home.folderContains(x, y)) {
                evaluateFolder(now);
                return;
            }
            // Dragged outside the folder panel: the app lands on the page behind it.
            int page = Math.max(0, home.currentGridIndex());
            while (page >= layout.pages.size()) layout.pages.add(new ArrayList<>());
            item = layout.takeOut(fromFolder, folderAppKey, page, layout.pages.get(page).size());
            fromFolder = null;
            folderAppKey = null;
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
                Haptics.tick(home.root());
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
        // An app joins an app or a folder; a folder joins another folder only.
        boolean centre = fx > 0.18f && fx < 0.82f && (!item.isFolder() || over.isFolder());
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
                // Held over another icon long enough: letting go here joins the two.
                Haptics.threshold(home.root(), true);
            }
        } else if (held > REORDER_DWELL) {
            clearTarget();
            hoverItem = null;
            layout.move(item, pageIndex, cell);
            Haptics.tick(home.root());
            home.syncPages(true);
        }
    }

    /** The icon is carried over the folder it is in: the others make room where it stops. */
    private void evaluateFolder(long now) {
        FolderOverlay folder = home.openedFolder();
        if (!carried || folder == null) return;
        folder.carriedAt(y);
        String over = folder.appAt(x, y);
        if (over == null || over.equals(folderAppKey)) {
            hoverKey = null;
        } else if (!over.equals(hoverKey)) {
            hoverKey = over;
            hoverSince = now;
        } else if (now - hoverSince > REORDER_DWELL) {
            hoverKey = null;
            if (folder.move(folderAppKey, over)) Haptics.tick(home.root());
        }
    }

    /** The icon is carried over the page of the most used apps: the others make room where it stops. */
    private void evaluateFrequent(long now) {
        GridPage page = home.frequentGrid();
        List<Layout.Item> items = home.frequentItems();
        if (page == null || home.pager().currentView() != page || !home.pager().settled()) return;
        int mine = items.indexOf(item);
        if (mine < 0) {
            cancel();
            return;
        }
        int[] a = new int[2];
        int[] b = new int[2];
        page.getLocationOnScreen(a);
        home.root().getLocationOnScreen(b);
        float px = x - (a[0] - b[0]);
        float py = y - (a[1] - b[1]);
        if (py < 0 || py > page.getHeight()) {
            hoverItem = null;
            return;
        }
        int cell = Math.min(page.cellAt(px, py), items.size() - 1);
        if (cell == mine) {
            hoverItem = null;
            return;
        }
        Layout.Item over = items.get(cell);
        if (over != hoverItem) {
            hoverItem = over;
            hoverSince = now;
            return;
        }
        if (now - hoverSince > REORDER_DWELL) {
            hoverItem = null;
            items.remove(mine);
            items.add(cell, item);
            rearranged = true;
            Haptics.tick(home.root());
            home.bindFrequent(true);
        }
    }

    private void clearTarget() {
        if (dropTarget == null) return;
        GridPage page = home.currentGrid();
        if (page != null) {
            IconView v = page.viewFor(dropTarget);
            if (v != null) v.setDropTarget(false);
        }
        if (active) Haptics.threshold(home.root(), false);
        dropTarget = null;
    }

    public void drop() {
        if (!active) return;
        Layout layout = home.layout();
        Layout.Item into = null;
        if (fromFolder == null && item != null && item.isFolder() && dropTarget != null) {
            // Two folders become one only if the user says so: until then this one goes back.
            final Layout.Item one = item;
            final Layout.Item other = dropTarget;
            clearTarget();
            finish(null);
            home.askMerge(one, other);
            return;
        }
        if (fromFolder == null && item != null && dropTarget != null) {
            into = dropTarget;
            layout.combine(item, dropTarget, home.getString(R.string.folder_default));
        }
        final IconView asked = carried ? null : held;
        finish(into);
        if (asked != null) home.iconHeld(asked);
    }

    public void cancel() {
        if (!active) return;
        finish(null);
    }

    /**
     * The drag is over. The icon is not simply there: it flies from the finger to its place and
     * settles, or into the folder it was dropped on, which swells as it takes it.
     */
    private void finish(final Layout.Item into) {
        active = false;
        App.MAIN.removeCallbacks(tick);
        lift.cancel();
        carry.cancel();
        final Layout.Item landed = item;
        // Let go in the folder it was picked up in, it lands in its place there.
        final boolean inside = fromFolder != null;
        final Bitmap sprite = ghost;
        final float fromX = x + offX * carryNow();
        final float fromY = y - ghostRise() + offY * carryNow();
        dropTarget = null;
        hoverItem = null;
        fromFolder = null;
        // Its cell stays empty until it has landed.
        item = into == null ? landed : null;
        if (frequent) {
            // Put down somewhere else, it is pinned there; put down where it was, nothing changes.
            if (rearranged && landed != null) home.frequentArranged(landed);
            frequent = false;
        }
        home.layout().normalize(home.capacity());
        home.saveLayout();
        home.syncPages(true);
        final IconView target = inside ? home.folderIcon(folderAppKey) : home.iconFor(into != null ? into : landed);
        if (sprite == null || target == null || !Motion.on() || !inside
                && home.layout().pageOf(into != null ? into : landed) != home.currentGridIndex()) {
            item = null;
            folderAppKey = null;
            ghost = null;
            if (target != null) target.setHole(false);
            if (into != null) Haptics.done(home.root());
            else Haptics.drop(home.root());
            home.root().invalidate();
            return;
        }
        int[] a = new int[2];
        int[] b = new int[2];
        ((View) target.getParent()).getLocationOnScreen(a);
        home.root().getLocationOnScreen(b);
        target.iconBounds(tmp);
        final float toX = a[0] - b[0] + target.getLeft() + tmp.centerX();
        final float toY = a[1] - b[1] + target.getTop() + tmp.centerY();
        landing = new Landing(sprite, fromX, fromY, toX, toY, into != null, target);
        landing.start();
    }

    private float carryNow() {
        return carried ? (carry.isRunning() ? (float) carry.getAnimatedValue() : 0f) : 0f;
    }

    /** The flight of a dropped icon from the finger to where it belongs. */
    private final class Landing {
        final Bitmap sprite;
        final float fromX;
        final float fromY;
        final float toX;
        final float toY;
        final boolean intoFolder;
        final IconView target;
        final ValueAnimator fly = ValueAnimator.ofFloat(0f, 1f);
        boolean over;

        Landing(Bitmap sprite, float fromX, float fromY, float toX, float toY, boolean intoFolder, IconView target) {
            this.sprite = sprite;
            this.fromX = fromX;
            this.fromY = fromY;
            this.toX = toX;
            this.toY = toY;
            this.intoFolder = intoFolder;
            this.target = target;
            fly.setDuration(Motion.OPEN);
            fly.setInterpolator(Motion.CURVE);
            fly.addUpdateListener(a -> home.root().invalidate());
            fly.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    end();
                }
            });
        }

        void start() {
            fly.start();
        }

        void end() {
            if (over) return;
            over = true;
            fly.cancel();
            if (landing == this) landing = null;
            // The folder may have been bound again meanwhile, with other views.
            IconView inside = folderAppKey == null ? null : home.folderIcon(folderAppKey);
            item = null;
            folderAppKey = null;
            ghost = null;
            target.setHole(false);
            if (inside != null) inside.setHole(false);
            // It has arrived: the icon settles as if set down, the folder swells as it takes it.
            target.pop();
            if (intoFolder) Haptics.done(home.root());
            else Haptics.drop(home.root());
            home.root().invalidate();
        }

        void draw(Canvas c) {
            float t = (float) fly.getAnimatedValue();
            float cx = fromX + (toX - fromX) * t;
            float cy = fromY + (toY - fromY) * t;
            float s = sprite.getWidth() * (1.12f + ((intoFolder ? 0.34f : 1f) - 1.12f) * t);
            tmp.set(Math.round(cx - s / 2), Math.round(cy - s / 2), Math.round(cx + s / 2), Math.round(cy + s / 2));
            paint.setAlpha(intoFolder ? Math.round(235 * (1f - t * t)) : Math.round(235 + 20 * t));
            c.drawBitmap(sprite, null, tmp, paint);
            paint.setAlpha(255);
        }
    }

    /** Draws the icon under the finger; called by the root after its children. */
    public void draw(Canvas c, View root) {
        if (landing != null) {
            landing.draw(c);
            return;
        }
        if (!active || ghost == null) return;
        // Lifted: it grows a little, and comes from its place to the finger.
        float up = lift.isRunning() ? (float) lift.getAnimatedValue() : 1f;
        float k = carryNow();
        float s = ghost.getWidth() * (1f + 0.12f * up);
        float cx = x + offX * k;
        float cy = y - (carried ? ghostRise() : 0f) + offY * k;
        tmp.set(Math.round(cx - s / 2), Math.round(cy - s / 2), Math.round(cx + s / 2), Math.round(cy + s / 2));
        paint.setAlpha(235);
        c.drawBitmap(ghost, null, tmp, paint);
        paint.setAlpha(255);
    }
}
