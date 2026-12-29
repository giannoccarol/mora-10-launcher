/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.view.View;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;

/**
 * One of the launcher's own widgets: a view drawn by hand like the rest of the launcher, which
 * lives only on the widget page. It works (ticks, listens) only while the page is in sight.
 */
public abstract class MoraWidget extends View {
    public static final String DAY = "mora:day";
    public static final String CLOCK = "mora:clock";
    public static final String AGENDA = "mora:agenda";
    public static final String MUSIC = "mora:music";
    public static final String PEOPLE = "mora:people";
    public static final String ACTIONS = "mora:actions";
    public static final String SEARCH = "mora:search";
    public static final String DEVICE = "mora:device";
    public static final String TODO = "mora:todo";
    public static final String NOTE = "mora:note";
    public static final String COUNTDOWN = "mora:countdown";
    public static final String STOPWATCH = "mora:stopwatch";
    /** Every kind, in the order the picker shows them. */
    public static final String[] KINDS = {DAY, MUSIC, DEVICE, TODO, CLOCK, AGENDA, PEOPLE, ACTIONS, SEARCH, NOTE,
            COUNTDOWN, STOPWATCH};

    protected final HomeActivity home;
    protected final Look look;
    protected final WidgetModel.Item item;
    private boolean shown;
    private Runnable saver;

    protected MoraWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home);
        this.home = home;
        this.look = look;
        this.item = item;
    }

    public static MoraWidget create(HomeActivity home, Look look, WidgetModel.Item item) {
        switch (item.kind) {
            case DAY:
                return new DayWidget(home, look, item);
            case TODO:
                return new TodoWidget(home, look, item);
            case CLOCK:
                return new ClockWidget(home, look, item);
            case AGENDA:
                return new AgendaWidget(home, look, item);
            case MUSIC:
                return new MusicWidget(home, look, item);
            case PEOPLE:
                return new PeopleWidget(home, look, item);
            case ACTIONS:
                return new ActionsWidget(home, look, item);
            case SEARCH:
                return new SearchWidget(home, look, item);
            case DEVICE:
                return new DeviceWidget(home, look, item);
            case NOTE:
                return new NoteWidget(home, look, item);
            case COUNTDOWN:
                return new CountdownWidget(home, look, item);
            case STOPWATCH:
                return new StopwatchWidget(home, look, item);
            default:
                return null;
        }
    }

    public static int name(String kind) {
        switch (kind) {
            case DAY:
                return R.string.widget_day;
            case TODO:
                return R.string.widget_todo;
            case AGENDA:
                return R.string.widget_agenda;
            case MUSIC:
                return R.string.widget_music;
            case PEOPLE:
                return R.string.widget_people;
            case ACTIONS:
                return R.string.widget_actions;
            case SEARCH:
                return R.string.dock_search;
            case DEVICE:
                return R.string.widget_device;
            case NOTE:
                return R.string.widget_note;
            case COUNTDOWN:
                return R.string.widget_countdown;
            case STOPWATCH:
                return R.string.widget_stopwatch;
            default:
                return R.string.widget_clock;
        }
    }

    public static int about(String kind) {
        switch (kind) {
            case DAY:
                return R.string.widget_day_about;
            case TODO:
                return R.string.widget_todo_about;
            case AGENDA:
                return R.string.widget_agenda_about;
            case MUSIC:
                return R.string.widget_music_about;
            case PEOPLE:
                return R.string.widget_people_about;
            case ACTIONS:
                return R.string.widget_actions_about;
            case SEARCH:
                return R.string.widget_search_about;
            case DEVICE:
                return R.string.widget_device_about;
            case NOTE:
                return R.string.widget_note_about;
            case COUNTDOWN:
                return R.string.widget_countdown_about;
            case STOPWATCH:
                return R.string.widget_stopwatch_about;
            default:
                return R.string.widget_clock_about;
        }
    }

    /** The size a widget of this kind starts with: columns (2 or 4) and rows. */
    public static int[] size(String kind) {
        switch (kind) {
            case DAY:
            case AGENDA:
            case MUSIC:
            case DEVICE:
                return new int[] {4, 3};
            case TODO:
                return new int[] {4, 4};
            case PEOPLE:
            case ACTIONS:
                return new int[] {4, 2};
            case SEARCH:
                return new int[] {4, 1};
            case NOTE:
            case COUNTDOWN:
            case STOPWATCH:
                return new int[] {2, 2};
            default:
                return new int[] {4, 2};
        }
    }

    /** Called when the page comes into sight and when it leaves: the widget wakes and rests with it. */
    public final void setShown(boolean on) {
        if (shown == on) return;
        shown = on;
        if (on) onShown();
        else onHidden();
    }

    protected boolean isShownNow() {
        return shown;
    }

    protected void onShown() {}

    /** The page gives each widget the way to have what it keeps in its item written down. */
    public final void setSaver(Runnable r) {
        saver = r;
    }

    /** What the widget keeps in its item changed, by itself and not from its settings. */
    protected final void saved() {
        if (saver != null) saver.run();
    }

    protected void onHidden() {}

    /** Asks what the widget can be set to, in a sheet; null for a widget with nothing to set. */
    public Runnable settings(Context c, Runnable changed) {
        return null;
    }
}
