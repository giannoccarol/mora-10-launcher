/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.PowerManager;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import io.github.giannoccarol.mora10.hub.HubPanel;
import io.github.giannoccarol.mora10.settings.Backup;

/**
 * The Hub over another app, where the peek from its edge ({@link EdgePeek}) opens it. The app is
 * still there under it: the Hub slides off it to the left, as it does from the home, and the user
 * is back where they were.
 *
 * <p>It is a page of its own because the home cannot do this: Android draws the home below every
 * app, however see-through it is and whatever is in front.
 */
public final class HubActivity extends HubHost {
    /** The one that is there, in front or behind what was opened from it. */
    private static HubActivity up;

    /** Opens the Hub over the app in front, a new one each time. */
    static void open(Context c) {
        c.startActivity(new Intent(c, HubActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    /** The home is in front: it has the Hub itself. */
    static void leave() {
        if (up != null) up.end();
    }

    private Root root;
    private HubPanel hub;
    /** Where the Hub is, in pixels: 0 when it covers the app, less on its way out to the left. */
    private final Motion.Slide slide = new Motion.Slide(this::place);
    private final HubKeys keys = new HubKeys(this, this::shortcut);
    /** Something was opened from the Hub: Back in it comes back here. */
    private boolean opened;

    private Typeface madeWith;
    private boolean madeWithoutStatus;
    private int madeIn;
    private int madeAfter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        up = this;
        Ui.init(this);
        madeWith = Ui.regular;
        madeWithoutStatus = Bars.hidesStatus(this);
        madeIn = Prefs.colours(this);
        madeAfter = Backup.generation();
        root = new Root(this);
        hub = new HubPanel(this);
        root.addView(hub, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(Bars.over(this, new Keyboard(this, root)));
        place(0f);
        hub.onShown(false);
        Motion.beforeDraw(root, () -> {
            // Android 15 and later forget what the bars were told before the window was there.
            root.post(() -> place(slide.get()));
            // What was pulled in is a picture of this: it goes once this has reached the screen.
            root.postDelayed(EdgePeek::arrived, 250);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        opened = false;
        EdgePeek.hub(true);
        Look now = Look.get(this);
        Ui.fonts(this);
        if (madeWith != Ui.regular || madeWithoutStatus != Bars.hidesStatus(this) || madeIn != Prefs.colours(this)
                || madeAfter != Backup.generation() || hub.dark() != now.dark || hub.black() != now.black) {
            recreate();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hub.refresh();
    }

    @Override
    protected void onStop() {
        EdgePeek.hub(false);
        // Left for something that was not opened from here, it is not come back to. With the screen
        // off it stays where it was.
        PowerManager power = getSystemService(PowerManager.class);
        if (!opened && !isChangingConfigurations() && (power == null || power.isInteractive())) end();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (up == this) up = null;
        slide.stop();
        Sheet.leave(this);
        if (SideMenu.current() != null && SideMenu.current().getParent() == root) SideMenu.current().dismiss();
        // What was being written is kept.
        hub.onHidden();
        hub.destroy();
        super.onDestroy();
    }

    private void end() {
        if (isFinishing()) return;
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_CONTACTS) App.get().hub().peopleChanged();
        if (requestCode == REQ_CALENDAR) hub.calendarAnswered();
    }

    // ---- what the Hub asks for ---------------------------------------------------------------

    @Override
    public MenuRoot root() {
        return root;
    }

    @Override
    public void noteExternalLaunch(String owner) {
        opened = true;
        super.noteExternalLaunch(owner);
    }

    @Override
    public boolean startSafely(Intent intent, View source) {
        boolean started = super.startSafely(intent, source);
        if (started) opened = true;
        return started;
    }

    @Override
    public void closeHub(boolean fromKeys) {
        settle(false, 0f);
    }

    // ---- moving ------------------------------------------------------------------------------

    private void place(float at) {
        int w = root.getWidth();
        hub.setTranslationX(Motion.px(at));
        Motion.hold(hub, at != 0f);
        Look look = Look.get(this);
        // At rest it has the whole screen, the strips of the system's bars too.
        float edge = at == 0f ? Float.MAX_VALUE : root.getLeft() + w + Motion.px(at);
        Bars.set(this, look.base, 0, look.base, edge, !look.dark && -at < w / 2f, at != 0f);
    }

    /** All the way out, with the shadow that it casts on the app. */
    private float way() {
        return root.getWidth() + Ui.uf(Shade.EDGE);
    }

    private void settle(boolean open, float speed) {
        float to = open ? 0f : -way();
        if (slide.get() == to) return;
        if (!open) hideKeyboard(root);
        slide.to(to, open ? Motion.OPEN : Motion.CLOSE, speed != 0f ? speed : slide.speed(), open ? null : this::end);
    }

    @Override
    public void onBackPressed() {
        if (SideMenu.current() != null) SideMenu.current().dismiss();
        else if (!hub.onBack()) settle(false, 0f);
    }

    // ---- keys --------------------------------------------------------------------------------

    /** The shortcuts are the home's: it comes up and runs this one. */
    private void shortcut(String action) {
        HomeActivity.run(this, action);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        return Touchpad.onMotion(e, getWindow(), this) || super.onGenericMotionEvent(e);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        Touchpad.onKey(e);
        if (SideMenu.current() != null) return super.dispatchKeyEvent(e);
        if (e.getKeyCode() == KeyEvent.KEYCODE_ESCAPE) {
            if (e.getAction() == KeyEvent.ACTION_UP) onBackPressed();
            return true;
        }
        return keys.take(e, hub) || super.dispatchKeyEvent(e);
    }

    // ---- the finger --------------------------------------------------------------------------

    /** Drags the Hub off the app and back, and shows its accounts to a swipe the other way. */
    private final class Root extends MenuRoot {
        private final FingerSpeed finger = new FingerSpeed();
        private final int slop;
        private float downX;
        private float downY;
        private float from;
        private boolean dragging;
        /** The touch has had what it was for. */
        private boolean spent;

        Root(Context c) {
            super(c);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            if (SideMenu.current() != null) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    spent = false;
                    from = slide.get();
                    // On its way, it is taken hold of.
                    dragging = from != 0f;
                    slide.stop();
                    finger.add(e);
                    return dragging;
                case MotionEvent.ACTION_MOVE:
                    finger.add(e);
                    return dragging || spent || detect(e);
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    finger.clear();
                    return false;
                default:
                    return false;
            }
        }

        private boolean detect(MotionEvent e) {
            float dx = e.getX() - downX;
            if (e.getPointerCount() > 1 || Math.abs(dx) <= slop || Math.abs(dx) <= Math.abs(e.getY() - downY) * 1.3f
                    || hub.conversationOpen() || hub.drawerOpen()) {
                return false;
            }
            if (dx > 0) {
                spent = true;
                hub.onSwipeRight();
                return true;
            }
            // On a row of the list the drag is the row's: it shows its actions.
            if (hub.rowSwipeAt(this, downX, downY)) return false;
            dragging = true;
            downX = e.getX();
            return true;
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            finger.add(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    if (!dragging && !spent) detect(e);
                    if (dragging) follow(e);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
                        if (up) follow(e);
                        float v = finger.x(e);
                        int w = getWidth();
                        boolean open = up ? HomeRoot.opens(v, from > -w / 2f, w + slide.get(), w, slop) : from > -w / 2f;
                        settle(open, v);
                    }
                    dragging = false;
                    finger.clear();
                    return true;
                default:
                    return true;
            }
        }

        private void follow(MotionEvent e) {
            slide.hold(Math.max(-getWidth(), Math.min(0f, from + e.getX() - downX)));
        }
    }
}
