/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.setup;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Bars;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.HubService;
import io.github.giannoccarol.mora10.priv.Priv;
import io.github.giannoccarol.mora10.search.SearchEngine;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

/**
 * The first-launch guide: welcome, the launcher as home app, notification access for the Hub, the
 * optional accesses, and a last page with how to get around. Each step is a coloured card with
 * its own picture (tools/setup_art.py), a title and a few lines, and one key under it; "Back" and
 * "Skip" sit at the top. Every step can be skipped, and what is already granted shows as done.
 *
 * It opens from the icon in the app list, which is the only way into a launcher installed from a
 * store, and once from the home if the launcher became the home app some other way. In a ROM that
 * makes it the home app and grants notification access it never shows.
 */
public final class SetupActivity extends Activity {
    public static final String EXTRA_STEP = "step";
    private static final String DONE = "setup_done";
    private static final String WAITING = "waiting";
    private static final int WELCOME = 0;
    private static final int HOME = 1;
    private static final int HUB = 2;
    private static final int MORE = 3;
    private static final int FINISH = 4;
    private static final int STEPS = 5;
    private static final int REQ_HOME = 1;
    private static final int REQ_CONTACTS = 2;
    /** Shown from the home at most once per process, so pressing Home in the middle does not bring it back. */
    private static boolean sOfferedFromHome;
    /**
     * Set while the system asks which app is the home. Choosing this launcher brings its home to
     * the front, over the guide; the home then hands the screen back to the guide.
     */
    private static boolean sAwaitingHome;

    private Look look;
    private int step = -1;
    /** The step that sent the user to a screen of the system, to move on when the access comes back granted. */
    private int waitingFor = -1;
    private LinearLayout chrome;
    private KeyButton backKey;
    private TextView skipKey;
    private FrameLayout stage;
    /** A square or wide screen (the Classic): picture and words side by side. */
    private boolean wide;
    private FrameLayout bottom;
    private View page;

    // ---- when to show --------------------------------------------------------------------

    /** True when the home should open the guide: never finished, and something essential missing. */
    public static boolean shouldOfferFromHome(Context c) {
        if (sOfferedFromHome || Prefs.bool(c, DONE, false)) return false;
        if (isDefaultHome(c) && (hubGranted(c) || !hasHub(c))) {
            // A ROM, or someone who set everything up by hand: nothing to guide.
            Prefs.put(c, DONE, true);
            return false;
        }
        sOfferedFromHome = true;
        return true;
    }

    /** For the home: brings the guide back if the user just chose this launcher from inside it. */
    public static boolean returnAfterHomeChoice(Context c) {
        if (!sAwaitingHome) return false;
        sAwaitingHome = false;
        c.startActivity(new Intent(c, SetupActivity.class));
        return true;
    }

    public static boolean isDefaultHome(Context c) {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = c.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null && c.getPackageName().equals(ri.activityInfo.packageName);
    }

    /** False in the preview build, which has no notification listener. */
    private static boolean hasHub(Context c) {
        try {
            c.getPackageManager().getServiceInfo(new ComponentName(c, HubService.class), 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private static boolean hubGranted(Context c) {
        return HubService.granted(c);
    }

    // ---- life cycle ----------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        Intent in = getIntent();
        if (Prefs.bool(this, DONE, false) && in.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            // The guide was finished: the icon in the app list opens the settings from now on.
            startActivity(new Intent(this, SettingsActivity.class));
            finish();
            return;
        }
        sOfferedFromHome = true;
        int first = savedInstanceState != null ? savedInstanceState.getInt(EXTRA_STEP, WELCOME)
                : in.getIntExtra(EXTRA_STEP, WELCOME);
        // Becoming the home app restarts the process: what the guide was waiting for comes back too.
        if (savedInstanceState != null) waitingFor = savedInstanceState.getInt(WAITING, -1);
        look = Look.get(this);
        wide = Ui.screenW >= Ui.screenH * 0.9f;
        buildChrome();
        show(first, 0);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Brought back by the home or the icon: carry on where the guide was.
        setIntent(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(EXTRA_STEP, step);
        out.putInt(WAITING, waitingFor);
    }

    @Override
    protected void onResume() {
        super.onResume();
        sAwaitingHome = false;
        if (chrome == null) return;
        int back = waitingFor;
        waitingFor = -1;
        if (back == step && stepDone(step)) {
            // Back from the system with the access granted: say so, then on to the next step.
            chrome.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            show(step, 0);
            chrome.postDelayed(() -> {
                if (step == back) go(step + 1);
            }, 1400);
        } else if (back == step || step == MORE) {
            show(step, 0);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_HOME) return;
        waitingFor = HOME;
        if (!isDefaultHome(this)) {
            // Refused, or the system did not ask: its list of home apps still lets the user choose.
            sAwaitingHome = true;
            open(new Intent(Settings.ACTION_HOME_SETTINGS));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (SearchEngine.contactsAllowed(this)) chrome.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        show(step, 0);
    }

    @Override
    public void onBackPressed() {
        if (step > WELCOME && step < FINISH) {
            go(step - 1);
        } else {
            finishGuide(false);
        }
    }

    // ---- steps ---------------------------------------------------------------------------

    private boolean stepDone(int s) {
        switch (s) {
            case HOME:
                return isDefaultHome(this);
            case HUB:
                return hubGranted(this);
            default:
                return false;
        }
    }

    /** Steps that have nothing to ask on this phone are left out. */
    private boolean skipped(int s) {
        if (s == HUB) return !hasHub(this);
        if (s == MORE) return !usageWanted() && SearchEngine.contactsAllowed(this);
        return false;
    }

    private boolean usageWanted() {
        return !Priv.canListTasks(this);
    }

    private void go(int s) {
        int dir = s >= step ? 1 : -1;
        while (s > WELCOME && s < FINISH && skipped(s)) s += dir;
        show(Math.max(WELCOME, Math.min(FINISH, s)), dir);
    }

    // ---- screen --------------------------------------------------------------------------

    /** Ink and paper of the pictures (tools/setup_art.py), used for everything on a card. */
    private static final int INK = 0xFF15171E;
    private static final int PAPER = 0xFFFFFFFF;
    /** One colour for each step's card, the same as in tools/setup_art.py. */
    private static final int[] CARD = {0xFFA9D4FF, 0xFFFFD95A, 0xFFF79AC0, 0xFF8FE3C0, 0xFFC9BBFF};
    private static final int[][] ART = {
            {R.drawable.setup_welcome_back, R.drawable.setup_welcome_main, R.drawable.setup_welcome_float},
            {R.drawable.setup_home_back, R.drawable.setup_home_main, R.drawable.setup_home_float},
            {R.drawable.setup_hub_back, R.drawable.setup_hub_main, R.drawable.setup_hub_float},
            {R.drawable.setup_more_back, R.drawable.setup_more_main, R.drawable.setup_more_float},
            {R.drawable.setup_done_back, R.drawable.setup_done_main, R.drawable.setup_done_float},
    };

    /**
     * The parts that stay while the steps change: "Back" and "Skip" at the top, the coloured card
     * with the page marks at its foot, and the one key under it.
     */
    private void buildChrome() {
        chrome = new LinearLayout(this);
        chrome.setOrientation(LinearLayout.VERTICAL);
        chrome.setBackgroundColor(look.base);
        Ui.pad(chrome, 16, 2, 16, 14);

        FrameLayout top = new FrameLayout(this);
        backKey = new KeyButton(this, look, Glyph.BACK).round().bare();
        backKey.setContentDescription(getString(R.string.back));
        backKey.setOnClickListener(v -> go(step - 1));
        top.addView(backKey, new FrameLayout.LayoutParams(Ui.u(60), Ui.u(60), Gravity.START | Gravity.CENTER_VERTICAL));
        skipKey = Ui.line(this, 24, look.textDim, Ui.semibold);
        skipKey.setGravity(Gravity.CENTER);
        skipKey.setBackground(Ui.selector(0x00000000, look.tonal));
        skipKey.setFocusable(true);
        skipKey.setClickable(true);
        Ui.pad(skipKey, 18, 8, 18, 8);
        skipKey.setOnClickListener(v -> {
            if (step == WELCOME) finishGuide(false);
            else go(step + 1);
        });
        top.addView(skipKey, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.u(52),
                Gravity.END | Gravity.CENTER_VERTICAL));
        chrome.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(64)));

        stage = new FrameLayout(this);
        stage.setClipChildren(false);
        chrome.setClipChildren(false);
        chrome.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bottom = new FrameLayout(this);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(80));
        blp.topMargin = Ui.u(14);
        chrome.addView(bottom, blp);

        setContentView(Bars.wrap(this, chrome));
        Bars.set(this, look.base, !look.dark);
    }

    private void show(int s, int dir) {
        boolean same = s == step;
        step = s;
        backKey.setVisibility(step > WELCOME && step < FINISH ? View.VISIBLE : View.INVISIBLE);
        skipKey.setVisibility(step < FINISH ? View.VISIBLE : View.INVISIBLE);
        skipKey.setText(step == HOME || step == HUB ? R.string.setup_later : R.string.setup_skip);
        bottomKey();

        View next = pageFor(step);
        View old = page;
        page = next;
        stage.addView(next, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        if (old == null || same || dir == 0 || stage.getWidth() == 0) {
            if (old != null) stage.removeView(old);
            return;
        }
        // The cards slide past each other like pages, each in its own colour.
        float shift = (stage.getWidth() + Ui.uf(24)) * dir;
        next.setTranslationX(shift);
        next.animate().translationX(0f).setDuration(420).setInterpolator(new DecelerateInterpolator(2.2f));
        old.animate().translationX(-shift).setDuration(420).setInterpolator(new DecelerateInterpolator(2.2f))
                .withEndAction(() -> stage.removeView(old));
    }

    /** The one key under the card: what this step asks for, or on to the next one. */
    private void bottomKey() {
        bottom.removeAllViews();
        KeyButton key;
        Runnable action;
        switch (step) {
            case WELCOME:
                key = new KeyButton(this, look, Glyph.FORWARD).label(getString(R.string.setup_start));
                action = () -> go(HOME);
                break;
            case HOME:
                if (stepDone(HOME)) {
                    key = new KeyButton(this, look, Glyph.FORWARD).label(getString(R.string.setup_next));
                    action = () -> go(HUB);
                } else {
                    key = new KeyButton(this, look, Glyph.HOME).label(getString(R.string.setup_home_action));
                    action = this::askForHome;
                }
                break;
            case HUB:
                if (stepDone(HUB)) {
                    key = new KeyButton(this, look, Glyph.FORWARD).label(getString(R.string.setup_next));
                    action = () -> go(MORE);
                } else {
                    key = new KeyButton(this, look, Glyph.BELL).label(getString(R.string.setup_hub_action));
                    action = this::askForHub;
                }
                break;
            case MORE:
                key = new KeyButton(this, look, Glyph.FORWARD).label(getString(R.string.setup_next));
                action = () -> go(FINISH);
                break;
            default:
                key = new KeyButton(this, look, Glyph.HOME).label(getString(R.string.setup_go_home));
                action = () -> finishGuide(true);
                break;
        }
        // Ink on a light screen, paper on a dark one: the card above is the colour here.
        key.tone(look.dark ? 0xFFF4F6FA : INK, look.dark ? INK : PAPER);
        key.setContentDescription(key.getLabel());
        key.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            action.run();
        });
        // With a keyboard or a trackpad the first Enter belongs to this key, not to "Skip".
        key.setFocusedByDefault(true);
        bottom.addView(key, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        key.requestFocus();
    }

    /**
     * One step: a card in its colour with the picture, a title, a few lines, and the page marks.
     * On a tall screen the picture sits above the words; on a square or wide one, beside them.
     */
    private View pageFor(int s) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(look.keycap(CARD[s], 44));
        card.setClipToOutline(true);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(wide ? Gravity.START | Gravity.CENTER_VERTICAL : Gravity.CENTER_HORIZONTAL);
        scroll.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        boolean done = stepDone(s);
        Hero hero = new Hero(this, s, done);
        if (wide) {
            Ui.pad(col, 4, 12, 24, 4);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Ui.pad(row, 12, 6, 0, 0);
            row.addView(hero, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.43f));
            row.addView(scroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.57f));
            card.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            Ui.pad(col, 24, 14, 24, 8);
            // The picture takes whatever height the words leave, and never less than its minimum.
            col.addView(hero, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            card.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(26));
        mlp.topMargin = Ui.u(4);
        mlp.bottomMargin = Ui.u(wide ? 14 : 18);
        card.addView(new Marks(this, s), mlp);

        switch (s) {
            case WELCOME:
                title(col, R.string.setup_welcome_title);
                text(col, R.string.setup_welcome_text);
                bullets(col, new String[] {Glyph.LOCK, Glyph.KEY},
                        new int[] {R.string.setup_welcome_private, R.string.setup_welcome_keys});
                break;
            case HOME:
                title(col, R.string.setup_home_title);
                text(col, R.string.setup_home_text);
                if (done) chip(col, R.string.setup_home_done);
                break;
            case HUB:
                title(col, R.string.setup_hub_title);
                text(col, R.string.setup_hub_text);
                if (done) chip(col, R.string.setup_hub_done);
                else bullets(col, new String[] {Glyph.LOCK}, new int[] {R.string.setup_hub_private});
                break;
            case MORE:
                title(col, R.string.setup_more_title);
                text(col, wide ? R.string.setup_more_short : R.string.setup_more_text);
                if (usageWanted()) {
                    option(col, Glyph.FRAMES, R.string.setup_usage, R.string.setup_usage_sum,
                            Priv.usageAccess(this), this::askForUsage);
                }
                option(col, Glyph.PERSON, R.string.setup_contacts, R.string.setup_contacts_sum,
                        SearchEngine.contactsAllowed(this),
                        () -> requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, REQ_CONTACTS));
                break;
            default:
                title(col, R.string.setup_done_title);
                text(col, R.string.setup_done_text);
                bullets(col, new String[] {Glyph.FRAMES, Glyph.SEARCH, Glyph.GEAR},
                        new int[] {R.string.setup_tip_frames, R.string.setup_tip_search, R.string.setup_tip_settings});
                break;
        }
        return card;
    }

    // ---- pieces of a page ----------------------------------------------------------------

    private void title(LinearLayout col, int res) {
        TextView t = Ui.label(this, wide ? 38 : 44, INK, Ui.regular);
        t.setText(res);
        t.setGravity(wide ? Gravity.START : Gravity.CENTER);
        t.setLineSpacing(0f, 0.95f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.u(6);
        col.addView(t, lp);
    }

    private void text(LinearLayout col, int res) {
        TextView t = Ui.label(this, wide ? 23 : 24, Ui.withAlpha(INK, 0.78f), Ui.regular);
        t.setText(res);
        t.setGravity(wide ? Gravity.START : Gravity.CENTER);
        t.setLineSpacing(Ui.uf(4), 1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.u(10);
        col.addView(t, lp);
    }

    /** Short lines with a sign each, in a column under the text. */
    private void bullets(LinearLayout col, String[] glyphs, int[] lines) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < lines.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(new GlyphView(this, glyphs[i], INK), new LinearLayout.LayoutParams(Ui.u(28), Ui.u(28)));
            TextView t = Ui.label(this, 22, Ui.withAlpha(INK, 0.86f), Ui.regular);
            t.setText(lines[i]);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.u(14);
            row.addView(t, tlp);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = Ui.u(10);
            list.addView(row, rlp);
        }
        list.setBackground(look.keycap(Ui.withAlpha(PAPER, 0.42f), 24));
        Ui.pad(list, 18, 14, 18, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.u(wide ? 14 : 18);
        col.addView(list, lp);
    }

    /** A done step: a check and a short line on paper, popping in. */
    private void chip(LinearLayout col, int res) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(look.keycap(PAPER, 40));
        Ui.pad(row, 16, 10, 22, 10);
        row.addView(new GlyphView(this, Glyph.CHECK, INK), new LinearLayout.LayoutParams(Ui.u(28), Ui.u(28)));
        TextView t = Ui.line(this, 23, INK, Ui.semibold);
        t.setText(res);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.u(10);
        row.addView(t, tlp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.u(18);
        col.addView(row, lp);
        row.setScaleX(0.7f);
        row.setScaleY(0.7f);
        row.setAlpha(0f);
        row.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(150).setDuration(420)
                .setInterpolator(new OvershootInterpolator(2.2f));
    }

    /** An optional access on paper: its sign, name and why, and a key that asks for it or a check. */
    private void option(LinearLayout col, String glyph, int title, int summary, boolean granted, Runnable ask) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(look.keycap(PAPER, 26));
        Ui.pad(row, 16, 14, 14, 14);
        // Beside the picture there is room for the words and the key only; the sign shows once granted.
        if (!wide || granted) {
            int badge = Ui.u(wide ? 40 : 52);
            row.addView(new Badge(this, glyph, granted), new LinearLayout.LayoutParams(badge, badge));
        }
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.label(this, wide ? 22 : 24, INK, Ui.semibold);
        t.setText(title);
        texts.addView(t);
        TextView s = Ui.label(this, wide ? 20 : 21, Ui.withAlpha(INK, 0.7f), Ui.regular);
        s.setText(summary);
        s.setPadding(0, Ui.u(2), 0, 0);
        texts.addView(s);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.u(wide && !granted ? 4 : 14);
        tlp.rightMargin = Ui.u(10);
        row.addView(texts, tlp);
        if (!granted) {
            KeyButton b = new KeyButton(this, look, null).label(getString(R.string.setup_allow)).tone(INK, PAPER);
            b.setContentDescription(getString(R.string.setup_allow) + ": " + getString(title));
            b.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                ask.run();
            });
            row.addView(b, new LinearLayout.LayoutParams(Ui.u(wide ? 96 : 128), Ui.u(wide ? 50 : 56)));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.u(wide ? 10 : 14);
        col.addView(row, lp);
    }

    // ---- asking the system ---------------------------------------------------------------

    private void askForHome() {
        RoleManager roles = (RoleManager) getSystemService(Context.ROLE_SERVICE);
        if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
            try {
                sAwaitingHome = true;
                waitingFor = HOME;
                startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ_HOME);
                return;
            } catch (RuntimeException e) {
                // The list of home apps below.
            }
        }
        waitingFor = HOME;
        sAwaitingHome = true;
        open(new Intent(Settings.ACTION_HOME_SETTINGS));
    }

    private void askForHub() {
        waitingFor = HUB;
        Intent detail = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        new ComponentName(this, HubService.class).flattenToString());
        if (!open(detail)) open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }

    private void askForUsage() {
        Intent mine = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + getPackageName()));
        if (!open(mine)) open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
    }

    private boolean open(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void finishGuide(boolean goHome) {
        Prefs.put(this, DONE, true);
        if (goHome) {
            open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }

    // ---- pictures ------------------------------------------------------------------------

    /**
     * The picture of a step, in three layers drawn once into bitmaps: the dot screens at the back,
     * the subject, and the small things around it. The subject lands with a bounce, the small
     * things pop in after it and keep bobbing, the back drifts the other way. A tap makes the
     * subject jump. A done step gets a check stamped on its corner.
     */
    private final class Hero extends View {
        private final int kind;
        private final boolean done;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path scratch = new Path();
        private final Bitmap[] layers = new Bitmap[3];
        private final ValueAnimator enter = ValueAnimator.ofFloat(0f, 1f);
        private final ValueAnimator loop = ValueAnimator.ofFloat(0f, 1f);
        private final ValueAnimator pop = ValueAnimator.ofFloat(0f, 1f);
        private float tap;
        private float side;
        private int generation;
        private boolean entered;

        Hero(Context c, int kind, boolean done) {
            super(c);
            this.kind = kind;
            this.done = done;
            enter.setDuration(1000);
            enter.setInterpolator(new LinearInterpolator());
            enter.addUpdateListener(a -> invalidate());
            loop.setDuration(3600);
            loop.setRepeatCount(ValueAnimator.INFINITE);
            loop.setInterpolator(new LinearInterpolator());
            loop.addUpdateListener(a -> invalidate());
            pop.setDuration(520);
            pop.setStartDelay(350);
            pop.setInterpolator(new LinearInterpolator());
            pop.addUpdateListener(a -> invalidate());
            setOnClickListener(v -> jump());
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            // As tall as it is given, and at least this much where the page has to scroll.
            int min = Ui.u(kind == MORE ? 150 : 170);
            setMeasuredDimension(getDefaultSize(0, widthSpec), resolveSize(min, heightSpec));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            float s = Math.min(Math.min(w, h), Ui.uf(600));
            if (s <= 0 || Math.abs(s - side) < 1f) return;
            side = s;
            final int px = Math.max(1, Math.round(s));
            final int gen = ++generation;
            final Context c = getContext();
            // Drawing the vectors takes a moment: off the main thread, so the page is up at once
            // and the picture comes in when it is ready.
            App.IO.execute(() -> {
                final Bitmap[] made = new Bitmap[3];
                for (int i = 0; i < 3; i++) {
                    Drawable d = c.getDrawable(ART[kind][i]);
                    made[i] = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
                    d.setBounds(0, 0, px, px);
                    d.draw(new Canvas(made[i]));
                }
                App.MAIN.post(() -> {
                    if (gen != generation) {
                        for (Bitmap m : made) m.recycle();
                        return;
                    }
                    for (int i = 0; i < 3; i++) {
                        if (layers[i] != null) layers[i].recycle();
                        layers[i] = made[i];
                    }
                    if (isAttachedToWindow() && !enter.isStarted() && !entered) begin();
                    invalidate();
                });
            });
        }

        /** The picture is ready and on screen: let it in. */
        private void begin() {
            entered = true;
            enter.start();
            loop.start();
            if (done) pop.start();
        }

        private void jump() {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            ValueAnimator b = ValueAnimator.ofFloat(1f, 0f);
            b.setDuration(700);
            b.setInterpolator(new DecelerateInterpolator());
            b.addUpdateListener(a -> {
                tap = (float) a.getAnimatedValue();
                invalidate();
            });
            b.start();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (layers[1] != null && !entered) begin();
        }

        @Override
        protected void onDetachedFromWindow() {
            generation++;
            enter.cancel();
            loop.cancel();
            pop.cancel();
            super.onDetachedFromWindow();
        }

        private float clamp(float v) {
            return Math.max(0f, Math.min(1f, v));
        }

        /** Goes a little past 1 and settles, for things that land. */
        private float spring(float t) {
            if (t <= 0f) return 0f;
            if (t >= 1f) return 1f;
            return 1f - (float) (Math.exp(-6.5f * t) * Math.cos(11f * t));
        }

        @Override
        protected void onDraw(Canvas c) {
            if (layers[1] == null || !entered) return;
            float e = (float) enter.getAnimatedValue();
            float phase = (float) loop.getAnimatedValue();
            float wave = (float) Math.sin(phase * 2 * Math.PI);
            float left = (getWidth() - side) / 2f;
            float top = (getHeight() - side) / 2f;
            float cx = left + side / 2f;

            // Back: fades in and drifts a little against the rest.
            float eb = clamp(e * 2.2f);
            paint.setAlpha(Math.round(255 * eb));
            c.save();
            c.translate(0, -wave * side * 0.006f);
            c.scale(0.9f + 0.1f * eb, 0.9f + 0.1f * eb, cx, top + side / 2f);
            c.drawBitmap(layers[0], left, top, paint);
            c.restore();

            // The subject: grows from its foot with a bounce; a tap squashes it and lets it wobble.
            float em = spring(clamp(e * 1.5f));
            float squash = (float) Math.sin(tap * Math.PI) * 0.1f;
            paint.setAlpha(Math.round(255 * clamp(e * 5f)));
            c.save();
            c.translate(0, wave * side * 0.008f);
            c.rotate((1f - em) * -9f + (float) Math.sin(tap * Math.PI * 3) * 5f * tap, cx, top + side * 0.85f);
            c.scale((0.55f + 0.45f * em) * (1f + squash), (0.55f + 0.45f * em) * (1f - squash), cx, top + side * 0.85f);
            c.drawBitmap(layers[1], left, top, paint);
            c.restore();

            // The small things: pop in after the subject, then bob.
            float ef = spring(clamp((e - 0.3f) * 1.9f));
            if (ef > 0f) {
                paint.setAlpha(Math.round(255 * clamp((e - 0.3f) * 6f)));
                c.save();
                c.translate(0, -wave * side * 0.02f - tap * side * 0.03f);
                c.rotate(wave * 1.6f, cx, top + side / 2f);
                c.scale(0.7f + 0.3f * ef, 0.7f + 0.3f * ef, cx, top + side / 2f);
                c.drawBitmap(layers[2], left, top, paint);
                c.restore();
            }
            paint.setAlpha(255);

            if (done) {
                // The stamp: a check on paper with the pictures' outline and hard shadow.
                float p = spring(clamp((float) pop.getAnimatedValue()));
                if (p > 0f) {
                    float r = side * 0.105f * p;
                    float bx = left + side * 0.83f;
                    float by = top + side * 0.8f;
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(INK);
                    c.drawCircle(bx + side * 0.012f, by + side * 0.016f, r, paint);
                    paint.setColor(0xFF4FD1A1);
                    c.drawCircle(bx, by, r, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(side * 0.0135f);
                    paint.setColor(INK);
                    c.drawCircle(bx, by, r, paint);
                    paint.setStyle(Paint.Style.FILL);
                    float g = r * 1.25f;
                    Glyph.draw(c, Glyph.CHECK, bx - g / 2f, by - g / 2f, g, paint, 3.2f, scratch);
                }
            }
        }
    }

    /** A sign on an ink disc; mint with a check once its access is given. */
    private final class Badge extends View {
        private final String glyph;
        private final boolean granted;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();

        Badge(Context c, String glyph, boolean granted) {
            super(c);
            this.glyph = glyph;
            this.granted = granted;
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(granted ? 0xFF4FD1A1 : INK);
            c.drawCircle(s / 2f, s / 2f, s / 2f, paint);
            paint.setColor(granted ? INK : PAPER);
            float g = s * 0.5f;
            Glyph.draw(c, granted ? Glyph.CHECK : glyph, (s - g) / 2f, (s - g) / 2f, g, paint, granted ? 2.8f : 2.0f, scratch);
        }
    }

    private static final class GlyphView extends View {
        private final String glyph;
        private final int color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();

        GlyphView(Context c, String glyph, int color) {
            super(c);
            this.glyph = glyph;
            this.color = color;
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            paint.setColor(color);
            Glyph.draw(c, glyph, (getWidth() - s) / 2f, (getHeight() - s) / 2f, s, paint, 2.2f, scratch);
        }
    }

    /** Where the guide is, at the foot of the card: the current step long and in ink, the others on paper. */
    private static final class Marks extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int step;

        Marks(Context c, int step) {
            super(c);
            this.step = step;
        }

        @Override
        protected void onDraw(Canvas c) {
            float dot = Ui.uf(10);
            float wide = Ui.uf(30);
            float gap = Ui.uf(9);
            float total = wide + (STEPS - 1) * dot + (STEPS - 1) * gap;
            float x = (getWidth() - total) / 2f;
            float cy = getHeight() / 2f;
            for (int i = 0; i < STEPS; i++) {
                float w = i == step ? wide : dot;
                paint.setColor(i == step ? INK : Ui.withAlpha(PAPER, 0.85f));
                c.drawRoundRect(x, cy - dot / 2f, x + w, cy + dot / 2f, dot / 2f, dot / 2f, paint);
                x += w + gap;
            }
        }
    }
}
