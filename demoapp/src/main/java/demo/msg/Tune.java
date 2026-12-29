/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package demo.msg;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.SystemClock;

import java.util.ArrayList;

/**
 * Two players that play nothing: each tells the system that a song is on, with its name, who plays
 * it, its length and a cover, and answers to pause, play, next, previous and to a place in the
 * song. The first has a queue too, and an action of its own that keeps a song among the
 * favourites. For trying the launcher's music widget:
 *
 *   am start -n demo.msg.chat/demo.msg.Tune                 the first of them
 *   am start -n demo.msg.chat/demo.msg.Tune --ez two true   both
 *   am start -n demo.msg.chat/demo.msg.Tune --ez stop true  none
 */
public final class Tune extends Activity {
    private static final String KEEP = "demo.KEEP_FAVOURITE";

    private static final class Player extends MediaSession.Callback {
        final MediaSession session;
        final String[][] songs;
        final boolean queue;
        int song;
        boolean playing;
        boolean kept;
        long from;
        long since;

        Player(MediaSession s, String[][] songs, boolean queue, boolean playing, long from) {
            session = s;
            this.songs = songs;
            this.queue = queue;
            this.playing = playing;
            this.from = from;
            since = SystemClock.elapsedRealtime();
            s.setCallback(this);
            if (queue) {
                ArrayList<MediaSession.QueueItem> q = new ArrayList<>();
                for (int i = 0; i < songs.length; i++) {
                    q.add(new MediaSession.QueueItem(new MediaDescription.Builder().setTitle(songs[i][0])
                            .setSubtitle(songs[i][1]).build(), i));
                }
                s.setQueue(q);
            }
            tell();
            s.setActive(true);
        }

        private long at() {
            return from + (playing ? SystemClock.elapsedRealtime() - since : 0);
        }

        private void go(int to) {
            song = (to + songs.length) % songs.length;
            onSeekTo(0);
        }

        @Override
        public void onPlay() {
            from = at();
            since = SystemClock.elapsedRealtime();
            playing = true;
            tell();
        }

        @Override
        public void onPause() {
            from = at();
            playing = false;
            tell();
        }

        @Override
        public void onSeekTo(long to) {
            from = to;
            since = SystemClock.elapsedRealtime();
            tell();
        }

        @Override
        public void onSkipToNext() {
            go(song + 1);
        }

        @Override
        public void onSkipToPrevious() {
            go(song - 1);
        }

        @Override
        public void onSkipToQueueItem(long id) {
            go((int) id);
        }

        @Override
        public void onCustomAction(String action, Bundle extras) {
            if (KEEP.equals(action)) kept = !kept;
            tell();
        }

        private void tell() {
            session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, songs[song][0])
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, songs[song][1])
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, Long.parseLong(songs[song][2]) * 1000)
                    .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover(song + (queue ? 0 : 1))).build());
            PlaybackState.Builder b = new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
                            | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO
                            | (queue ? PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM : 0))
                    .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, at(), playing ? 1f : 0f)
                    .setActiveQueueItemId(song);
            if (queue) {
                b.addCustomAction(KEEP, kept ? "Remove from favourites" : "Add to favourites",
                        kept ? android.R.drawable.btn_star_big_on : android.R.drawable.btn_star_big_off);
            }
            session.setPlaybackState(b.build());
        }

        /** The sun over a harbour, over fields, or the moon. */
        private static Bitmap cover(int which) {
            Bitmap out = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            int[][] colours = {{0xFF3A1B2E, 0xFFF0A35E, 0xFF241223}, {0xFFD8E0D2, 0xFFE08A4B, 0xFF5E7F58},
                    {0xFF14283C, 0xFFE9E4D0, 0xFF0B1826}};
            int[] k = colours[which % colours.length];
            c.drawColor(k[0]);
            p.setColor(k[1]);
            c.drawCircle(264, 152, 84, p);
            p.setColor(k[2]);
            c.drawRect(0, 248, 400, 400, p);
            c.drawRect(24, 176, 72, 248, p);
            c.drawRect(72, 200, 108, 248, p);
            c.drawRect(108, 150, 134, 248, p);
            p.setColor(k[1]);
            for (int i = 0; i < 4; i++) c.drawRoundRect(200 + i * 18, 262 + i * 24, 328 - i * 18, 272 + i * 24, 5, 5, p);
            return out;
        }
    }

    private static Player music;
    private static Player talk;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (getIntent().getBooleanExtra("stop", false)) {
            if (music != null) music.session.release();
            if (talk != null) talk.session.release();
            music = talk = null;
        } else if (music == null) {
            music = new Player(new MediaSession(getApplicationContext(), "music"), new String[][] {
                    {"Notte sul porto", "Trio Calafati", "222"}, {"Lanterne", "Trio Calafati", "187"},
                    {"Bassa marea", "Trio Calafati", "254"}}, true, true, 92000);
        }
        if (getIntent().getBooleanExtra("two", false) && talk == null) {
            talk = new Player(new MediaSession(getApplicationContext(), "talk"), new String[][] {
                    {"Orti in città, 12", "Radio Cortile", "1904"}}, false, false, 640000);
        }
        finish();
    }
}
