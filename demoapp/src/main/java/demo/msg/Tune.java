/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package demo.msg;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;

/**
 * A player that plays nothing: it tells the system that a song is on, with its name, who plays it
 * and a cover, and answers to pause, play, next and previous. For trying the launcher's "now
 * playing" widget:  am start -n demo.msg.chat/demo.msg.Tune
 */
public final class Tune extends Activity {
    private static final String[][] SONGS = {{"Blue in Green", "Miles Davis"}, {"So What", "Miles Davis"},
            {"Naima", "John Coltrane"}};
    private static MediaSession session;
    private static int song;
    private static boolean playing = true;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (session == null) {
            session = new MediaSession(getApplicationContext(), "demo");
            session.setCallback(new MediaSession.Callback() {
                @Override
                public void onPlay() {
                    playing = true;
                    tell();
                }

                @Override
                public void onPause() {
                    playing = false;
                    tell();
                }

                @Override
                public void onSkipToNext() {
                    song = (song + 1) % SONGS.length;
                    tell();
                }

                @Override
                public void onSkipToPrevious() {
                    song = (song + SONGS.length - 1) % SONGS.length;
                    tell();
                }
            });
        }
        tell();
        session.setActive(true);
        finish();
    }

    private static void tell() {
        Bitmap cover = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(cover);
        c.drawColor(new int[] {0xFF1B3A5C, 0xFF5C1B3A, 0xFF1B5C3A}[song]);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x55FFFFFF);
        c.drawCircle(150, 150, 110, p);
        p.setColor(0xFF101010);
        c.drawCircle(150, 150, 26, p);
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, SONGS[song][0])
                .putString(MediaMetadata.METADATA_KEY_ARTIST, SONGS[song][1])
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover).build());
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
                        | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, 0, 1f).build());
    }
}
