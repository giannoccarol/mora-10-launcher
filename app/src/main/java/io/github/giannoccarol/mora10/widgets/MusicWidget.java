/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.Rating;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.SystemClock;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.HubService;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What is playing: its cover, the song and who plays it, how far it is, in grains that can be
 * dragged, and the keys. It follows whichever player is playing, through the access to
 * notifications the Hub already has; with two of them a key goes from one to the other.
 *
 * <p>The favourite and the queue are the player's own: their keys are there only for a player that
 * offers them.
 */
final class MusicWidget extends SpotWidget {
    private static final int COVER = 1;
    private static final int GRAINS = 2;
    private static final int BACK = 3;
    private static final int PLAY = 4;
    private static final int NEXT = 5;
    private static final int LIKE = 6;
    private static final int QUEUE = 7;
    private static final int OTHER = 8;
    /** How players name the action that keeps a song, among those they add of their own. */
    private static final Pattern KEEPS = Pattern.compile(
            "fav|like|love|heart|thumb|star|rate|rating|save|collection|library|prefer|cuore|cœur|lieb|gefällt|polub|beğen|suka|curt",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private MediaController player;
    private int players;
    /** The player the key was used to go to; it stays the one shown while it is there. */
    private MediaSession.Token asked;
    private boolean allowed = true;

    private PlaybackState state;
    private String title;
    private String artist;
    private String source;
    private String output;
    private boolean headphones;
    private long length;
    private Bitmap cover;
    /** The cover as wide as it is drawn, made once for each song and size. */
    private Bitmap drawn;
    private BitmapShader shader;
    private float drawnSide;
    private boolean canSeek;
    private Boolean hearted;
    private PlaybackState.CustomAction like;
    private Drawable likeIcon;
    private boolean queue;
    /** Where the finger is along the song, or -1. */
    private float drag = -1f;

    private final MediaController.Callback follow = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState s) {
            state = s;
            keys();
            change();
            run();
        }

        @Override
        public void onMetadataChanged(MediaMetadata m) {
            song(m);
            change();
        }

        @Override
        public void onQueueChanged(List<MediaSession.QueueItem> q) {
            queue = q != null && q.size() > 1;
            change();
        }

        @Override
        public void onSessionDestroyed() {
            find();
        }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = controllers -> find();
    /** The song goes on: drawn again when the next second, or the next grain, is due. */
    private final Runnable run = this::run;

    // Worked out in place().
    private boolean small;
    private boolean low;
    private float pad;
    private float side;
    private float coverTop;
    private float left;
    private float headTop;
    private float titleTop;
    private float titleSize;
    private float artistSize;
    private float grainsTop;
    private float grainsTall;
    private float timesTop;
    private int count;
    private float dot;
    private float keysY;
    private float keySide;
    private float playSide;
    private final ArrayList<float[]> keyAt = new ArrayList<>();
    private final float[] dots = new float[64];

    MusicWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_music));
    }

    // ---- the player ----------------------------------------------------------------------------

    private MediaSessionManager manager() {
        return (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
    }

    private List<MediaController> all() {
        ArrayList<MediaController> out = new ArrayList<>();
        try {
            for (MediaController c : manager().getActiveSessions(new ComponentName(getContext(), HubService.class))) {
                if (c.getMetadata() != null) out.add(c);
            }
            allowed = true;
        } catch (SecurityException e) {
            allowed = false;
        } catch (RuntimeException ignored) {
            // No media service on this build.
        }
        return out;
    }

    private static boolean plays(PlaybackState s) {
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    /** Takes the player that was asked for, or the one that is playing, or else the first that has a song. */
    private void find() {
        List<MediaController> all = all();
        players = all.size();
        MediaController best = null;
        for (MediaController c : all) if (c.getSessionToken().equals(asked)) best = c;
        if (best == null) asked = null;
        for (MediaController c : all) if (best == null && plays(c.getPlaybackState())) best = c;
        if (best == null && !all.isEmpty()) best = all.get(0);
        take(best);
    }

    private void take(MediaController c) {
        if (player != null) player.unregisterCallback(follow);
        player = c;
        drag = -1f;
        state = null;
        if (c != null) {
            if (isShownNow()) c.registerCallback(follow);
            state = c.getPlaybackState();
            source = null;
            try {
                PackageManager pm = getContext().getPackageManager();
                source = pm.getApplicationLabel(pm.getApplicationInfo(c.getPackageName(), 0)).toString();
            } catch (PackageManager.NameNotFoundException e) {
                // A player this build may not see: the song says enough.
            }
            List<MediaSession.QueueItem> q = c.getQueue();
            queue = q != null && q.size() > 1;
            song(c.getMetadata());
            keys();
            route();
        }
        change();
        run();
    }

    private void song(MediaMetadata m) {
        title = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_TITLE);
        if (TextUtils.isEmpty(title) && m != null) title = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        artist = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (TextUtils.isEmpty(artist) && m != null) artist = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        if (TextUtils.isEmpty(artist) && m != null) artist = m.getString(MediaMetadata.METADATA_KEY_ALBUM);
        length = m == null ? 0 : Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
        Bitmap b = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null && m != null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b == null && m != null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        cover(b);
        hearted = null;
        Rating r = m == null ? null : m.getRating(MediaMetadata.METADATA_KEY_USER_RATING);
        if (player != null && player.getRatingType() == Rating.RATING_HEART) hearted = r != null && r.isRated() && r.hasHeart();
        if (b != null || m == null) return;
        // The cover may be a file of the player's that it lets others read.
        String at = m.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI);
        if (at == null) at = m.getString(MediaMetadata.METADATA_KEY_ART_URI);
        if (at == null || !at.startsWith("content:")) return;
        final Uri uri = Uri.parse(at);
        final String song = title;
        final Context c = getContext().getApplicationContext();
        App.IO.execute(() -> {
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                final Bitmap found = BitmapFactory.decodeStream(in);
                App.MAIN.post(() -> {
                    if (found == null || !TextUtils.equals(song, title) || cover != null) return;
                    cover(found);
                    change();
                });
            } catch (java.io.IOException | RuntimeException e) {
                // The note stands in.
            }
        });
    }

    private void cover(Bitmap b) {
        cover = b;
        drawn = null;
        shader = null;
    }

    /** What the player lets be done with the song, beyond playing it. */
    private void keys() {
        canSeek = state != null && (state.getActions() & PlaybackState.ACTION_SEEK_TO) != 0;
        PlaybackState.CustomAction found = null;
        if (state != null && player != null
                && (hearted == null || (state.getActions() & PlaybackState.ACTION_SET_RATING) == 0)) {
            hearted = null;
            for (PlaybackState.CustomAction a : state.getCustomActions()) {
                if (KEEPS.matcher(a.getAction() + " " + a.getName()).find()) {
                    found = a;
                    break;
                }
            }
        }
        if (found == null) likeIcon = null;
        else if (like == null || likeIcon == null || like.getIcon() != found.getIcon()) likeIcon = picture(found.getIcon());
        like = likeIcon == null ? null : found;
    }

    private Drawable picture(int id) {
        try {
            Resources r = getContext().getPackageManager().getResourcesForApplication(player.getPackageName());
            Drawable d = r.getDrawable(id, null);
            return d == null ? null : d.mutate();
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }

    /** Where the sound comes out: the name of what is connected, or the phone itself. */
    private void route() {
        output = null;
        headphones = false;
        try {
            AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                int t = d.getType();
                // 26 and 27 are the headset and the speaker of Bluetooth LE, newer than Android 11.
                if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == 26 || t == 27) {
                    headphones = true;
                    output = d.getProductName() == null ? null : d.getProductName().toString();
                    break;
                }
                if (t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                        || t == AudioDeviceInfo.TYPE_USB_HEADSET) {
                    headphones = true;
                    output = getContext().getString(R.string.music_headphones);
                }
            }
        } catch (RuntimeException e) {
            // Not said.
        }
    }

    private long position() {
        if (state == null) return 0;
        long at = state.getPosition();
        if (plays(state) && state.getLastPositionUpdateTime() > 0) {
            at += (long) ((SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime()) * state.getPlaybackSpeed());
        }
        return Math.max(0, length > 0 ? Math.min(length, at) : at);
    }

    private void run() {
        removeCallbacks(run);
        if (!isShownNow() || !plays(state) || length <= 0 || count == 0) return;
        invalidate();
        float speed = Math.max(0.1f, state.getPlaybackSpeed());
        // Without the times under them only the grains move.
        long each = timesTop > 0 ? 1000 : Math.max(1000, length / count);
        postDelayed(run, (long) ((each - position() % each) / speed) + 20);
    }

    @Override
    protected void onShown() {
        try {
            manager().addOnActiveSessionsChangedListener(sessions, new ComponentName(getContext(), HubService.class));
        } catch (RuntimeException ignored) {
            // Without the access to notifications: find() says so.
        }
        find();
    }

    @Override
    protected void onHidden() {
        removeCallbacks(run);
        try {
            manager().removeOnActiveSessionsChangedListener(sessions);
        } catch (RuntimeException ignored) {
            // Never added.
        }
        if (player != null) player.unregisterCallback(follow);
    }

    // ---- what the keys do ----------------------------------------------------------------------

    private void open() {
        if (!allowed) {
            home.startSafely(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), null);
            return;
        }
        if (player == null) {
            home.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC), null);
            return;
        }
        try {
            PendingIntent open = player.getSessionActivity();
            if (open != null) {
                open.send();
                return;
            }
        } catch (PendingIntent.CanceledException ignored) {
            // The app is opened by its front door instead.
        }
        Intent launch = home.getPackageManager().getLaunchIntentForPackage(player.getPackageName());
        if (launch != null) home.startSafely(launch, null);
    }

    private void press(int key) {
        if (player == null) return;
        MediaController.TransportControls t = player.getTransportControls();
        Haptics.tap(this);
        switch (key) {
            case BACK:
                t.skipToPrevious();
                break;
            case NEXT:
                t.skipToNext();
                break;
            case PLAY:
                if (plays(state)) t.pause();
                else t.play();
                break;
            case LIKE:
                if (hearted != null) t.setRating(Rating.newHeartRating(!hearted));
                else if (like != null) t.sendCustomAction(like, null);
                break;
            default:
                break;
        }
    }

    private void other() {
        List<MediaController> all = all();
        players = all.size();
        if (players < 2 || player == null) {
            find();
            return;
        }
        Haptics.tap(this);
        int at = 0;
        for (int i = 0; i < all.size(); i++) if (all.get(i).getSessionToken().equals(player.getSessionToken())) at = i;
        MediaController to = all.get((at + 1) % all.size());
        asked = to.getSessionToken();
        take(to);
    }

    private void queue() {
        final MediaController from = player;
        List<MediaSession.QueueItem> q = from == null ? null : from.getQueue();
        if (q == null || q.isEmpty()) return;
        Sheet s = new Sheet(home, home.getString(R.string.music_queue));
        long now = state == null ? -1 : state.getActiveQueueItemId();
        int start = 0;
        for (int i = 0; i < q.size(); i++) if (q.get(i).getQueueId() == now) start = i;
        for (int i = start; i < q.size() && i < start + 30; i++) {
            final MediaSession.QueueItem it = q.get(i);
            CharSequence name = it.getDescription().getTitle();
            s.choice(null, null, name == null ? "–" : name, it.getDescription().getSubtitle(), it.getQueueId() == now,
                    () -> from.getTransportControls().skipToQueueItem(it.getQueueId()));
        }
        s.show();
    }

    private void seek(float part, boolean done) {
        if (player == null || length <= 0) return;
        if (done) {
            player.getTransportControls().seekTo((long) (part * length));
            Haptics.tick(this);
            // Until the player says where it is, it is where the finger left it.
            final float left = part;
            drag = part;
            postDelayed(() -> {
                if (drag == left) drag = -1f;
                invalidate();
            }, 400);
        } else {
            if ((int) (part * count) != (int) (drag * count)) Haptics.tickFast(this);
            drag = part;
        }
        invalidate();
    }

    // ---- where it goes -------------------------------------------------------------------------

    @Override
    protected void place(int w, int h) {
        float uw = w / Ui.uf(1);
        small = uw < 440;
        boolean tight = small ? uw < 320 : uw < 640;
        pad = Ui.uf(small ? (tight ? 16 : 18) : tight ? 22 : 26);
        keyAt.clear();
        count = 0;
        timesTop = 0;
        if (!allowed || player == null) {
            spot(COVER, getContext().getString(allowed ? R.string.widget_music_none : R.string.hub_allow_access), pad, pad, w - pad,
                    h - pad, this::open);
            return;
        }
        float tall = h - pad * 2;
        low = tall < Ui.uf(110);
        boolean times = !small && tall > Ui.uf(200);
        boolean grains = !low && length > 0;
        // Two rows of a tall phone's page: everything has to be a little shorter to stand apart.
        boolean squat = !small && !low && tall < Ui.uf(156);
        titleSize = Ui.uf(small || low ? 23 : squat ? 25 : tight ? 29 : times ? 32 : 28);
        artistSize = Ui.uf(small || low || squat ? 19 : 22);
        float titleLine = titleSize * 1.24f;
        float artistLine = artistSize * 1.36f;
        playSide = Ui.uf(low ? 52 : small ? (tight ? 52 : 58) : squat ? 54 : tight ? 60 : times ? 68 : 60);
        keySide = Ui.uf(low ? 46 : small ? (tight ? 48 : 52) : tight ? 46 : 54);
        grainsTall = Ui.uf(squat ? 20 : small ? 26 : 30);
        headTop = -1;
        if (small) {
            side = Math.min(Ui.uf(tight ? 60 : 74), tall);
            coverTop = low ? (h - side) / 2f : pad;
            left = pad + side + Ui.uf(14);
            titleTop = coverTop + (side - titleLine - artistLine) / 2f;
            keysY = h - pad - playSide / 2f;
            float free = keysY - playSide / 2f - coverTop - side;
            grainsTop = coverTop + side + (free - grainsTall) / 2f;
        } else {
            side = Math.min(tall, (w - pad * 2) * 0.46f);
            coverTop = (h - side) / 2f;
            left = pad + side + Ui.uf(low ? 16 : tight ? 22 : 28);
            if (low) {
                titleTop = (h - titleLine - artistLine) / 2f;
                keysY = h / 2f;
            } else {
                keysY = h - pad - playSide / 2f;
                float top = pad;
                if (times) {
                    headTop = pad;
                    top += Ui.uf(26);
                }
                float block = titleLine + artistLine;
                float slide = grains ? grainsTall + (times ? Ui.uf(24) : 0) : 0;
                float space = (keysY - playSide / 2f - top - block - slide) / (grains ? times ? 3 : 2 : 2);
                titleTop = top + (times ? space : 0);
                grainsTop = titleTop + block + space;
                if (grains && times) timesTop = grainsTop + grainsTall;
            }
        }
        float right = w - pad;
        spot(COVER, TextUtils.isEmpty(artist) ? name() : name() + ", " + artist, pad, coverTop,
                low && !small ? right - playSide - keySide * 2 - Ui.uf(24) : right,
                small ? coverTop + side : low ? coverTop + side : titleTop + titleLine + artistLine, this::open);
        if (headTop >= 0 && players > 1) {
            float s = Ui.uf(44);
            spot(OTHER, getContext().getString(R.string.music_other), right - s + Ui.uf(8), headTop + Ui.uf(13) - s / 2f,
                    right + Ui.uf(8), headTop + Ui.uf(13) + s / 2f, this::other);
        }
        float from = small ? pad : left;
        if (grains) {
            count = small ? 20 : 24;
            dot = Ui.uf(small ? (tight ? 8 : 9) : tight ? 8 : 9.5f);
            Spot s = spot(GRAINS, getContext().getString(R.string.music_position) + ", " + mmss(position()) + ", " + mmss(length), from,
                    grainsTop, right, grainsTop + grainsTall, null);
            if (canSeek) {
                s.slide = this::seek;
                s.step = by -> seek(Math.max(0f, Math.min(1f, (position() + by * 10000f) / length)), true);
            }
        }
        // The keys, as far apart as they can be; the player's own at the two ends.
        ArrayList<Integer> ids = new ArrayList<>();
        boolean ends = !small && !low;
        if (ends && (like != null || hearted != null)) ids.add(LIKE);
        ids.add(BACK);
        ids.add(PLAY);
        ids.add(NEXT);
        if (ends && queue) ids.add(QUEUE);
        if (small && low) {
            // One row, half the page: the song and its one key.
            ids.clear();
            ids.add(PLAY);
        }
        float x = from;
        float space;
        float total = playSide + keySide * (ids.size() - 1);
        if (low) {
            space = Ui.uf(12);
            x = right - total - space * (ids.size() - 1);
        } else {
            space = ids.size() < 2 ? 0 : (right - from - total) / (ids.size() - 1);
            // Three alone on a wide widget stand together rather than at its ends.
            if (!small && ids.size() == 3) {
                space = Math.min(space, Ui.uf(28));
                x = from + (right - from - total - space * 2) / 2f;
            }
        }
        for (int id : ids) {
            float s = id == PLAY ? playSide : keySide;
            float cx = x + s / 2f;
            keyAt.add(new float[] {id, cx, s});
            final int which = id;
            spot(id, called(id), cx - s / 2f, keysY - s / 2f, cx + s / 2f, keysY + s / 2f,
                    id == QUEUE ? this::queue : () -> press(which));
            x += s + space;
        }
    }

    private String name() {
        return TextUtils.isEmpty(title) ? getContext().getString(R.string.widget_music) : title;
    }

    private String called(int id) {
        switch (id) {
            case BACK:
                return getContext().getString(R.string.music_back);
            case NEXT:
                return getContext().getString(R.string.music_next);
            case LIKE:
                return like != null ? like.getName().toString() : getContext().getString(R.string.music_like);
            case QUEUE:
                return getContext().getString(R.string.music_queue);
            default:
                return getContext().getString(plays(state) ? R.string.music_pause : R.string.music_play);
        }
    }

    private static String mmss(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    // ---- the drawing ---------------------------------------------------------------------------

    @Override
    protected void paint(Canvas c, int w, int h) {
        Context ctx = getContext();
        if (!allowed || player == null) {
            float g = Ui.uf(34);
            icon(c, Glyph.MUSIC, pad + g / 2f, h / 2f, g, look.textFaint);
            face(Ui.regular, Ui.uf(small ? 21 : 25), allowed ? look.textDim : look.accent);
            String s = ctx.getString(allowed ? R.string.widget_music_none : R.string.hub_allow_access);
            c.drawText(Ui.fit(s, tp, w - pad * 2 - g - Ui.uf(16), 0.8f), pad + g + Ui.uf(16), h / 2f + Ui.uf(small ? 7 : 9), tp);
            return;
        }
        cover(c);
        float right = w - pad;
        float end = low ? keyAt.get(0)[1] - keyAt.get(0)[2] / 2f - Ui.uf(14) : right;
        if (headTop >= 0) {
            icon(c, headphones ? Glyph.HEADPHONES : Glyph.SPEAKER, left + Ui.uf(11), headTop + Ui.uf(13), Ui.uf(23), look.textDim);
            face(Ui.regular, Ui.uf(20), look.textDim);
            String s = TextUtils.isEmpty(source) ? output : TextUtils.isEmpty(output) ? source : source + " · " + output;
            float at = left + Ui.uf(31);
            if (s != null) {
                c.drawText(cut(s, right - at - (players > 1 ? Ui.uf(44) : 0)), at, base(headTop, Ui.uf(26), Ui.uf(20)), tp);
            }
            if (players > 1) {
                float lit = pressed(OTHER);
                icon(c, Glyph.SWAP, right - Ui.uf(14), headTop + Ui.uf(13), Ui.uf(24),
                        lit == 0f ? look.text : Ui.blend(look.text, look.accent, lit));
            }
        }
        face(Ui.semibold, titleSize, look.text);
        c.drawText(cut(name(), end - left), left, base(titleTop, titleSize * 1.24f, titleSize), tp);
        if (!TextUtils.isEmpty(artist)) {
            face(Ui.regular, artistSize, look.textDim);
            c.drawText(cut(artist, end - left), left, base(titleTop + titleSize * 1.24f, artistSize * 1.36f, artistSize), tp);
        }
        if (count > 0) grains(c, small ? pad : left, right);
        for (float[] k : keyAt) {
            int id = (int) k[0];
            if (id == LIKE || id == QUEUE) {
                loose(c, id, k[1]);
                continue;
            }
            String g = id == BACK ? Glyph.PREVIOUS : id == NEXT ? Glyph.NEXT : plays(state) ? Glyph.PAUSE : Glyph.PLAY;
            key(c, id, g, k[1], keysY, k[2], Ui.uf(id == PLAY ? 32 : 26), id == PLAY);
        }
    }

    /** The player's own two, without a ground of their own. */
    private void loose(Canvas c, int id, float cx) {
        float lit = pressed(id);
        if (lit > 0f) {
            float r = Ui.uf(Look.R_KEY);
            paint.setColor(Ui.withAlpha(look.key, lit));
            c.drawRoundRect(cx - keySide / 2f, keysY - keySide / 2f, cx + keySide / 2f, keysY + keySide / 2f, r, r, paint);
        }
        float s = Ui.uf(26);
        if (id == QUEUE) {
            icon(c, Glyph.QUEUE, cx, keysY, s, look.text);
        } else if (hearted != null) {
            icon(c, hearted ? Glyph.HEART_SOLID : Glyph.HEART, cx, keysY, s, hearted ? look.bright : look.text);
        } else if (likeIcon != null) {
            // The player's own drawing: it tells whether the song is kept, in its own way.
            likeIcon.setTint(look.text);
            int half = Math.round(s / 2f);
            likeIcon.setBounds(Math.round(cx) - half, Math.round(keysY) - half, Math.round(cx) + half, Math.round(keysY) + half);
            likeIcon.draw(c);
        }
    }

    private void cover(Canvas c) {
        float r = Ui.uf(small || low ? Look.R_SMALL : Look.R_KEY);
        rect.set(pad, coverTop, pad + side, coverTop + side);
        if (cover != null && (shader == null || drawnSide != side)) {
            // The middle square of the cover, at the size it is drawn in.
            int s = Math.min(cover.getWidth(), cover.getHeight());
            int px = Math.max(1, Math.round(side));
            try {
                Bitmap square = Bitmap.createBitmap(cover, (cover.getWidth() - s) / 2, (cover.getHeight() - s) / 2, s, s);
                drawn = Bitmap.createScaledBitmap(square, px, px, true);
                shader = new BitmapShader(drawn, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                drawnSide = side;
            } catch (RuntimeException e) {
                cover((Bitmap) null);
            }
        }
        if (shader != null) {
            Matrix m = new Matrix();
            m.setTranslate(rect.left, rect.top);
            shader.setLocalMatrix(m);
            paint.setColor(0xFFFFFFFF);
            paint.setShader(shader);
            c.drawRoundRect(rect, r, r, paint);
            paint.setShader(null);
        } else {
            paint.setColor(look.key);
            c.drawRoundRect(rect, r, r, paint);
            icon(c, Glyph.MUSIC, rect.centerX(), rect.centerY(), side * 0.4f, look.textFaint);
        }
    }

    private void grains(Canvas c, float from, float to) {
        float part = drag >= 0f ? drag : length <= 0 ? 0f : position() / (float) length;
        int now = Math.min(count - 1, (int) (part * count));
        float big = dot + Ui.uf(4);
        float y = grainsTop + grainsTall / 2f;
        // The one that is now is larger, and the others make room for it.
        float gap = (to - from - dot * (count - 1) - big) / (count - 1);
        float x = from;
        float nowX = from;
        for (int i = 0; i < count; i++) {
            float d = i == now ? big : dot;
            if (i == now) nowX = x + d / 2f;
            dots[i * 2] = x + d / 2f;
            dots[i * 2 + 1] = y;
            x += d + gap;
        }
        grains(c, dots, now, dot, look.accentLine);
        if (now < count - 1) {
            float[] rest = java.util.Arrays.copyOfRange(dots, (now + 1) * 2, count * 2);
            grains(c, rest, count - 1 - now, dot, look.grain);
        }
        grains(c, new float[] {nowX, y}, 1, drag >= 0f ? big * 1.35f : big, look.bright);
        if (timesTop <= 0) return;
        face(Ui.regular, Ui.uf(19), look.textDim);
        float by = base(timesTop, Ui.uf(24), Ui.uf(19));
        c.drawText(mmss((long) (part * length)), from, by, tp);
        String end = mmss(length);
        c.drawText(end, to - tp.measureText(end), by, tp);
    }
}
