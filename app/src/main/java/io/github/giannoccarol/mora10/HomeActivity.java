/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.AppModel;
import io.github.giannoccarol.mora10.apps.AppShortcuts;
import io.github.giannoccarol.mora10.apps.DragController;
import io.github.giannoccarol.mora10.apps.FolderOverlay;
import io.github.giannoccarol.mora10.apps.Frequent;
import io.github.giannoccarol.mora10.apps.GridPage;
import io.github.giannoccarol.mora10.apps.IconActivity;
import io.github.giannoccarol.mora10.apps.IconView;
import io.github.giannoccarol.mora10.apps.Layout;
import io.github.giannoccarol.mora10.frames.FrameInfo;
import io.github.giannoccarol.mora10.frames.FrameView;
import io.github.giannoccarol.mora10.frames.FramesPage;
import io.github.giannoccarol.mora10.frames.TaskSource;
import io.github.giannoccarol.mora10.hub.Accounts;
import io.github.giannoccarol.mora10.hub.HubItem;
import io.github.giannoccarol.mora10.hub.HubPanel;
import io.github.giannoccarol.mora10.hub.HubService;
import io.github.giannoccarol.mora10.hub.HubStore;
import io.github.giannoccarol.mora10.priv.Priv;
import io.github.giannoccarol.mora10.priv.RemoteAnim;
import io.github.giannoccarol.mora10.search.SearchOverlay;
import io.github.giannoccarol.mora10.settings.Backup;
import io.github.giannoccarol.mora10.settings.SettingsActivity;
import io.github.giannoccarol.mora10.widgets.WidgetHost;
import io.github.giannoccarol.mora10.widgets.WidgetPicker;
import io.github.giannoccarol.mora10.widgets.WidgetsPage;
import io.github.giannoccarol.mora10.setup.SetupActivity;
import io.github.giannoccarol.mora10.settings.Shortcuts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The home screen. From left to right: the Hub, the Active Frames, then the pages of apps; a dock
 * with phone, search and camera stays at the bottom.
 */
public final class HomeActivity extends Activity implements AppModel.Listener, TaskSource.Listener,
        Pager.Listener, Dock.Listener, PageIndicator.Listener, RemoteAnim.HomeTarget {
    public static final int REQ_CONTACTS = 1;
    public static final int REQ_CALENDAR = 2;
    public static final int REQ_SMS = 5;

    private HomeRoot root;
    private LinearLayout content;
    private Pager pager;
    private PageIndicator indicator;
    private Dock dock;
    /** The pages are see-through under the search. */
    private boolean dimmed;
    /** Not there until it is wanted: see {@link #hub()}. */
    private HubPanel hub;
    private SearchOverlay search;
    private FolderOverlay folder;
    private FramesPage framesPage;
    /**
     * The page of widgets: the last page of the pager, to the right of the apps, while it holds
     * something and has not been turned off in the settings.
     */
    private WidgetsPage widgetsPage;
    private WidgetHost widgetHost;
    /** The panel to choose a widget from, once it has been asked for. */
    private Sheet widgetPicker;
    /**
     * The page the home opens on, right after Active Frames: the page of the most used apps when
     * there is one, else the first page of all the apps.
     */
    private static final int HOME_PAGE = 1;
    /**
     * The page of the most used apps (apps.Frequent), in the pager while it is on in the
     * settings: its icons, or while it holds none a picture that says what will come there.
     */
    private GridPage frequentGrid;
    private FrameLayout frequentEmpty;
    private EmptyState frequentEmptyState;
    private final ArrayList<Layout.Item> frequentItems = new ArrayList<>();
    /** Its entries, by app: one that stays on the page stays the same object, so its icon slides. */
    private final HashMap<String, Layout.Item> frequentEntries = new HashMap<>();
    /** The typeface this screen was made with: see onStart(). */
    private android.graphics.Typeface madeWith;
    /** Whether this home was laid out without its status bar: see Bars.hidesStatus(). */
    private boolean madeWithoutStatus;
    private int madeIn;
    /** The last arrangement brought back from a file when this home was made: a later one makes it again. */
    private int madeAfter;
    private final ArrayList<GridPage> grids = new ArrayList<>();
    private Layout layout;
    private DragController drag;
    private final Hints hints = new Hints(this);
    private AppModel apps;
    private TaskSource tasks;
    private HubStore hubStore;

    private boolean editMode;
    private boolean started;
    private boolean wasStopped;
    /** True between onStart and onResume when the launcher comes back from behind another app. */
    private boolean returning;
    private long pausedAt;
    /**
     * When the launcher last came back into view from behind an app, or 0 once the user has touched
     * it or a Home press has been handled. With gesture navigation the system shows the launcher
     * again while the finger is still pushing the app away and sends the Home intent only when the
     * swipe ends: by then the launcher is in front, and only this tells that return from a Home
     * press on the launcher itself.
     */
    private long cameBackAt;
    private boolean hiddenByApp;
    private boolean startOnApps = true;
    /**
     * The pages start on Active Frames and not on the apps: this home was made again while an app
     * was in front (Android had closed the launcher to make room), or while the frames were.
     */
    private boolean startOnFrames;
    private Backdrop backdrop;
    private static final String ON_FRAMES = "on_frames";
    private boolean contentPinned;
    /** How long after the launcher reappears a Home intent still counts as leaving an app. */
    private static final long RETURN_WINDOW_MS = 4000;
    private int iconLook;
    /** The frame an app is about to grow out of, between the tap and the start of the app. */
    private FrameInfo launchingFrame;
    private float hubProgress;
    private boolean hubOpen;
    /** The Hub, its strip and the home on their way, in pixels: see {@link HomeRoot#placeHub}. */
    private final Motion.Slide hubSlide = new Motion.Slide(far -> root.placeHub(far));
    private float pagerPosition;
    private int cols;
    private int rows;
    private boolean remoteHome;
    /** Package opened last from here; its frame is the one a return to the home lands on. */
    private String lastLaunched;
    private boolean animateReturn;
    private int armedKey;
    private char armedChar;
    /** In the Hub: the letter pressed last, which waits to know whether it is held. */
    private KeyEvent hubLetter;
    /** The letter whose shortcut has run while it was held: the rest of its press says nothing. */
    private int hubSpent;
    private final Runnable onHubChanged = this::onHubChanged;

    /** In the intent that brings the home up with the Hub open. */
    static final String HUB = "hub";
    /** When that last happened. */
    private long pulledAt = -10000;

    // ---- life cycle ----------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        madeWith = Ui.regular;
        madeWithoutStatus = Bars.hidesStatus(this);
        madeIn = Prefs.colours(this);
        apps = App.get().apps();
        tasks = App.get().tasks();
        hubStore = App.get().hub();
        drag = new DragController(this);
        cols = Prefs.cols(this);
        rows = Prefs.rows(this);
        iconLook = Prefs.iconPercent(this) * 2 + (Prefs.bool(this, Prefs.ICON_LABELS, true) ? 1 : 0);
        layout = Layout.load(this);
        madeAfter = Backup.generation();

        root = new HomeRoot(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        pager = new Pager(this);
        pager.setListener(this);
        framesPage = new FramesPage(this);
        pager.addView(framesPage);
        widgetHost = new WidgetHost(this);
        widgetsPage = new WidgetsPage(this, widgetHost, this::syncWidgetsPage);
        // The pages of apps come in before it as they are made: see syncPages().
        if (widgetsWanted()) pager.addView(widgetsPage);
        content.addView(pager, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        dock = new Dock(this, this);
        indicator = dock.indicator();
        indicator.setListener(this);
        content.addView(dock, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.u(Dock.HEIGHT)));
        root.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            // The keyboard that a search brought up has gone: see unpinContent().
            if (contentPinned && search == null && b - t >= content.getHeight()) root.post(this::unpinContent);
        });

        setContentView(Bars.wrap(this, new Keyboard(this, root)));
        backdrop = new Backdrop(this);
        // The Hub is out of sight at the start, and takes longer to make than all the rest of the
        // home: it is made once the home has been drawn and the phone has nothing else to do.
        // What Android needs to write a date is the slowest part of it, and can be got ready aside.
        App.IO.execute(() -> android.text.format.DateUtils.formatDateTime(App.get(), 0L,
                android.text.format.DateUtils.FORMAT_SHOW_DATE | android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY));
        Motion.beforeDraw(root, () -> root.post(() -> Looper.myQueue().addIdleHandler(() -> {
            if (!isDestroyed()) hub();
            readySearch();
            return false;
        })));
        applyLook();

        apps.addListener(this);
        tasks.addListener(this);
        hubStore.addListener(onHubChanged);
        // Until the apps are listed there is only the page of the frames, and it would say that
        // nothing is open: the pages stay out of sight until they have something to show.
        if (!apps.isLoaded() && Motion.on()) pager.setAlpha(0f);
        if (apps.isLoaded()) onAppsChanged();
        onFramesChanged(tasks.frames());
        // Start on the apps, as a freshly booted BB10 does when nothing is open. On a cold start
        // the app list is still loading, so the page is chosen again once it has arrived.
        startOnFrames = savedInstanceState != null && savedInstanceState.getBoolean(ON_FRAMES);
        if (!grids.isEmpty()) {
            pager.setCurrent(startOnFrames ? 0 : HOME_PAGE, false);
            startOnApps = false;
        }

        if (Priv.canRemoteAnimate(this)) remoteHome = RemoteAnim.registerHome(this, this);
        if (savedInstanceState == null && getIntent().getBooleanExtra(HUB, false)) root.post(this::hubAtOnce);
    }

    private int dimColor() {
        return Prefs.wallDim(this) ? 0x40000000 : 0x00000000;
    }

    private void applyLook() {
        root.setTint(dimColor());
        // The strip behind the status bar gets the same tint, so the wallpaper reads as one surface.
        tintStatusBar(hubProgress);
    }

    private void tintStatusBar(float p) {
        Look look = Look.get(this);
        int w = root.getWidth() > 0 ? root.getWidth() : Ui.screenW;
        // Phones with a gesture or button bar: the wallpaper continues under it, as under the
        // status bar, and at the bottom the Hub's own colour comes in with the Hub. Dark bar icons
        // over a light Hub.
        // The strip of the peek has no ground of its own: over it the bars stay the wallpaper's.
        int dim = dimColor();
        Bars.set(this, Ui.blend(dim, look.base, p), dim, look.base, p * w, !look.dark && p > 0.5f, p > 0f && p < 1f);
    }

    /** The Hub, made now if it has not been yet. */
    private HubPanel hub() {
        if (hub == null) buildHub();
        return hub;
    }

    /** Creates the Hub panel, or replaces it when the light or dark theme has changed. */
    private void buildHub() {
        if (hub != null) {
            hub.destroy();
            root.removeView(hub);
        }
        hub = new HubPanel(this);
        root.addView(hub, 1, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setHubProgress(hubOpen ? 1f : 0f);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        EdgePeek.home(this, true);
        // Another font was chosen in the settings: every text on the home is made again with it.
        Ui.fonts(this);
        // The same when the status bar was turned off or on: the window is laid out another way.
        // And when the accent is another, or an arrangement was brought back from a file.
        if (madeWith != Ui.regular || madeWithoutStatus != Bars.hidesStatus(this)
                || madeIn != Prefs.colours(this) || outdated()) {
            madeWith = Ui.regular;
            madeWithoutStatus = Bars.hidesStatus(this);
            madeIn = Prefs.colours(this);
            recreate();
        }
        // Icons in another style, or in other colours: they are drawn again.
        apps.checkStyle();
        // The page of widgets may have been turned on or off in the settings meanwhile.
        syncWidgetsPage(false);
        if (widgetsShown()) widgetHost.start();
        widgetsPage.setShown(pager.currentView() == widgetsPage);
        returning = wasStopped;
        if (wasStopped && hiddenByApp) cameBackAt = SystemClock.uptimeMillis();
        wasStopped = false;
        int c = Prefs.cols(this);
        int r = Prefs.rows(this);
        int look = Prefs.iconPercent(this) * 2 + (Prefs.bool(this, Prefs.ICON_LABELS, true) ? 1 : 0);
        if (look != iconLook) {
            // Size or names changed: icons are drawn again, at the new size.
            boolean resized = look / 2 != iconLook / 2;
            iconLook = look;
            if (resized) apps.reload();
            else if (!grids.isEmpty()) syncPages(false);
        }
        if (c != cols || r != rows) {
            cols = c;
            rows = r;
            boolean onWidgets = pager.currentView() == widgetsPage;
            boolean had = frequentThere();
            int at = pager.current();
            for (GridPage g : grids) pager.removeView(g);
            grids.clear();
            // The page of the most used apps is made again too: it holds as many as any page.
            if (frequentGrid != null) {
                if (frequentShown()) pager.removeView(frequentGrid);
                frequentGrid = null;
                frequentItems.clear();
            }
            if (layout.fit(capacity(), cols)) saveLayout();
            syncPages(false);
            if (apps.isLoaded()) syncFrequent(true, false);
            // The page that was in front is in front again, wherever the pages have gone meanwhile.
            if (onWidgets) pager.setCurrent(pager.indexOfChild(widgetsPage), false);
            else if (at <= HOME_PAGE && (at < HOME_PAGE || had)) pager.setCurrent(at, false);
            else pager.setCurrent(Math.min(at + (frequentThere() ? 1 : 0) - (had ? 1 : 0), lastGridPage()), false);
        } else if (apps.isLoaded() && !editMode && !drag.active()) {
            // What was opened since the home was last in front changes the page of the most
            // used apps now, while nobody is looking at it; and the page may have been turned
            // off or on in the settings.
            syncFrequent(true, false);
        }
        applyLook();
        dock.refresh();
        // Animations stop while the launcher is out of sight (an app opened over it half way
        // through one): what they were bringing in is simply there when it comes back.
        framesPage.animate().cancel();
        framesPage.setAlpha(1f);
        pager.still();
        framesPage.relayout();
        Look now = Look.get(this);
        if (hub != null && (hub.dark() != now.dark || hub.black() != now.black)) buildHub();
        if (!HubService.connected() && HubService.granted(this)) {
            // The listener is enabled but the system has not bound it (after an update, for instance).
            try {
                android.service.notification.NotificationListenerService.requestRebind(
                        new android.content.ComponentName(this, HubService.class));
            } catch (RuntimeException ignored) {
                // Nothing more to try.
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        returning = false;
        // Also here, not only in onStart: an app with a see-through window pauses the launcher
        // without stopping it.
        tasks.refresh();
        if (hub != null) hub.refresh();
        onHubChanged();
        // Chosen as home from inside the guide: back to the guide. Made the home app without it
        // (from Android's settings): show it once.
        if (!SetupActivity.returnAfterHomeChoice(this) && SetupActivity.shouldOfferFromHome(this)) {
            startSafely(new Intent(this, SetupActivity.class), null);
        }
    }

    @Override
    protected void onPause() {
        pausedAt = SystemClock.uptimeMillis();
        launchingFrame = null;
        super.onPause();
    }

    @Override
    protected void onStop() {
        started = false;
        EdgePeek.home(this, false);
        widgetsPage.setShown(false);
        widgetHost.stop();
        backdrop.drop();
        wasStopped = true;
        // Stopped with the screen on means that an app covers the launcher; the screen going off
        // stops it too, and coming back from that is not a return from an app.
        android.os.PowerManager power = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        hiddenByApp = power == null || power.isInteractive();
        if (drag.active()) drag.cancel();
        root.dropPeek();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(ON_FRAMES, pager.current() == 0);
    }

    /**
     * The user is using the launcher: the next Home press is a press on the launcher. Not in
     * onUserInteraction, which Android also calls by itself each time the launcher gives way to
     * something else: there a return from an app could be taken for a press on the launcher.
     */
    private void used() {
        cameBackAt = 0;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) used();
        return super.dispatchTouchEvent(e);
    }

    /** Whether Home goes to Active Frames wherever it is pressed. */
    private boolean homeToFrames() {
        return Prefs.bool(this, Prefs.HOME_TO_FRAMES, false);
    }

    @Override
    protected void onDestroy() {
        apps.removeListener(this);
        tasks.removeListener(this);
        hubStore.removeListener(onHubChanged);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!Intent.ACTION_MAIN.equals(intent.getAction())) return;
        if (intent.getBooleanExtra(HUB, false)) {
            hubAtOnce();
            return;
        }
        // A Home press reaches an activity that is already in front right after pausing it. One
        // that was behind another app was stopped, or (under a see-through window) paused long ago.
        // A gesture that swipes an app away brings the launcher in front before the intent comes:
        // that is a return too, for as long as the swipe may reasonably last.
        long now = SystemClock.uptimeMillis();
        boolean cameBack = cameBackAt != 0 && now - cameBackAt < RETURN_WINDOW_MS;
        boolean wasFront = !returning && !cameBack && now - pausedAt < 400;
        cameBackAt = 0;
        closeTransient();
        if (!wasFront) {
            // Coming back from an app: land on its frame, as minimising does on BB10.
            if (hubProgress > 0) settleHub(false, false);
            // With window animations the frame is prepared in prepareHome(); showing the page
            // here as well covers returns that the system does not animate through the launcher.
            animateReturn = !remoteHome && lastLaunched != null;
            startOnFrames = true;
            backdrop.comeBack(intent);
            showFramesNow();
            return;
        }
        if (homeToFrames() && framesPage.count() > 0) {
            if (hubOpen || hubProgress > 0) settleHub(false, true);
            pager.setCurrent(0, true);
            framesPage.scrollToTop();
        } else if (hubOpen || hubProgress > 0) {
            settleHub(false, true);
        } else if (pager.current() < HOME_PAGE || framesPage.count() == 0) {
            pager.setCurrent(HOME_PAGE, true);
        } else {
            pager.setCurrent(0, true);
        }
    }

    @Override
    public void onEnterAnimationComplete() {
        super.onEnterAnimationComplete();
        backdrop.clear();
    }

    /** Closes whatever is temporarily on top of the home: a panel, search, folder, menu, edit mode. */
    private void closeTransient() {
        Sheet.leave(this);
        if (SideMenu.current() != null) SideMenu.current().dismiss();
        if (search != null) closeSearch();
        if (folder != null) closeFolder();
        if (editMode) setEditMode(false);
    }

    @Override
    public void onBackPressed() {
        if (SideMenu.current() != null) {
            SideMenu.current().dismiss();
        } else if (search != null) {
            closeSearch();
        } else if (folder != null) {
            closeFolder();
        } else if (hubOpen) {
            if (!hub.onBack()) settleHub(false, true);
        } else if (editMode) {
            setEditMode(false);
        } else if (pager.currentView() == widgetsPage) {
            widgetsPage.onBack();
        }
        // Back does nothing else on the home screen.
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && remoteHome && root.getRootWindowInsets() != null) {
            RemoteAnim.setTopInset(root.getRootWindowInsets().getStableInsetTop());
        }
        if (hasFocus && getCurrentFocus() == null && !root.isInTouchMode()) focusCurrentPage();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_CONTACTS) App.get().hub().peopleChanged();
        if (requestCode == REQ_CALENDAR) hub().calendarAnswered();
        widgetsPage.refresh();
        if (requestCode == REQ_CONTACTS && search != null) search.rerun();
    }

    // ---- accessors used by the views -----------------------------------------------------

    public HomeRoot root() {
        return root;
    }

    public Pager pager() {
        return pager;
    }

    /** The pages and the dock, as the one thing that slides aside for the Hub. */
    public View content() {
        return content;
    }

    public Layout layout() {
        return layout;
    }

    public FramesPage frames() {
        return framesPage;
    }

    Hints hints() {
        return hints;
    }

    public DragController drag() {
        return drag;
    }

    public TaskSource tasks() {
        return tasks;
    }

    public int capacity() {
        return cols * rows;
    }

    public boolean editMode() {
        return editMode;
    }

    public float hubProgress() {
        return hubProgress;
    }

    public boolean hubOpen() {
        return hubOpen;
    }

    public boolean overlayOpen() {
        return search != null || folder != null || SideMenu.current() != null;
    }

    public boolean pagerAtFirstPage() {
        return pager.current() == 0 && pager.settled() && pager.getScrollX() == 0;
    }

    /** True when the page in front has more to show above (-1) or below (1), so a swipe that way is its own. */
    public boolean currentPageCanScroll(int direction) {
        View v = pager.currentView();
        return v != null && v.canScrollVertically(direction);
    }

    /** Where the pages end and the dock begins, as a height of the root. */
    public int pagesBottom() {
        int[] page = new int[2];
        int[] all = new int[2];
        pager.getLocationOnScreen(page);
        root.getLocationOnScreen(all);
        return page[1] - all[1] + pager.getHeight();
    }

    /**
     * True when a point of the screen falls on an empty place of the page in front: on the page
     * and not on an icon, a frame, a widget or a key of it.
     */
    public boolean emptyAt(float x, float y) {
        if (editMode || hubProgress > 0f || overlayOpen() || drag.active() || !pager.settled()) return false;
        View page = pager.currentView();
        if (page == null) return false;
        View v = viewAt(page, Math.round(x), Math.round(y), new int[2]);
        if (v == null) return false;
        for (View at = v; at != page; at = (View) at.getParent()) {
            android.view.ViewParent p = at.getParent();
            // What only holds the things of a page, or says that the page is empty, is no thing of it.
            boolean holder = at instanceof android.widget.ScrollView || p instanceof android.widget.ScrollView
                    || at instanceof EmptyState || (p instanceof EmptyState && !(at instanceof KeyButton));
            if (!holder) return false;
        }
        return true;
    }

    /** The innermost view that is shown at a point of the screen, from v down; null when v is not there. */
    private static View viewAt(View v, int x, int y, int[] at) {
        if (v.getVisibility() != View.VISIBLE) return null;
        v.getLocationOnScreen(at);
        if (x < at[0] || y < at[1] || x >= at[0] + v.getWidth() || y >= at[1] + v.getHeight()) return null;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View found = viewAt(g.getChildAt(i), x, y, at);
                if (found != null) return found;
            }
        }
        return v;
    }

    public boolean hubListShowing() {
        return hubOpen && !hub.conversationOpen() && !hub.drawerOpen();
    }

    // ---- widgets ---------------------------------------------------------------------------

    /** Asks which widget to put on the page of widgets. */
    public void addWidget() {
        if (widgetPicker != null && widgetPicker.isShowing()) return;
        widgetPicker = WidgetPicker.show(this, widgetsPage, widgetHost);
    }

    /** False while the page of widgets is off in the settings, as it is at first: its widgets are kept. */
    public boolean widgetsOn() {
        return Prefs.widgetsPage(this);
    }

    /** The page of widgets is there while it is turned on, empty too: it then says how to fill it. */
    private boolean widgetsWanted() {
        return widgetsOn();
    }

    /** The page of widgets is in the pager: its last page. */
    private boolean widgetsShown() {
        return widgetsPage.getParent() == pager;
    }

    /** The page of the most used apps is in the pager with its icons. */
    private boolean frequentShown() {
        return frequentGrid != null && frequentGrid.getParent() == pager;
    }

    /** The page of the most used apps is in the pager, the one after Active Frames: with icons or still empty. */
    private boolean frequentThere() {
        return frequentShown() || (frequentEmpty != null && frequentEmpty.getParent() == pager);
    }

    /** Where the pages of all the apps begin in the pager: after Active Frames and the page of the most used apps. */
    private int firstGrid() {
        return frequentThere() ? HOME_PAGE + 1 : HOME_PAGE;
    }

    /**
     * Pages in the pager: Active Frames, the page of the most used apps when it is there, the
     * pages of apps, and the page of widgets when it is there.
     */
    private int pageCount() {
        return firstGrid() + grids.size() + (widgetsShown() ? 1 : 0);
    }

    /** The pager's page that holds the last page of apps. */
    private int lastGridPage() {
        return firstGrid() + grids.size() - 1;
    }

    /**
     * The page of widgets is in the pager while it is turned on in the settings, at the far
     * right: it comes in as soon as it is turned on, empty at first, and goes when turned off.
     *
     * @param added a widget was just put on it: the pager turns to the page, to show it there
     */
    private void syncWidgetsPage(boolean added) {
        boolean want = widgetsWanted();
        if (want != widgetsShown()) {
            if (want) {
                pager.addView(widgetsPage);
                if (started) widgetHost.start();
            } else {
                boolean onIt = pager.currentView() == widgetsPage;
                pager.removeView(widgetsPage);
                widgetHost.stop();
                if (onIt) pager.setCurrent(Math.max(0, lastGridPage()), false);
            }
            indicator.setWidgets(want);
            indicator.setPages(pageCount());
        }
        if (added && want) {
            if (hubProgress > 0) settleHub(false, false);
            pager.post(() -> pager.setCurrent(pager.indexOfChild(widgetsPage), true));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (widgetHost.onActivityResult(requestCode, resultCode, data)) return;
        super.onActivityResult(requestCode, resultCode, data);
    }

    /** The card of a person (call, text, mail, their conversations), for a contact the search found. */
    public void showPerson(String name, io.github.giannoccarol.mora10.hub.People.Person p) {
        hub().showPerson(name, p);
    }

    public boolean hubRowSwipeAt(float x, float y) {
        return hub().rowSwipeAt(root, x, y);
    }

    public void onHubSwipeRight() {
        hub().onSwipeRight();
    }

    public List<Accounts.Account> peekAccounts() {
        return hub().peekAccounts();
    }

    public GridPage currentGrid() {
        int i = currentGridIndex();
        return i >= 0 && i < grids.size() ? grids.get(i) : null;
    }

    /**
     * Index of the current page among the pages of all the apps, or -1 on Active Frames, on the
     * page of the most used apps and on the page of widgets.
     */
    public int currentGridIndex() {
        int i = pager.current() - firstGrid();
        return i >= 0 && i < grids.size() ? i : -1;
    }

    // ---- apps and pages ------------------------------------------------------------------

    private Set<String> hiddenApps() {
        return Prefs.get(this).getStringSet(Prefs.HIDDEN_APPS, new HashSet<>());
    }

    /** A cold start: the pages were kept out of sight until there was something to show, and come forward now. */
    private void comeForward() {
        if (pager.getAlpha() >= 1f) return;
        pager.setScaleX(0.95f);
        pager.setScaleY(0.95f);
        pager.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE)
                .withEndAction(() -> {
                    // It may have taken over from the search on its way out (dimPages).
                    dimmed = search != null;
                    holdPages();
                }).start();
    }

    @Override
    public void onAppsChanged() {
        boolean coming = false;
        if (drag.active()) drag.cancel();
        // Not a rearrangement of the user's: saved as it is, with what it was before it was cut.
        boolean refitted = layout.fit(capacity(), cols);
        if (layout.reconcile(apps.onHome(), hiddenApps(), capacity()) | refitted) saveLayout();
        if (Frequent.on(this)) Frequent.seed(this, apps, tasks.recent(8));
        syncFrequent(!editMode, false);
        syncPages(false);
        if (startOnApps && !grids.isEmpty()) {
            startOnApps = false;
            pager.setCurrent(startOnFrames ? 0 : HOME_PAGE, false);
            coming = true;
        }
        dock.refresh();
        if (folder != null) {
            if (layout.pageOf(folder.folder()) < 0) closeFolder();
            else folder.bind(folder.folder(), apps, editMode, false);
        }
        tasks.refresh();
        // On Active Frames the frames are waited for as well: they are read after the apps, and the
        // page would say for a moment that nothing is open.
        if (coming && startOnFrames) App.IO.execute(() -> App.MAIN.post(this::comeForward));
        else if (coming) comeForward();
        root.removeCallbacks(warmPages);
        root.postDelayed(warmPages, 600);
    }

    /** Gets the pages that have not been seen yet ready, a few icons at a time, while nothing moves. */
    private final Runnable warmPages = new Runnable() {
        @Override
        public void run() {
            if (isDestroyed()) return;
            if (!pager.settled() || search != null || hubSlide.running() || drag.active()) {
                root.postDelayed(this, 400);
                return;
            }
            for (GridPage g : iconPages()) {
                if (g.warm()) {
                    root.postDelayed(this, 30);
                    return;
                }
            }
        }
    };

    public void saveLayout() {
        // This home is about to be made again from what a file brought back: it must not write over it.
        if (!outdated()) layout.save(this);
    }

    /** An arrangement was brought back from a file since this home was made. */
    private boolean outdated() {
        return madeAfter != Backup.generation();
    }

    @Override
    public void onInstallProgress() {
        for (GridPage g : iconPages()) {
            for (int i = 0; i < g.getChildCount(); i++) ((IconView) g.getChildAt(i)).showProgress();
        }
        if (folder != null) folder.showProgress();
    }

    /** How far the installing or updating of an app has come; -1 when there is none. */
    public float installProgress(AppInfo app) {
        return apps.progress(app);
    }

    /** An app that is on its way cannot be opened: what is installing it is asked to show it. */
    private void openInstaller(AppInfo app) {
        Intent[] ways = {apps.installDetails(app), new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + app.pkg))};
        for (Intent i : ways) {
            if (i == null) continue;
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (RuntimeException e) {
                // It has nothing to show: the next one may.
            }
        }
        Haptics.refuse(root);
        toast(R.string.app_arriving_wait);
    }

    /** A page of icons: a touch on its empty part ends edit mode, a long one brings the home's menu. */
    private GridPage newGrid() {
        GridPage g = new GridPage(this, cols, rows);
        g.setLongClickable(true);
        g.setOnLongClickListener(v -> {
            showHomeMenu();
            return true;
        });
        g.setOnClickListener(v -> {
            if (editMode) setEditMode(false);
        });
        return g;
    }

    // ---- the page of the most used apps --------------------------------------------------

    public GridPage frequentGrid() {
        return frequentShown() ? frequentGrid : null;
    }

    /** What the page shows, in order: the drag moves the entries about in it. */
    public List<Layout.Item> frequentItems() {
        return frequentItems;
    }

    public boolean frequentPinned(String key) {
        return Frequent.pinned(this, key);
    }

    /**
     * Brings the page of the most used apps in line with what it should hold. While it is on in
     * the settings it is the page after Active Frames, and the other pages are one place further:
     * its icons, or with none to show the picture that says what the page is for.
     *
     * @param again work out what it holds anew; false keeps what is on it (while it is arranged)
     */
    private void syncFrequent(boolean again, boolean animate) {
        boolean on = Frequent.on(this) && apps.isLoaded();
        if (!on) {
            frequentItems.clear();
        } else if (again || frequentItems.isEmpty()) {
            frequentItems.clear();
            for (String key : Frequent.page(this, apps, hiddenApps(), capacity())) {
                Layout.Item it = frequentEntries.get(key);
                if (it == null) {
                    it = new Layout.Item();
                    it.key = key;
                    frequentEntries.put(key, it);
                }
                frequentItems.add(it);
            }
        } else {
            // Kept as it is, less what is gone or hidden meanwhile.
            Set<String> hidden = hiddenApps();
            for (int i = frequentItems.size() - 1; i >= 0; i--) {
                String key = frequentItems.get(i).key;
                if (apps.get(key) == null || hidden.contains(key)) frequentItems.remove(i);
            }
        }
        View have = frequentShown() ? frequentGrid : frequentThere() ? frequentEmpty : null;
        View want = null;
        if (on && frequentItems.isEmpty()) {
            if (frequentEmpty == null) makeFrequentEmpty();
            want = frequentEmpty;
        } else if (on) {
            if (frequentGrid == null) frequentGrid = newGrid().frequent();
            want = frequentGrid;
        }
        if (want != have) {
            int at = pager.current();
            boolean onWidgets = pager.currentView() == widgetsPage;
            if (have != null) pager.removeView(have);
            if (want != null) pager.addView(want, HOME_PAGE);
            // The page that was in front stays in front, one place further or nearer; the page
            // of the most used apps that only changes what it shows stays where it is.
            if (have == null && at >= HOME_PAGE) pager.setCurrent(at + 1, false);
            else if (want == null && at > HOME_PAGE) pager.setCurrent(at - 1, false);
            if (onWidgets) pager.setCurrent(pager.indexOfChild(widgetsPage), false);
            indicator.setFrequent(want != null);
            indicator.setPages(pageCount());
            onPagerScroll(pager.current());
            if (want != null && want == frequentEmpty && pager.current() == HOME_PAGE && !root.isInTouchMode()) {
                // The icon that had the focus is gone with the last app: the key takes it.
                focusCurrentPage();
            }
        }
        bindFrequent(animate);
    }

    /** The page of the most used apps while it has none: a picture, what will come, a key to choose some now. */
    private void makeFrequentEmpty() {
        frequentEmptyState = new EmptyState(this, null);
        frequentEmptyState.set(Picture.SPOT_FREQUENT, getString(R.string.frequent_empty),
                getString(R.string.frequent_empty_text));
        frequentEmptyState.action(getString(R.string.frequent_empty_action), this::chooseFrequent);
        frequentEmpty = new FrameLayout(this) {
            @Override
            public View focusSearch(View focused, int direction) {
                // The trackpad leaves the page by its sides as it leaves a page of icons.
                if (direction == FOCUS_LEFT) return focusFromPageEdge(this, 0, -1, focused);
                if (direction == FOCUS_RIGHT) return focusFromPageEdge(this, 0, 1, focused);
                return super.focusSearch(focused, direction);
            }
        };
        frequentEmpty.addView(frequentEmptyState, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        frequentEmpty.setLongClickable(true);
        frequentEmpty.setOnLongClickListener(v -> {
            showHomeMenu();
            return true;
        });
    }

    /** Asks which apps are pinned to the page of the most used apps. */
    private void chooseFrequent() {
        Frequent.choosePinned(this, apps, capacity(), () -> syncFrequent(true, true));
    }

    /** Shows the entries of the page of the most used apps as they are now. */
    public void bindFrequent(boolean animate) {
        if (frequentShown()) frequentGrid.bind(frequentItems, apps, editMode, animate, drag.item());
    }

    /** An icon of the page was put down in another place: it is pinned there, and the page is kept so. */
    public void frequentArranged(Layout.Item moved) {
        ArrayList<String> order = new ArrayList<>();
        for (Layout.Item it : frequentItems) order.add(it.key);
        Frequent.arranged(this, order, moved.key);
    }

    /** Pins an app to the page of the most used apps where it is, or lets it go. */
    private void pinFrequent(String key, boolean on) {
        Layout.Item entry = frequentEntries.get(key);
        int at = entry == null ? -1 : frequentItems.indexOf(entry);
        if (on) {
            // One that is not on the page comes after the ones that are, or takes the last place.
            if (!Frequent.pin(this, key, at >= 0 ? at : Math.min(frequentItems.size(), capacity() - 1), capacity())) {
                Haptics.refuse(root);
                toast(R.string.frequent_full);
                return;
            }
        } else {
            Frequent.unpin(this, key);
        }
        Haptics.toggle(root, on);
        IconView v = at >= 0 && frequentShown() ? frequentGrid.viewFor(entry) : null;
        // Where it stands only its mark changes: one let go stays until its use says otherwise.
        // Pinned from another page, it is brought in.
        if (v != null) v.setPinned(on);
        else syncFrequent(true, true);
    }

    /** Takes an app off the page of the most used apps: it does not come back by being used. */
    private void removeFromFrequent(String key) {
        Frequent.remove(this, key);
        Layout.Item it = frequentEntries.get(key);
        frequentItems.remove(it);
        // With edit mode on the others close the gap and nothing new comes in; else the next one does.
        syncFrequent(!editMode, true);
        if (!frequentShown() && editMode) setEditMode(false);
    }

    /** Makes the pager match the layout: one grid per page, each showing its entries. */
    public void syncPages(boolean animate) {
        if (layout.pages.isEmpty()) layout.pages.add(new ArrayList<>());
        boolean onWidgets = pager.currentView() == widgetsPage;
        while (grids.size() < layout.pages.size()) {
            GridPage g = newGrid();
            grids.add(g);
            // After the other pages of apps, and before the page of widgets, which stays the last.
            pager.addView(g, firstGrid() + grids.size() - 1);
        }
        while (grids.size() > layout.pages.size()) {
            GridPage g = grids.remove(grids.size() - 1);
            pager.removeView(g);
        }
        // A page of apps more or less moves the page of widgets: it stays in front if it was.
        if (onWidgets) pager.setCurrent(pager.indexOfChild(widgetsPage), false);
        else if (pager.current() > lastGridPage()) pager.setCurrent(lastGridPage(), false);
        for (int i = 0; i < grids.size(); i++) {
            grids.get(i).bind(layout.pages.get(i), apps, editMode, animate, drag.item());
        }
        bindFrequent(animate);
        indicator.setFrequent(frequentThere());
        indicator.setWidgets(widgetsShown());
        indicator.setPages(pageCount());
    }

    public int badgeFor(Layout.Item it) {
        if (!Prefs.bool(this, Prefs.SHOW_BADGES, true)) return 0;
        if (!it.isFolder()) {
            AppInfo a = apps.get(it.key);
            return a == null ? 0 : unreadOf(a);
        }
        int n = 0;
        for (String key : it.apps) {
            AppInfo a = apps.get(key);
            if (a != null) n += unreadOf(a);
        }
        return n;
    }

    /** What is unread of an app, in its own profile. */
    public int badgeFor(AppInfo a) {
        return Prefs.bool(this, Prefs.SHOW_BADGES, true) ? unreadOf(a) : 0;
    }

    /** A shortcut carries no count: what is unread belongs to the app it came from. */
    private int unreadOf(AppInfo a) {
        return a.shortcut != null || a.arriving ? 0 : hubStore.unreadFor(a.pkg, a.serial, a.work);
    }

    public int hubUnreadFor(FrameInfo f) {
        AppInfo a = f.app;
        return a != null ? hubStore.unreadFor(a.pkg, a.serial, a.work) : hubStore.unreadFor(f.pkg, 0, false);
    }

    public String hubSnippetFor(FrameInfo f) {
        AppInfo a = f.app;
        return a != null ? hubStore.snippetFor(a.pkg, a.serial, a.work) : hubStore.snippetFor(f.pkg, 0, false);
    }

    private void onHubChanged() {
        indicator.setUnread(hubStore.unreadTotal());
        for (GridPage g : iconPages()) {
            for (int i = 0; i < g.getChildCount(); i++) {
                IconView v = (IconView) g.getChildAt(i);
                v.setBadge(badgeFor(v.item));
            }
        }
        framesPage.refreshHubInfo();
    }

    // ---- icons ---------------------------------------------------------------------------

    /** Every page of icons that is in the pager: the page of the most used apps, then the pages of all of them. */
    private List<GridPage> iconPages() {
        if (!frequentShown()) return grids;
        ArrayList<GridPage> all = new ArrayList<>(grids.size() + 1);
        all.add(frequentGrid);
        all.addAll(grids);
        return all;
    }

    public void onIconClick(IconView v) {
        if (v.item != null && v.item.isFolder()) {
            openFolder(v.item, false);
            return;
        }
        if (editMode && v.frequent && v.item != null) {
            // While the page of the most used apps is arranged, a touch pins an app or lets it
            // go; one picked up with the trackpad is put down.
            if (v.isPicked()) v.setPicked(false);
            else pinFrequent(v.item.key, !Frequent.pinned(this, v.item.key));
            return;
        }
        if (editMode) {
            // In edit mode Enter picks an icon up and puts it down; a touch does nothing.
            if (!root.isInTouchMode()) v.setPicked(!v.isPicked());
            return;
        }
        if (v.app != null) {
            launchApp(v.app, v);
            if (folder != null) closeFolder();
        }
    }

    public void onIconLongPress(IconView v) {
        int[] a = new int[2];
        int[] b = new int[2];
        v.getLocationOnScreen(a);
        root.getLocationOnScreen(b);
        Rect r = new Rect();
        v.iconBounds(r);
        drag.start(v, a[0] - b[0] + r.centerX(), a[1] - b[1] + r.centerY());
    }

    public void onIconDelete(IconView v) {
        if (v.app == null) return;
        if (v.frequent) removeFromFrequent(v.app.key);
        else if (v.app.shortcut != null) removeShortcut(v.app);
        else uninstall(v.app);
    }

    /** Takes a shortcut off the home, after asking: it can only be had again from its app. */
    private void removeShortcut(final AppInfo app) {
        Sheet.confirm(this, getString(R.string.shortcut_remove), getString(R.string.shortcut_remove_text, app.label),
                getString(R.string.shortcut_remove_do), true, () -> {
                    if (folder != null) closeFolder();
                    apps.unpin(app);
                });
    }

    private void uninstall(AppInfo app) {
        Intent i = new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.pkg, null));
        // The app of a work profile is removed from that profile, not from the user's own.
        if (app.work) i.putExtra(Intent.EXTRA_USER, app.user);
        startSafely(i, null);
    }

    public void setEditMode(boolean on) {
        if (editMode == on) return;
        editMode = on;
        pager.setLively(on);
        for (GridPage g : iconPages()) {
            for (int i = 0; i < g.getChildCount(); i++) ((IconView) g.getChildAt(i)).setEdit(on);
        }
        if (folder != null) folder.bind(folder.folder(), apps, on, false);
        if (!on) saveLayout();
    }

    public void showIconMenu(final IconView v) {
        iconMenu(v, false);
    }

    /**
     * An icon was held and let go where it was: its menu comes in over the home, which can be
     * arranged by then. Closed without choosing, the home stays so; anything chosen but "Move"
     * puts it back as it was.
     */
    public void iconHeld(IconView v) {
        iconMenu(v, true);
    }

    private void iconMenu(final IconView v, boolean held) {
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        String title = iconActions(v, held, a);
        if (title == null) return;
        if (held) {
            final String move = getString(R.string.menu_move);
            ArrayList<SideMenu.Action> after = new ArrayList<>();
            for (SideMenu.Action x : a) {
                after.add(move.contentEquals(x.label) ? x : x.before(() -> setEditMode(false)));
            }
            a = after;
        }
        SideMenu.show(root, title, a);
    }

    /** Fills in what can be done with an icon, and gives the name to put over it; null for nothing. */
    private String iconActions(final IconView v, final boolean held, ArrayList<SideMenu.Action> a) {
        final Layout.Item it = v.item;
        // A finger carries the icon itself; without one it is picked up for the arrows.
        final Runnable move = () -> {
            if (held) return;
            if (v.parentFolder == null) pickUp(it);
            else if (v.app != null) pickUpInFolder(v.app.key);
        };
        if (it != null && it.isFolder()) {
            a.add(new SideMenu.Action(Glyph.FOLDER, getString(R.string.open), () -> openFolder(it, false)));
            a.add(new SideMenu.Action(Glyph.COMPOSE, getString(R.string.folder_rename), () -> openFolder(it, true)));
            a.add(new SideMenu.Action(Glyph.FRAMES, getString(R.string.menu_move), move));
            a.add(new SideMenu.Action(Glyph.CLOSE, getString(R.string.folder_dissolve), () -> {
                int page = layout.pageOf(it);
                for (String key : new ArrayList<>(it.apps)) layout.takeOut(it, key, page, layout.pages.get(page).size());
                layout.normalize(capacity());
                saveLayout();
                syncPages(true);
            }));
            return it.title == null ? "" : it.title;
        }
        final AppInfo app = v.app;
        if (app == null) return null;
        SideMenu.Action open = new SideMenu.Action(Glyph.OPEN, getString(R.string.open), () -> launchApp(app, null));
        a.add(open);
        // The places inside the app that it offers, each with its own picture.
        for (final ShortcutInfo s : AppShortcuts.of(apps, app)) {
            open = new SideMenu.Action(Glyph.OPEN, AppShortcuts.label(s), () -> openShortcut(app, s))
                    .icon(AppShortcuts.icon(apps, s, Ui.u(76)));
            a.add(open);
        }
        if (a.size() > 1) open.last();
        if (app.arriving) {
            // There is nothing else to do with an app that is not there yet.
            if (v.parentFolder == null && it != null) {
                a.add(new SideMenu.Action(Glyph.FRAMES, getString(R.string.menu_move), move));
            }
            return app.label;
        }
        // A shortcut has no page of its own in Android's settings, cannot be hidden and is not
        // uninstalled: it is taken off the home.
        final boolean shortcut = app.shortcut != null;
        if (!shortcut) a.add(new SideMenu.Action(Glyph.INFO, getString(R.string.menu_app_info), () -> {
            try {
                apps.launcherApps().startAppDetailsActivity(app.component, app.user, null, null);
            } catch (RuntimeException e) {
                toast(R.string.app_not_found);
            }
        }));
        a.add(new SideMenu.Action(Glyph.IMAGE, getString(R.string.icon_change),
                () -> startActivity(IconActivity.of(this, app))));
        if (Frequent.on(this)) {
            // On its page an app is pinned where it is, let go, or taken off; from any other
            // place it is pinned to that page.
            final boolean pinned = Frequent.pinned(this, app.key);
            a.add(new SideMenu.Action(Glyph.TACK, getString(v.frequent
                    ? (pinned ? R.string.frame_unpin : R.string.frequent_pin_here)
                    : (pinned ? R.string.frequent_unpin : R.string.frequent_pin)),
                    () -> pinFrequent(app.key, !pinned)));
            if (v.frequent) {
                a.add(new SideMenu.Action(Glyph.MINUS, getString(R.string.frequent_remove),
                        () -> removeFromFrequent(app.key)));
            }
        }
        if (v.parentFolder == null && it != null) {
            a.add(new SideMenu.Action(Glyph.FRAMES, getString(R.string.menu_move), move));
        } else if (v.parentFolder != null) {
            final Layout.Item parent = v.parentFolder;
            a.add(new SideMenu.Action(Glyph.FRAMES, getString(R.string.menu_move), move));
            a.add(new SideMenu.Action(Glyph.FOLDER, getString(R.string.folder_remove), () -> {
                int page = Math.max(0, layout.pageOf(parent));
                layout.takeOut(parent, app.key, page, layout.pages.get(page).size());
                layout.normalize(capacity());
                saveLayout();
                closeFolder();
                syncPages(true);
            }));
        }
        if (shortcut) {
            a.add(new SideMenu.Action(Glyph.TRASH, getString(R.string.shortcut_remove), () -> removeShortcut(app))
                    .danger());
            return app.label;
        }
        a.add(new SideMenu.Action(Glyph.EYE_OFF, getString(R.string.menu_hide), () -> {
            HashSet<String> hidden = new HashSet<>(hiddenApps());
            hidden.add(app.key);
            Prefs.get(this).edit().putStringSet(Prefs.HIDDEN_APPS, hidden).apply();
            if (folder != null) closeFolder();
            onAppsChanged();
        }));
        if (!app.system) {
            a.add(new SideMenu.Action(Glyph.TRASH, getString(R.string.menu_uninstall), () -> uninstall(app)).danger());
        }
        return app.label;
    }

    /** Opens a place inside an app, chosen from the menu of its icon. */
    private void openShortcut(AppInfo app, ShortcutInfo s) {
        try {
            if (folder != null) closeFolder();
            apps.launcherApps().startShortcut(s, null, launchOptions(null));
            launched(app);
        } catch (RuntimeException e) {
            // Withdrawn by its app while the menu was open.
            Haptics.refuse(root);
            toast(R.string.app_not_found);
        }
    }

    /** Starts moving an icon with the trackpad: arrows move it, Enter drops it. */
    private void pickUp(Layout.Item it) {
        setEditMode(true);
        root.post(() -> {
            IconView v = viewFor(it);
            if (v != null) {
                v.requestFocus();
                v.setPicked(true);
            }
        });
    }

    /** The same for an app in the open folder: the arrows move it among the others there. */
    private void pickUpInFolder(String key) {
        setEditMode(true);
        root.post(() -> {
            IconView v = folderIcon(key);
            if (v != null) {
                v.requestFocus();
                v.setPicked(true);
            }
        });
    }

    private IconView viewFor(Layout.Item it) {
        for (GridPage g : iconPages()) {
            IconView v = g.viewFor(it);
            if (v != null) return v;
        }
        return null;
    }

    public void showHomeMenu() {
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.SEARCH, getString(R.string.dock_search), () -> openSearch("")));
        a.add(new SideMenu.Action(Glyph.FRAMES, getString(R.string.menu_edit_home), () -> setEditMode(true)));
        if (frequentThere() && pager.current() == HOME_PAGE) {
            a.add(new SideMenu.Action(Glyph.TACK, getString(R.string.set_frequent_pinned), this::chooseFrequent));
        }
        if (widgetsOn()) a.add(new SideMenu.Action(Glyph.PLUS, getString(R.string.widget_add), this::addWidget));
        a.add(new SideMenu.Action(Glyph.IMAGE, getString(R.string.set_wallpaper),
                () -> startSafely(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), null), null)));
        a.add(new SideMenu.Action(Glyph.GEAR, getString(R.string.settings_title),
                () -> startSafely(new Intent(this, SettingsActivity.class), null)));
        a.add(new SideMenu.Action(Glyph.KEY, getString(R.string.set_all),
                () -> startSafely(new Intent(Settings.ACTION_SETTINGS), null)));
        SideMenu.show(root, getString(R.string.app_name), a);
    }

    /** The same on the page of the most used apps: the icon changes place within the page, and is pinned there. */
    private boolean moveFrequentWithKeys(IconView v, int keyCode) {
        int index = frequentItems.indexOf(v.item);
        if (index < 0) return false;
        int last = frequentItems.size() - 1;
        int to;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                to = index - 1;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                to = index + 1;
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                to = index - cols < 0 ? index : index - cols;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                to = index + cols;
                break;
            default:
                return false;
        }
        to = Math.max(0, Math.min(last, to));
        if (to == index) return true;
        Layout.Item it = frequentItems.remove(index);
        frequentItems.add(to, it);
        frequentArranged(it);
        bindFrequent(true);
        IconView moved = frequentGrid.viewFor(it);
        if (moved != null) {
            moved.requestFocus();
            moved.setPicked(true);
        }
        return true;
    }

    private boolean moveWithKeys(IconView v, int keyCode) {
        if (v.frequent) return moveFrequentWithKeys(v, keyCode);
        Layout.Item it = v.item;
        int page = layout.pageOf(it);
        if (page < 0) return false;
        int index = layout.pages.get(page).indexOf(it);
        int size = layout.pages.get(page).size();
        int toPage = page;
        int toIndex = index;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (index > 0) toIndex = index - 1;
                else if (page > 0) {
                    toPage = page - 1;
                    toIndex = layout.pages.get(toPage).size();
                } else return true;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (index < size - 1) toIndex = index + 1;
                else {
                    if (size == 1 && page == layout.pages.size() - 1) return true;
                    toPage = page + 1;
                    toIndex = 0;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (index - cols < 0) return true;
                toIndex = index - cols;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (index + cols > size - 1) toIndex = size - 1;
                else toIndex = index + cols;
                break;
            default:
                return false;
        }
        layout.move(it, toPage, toIndex);
        layout.normalize(capacity());
        syncPages(true);
        int now = layout.pageOf(it);
        if (now >= 0 && pager.current() != now + firstGrid()) pager.setCurrent(now + firstGrid(), true);
        IconView moved = viewFor(it);
        if (moved != null) {
            moved.requestFocus();
            moved.setPicked(true);
        }
        return true;
    }

    /** Called while an icon is held at the screen edge. */
    public void flipPageForDrag(int dir, Layout.Item item) {
        int target = pager.current() + dir;
        // Not onto Active Frames, and not onto the page of the most used apps: it takes no entry of the layout.
        if (target < firstGrid()) return;
        if (target > lastGridPage()) {
            int page = layout.pageOf(item);
            if (item == null || page < 0 || layout.pages.get(page).size() <= 1) return;
            layout.pages.add(new ArrayList<>());
            syncPages(false);
        }
        pager.setCurrent(target, true);
    }

    // ---- folders -------------------------------------------------------------------------

    /** A folder was dropped on another: asks whether the two should be one, and makes them so. */
    public void askMerge(final Layout.Item one, final Layout.Item other) {
        // Two that were never given a name have the same one, which would tell nothing.
        String words = String.valueOf(one.title).equals(String.valueOf(other.title)) ? getString(R.string.folder_merge_same)
                : getString(R.string.folder_merge_text, one.title, other.title);
        Sheet.confirm(this, getString(R.string.folder_merge), words,
                getString(R.string.folder_merge_do), false, () -> {
                    if (layout.pageOf(one) < 0 || layout.pageOf(other) < 0) return;
                    layout.merge(one, other);
                    layout.normalize(capacity());
                    saveLayout();
                    syncPages(true);
                    IconView v = iconFor(other);
                    if (v != null) {
                        v.pop();
                        Haptics.done(v);
                    }
                });
    }

    public void openFolder(Layout.Item it, boolean rename) {
        boolean fresh = folder == null;
        if (fresh) {
            folder = new FolderOverlay(this);
            root.addView(folder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        folder.bind(it, apps, editMode, rename);
        if (fresh) folder.enter(iconRect(viewFor(it)));
    }

    public void closeFolder() {
        if (folder == null) return;
        final FolderOverlay f = folder;
        final Layout.Item item = f.folder();
        folder = null;
        hideKeyboard(f);
        saveLayout();
        syncPages(false);
        // Back into its icon, wherever that is now; the icon takes it with a small swell.
        final IconView icon = viewFor(item);
        f.leave(pager.current() == 0 ? null : iconRect(icon), () -> {
            root.removeView(f);
            if (icon != null && icon.isAttachedToWindow()) icon.pop();
        });
        if (!root.isInTouchMode()) {
            if (icon != null) icon.requestFocus();
            else focusCurrentPage();
        }
    }

    /** The artwork of an icon in the root's coordinates, or null when the icon is not on screen. */
    private Rect iconRect(IconView v) {
        if (v == null || !v.isAttachedToWindow() || v.getWidth() == 0) return null;
        int[] a = new int[2];
        int[] b = new int[2];
        v.getLocationOnScreen(a);
        root.getLocationOnScreen(b);
        Rect r = new Rect();
        v.iconBounds(r);
        r.offset(a[0] - b[0], a[1] - b[1]);
        return r;
    }

    /** The view of a layout entry on the home pages, or null. */
    public IconView iconFor(Layout.Item it) {
        return it == null ? null : viewFor(it);
    }

    /** The folder that is open, or null. */
    public FolderOverlay openedFolder() {
        return folder;
    }

    /** The view of an app in the open folder, or null. */
    public IconView folderIcon(String key) {
        return folder == null ? null : folder.iconFor(key);
    }

    public boolean folderContains(float x, float y) {
        return folder != null && folder.contains(x, y);
    }

    // ---- launching -----------------------------------------------------------------------

    /**
     * Opens an app the BB10 way: the home moves to Active Frames, the app takes the first frame,
     * and the frame grows to fill the screen. It is the way home, played backwards.
     */
    public void launchApp(final AppInfo app, View source) {
        if (app.arriving) {
            openInstaller(app);
            return;
        }
        if (app.paused) {
            // Its work profile is paused: nothing of it opens until the profile is turned on.
            Sheet.confirm(this, getString(R.string.work_paused), getString(R.string.work_paused_text, app.label),
                    getString(R.string.work_turn_on), false, () -> {
                        if (!apps.resume(app)) toast(R.string.app_not_found);
                    });
            return;
        }
        open(app, source, from -> startApp(app, from));
    }

    /**
     * Opens what a key of the home asks for, the phone or the camera for one, as an app is opened:
     * in the frame of the app that takes it. Where the system would ask which app, or when it is
     * not asked by a key, it just opens.
     *
     * @param source the key; null for a gesture or a letter
     */
    public void launchIntent(final Intent intent, View source) {
        AppInfo app = source == null ? null : takerOf(intent);
        if (app == null) startSafely(intent, source);
        else open(app, source, from -> startSafely(intent, from));
    }

    /** The app that the system would open for this, or null when that is not one app alone. */
    private AppInfo takerOf(Intent intent) {
        ResolveInfo r = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null || r.activityInfo == null) return null;
        // One package can have two icons, the phone and the contacts: the one that is meant first.
        AppInfo named = apps.get(new ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToShortString());
        return named != null ? named : apps.forPackage(r.activityInfo.packageName);
    }

    /** Starts something, growing out of this view. */
    private interface Start {
        boolean from(View source);
    }

    private void open(final AppInfo app, View source, final Start start) {
        if (!Prefs.bool(this, Prefs.LAUNCH_VIA_FRAMES, true)) {
            if (start.from(source)) launched(app);
            return;
        }
        if (launchingFrame != null) return;
        if (search != null) closeSearch();
        if (editMode) setEditMode(false);
        if (hubProgress > 0) settleHub(false, false);
        launched(app);

        ArrayList<FrameInfo> order = new ArrayList<>(framesPage.frames());
        FrameInfo frame = null;
        for (int k = 0; k < order.size(); k++) {
            if (app.owner.equals(order.get(k).owner)) {
                frame = order.get(k);
                break;
            }
        }
        if (frame == null) {
            // A shortcut opens inside the app it came from: the frame is that app's.
            AppInfo host = app.shortcut != null ? apps.hostOf(app) : app;
            if (host == null) host = app;
            frame = new FrameInfo();
            frame.pkg = app.pkg;
            frame.owner = app.owner;
            frame.component = host.component;
            frame.app = host;
            frame.label = host.label;
        }
        // A pinned app opens where it is pinned; any other takes the first place after the pinned ones.
        final int place = TaskSource.promote(order, frame);
        while (order.size() > TaskSource.MAX_FRAMES) order.remove(order.size() - 1);

        final FrameInfo target = frame;
        final ArrayList<FrameInfo> shown = order;
        launchingFrame = target;
        final boolean wasOnFrames = pager.current() == 0;
        // The icon that was touched, where it is now: it flies from here into its frame.
        Bitmap sprite = null;
        Bitmap becomes = null;
        Rect from = null;
        Dock.Button key = null;
        if (source != null && source.isAttachedToWindow() && source.getWidth() > 0) {
            if (source instanceof IconView) {
                sprite = ((IconView) source).snapshot();
                from = sourceRect(source);
            } else if (source instanceof Dock.Button && Motion.on()) {
                // A key of the bottom row: its mark turns into the icon of the app on the way.
                key = (Dock.Button) source;
                sprite = key.snapshot();
                if (key.marked() && target.app != null) becomes = target.app.icon;
                from = sourceRect(source);
            }
        }
        // A picture of the page of icons as it is, without the icon that flies: it is left
        // where the page was and clears away, so the page is not simply cut off the screen.
        Bitmap leaving = null;
        Rect leavingAt = null;
        View page = pager.currentView();
        if (!wasOnFrames && Motion.on() && page != null && page.getWidth() > 0 && page.getHeight() > 0) {
            boolean hole = source instanceof IconView && ((IconView) source).parentFolder == null;
            if (hole) ((IconView) source).setHole(true);
            try {
                leaving = Bitmap.createBitmap(page.getWidth() / 2, page.getHeight() / 2, Bitmap.Config.ARGB_8888);
                android.graphics.Canvas c = new android.graphics.Canvas(leaving);
                c.scale(0.5f, 0.5f);
                page.draw(c);
                int[] at = new int[2];
                pager.getLocationOnScreen(at);
                leavingAt = new Rect(at[0], at[1], at[0] + page.getWidth(), at[1] + page.getHeight());
            } catch (RuntimeException | OutOfMemoryError e) {
                leaving = null;
            }
            if (hole) ((IconView) source).setHole(false);
        }
        showFramesNow();
        // Out of sight they changed place already: coming into sight they only light up.
        framesPage.bind(shown, wasOnFrames);
        if (!wasOnFrames && Motion.on()) {
            framesPage.animate().cancel();
            framesPage.setAlpha(0f);
            framesPage.animate().alpha(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
            if (leaving != null) root.leave(leaving, leavingAt, Motion.CLOSE);
        }
        if (sprite != null && framesPage.getWidth() > 0) {
            Rect slot = new Rect();
            Rect to = new Rect();
            framesPage.slotOnScreen(place, slot);
            // The frames are a page to the left of the one in sight: where the slot will be.
            if (!wasOnFrames) slot.offset(pager.getScrollX(), 0);
            boolean picture = target.thumb != null;
            String line = picture ? null : hubSnippetFor(target);
            FrameView.artIn(slot, picture, line, to);
            FrameView waits = picture ? null : framesPage.viewFor(target.key());
            if (waits != null) waits.setAwaiting(true);
            final Dock.Button left = key;
            if (left != null) left.away(true);
            root.fly(sprite, becomes, from, to, picture, Motion.OPEN, () -> {
                if (waits != null) waits.setAwaiting(false);
                if (left != null) left.away(false);
            });
        }
        // Long enough to see the frame all but arrive, short enough not to feel like waiting.
        root.postDelayed(() -> {
            if (launchingFrame != target) return;
            FrameView v = framesPage.viewFor(target.key());
            if (!start.from(v)) {
                launchingFrame = null;
                tasks.refresh();
            }
        }, Motion.CLOSE);
    }

    /** Starts an app in the profile it belongs to: its own, or the work profile. */
    private boolean startApp(AppInfo app, View source) {
        if (app.shortcut != null) {
            try {
                // Only the system knows what a shortcut opens, and it opens it for the home app.
                Rect from = source != null && source.isAttachedToWindow() ? sourceRect(source) : null;
                apps.launcherApps().startShortcut(app.pkg, app.shortcut, from, launchOptions(source), app.user);
                return true;
            } catch (RuntimeException e) {
                Haptics.refuse(root);
                toast(R.string.app_not_found);
                return false;
            }
        }
        if (!app.work) {
            return startSafely(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.component)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED), source);
        }
        try {
            // Only the system starts something in another profile, and it does it for the home app.
            Rect from = source != null && source.isAttachedToWindow() ? sourceRect(source) : null;
            apps.launcherApps().startMainActivity(app.component, app.user, from, launchOptions(source));
            return true;
        } catch (RuntimeException e) {
            Haptics.refuse(root);
            toast(R.string.app_not_found);
            return false;
        }
    }

    /**
     * @param owner the app's package in its profile ({@link AppInfo#owner}); the package alone
     *     for an app of the user's own profile
     */
    public void noteExternalLaunch(String owner) {
        lastLaunched = owner;
        tasks.noteLaunch(owner);
        AppInfo a = apps.forOwner(owner);
        if (a != null) Frequent.used(this, a.key);
    }

    /**
     * An app or a shortcut was opened by its icon: its frame is the one a return lands on, and
     * it counts for the page of the most used apps. A shortcut counts as itself, not as its app.
     */
    private void launched(AppInfo app) {
        lastLaunched = app.owner;
        tasks.noteLaunch(app.owner);
        Frequent.used(this, app.key);
    }

    /** The same for something opened from the Hub, which knows the profile by its serial number. */
    public void noteExternalLaunch(String pkg, long serial) {
        noteExternalLaunch(apps.ownerOf(pkg, serial));
    }

    public boolean startSafely(Intent intent, View source) {
        try {
            if (intent.getComponent() == null || !getPackageName().equals(intent.getComponent().getPackageName())) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            startActivity(intent, launchOptions(source));
            // A screen of the launcher itself rises over the home, which stays where it is.
            if (intent.getComponent() != null && getPackageName().equals(intent.getComponent().getPackageName())) {
                overridePendingTransition(R.anim.rise_enter, R.anim.stay);
            }
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Haptics.refuse(root);
            toast(R.string.app_not_found);
            return false;
        }
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }

    /** Where on screen a launch should appear to grow from. */
    private Rect sourceRect(View source) {
        int[] loc = new int[2];
        source.getLocationOnScreen(loc);
        Rect r = new Rect();
        if (source instanceof IconView) {
            ((IconView) source).iconBounds(r);
            r.offset(loc[0], loc[1]);
        } else if (source instanceof Dock.Button) {
            ((Dock.Button) source).art(r);
            r.offset(loc[0], loc[1]);
        } else if (source instanceof FrameView) {
            r.set(loc[0], loc[1], loc[0] + source.getWidth(), loc[1] + source.getHeight() - FrameView.footer());
        } else {
            r.set(loc[0], loc[1], loc[0] + source.getWidth(), loc[1] + source.getHeight());
        }
        return r;
    }

    private Bundle launchOptions(View source) {
        if (source == null || !source.isAttachedToWindow()) return null;
        Rect r = sourceRect(source);
        if (Priv.canRemoteAnimate(this)) {
            Bundle b = RemoteAnim.launchOptions(r);
            if (b != null) return b;
        }
        int[] loc = new int[2];
        source.getLocationOnScreen(loc);
        return ActivityOptions.makeScaleUpAnimation(source, r.left - loc[0], r.top - loc[1], r.width(), r.height())
                .toBundle();
    }

    // ---- active frames -------------------------------------------------------------------

    @Override
    public void onFramesChanged(List<FrameInfo> frames) {
        // While an app is on its way out of its frame the grid is left as it was arranged for it.
        if (launchingFrame != null) return;
        // While one is carried by hand they are in the order it is given; it asks for the list after.
        if (framesPage.arranging()) return;
        framesPage.bind(frames, started);
        if (animateReturn && started) {
            animateReturn = false;
            final FrameView v = framesPage.viewForTask(-1, lastLaunched);
            if (v != null) growIntoPlace(v);
        }
    }

    /**
     * Unprivileged stand-in for the minimise animation: the frame of the app just left starts as
     * large as the page and goes to its slot, while the others light up around it. The window
     * itself is animated by the system.
     */
    private void growIntoPlace(FrameView v) {
        if (v.getWidth() == 0) return;
        float s = pager.getWidth() / (float) v.getWidth();
        v.animate().cancel();
        v.setPivotX(0);
        v.setPivotY(0);
        v.setScaleX(s);
        v.setScaleY(s);
        v.setTranslationX(-v.getLeft());
        v.setTranslationY(-v.getTop());
        v.setTranslationZ(Ui.u(8));
        v.setAlpha(0.6f);
        v.animate().scaleX(1f).scaleY(1f).translationX(0).translationY(0).alpha(1f).setDuration(Motion.OPEN)
                .setInterpolator(Motion.CURVE).withEndAction(() -> v.setTranslationZ(0)).start();
        framesPage.lightAround(v);
    }

    public void openFrame(FrameView v) {
        FrameInfo f = v.info;
        if (f.app != null && f.app.paused) {
            launchApp(f.app, v);
            return;
        }
        Bundle opts = launchOptions(v);
        String owner = f.owner != null ? f.owner : f.pkg;
        lastLaunched = owner;
        tasks.noteLaunch(owner);
        // Going back to an app that is open is using it.
        if (f.app != null) Frequent.used(this, f.app.key);
        if (f.taskId >= 0) {
            if (Priv.canStartFromRecents(this) && Priv.startFromRecents(f.taskId, opts)) return;
            try {
                ((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).moveTaskToFront(f.taskId, 0, opts);
                return;
            } catch (RuntimeException ignored) {
                // Fall through to a plain launch.
            }
        }
        if (f.app != null) {
            startApp(f.app, v);
            return;
        }
        Intent i = getPackageManager().getLaunchIntentForPackage(f.pkg);
        if (i == null) {
            toast(R.string.app_not_found);
            return;
        }
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i, opts);
        } catch (ActivityNotFoundException | SecurityException e) {
            toast(R.string.app_not_found);
        }
    }

    public void closeFrame(final FrameView v) {
        final FrameInfo f = v.info;
        if (f.resting) return;
        Haptics.tick(v);
        if (f.pinned) {
            // A pinned app is closed and its frame stays where it is, empty.
            v.animate().alpha(0.4f).setDuration(Motion.TOUCH).setInterpolator(Motion.CURVE)
                    .withEndAction(() -> tasks.close(f)).start();
            return;
        }
        v.animate().scaleX(0.86f).scaleY(0.86f).alpha(0f).setDuration(Motion.CLOSE).setInterpolator(Motion.CURVE)
                .withEndAction(() -> tasks.close(f)).start();
    }

    /** What can be done with a frame that is held: open it, pin it or let it go, close it. */
    public void showFrameMenu(final FrameView v) {
        final FrameInfo f = v.info;
        if (f == null) return;
        Haptics.hold(v);
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.OPEN, getString(R.string.open), () -> openFrame(v)));
        final String owner = f.owner != null ? f.owner : f.pkg;
        if (f.pinned) {
            a.add(new SideMenu.Action(Glyph.TACK, getString(R.string.frame_unpin), () -> tasks.setPinned(owner, false)));
        } else if (f.app != null) {
            a.add(new SideMenu.Action(Glyph.TACK, getString(R.string.frame_pin), () -> {
                if (tasks.canPin()) {
                    tasks.setPinned(owner, true);
                } else {
                    Haptics.refuse(v);
                    Toast.makeText(this, getString(R.string.frame_pin_full, TaskSource.MAX_PINNED), Toast.LENGTH_SHORT)
                            .show();
                }
            }));
        }
        // With a finger the frame is carried there; without one, the arrows take it.
        if (!root.isInTouchMode() && framesPage.count() > 1) {
            a.add(new SideMenu.Action(Glyph.FRAMES, getString(R.string.menu_move),
                    () -> root.post(() -> framesPage.pickUp(v))));
        }
        if (f.app != null) {
            final AppInfo app = f.app;
            a.add(new SideMenu.Action(Glyph.INFO, getString(R.string.menu_app_info), () -> {
                try {
                    apps.launcherApps().startAppDetailsActivity(app.component, app.user, null, null);
                } catch (RuntimeException e) {
                    toast(R.string.app_not_found);
                }
            }));
        }
        if (!f.resting) a.add(new SideMenu.Action(Glyph.CLOSE, getString(R.string.close), () -> closeFrame(v)));
        SideMenu.show(root, f.label, a);
    }

    public void showFrames() {
        closeTransient();
        if (hubProgress > 0) settleHub(false, true);
        pager.setCurrent(0, true);
        if (!root.isInTouchMode()) focusCurrentPage();
    }

    private void showFramesNow() {
        pager.setCurrent(0, false);
        framesPage.scrollToTop();
    }

    public void focusAfterFramesEmpty() {
        if (pager.current() == 0 && grids.size() > 0) {
            pager.setCurrent(HOME_PAGE, true);
            focusCurrentPage();
        }
    }

    @Override
    public Rect prepareHome(int taskId) {
        closeTransient();
        if (SystemClock.uptimeMillis() - pulledAt > 1000) {
            hubSlide.stop();
            setHubProgress(0f);
            root.hubRests();
            setHubOpen(false);
        }
        showFramesNow();
        // The app that is being left becomes the first frame after the pinned ones, or goes back
        // to its own place if it is pinned; make room for it straight away.
        ArrayList<FrameInfo> order = new ArrayList<>(framesPage.frames());
        int place = 0;
        while (place < order.size() && order.get(place).pinned) place++;
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i).taskId == taskId) {
                if (order.get(i).owner != null) tasks.noteLeft(order.get(i).owner);
                place = TaskSource.promote(order, order.get(i));
                break;
            }
        }
        framesPage.bind(order, true);
        tasks.refresh();
        Rect r = new Rect();
        framesPage.slotOnScreen(place, r);
        r.bottom -= FrameView.footer();
        return r;
    }

    @Override
    public void homeFinished(final int taskId) {
        final Runnable reload = () -> {
            FrameView v = framesPage.viewForTask(taskId, null);
            if (v != null) tasks.loadThumb(v.info, v::invalidate);
        };
        reload.run();
        // The system stores the new screenshot a moment after the window is gone.
        App.MAIN.postDelayed(reload, 450);
        tasks.refresh();
    }

    // ---- hub -----------------------------------------------------------------------------

    /**
     * Pulled in from the edge of another app ({@link EdgePeek}): the Hub is simply there, under the
     * ground that came in with the finger. The app that is left behind has its frame.
     */
    private void hubAtOnce() {
        cameBackAt = 0;
        pulledAt = SystemClock.uptimeMillis();
        closeTransient();
        startOnFrames = true;
        showFramesNow();
        hub();
        hubSlide.stop();
        root.hubRests();
        setHubProgress(1f);
        finishHub(true, false);
        // Not before Android has finished sending the app away under it.
        root.postDelayed(EdgePeek::arrived, 350);
    }

    /**
     * The Hub as it is now, drawn while the home is out of sight.
     *
     * @param width of the screen: a home that was laid out for another has no picture to give
     * @param at is given where on the screen it belongs
     */
    android.graphics.Picture pictureOfHub(int width, int[] at) {
        int w = root.getWidth();
        int h = root.getHeight();
        if (hub == null || isDestroyed() || w != width || h == 0) return null;
        hub.refresh();
        // Out of sight nothing is laid out by itself.
        hub.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        hub.layout(0, 0, w, h);
        root.getLocationInWindow(at);
        android.graphics.Picture p = new android.graphics.Picture();
        hub.draw(p.beginRecording(w, h));
        p.endRecording();
        return p;
    }


    public void setHubProgress(float p) {
        hubProgress = p;
        if (p < 1f) setSolid(false);
        int w = root.getWidth() > 0 ? root.getWidth() : Ui.screenW;
        if (hub != null || p > 0f) {
            // Out of sight it keeps its size, so that it does not have to be laid out as it comes in.
            boolean near = p > 0f || hubAwaited;
            hub().setVisibility(near ? View.VISIBLE : View.INVISIBLE);
            hub.setTranslationX(Motion.px((p - 1f) * w));
            Motion.hold(hub, near && p < 1f);
        }
        // The home, and what a held swipe up has brought in (HomeRoot), go with the Hub.
        root.hubMoved();
        tintStatusBar(p);
        indicator.setPosition(pagerPosition - p);
        holdPages();
        root.invalidate();
    }

    /** A finger is on the edge the Hub comes in from. */
    private boolean hubAwaited;

    /**
     * A finger has come down on the edge the Hub comes in from, or has left it. The pictures the
     * two go by as (see holdPages) are made while the finger has not moved yet: made with the
     * first step, both at once, they would hold it up.
     */
    void awaitHub(boolean on) {
        if (hubAwaited == on || hub == null) return;
        hubAwaited = on;
        if (hubProgress == 0f && !hubSlide.running()) setHubProgress(0f);
    }

    public void cancelHubAnimation() {
        hubSlide.stop();
    }

    /** The Hub is on its way in or out by itself. */
    boolean hubMoving() {
        return hubSlide.running();
    }

    public void openHub(boolean fromKeys) {
        closeTransient();
        settleHub(true, fromKeys);
    }

    public void closeHub(boolean fromKeys) {
        settleHub(false, fromKeys);
    }

    public void settleHub(boolean open, boolean fromKeys) {
        settleHub(open, fromKeys, 0f);
    }

    /** @param speed of the finger that lets the Hub go, in pixels a second to the right */
    void settleHub(final boolean open, final boolean fromKeys, float speed) {
        float own = hubSlide.speed();
        root.takeStrip();
        float target = open ? root.hubWay() : 0f;
        if (root.hubReach() == target || (open && hubProgress == 1f)) {
            hubSlide.stop();
            finishHub(open, fromKeys);
            return;
        }
        hubSlide.hold(root.hubReach());
        hubSlide.to(target, open ? Motion.OPEN : Motion.CLOSE, speed != 0f ? speed : own,
                () -> finishHub(open, fromKeys));
    }

    /** The Hub covers the home while it is open: nothing of the home takes the focus from under it. */
    private void setHubOpen(boolean open) {
        hubOpen = open;
        hubLetter = null;
        content.setDescendantFocusability(open ? ViewGroup.FOCUS_BLOCK_DESCENDANTS : ViewGroup.FOCUS_BEFORE_DESCENDANTS);
    }

    /** The window is opaque: see {@link #setSolid}. */
    private boolean solid;
    private final Runnable makeSolid = () -> setSolid(true);

    /**
     * Tells the system whether something of the wallpaper shows. The home is a see-through window
     * over it, and the graphics card lays the one and mixes in the other at every frame. With the
     * Hub over all of it there is nothing to see through: the wallpaper is left out, and a frame
     * costs about half. The system only marks the window, it does not make it again.
     */
    private void setSolid(boolean on) {
        App.MAIN.removeCallbacks(makeSolid);
        if (solid == on) return;
        solid = on;
        getWindow().setFormat(on ? PixelFormat.OPAQUE : PixelFormat.UNKNOWN);
    }

    private void finishHub(boolean open, boolean fromKeys) {
        boolean was = hubOpen;
        // Not before the last picture with some of the home in it has left the screen.
        App.MAIN.removeCallbacks(makeSolid);
        if (open) App.MAIN.postDelayed(makeSolid, 120);
        setHubOpen(open);
        root.hubRests();
        if (open) {
            hub().onShown(fromKeys);
        } else if (hub != null && (was || hub.hasFocus())) {
            hub.onHidden();
            if (!root.isInTouchMode() || fromKeys) focusCurrentPage();
        }
    }

    public void openHubItem(HubItem it) {
        openHubItem(it, 0);
    }

    /** Opens an entry of the Hub; with a time, at the message of that time. */
    public void openHubItem(HubItem it, long at) {
        openHub(true);
        hub().show(it, at);
    }

    // ---- search --------------------------------------------------------------------------

    public void openSearch(String initial) {
        if (search == null) {
            closeTransient();
            pinContent();
            // However the search starts, it comes in the same way: its bar rises from under the
            // edge at its full width, with the keyboard, while the marks of the pages clear and
            // the pages dim. What is typed meanwhile goes into it.
            indicator.startSearch();
            dimPages(true);
            search = nextSearch != null && nextSearch.madeWith(Look.get(this)) ? nextSearch : new SearchOverlay(this);
            nextSearch = null;
            root.addView(search, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            search.enter();
        }
        search.open(initial);
        // A search that was not started by typing asks for the on-screen keyboard. With a physical
        // keyboard attached the system shows it only if the user has asked for that in its settings.
        if (initial.isEmpty()
                || getResources().getConfiguration().keyboard != android.content.res.Configuration.KEYBOARD_QWERTY) {
            showKeyboard(search.field());
        }
    }

    /** The search that opens next, made ahead: its field alone takes longer than a frame lasts. */
    private SearchOverlay nextSearch;

    /** Makes the next search, once the phone has nothing else to do. */
    private void readySearch() {
        Looper.myQueue().addIdleHandler(() -> {
            if (nextSearch == null && !isDestroyed()) nextSearch = new SearchOverlay(this);
            return false;
        });
    }

    /** The search goes back under the edge, all of it together, and the home lights up again. */
    public void closeSearch() {
        if (search == null) return;
        final SearchOverlay s = search;
        search = null;
        armedKey = 0;
        tintStatusBar(hubProgress);
        dimPages(false);
        hideKeyboard(s);
        s.release();
        indicator.endSearch();
        s.leave(() -> {
            root.removeView(s);
            readySearch();
        });
        if (!root.isInTouchMode()) focusCurrentPage();
        // The home takes its own size again once the keyboard has gone; at the latest, soon.
        if (root.getHeight() >= content.getHeight()) unpinContent();
        else App.MAIN.postDelayed(this::unpinContent, 900);
    }

    /**
     * The search has nothing behind it: the pages step back while it is up, so that icons do not
     * show through between its bar and its cards. The wallpaper is left as it is.
     */
    private void dimPages(boolean dim) {
        dimmed = true;
        holdPages();
        pager.animate().alpha(dim ? 0.28f : 1f).setDuration(dim ? Motion.OPEN : Motion.CLOSE)
                .setInterpolator(Motion.CURVE)
                .withEndAction(dim ? null : () -> {
                    dimmed = false;
                    holdPages();
                }).start();
    }

    /**
     * The pages go as one picture while something carries them along (the Hub, the menu, the peek)
     * and for as long as the search has them see-through: they are not drawn again under it at
     * every letter.
     */
    void holdPages() {
        Motion.hold(pager, dimmed || (hubProgress > 0f || hubAwaited) && hubProgress < 1f || root.carrying());
    }

    /**
     * Keeps the home at the size it has now. The search has no backdrop, and the on-screen
     * keyboard shrinks the window: without this the pages in view behind the search would be
     * squeezed into what is left above the keyboard.
     */
    private void pinContent() {
        if (contentPinned || content.getHeight() == 0) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) content.getLayoutParams();
        lp.height = content.getHeight();
        lp.gravity = android.view.Gravity.TOP;
        content.setLayoutParams(lp);
        contentPinned = true;
    }

    private void unpinContent() {
        if (!contentPinned || search != null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) content.getLayoutParams();
        lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
        content.setLayoutParams(lp);
        contentPinned = false;
    }

    public void showKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        v.post(() -> imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT));
    }

    public void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    // ---- dock, indicator, pager ----------------------------------------------------------

    @Override
    public void onDockAction(String action, View source) {
        Shortcuts.run(this, action, source);
    }

    @Override
    public void onDockConfigure(final int which) {
        Shortcuts.choose(this, getString(which == Dock.LEFT ? R.string.set_dock_left : R.string.set_dock_right), false,
                Dock.action(this, which), action -> {
                    Prefs.put(this, which == Dock.LEFT ? Dock.PREF_LEFT : Dock.PREF_RIGHT, action);
                    dock.refresh();
                });
    }

    @Override
    public void onIndicatorTap(int position) {
        if (position < 0) openHub(false);
        else if (position == pager.current() && hubProgress == 0f) {
            // The mark of the page that is in front: it says that it is this one.
            pager.beat();
        } else {
            if (hubProgress > 0) settleHub(false, false);
            pager.setCurrent(position, true);
        }
    }

    @Override
    public void onIndicatorScrub(int position) {
        if (hubProgress > 0) settleHub(false, false);
        pager.setCurrent(position, true);
    }

    @Override
    public void onIndicatorHold() {
        if (search == null && !editMode && !drag.active()) openSearch("");
    }

    @Override
    public void onPagerScroll(float position) {
        pagerPosition = position;
        indicator.setPosition(position - hubProgress);
    }

    @Override
    public void onPageKept() {
        hints.missed(Hints.FARTHER);
    }

    @Override
    public void onPageSelected(int page) {
        hints.right(Hints.FARTHER);
        widgetsPage.setShown(started && pager.currentView() == widgetsPage);
        View focus = getCurrentFocus();
        if (focus != null && !root.isInTouchMode() && isInside(focus, pager) && !isInside(focus, pager.currentView())) {
            focusCurrentPage();
        }
    }

    private static boolean isInside(View v, View ancestor) {
        for (Object p = v; p instanceof View; p = ((View) p).getParent()) {
            if (p == ancestor) return true;
        }
        return false;
    }

    /** True when the settings give something to do to a gesture on the pages (Prefs.GESTURE_UP and the others). */
    public boolean hasGesture(String which) {
        return Prefs.gesture(this, which) != null;
    }

    /** A swipe up or down on a page, or a double touch on an empty place of it: does what the settings say. */
    public void onGesture(String which) {
        hints.right(Hints.STRAIGHTER);
        if (Prefs.GESTURE_UP.equals(which)) hints.right(Hints.HIGHER);
        Shortcuts.run(this, Prefs.gesture(this, which));
    }

    // ---- focus (trackpad) ----------------------------------------------------------------

    public void focusCurrentPage() {
        View page = pager.currentView();
        View target = null;
        if (page == framesPage) target = framesPage.firstFrame();
        else if (page == frequentEmpty) target = frequentEmptyState.key();
        else if (page == widgetsPage) target = widgetsPage.firstCard();
        else if (page instanceof GridPage) target = ((GridPage) page).viewAt(0);
        if (target == null) target = dock.button(Dock.LEFT);
        target.requestFocus();
    }

    /**
     * Trackpad moved past the left or right edge of a page: a page of icons, the page of the
     * most used apps while it is empty, the page of widgets. The page next to it takes the
     * focus, when it has something to take it.
     */
    public View focusFromPageEdge(View page, int row, int dir, View focused) {
        int at = pager.indexOfChild(page) + dir;
        if (at < 0 || at >= pager.getChildCount()) return focused;
        View next = pager.getChildAt(at);
        View v;
        if (next == framesPage) {
            v = framesPage.firstFrame();
            if (v == null) {
                // Nothing is open: past the first page of icons there is the Hub.
                openHub(true);
                return focused;
            }
        } else if (next instanceof GridPage) {
            v = ((GridPage) next).entryFocus(row, dir);
        } else if (next == frequentEmpty) {
            v = frequentEmptyState.key();
        } else {
            v = next == widgetsPage ? widgetsPage.firstCard() : null;
        }
        if (v == null) return focused;
        pager.setCurrent(at, true);
        return v;
    }

    /** Trackpad moved past the left edge of the page of widgets: back to the last page of apps. */
    public View focusFromWidgetsEdge(View focused) {
        return focusFromPageEdge(widgetsPage, 0, -1, focused);
    }

    public View focusFromFramesEdge(View focused) {
        return focusFromPageEdge(framesPage, 0, 1, focused);
    }

    public View focusDock(int col, int ofCols, View focused) {
        return dock.button(col * 2 < ofCols ? Dock.LEFT : Dock.RIGHT);
    }

    /** Trackpad moved up from a dock key. */
    public View focusFromDock(int which, View focused) {
        View page = pager.currentView();
        if (page == framesPage) {
            View f = framesPage.firstFrame();
            return f != null ? f : focused;
        }
        if (page instanceof GridPage) {
            GridPage g = (GridPage) page;
            int n = g.getChildCount();
            if (n == 0) return focused;
            int lastRow = ((n - 1) / g.cols()) * g.cols();
            int col = which == Dock.LEFT ? 0 : g.cols() - 1;
            return g.getChildAt(Math.min(n - 1, lastRow + col));
        }
        return focused;
    }

    // ---- keys ----------------------------------------------------------------------------

    private static boolean isTypingKey(KeyEvent e) {
        if (e.isCtrlPressed() || e.isMetaPressed()) return false;
        int code = e.getKeyCode();
        if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_SPACE || code == KeyEvent.KEYCODE_TAB
                || code == KeyEvent.KEYCODE_DEL || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            return false;
        }
        int ch = e.getUnicodeChar();
        return ch > ' ' && (Character.isLetterOrDigit(ch) || ch == '+' || ch == '*' || ch == '#' || ch == '@');
    }

    /**
     * A letter held in the Hub runs its shortcut, as on the home. The letter's own command there
     * (N for the next entry) then waits for it to be let go; a letter without a shortcut does not
     * wait.
     *
     * @return true when the key has been dealt with here
     */
    private boolean hubLetter(KeyEvent e) {
        int code = e.getKeyCode();
        KeyEvent waiting = hubLetter;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            hubSpent = 0;
            hubLetter = null;
            // Two letters typed one over the other: the first is let go by the second.
            if (waiting != null) hub.onShortcut(waiting.getKeyCode(), waiting);
            if (!hubOpen || !hub.takesLetters() || !isTypingKey(e) || e.isShiftPressed() || e.isAltPressed()
                    || Shortcuts.forKey(this, (char) e.getUnicodeChar()) == null) {
                return false;
            }
            hubLetter = new KeyEvent(e);
            return true;
        }
        if (code == hubSpent) {
            if (e.getAction() == KeyEvent.ACTION_UP) hubSpent = 0;
            return true;
        }
        if (waiting == null || code != waiting.getKeyCode()) return false;
        if (e.getAction() == KeyEvent.ACTION_UP) {
            hubLetter = null;
            if (!e.isCanceled()) hub.onShortcut(code, waiting);
        } else if (e.isLongPress() || e.getEventTime() - e.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
            hubLetter = null;
            hubSpent = code;
            Haptics.hold(hub);
            Shortcuts.run(this, Shortcuts.forKey(this, (char) waiting.getUnicodeChar()));
        }
        return true;
    }

    // What the finger does on a keyboard that feels it (a Titan's) ends here, since no view
    // reads it: it moves the focus as the trackpad does.
    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        return Touchpad.onMotion(e, getWindow(), this) || super.onGenericMotionEvent(e);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        used();
        Touchpad.onKey(e);
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (SideMenu.current() != null) return super.dispatchKeyEvent(e);

        if (search != null) {
            if (code == armedKey && armedKey != 0) {
                if (!down) {
                    armedKey = 0;
                } else if (e.getRepeatCount() > 0) {
                    // Holding the first typed key runs that key's shortcut instead of searching.
                    if (search.query().length() == 1
                            && e.getEventTime() - e.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
                        String action = Shortcuts.forKey(this, armedChar);
                        if (action != null) {
                            armedKey = 0;
                            closeSearch();
                            Shortcuts.run(this, action);
                        }
                    }
                    return true;
                }
            }
            if (code == KeyEvent.KEYCODE_ESCAPE) {
                if (!down) closeSearch();
                return true;
            }
            // Keys typed right after the first one arrive before the field is laid out, and the
            // view tree drops keys for views without bounds: hand those to the field directly.
            if (down && (!search.fieldFocused() || !search.field().isLaidOut())
                    && (isTypingKey(e) || code == KeyEvent.KEYCODE_DEL || code == KeyEvent.KEYCODE_SPACE)) {
                search.type(e);
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
        if (folder != null) {
            boolean arrow = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                    || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                    || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_TAB;
            // Opened with a finger, the folder has no focus yet: the trackpad would go to the page behind it.
            if (down && arrow && folder.takeFocus()) return true;
            View focus = getCurrentFocus();
            if (down && editMode && focus instanceof IconView && ((IconView) focus).isPicked()
                    && folder.moveWithKeys((IconView) focus, code)) {
                return true;
            }
            return super.dispatchKeyEvent(e);
        }

        if (hubOpen) {
            if (code == KeyEvent.KEYCODE_ESCAPE) {
                if (!down) onBackPressed();
                return true;
            }
            if (hubLetter(e)) return true;
            boolean arrow = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                    || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                    || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_TAB;
            // Opened with a finger, the Hub has no focus yet: the first move of the trackpad gives it one.
            if (down && arrow && hub.takeFocus()) return true;
            if (down && hub.onShortcut(code, e)) return true;
            return super.dispatchKeyEvent(e);
        }

        if (down) {
            View focus = getCurrentFocus();
            if (editMode && focus instanceof IconView && ((IconView) focus).isPicked()
                    && moveWithKeys((IconView) focus, code)) {
                return true;
            }
            if (code == KeyEvent.KEYCODE_ESCAPE && editMode) {
                setEditMode(false);
                return true;
            }
            if (code == KeyEvent.KEYCODE_MENU) {
                if (focus instanceof IconView) showIconMenu((IconView) focus);
                else if (focus instanceof FrameView) showFrameMenu((FrameView) focus);
                else if (pager.currentView() == widgetsPage && widgetsPage.onMenuKey(focus)) return true;
                else showHomeMenu();
                return true;
            }
            if (code == KeyEvent.KEYCODE_SPACE && !(focus instanceof EditText)) {
                pager.setCurrent(pager.current() + (e.isShiftPressed() ? -1 : 1), true);
                if (!root.isInTouchMode()) focusCurrentPage();
                return true;
            }
            if (isTypingKey(e) && e.getRepeatCount() == 0 && !editMode && !(focus instanceof EditText)) {
                char ch = (char) e.getUnicodeChar();
                if (!Prefs.bool(this, Prefs.TYPE_TO_SEARCH, true)) {
                    String action = Shortcuts.forKey(this, ch);
                    if (action != null) {
                        Shortcuts.run(this, action);
                        return true;
                    }
                }
                armedKey = code;
                armedChar = ch;
                openSearch(String.valueOf(ch));
                return true;
            }
        } else if (code == KeyEvent.KEYCODE_MENU) {
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
