/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.content.SharedPreferences;

/** Small typed wrapper around the launcher's settings. */
public final class Prefs {
    private Prefs() {}

    public static final String COLS = "grid_cols";
    public static final String ROWS = "grid_rows";
    /** true: a key press on the home starts a search; false: it runs the key's shortcut. */
    public static final String TYPE_TO_SEARCH = "type_to_search";
    public static final String FRAME_LIMIT_CLOSE = "frame_limit_close";
    /** Frames in a row: 2, 3, or 0 (default) for three on a wide screen and two otherwise. */
    public static final String FRAME_COLS = "frame_cols";

    /**
     * Rows of frames on one screen: 0 frames as large as on BB10, so that a second row may go on
     * below the edge; 2 two whole rows; 3 smaller frames and more of them. Not chosen, they are as
     * large as on BB10 where two rows of that size fit, and two whole rows on a square screen.
     */
    public static final String FRAME_ROWS = "frame_rows";

    public static int frameRows(Context c) {
        return get(c).getInt(FRAME_ROWS, 0) == 3 ? 3 : 2;
    }

    /** Frames of the size BB10 gave them, whatever part of the last row that leaves below the edge. */
    public static boolean frameFull(Context c) {
        // Two rows of them need a screen a quarter higher than it is wide, with the bars above and below.
        if (!get(c).contains(FRAME_ROWS)) return Ui.screenH >= Ui.screenW * 1.25f;
        int v = get(c).getInt(FRAME_ROWS, 0);
        return v != 2 && v != 3;
    }

    /** The app's icon in a frame that has no picture of the app: 0 (default) large, 1 medium, 2 small. */
    public static final String FRAME_ICON = "frame_icon";
    /** How much of the wallpaper comes through the frames, in percent: 0 (default), 25, 50 or 75. */
    public static final String FRAME_CLEAR = "frame_clear";
    /** The colour of the counts on the icons and the frames; 0 (default) for the accent. */
    public static final String COUNT_COLOUR = "count_colour";

    /** Frames in a row, as chosen or as the screen allows. */
    public static int frameCols(Context c) {
        int chosen = get(c).getInt(FRAME_COLS, 0);
        if (chosen == 2 || chosen == 3) return chosen;
        return Ui.widthUnits() >= 900 ? 3 : 2;
    }
    public static final String HUB_KEEP_DAYS = "hub_keep_days";
    public static final String HUB_SILENT = "hub_show_silent";
    public static final String HUB_MARK_READ = "hub_mark_read_on_open";
    /**
     * true: a row dragged to the left shows its actions, and the Hub then goes away only from
     * its edges. Off unless turned on, as on BB10: a drag to the left anywhere on the list sends
     * the Hub away, one to the right opens the accounts, and a row is dealt with from its menu
     * or while tidying. With both on the same gesture a full list left no clear place to leave by.
     */
    public static final String HUB_ROW_SWIPE = "hub_row_swipe";
    /** The peek from the edge of the screen inside other apps ({@link EdgePeek}); off by default. */
    public static final String EDGE_PEEK = "edge_peek";
    public static final boolean HUB_ROW_SWIPE_DEFAULT = false;
    /** What a row dragged all the way does: 0 (default) delete, 1 later, 2 flag, 3 nothing. */
    public static final String HUB_SWIPE_ACTION = "hub_swipe_action";
    /** What a pinch on the list narrows it to: 0 (default) unread, 1 flagged, 2 priority. */
    public static final String HUB_PINCH = "hub_pinch";
    /** The two keys a row shows while tidying up: places in HubList.TIDY_1 and TIDY_2. */
    public static final String HUB_TIDY_1 = "hub_tidy_1";
    public static final String HUB_TIDY_2 = "hub_tidy_2";
    /** The list the Hub opens on: 0 (default) everything, 1 priority. */
    public static final String HUB_START = "hub_start";
    /**
     * How high the Hub's rows are, and so how many of them a screen shows: 0 (default) large on a
     * tall screen and medium on a square one, 1 large, 2 medium, 3 small.
     */
    public static final String HUB_ROWS = "hub_rows";
    /** true (default): an app's plain notifications of one day are gathered in one row. */
    public static final String HUB_STACKS = "hub_stacks";
    /** true (default): the pictures that messages and notifications carry are kept with them. */
    public static final String HUB_PICTURES = "hub_pictures";
    /** The user's ready answers, one a line; absent until they are changed. */
    public static final String HUB_QUICK_REPLIES = "hub_quick_replies";
    /** How far ahead the Hub's agenda looks: 0 (default) today and tomorrow, 1 today, 2 a week. */
    public static final String HUB_AGENDA_DAYS = "hub_agenda_days";
    /** true (default): once allowed, the Hub reads the call log, and the text messages. */
    public static final String HUB_CALLS = "hub_calls";
    public static final String HUB_SMS = "hub_sms";
    public static final String SHOW_BADGES = "show_badges";
    /** true: the page of widgets is on the home while it holds something; false: never. */
    public static final String WIDGETS_PAGE = "widgets_page";
    /**
     * Whether the page of widgets is on until the user says otherwise. Off for now: it is turned
     * on in the settings. Making this true also brings the step about widgets into the
     * first-launch guide (SetupActivity).
     */
    public static final boolean WIDGETS_PAGE_DEFAULT = false;

    public static boolean widgetsPage(Context c) {
        return get(c).getBoolean(WIDGETS_PAGE, WIDGETS_PAGE_DEFAULT);
    }
    /**
     * true (default): the first page of apps holds the ones opened most and the ones pinned
     * there (apps.Frequent); false: the home is the pages of all the apps, as on BB10.
     */
    public static final String FREQUENT_PAGE = "frequent_page";

    public static boolean frequentPage(Context c) {
        return get(c).getBoolean(FREQUENT_PAGE, true);
    }
    public static final String WALL_DIM = "wallpaper_dim";

    /**
     * Whether the home lays a dark veil over the wallpaper. On by default, but not where the
     * system is moved with gestures: there Android hides the home's window for a moment when
     * the home gesture is made on the home itself, the veil goes with it, and the wallpaper
     * flashes lighter. Whoever chose in the settings has what they chose.
     */
    public static boolean wallDim(Context c) {
        return get(c).getBoolean(WALL_DIM, wallDimDefault(c));
    }

    public static boolean wallDimDefault(Context c) {
        return !Bars.gestureNavigation(c);
    }
    /** false (default): the home shows the status bar; true: it hides it, for the room it takes. */
    public static final String HIDE_STATUS_BAR = "hide_status_bar";
    public static final String HIDDEN_APPS = "hidden_apps";
    /**
     * What a swipe up, a swipe down and a double touch on an empty place of the home do: an
     * action of settings.Shortcuts ("act:search", "app:...", ...), or "none".
     */
    public static final String GESTURE_UP = "gesture_up";
    public static final String GESTURE_DOWN = "gesture_down";
    public static final String GESTURE_DOUBLE = "gesture_double";
    /** true (default): a line of advice after a gesture that failed twice (Hints), and how often each was read. */
    public static final String HINTS = "gesture_hints";
    static final String HINTS_SHOWN = "gesture_hint_shown_";

    /**
     * The action of a gesture, or null for none. Out of the box a swipe down brings the
     * notifications and a swipe up the search; a double touch does nothing.
     */
    public static String gesture(Context c, String which) {
        String v = get(c).getString(which, null);
        if (v != null) return "none".equals(v) ? null : v;
        if (GESTURE_UP.equals(which)) return "act:search";
        if (GESTURE_DOWN.equals(which)) {
            // What was chosen when the swipe down had three choices of its own.
            int old = swipeDown(c);
            return old == SWIPE_SEARCH ? "act:search" : old == SWIPE_QUICK ? "act:quick_settings" : "act:notifications";
        }
        return null;
    }

    /** The old choice between the two panels, read still by {@link #swipeDown} for who made it. */
    public static final String SWIPE_DOWN_PANEL = "swipe_down_panel";
    /** What a swipe down on the home brings: 0 the notifications, 1 the quick settings, 2 the search. */
    public static final String SWIPE_DOWN = "swipe_down";
    public static final int SWIPE_NOTIFICATIONS = 0;
    public static final int SWIPE_QUICK = 1;
    public static final int SWIPE_SEARCH = 2;
    /** true (default): an app opens by taking a frame on Active Frames and growing out of it. */
    public static final String LAUNCH_VIA_FRAMES = "launch_via_frames";
    /** true: Home goes to Active Frames wherever it is pressed; false (default): on Active Frames it goes to the apps. */
    public static final String HOME_TO_FRAMES = "home_to_frames";
    /** 0 (default): the Hub follows the system's light or dark theme; 1: always light; 2: always dark. */
    public static final String HUB_THEME = "hub_theme";

    /** The colour of what is new, lit or primary, as a fill ({@link Accent}); absent for the launcher's own blue. */
    public static final String ACCENT = "accent";

    /** Changes when a colour does that the home was made in. */
    static int colours(Context c) {
        return accent(c) * 31 + get(c).getInt(COUNT_COLOUR, 0);
    }

    public static int accent(Context c) {
        // Whatever a file brought back says, it is a whole colour.
        return get(c).getInt(ACCENT, Accent.BLUE) | 0xFF000000;
    }

    /** The system's number for the launcher's own wallpaper when it was set; it follows the accent while it is there. */
    public static final String RINGS = "rings_id";

    /** false (default): everything is written in the phone's own font; true: in the launcher's Source Sans 3. */
    public static final String OWN_FONT = "own_font";

    /** Icon size on the home, in percent of the normal size. */
    public static final String ICON_SIZE = "icon_size";
    /** What the icons look like: apps.IconStyle, the apps' own (""), two tones, or the package of a pack. */
    public static final String ICON_STYLE = "icon_style";
    /** false: icons are shown without their names. */
    public static final String ICON_LABELS = "icon_labels";
    /** false: apps hidden from the home are left out of the search too. */
    public static final String SEARCH_HIDDEN = "search_hidden";
    /** true (default): the search remembers what is chosen, to put it first the next time. */
    public static final String SEARCH_HISTORY = "search_history";
    /** true (default): the search looks among the shortcuts apps publish, and among the appointments. */
    public static final String SEARCH_SHORTCUTS = "search_shortcuts";
    public static final String SEARCH_EVENTS = "search_events";
    /** Which web search the last line hands over to: 0 (default) the phone's own, then the ones of Web.ENGINES. */
    public static final String SEARCH_ENGINE = "search_engine";
    /** The user's own keywords: one a line, the word, a space, an address with %s where the words go. */
    public static final String SEARCH_KEYWORDS = "search_keywords";
    /** The apps a search can be handed to, one package a line; and true to list them before the web search. */
    public static final String SEARCH_APPS = "search_apps";
    public static final String SEARCH_APPS_FIRST = "search_apps_first";
    public static final int[] ICON_SIZES = {70, 85, 100, 115, 130, 150};

    private static SharedPreferences sp;

    public static int iconPercent(Context c) {
        return Math.max(60, Math.min(160, get(c).getInt(ICON_SIZE, 100)));
    }

    public static SharedPreferences get(Context c) {
        if (sp == null) {
            sp = c.getApplicationContext().getSharedPreferences("mora10", Context.MODE_PRIVATE);
        }
        return sp;
    }

    public static int cols(Context c) {
        return get(c).getInt(COLS, 5);
    }

    /** Rows per page: the user's choice, or as many as fit at the row height of the square device. */
    public static int rows(Context c) {
        int chosen = get(c).getInt(ROWS, 0);
        if (chosen > 0) return chosen;
        return autoRows();
    }

    /** As many rows as fit comfortably: three on the square Classic, about six on a tall phone. */
    public static int autoRows() {
        float units = Ui.screenH / Math.max(0.01f, Ui.scale);
        return Math.max(3, Math.min(7, Math.round((units - 150f) / 178f)));
    }

    public static int swipeDown(Context c) {
        return get(c).getInt(SWIPE_DOWN, bool(c, SWIPE_DOWN_PANEL, false) ? SWIPE_QUICK : SWIPE_NOTIFICATIONS);
    }

    public static boolean bool(Context c, String key, boolean def) {
        return get(c).getBoolean(key, def);
    }

    public static void put(Context c, String key, boolean v) {
        get(c).edit().putBoolean(key, v).apply();
    }

    public static void put(Context c, String key, int v) {
        get(c).edit().putInt(key, v).apply();
    }

    public static void put(Context c, String key, String v) {
        get(c).edit().putString(key, v).apply();
    }
}
