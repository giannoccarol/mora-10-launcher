/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * A conversation as bubbles. A run of messages from the same side sits close together; the name
 * is shown once above a run when it is not the same person as the chat's title, the time once
 * below it. In a group each run carries the picture of who wrote. The name of the day stands
 * between messages of different days, and a line marks where the new ones begin. A picture sent
 * with a message shows above its words; links, numbers and addresses in the words can be touched.
 */
final class Bubbles extends BaseAdapter {
    interface Host {
        /** A message held: what can be done with its words. */
        void bubbleMenu(HubItem.Msg m);

        /** Something touched that only the app can show: a picture, a message Android hides. */
        void openMessage(HubItem.Msg m);
    }

    private static final int MSG = 0;
    private static final int DAY = 1;
    private static final int NEW = 2;

    private static final class Line {
        int type;
        HubItem.Msg msg;
        String label;
        boolean first;
        boolean lastOfRun;
    }

    private final Look look;
    private final ListView list;
    private final Host host;
    private final ArrayList<Line> lines = new ArrayList<>();
    private List<HubItem.Msg> msgs = new ArrayList<>();
    private HubItem item;
    private HubItem shownFor;
    private boolean group;

    Bubbles(Look look, ListView list, Host host) {
        this.look = look;
        this.list = list;
        this.host = host;
    }

    /**
     * Shows the messages of an entry.
     *
     * @param newAfter messages that came in after this time are new: a line stands above the first
     * @param at the time of a message to bring into view, or 0 for the newest
     */
    void set(HubItem it, List<HubItem.Msg> list, long newAfter, long at) {
        // One more message in the conversation that is open: its bubble clears in its place.
        final boolean grew = it == shownFor && list.size() == msgs.size() + 1 && !msgs.isEmpty();
        // The same messages again (something else in the Hub changed): the reader stays where he is.
        final boolean same = it == shownFor && list.size() == msgs.size() && at == 0;
        // Where the lowest message in sight stood, to move them all up from there.
        long lastTime = 0;
        int lastTop = 0;
        for (int i = this.list.getChildCount() - 1; grew && i >= 0; i--) {
            int at0 = this.list.getFirstVisiblePosition() + i;
            if (at0 >= lines.size() || lines.get(at0).type != MSG) continue;
            lastTime = lines.get(at0).msg.time;
            lastTop = this.list.getChildAt(i).getTop();
            break;
        }
        final long stoodTime = lastTime;
        final int stoodTop = lastTop;
        shownFor = it;
        item = it;
        msgs = list;
        group = false;
        String one = null;
        for (HubItem.Msg m : list) {
            if (m.outgoing || TextUtils.isEmpty(m.sender)) continue;
            if (one == null) one = m.sender;
            else if (!one.equals(m.sender)) group = true;
        }
        lines.clear();
        Context c = this.list.getContext();
        Calendar cal = Calendar.getInstance();
        long lastDay = -1;
        boolean marked = false;
        for (int i = 0; i < list.size(); i++) {
            HubItem.Msg m = list.get(i);
            if (m.time > 0) {
                cal.setTimeInMillis(m.time);
                long day = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR);
                if (day != lastDay && (lastDay != -1 || !DateUtils.isToday(m.time))) {
                    Line d = new Line();
                    d.type = DAY;
                    d.label = dayLabel(c, m.time);
                    lines.add(d);
                }
                lastDay = day;
            }
            if (!marked && !m.outgoing && newAfter > 0 && m.time > newAfter && i > 0) {
                Line n = new Line();
                n.type = NEW;
                lines.add(n);
                marked = true;
            }
            Line l = new Line();
            l.type = MSG;
            l.msg = m;
            Line before = lines.isEmpty() ? null : lines.get(lines.size() - 1);
            l.first = before == null || before.type != MSG || !sameSide(before.msg, m);
            lines.add(l);
        }
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            if (l.type != MSG) continue;
            Line next = i + 1 < lines.size() ? lines.get(i + 1) : null;
            l.lastOfRun = next == null || next.type != MSG || !sameSide(l.msg, next.msg);
        }
        notifyDataSetChanged();
        final int target = at > 0 ? positionOfTime(at) : Math.max(0, lines.size() - 1);
        final ListView lv = this.list;
        if (same) return;
        lv.post(() -> {
            lv.setSelection(target);
            if (!grew || !Motion.on()) return;
            Motion.beforeDraw(lv, () -> {
                View row = lv.getChildAt(lv.getChildCount() - 1);
                if (row == null || msgs.isEmpty()) return;
                // The place opens and the bubble clears in it: those above go up together.
                float up = 0f;
                for (int i = lv.getChildCount() - 1; stoodTime > 0 && i >= 0; i--) {
                    Line l = lines.get(Math.min(lines.size() - 1, lv.getFirstVisiblePosition() + i));
                    if (l.type != MSG || l.msg.time != stoodTime || lv.getChildAt(i) == row) continue;
                    up = Math.max(0f, stoodTop - lv.getChildAt(i).getTop());
                    break;
                }
                for (int i = 0; i < lv.getChildCount(); i++) {
                    View v = lv.getChildAt(i);
                    v.setTranslationY(up);
                    v.animate().translationY(0f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
                }
                row.setAlpha(0f);
                row.animate().alpha(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
            });
        });
    }

    /** The newest message that came from the other side, or null. */
    HubItem.Msg newestIncoming() {
        for (int i = msgs.size() - 1; i >= 0; i--) if (!msgs.get(i).outgoing) return msgs.get(i);
        return null;
    }

    HubItem.Msg newest() {
        return msgs.isEmpty() ? null : msgs.get(msgs.size() - 1);
    }

    private int positionOfTime(long time) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).type == MSG && lines.get(i).msg.time >= time) return i;
        }
        return Math.max(0, lines.size() - 1);
    }

    private static String dayLabel(Context c, long time) {
        if (DateUtils.isToday(time)) return c.getString(R.string.today);
        if (DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS)) return c.getString(R.string.yesterday);
        String s = DateUtils.formatDateTime(c, time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_ABBREV_MONTH);
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
    }

    private static boolean sameSide(HubItem.Msg a, HubItem.Msg b) {
        return a.outgoing == b.outgoing && TextUtils.equals(a.sender, b.sender);
    }

    @Override
    public int getCount() {
        return lines.size();
    }

    @Override
    public Object getItem(int position) {
        return lines.get(position).msg;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public boolean isEnabled(int position) {
        return false;
    }

    @Override
    public int getViewTypeCount() {
        return 3;
    }

    @Override
    public int getItemViewType(int position) {
        return lines.get(position).type;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Context c = parent.getContext();
        Line l = lines.get(position);
        if (l.type != MSG) {
            TextView t = (TextView) convertView;
            if (t == null) {
                t = Ui.line(c, 20, look.textDim, Ui.semibold);
                t.setGravity(Gravity.CENTER);
                t.setLayoutParams(new ListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.u(58)));
            }
            t.setTextColor(l.type == NEW ? look.accent : look.textDim);
            t.setText(l.type == NEW ? c.getString(R.string.hub_new) : l.label);
            return t;
        }
        Row row = convertView instanceof Row ? (Row) convertView : new Row(c);
        row.bind(l);
        return row;
    }

    /** One message: the picture of who wrote (in a group), then the name, the picture sent, the words, the time. */
    private final class Row extends LinearLayout {
        private final FaceView face;
        private final LinearLayout column;
        private final TextView who;
        private final ImageView picture;
        private final TextView body;
        private final TextView meta;
        private final Runnable pictureArrived = this::showPicture;
        private HubItem.Msg msg;

        Row(Context c) {
            super(c);
            setOrientation(HORIZONTAL);
            face = new FaceView(c, look);
            LayoutParams flp = new LayoutParams(Ui.u(46), Ui.u(46));
            flp.setMargins(0, Ui.u(24), Ui.u(10), 0);
            addView(face, flp);
            column = new LinearLayout(c);
            column.setOrientation(VERTICAL);
            who = Ui.line(c, 20, look.textDim, Ui.semibold);
            Ui.pad(who, 14, 0, 14, 5);
            picture = new ImageView(c);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setClipToOutline(true);
            picture.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Ui.uf(Look.R_KEY));
                }
            });
            picture.setOnClickListener(v -> {
                if (msg != null) host.openMessage(msg);
            });
            body = Ui.label(c, 26, look.text, Ui.regular);
            body.setLineSpacing(Ui.uf(3), 1f);
            Ui.pad(body, 22, 13, 22, 14);
            body.setMaxWidth(Math.round(Ui.screenW * 0.76f));
            body.setAutoLinkMask(Linkify.WEB_URLS | Linkify.EMAIL_ADDRESSES | Linkify.PHONE_NUMBERS);
            body.setLinksClickable(true);
            body.setOnLongClickListener(v -> {
                if (msg != null) host.bubbleMenu(msg);
                return true;
            });
            meta = Ui.line(c, 19, look.textFaint, Ui.regular);
            Ui.pad(meta, 14, 5, 14, 0);
            column.addView(who, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            LayoutParams plp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            plp.bottomMargin = Ui.u(4);
            column.addView(picture, plp);
            column.addView(body, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            column.addView(meta, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            addView(column, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            App.get().hub().pictures().addListener(pictureArrived);
        }

        @Override
        protected void onDetachedFromWindow() {
            App.get().hub().pictures().removeListener(pictureArrived);
            super.onDetachedFromWindow();
        }

        void bind(Line l) {
            // A row taken up again starts as it stands, whatever it was doing when it left.
            animate().cancel();
            setScaleX(1f);
            setScaleY(1f);
            setAlpha(1f);
            Context c = getContext();
            HubItem.Msg m = l.msg;
            msg = m;
            setGravity(m.outgoing ? Gravity.END : Gravity.START);
            column.setGravity(m.outgoing ? Gravity.END : Gravity.START);
            setPadding(Ui.u(16), Ui.u(l.first ? 12 : 3), Ui.u(16), 0);

            boolean named = l.first && !m.outgoing && !TextUtils.isEmpty(m.sender)
                    && item != null && !TextUtils.equals(m.sender, item.title);
            who.setVisibility(named ? VISIBLE : GONE);
            who.setText(m.sender);

            // In a group the first message of a run carries the picture of who wrote; the others keep its place.
            boolean facePlace = group && !m.outgoing;
            face.setVisibility(!facePlace ? GONE : l.first ? VISIBLE : INVISIBLE);
            ((LayoutParams) face.getLayoutParams()).topMargin = Ui.u(named ? 24 : 0);
            if (facePlace && l.first) {
                face.set(m.face, item == null ? m.sender : item.conv + "|" + m.sender, m.sender);
            }

            boolean words = !TextUtils.isEmpty(m.text);
            body.setVisibility(words ? VISIBLE : GONE);
            body.setLinkTextColor(m.outgoing ? look.onAccent : look.accent);
            body.setText(m.text);
            body.setTextColor(m.outgoing ? look.onAccent : m.hidden ? look.textDim : look.text);
            body.setOnClickListener(m.hidden ? v -> host.openMessage(m) : null);
            body.setClickable(m.hidden);
            // Wide corners, with the one nearest the speaker tightened on the last bubble of a run.
            float big = Ui.uf(Look.R_KEY);
            float small = Ui.uf(8);
            GradientDrawable bubble = new GradientDrawable();
            bubble.setColor(m.outgoing ? look.accentFill : look.surface);
            float bl = !m.outgoing && l.lastOfRun ? small : big;
            float br = m.outgoing && l.lastOfRun ? small : big;
            bubble.setCornerRadii(new float[] {big, big, big, big, br, br, bl, bl});
            if (m.outgoing && look.edge != 0) bubble.setStroke(Ui.u(2), look.edge);
            if (!m.outgoing && !look.dark) bubble.setStroke(Math.max(1, Ui.u(1.5f)), look.line);
            body.setBackground(bubble);
            showPicture();

            String when = m.time > 0 ? DateUtils.formatDateTime(c, m.time, DateUtils.FORMAT_SHOW_TIME) : "";
            if (m.pending) when = (when.isEmpty() ? "" : when + " · ") + c.getString(R.string.hub_sending);
            meta.setVisibility((l.lastOfRun || m.pending) && !when.isEmpty() ? VISIBLE : GONE);
            meta.setText(when);
        }

        private void showPicture() {
            if (msg == null || msg.pic == null) {
                picture.setVisibility(GONE);
                return;
            }
            Bitmap b = App.get().hub().pictures().get(msg.pic);
            picture.setVisibility(VISIBLE);
            int w = Math.round(Ui.screenW * 0.6f);
            int h = b == null ? Math.round(w * 0.66f) : Math.round(w * Math.min(1.4f, b.getHeight() / (float) b.getWidth()));
            ViewGroup.LayoutParams lp = picture.getLayoutParams();
            if (lp.width != w || lp.height != h) {
                lp.width = w;
                lp.height = h;
                picture.setLayoutParams(lp);
            }
            picture.setImageBitmap(b);
            picture.setBackgroundColor(b == null ? look.surface : 0);
        }
    }
}
