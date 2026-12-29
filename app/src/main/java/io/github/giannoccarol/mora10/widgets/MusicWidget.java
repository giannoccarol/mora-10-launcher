/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.hub.HubService;

import java.util.List;

/**
 * What is playing: the song, who plays it, its cover, and the keys to go back, pause and go on.
 * It follows whichever player is playing, through the access to notifications the Hub already
 * has; a touch on the song opens the player.
 */
final class MusicWidget extends MoraWidget {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private MediaController player;
    private boolean allowed = true;
    private float touchX;
    private float keysLeft;
    private final MediaController.Callback follow = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            invalidate();
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            invalidate();
        }

        @Override
        public void onSessionDestroyed() {
            find();
        }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = controllers -> find();

    MusicWidget(HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_music));
        setOnClickListener(v -> tapped());
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchX = e.getX();
        return super.onTouchEvent(e);
    }

    private void tapped() {
        if (!allowed) {
            home.startSafely(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), null);
            return;
        }
        if (player == null) return;
        if (touchX >= keysLeft) {
            // Three keys side by side: back, play or pause, on.
            int key = (int) ((touchX - keysLeft) / Math.max(1f, (getWidth() - Ui.uf(16) - keysLeft) / 3f));
            MediaController.TransportControls t = player.getTransportControls();
            Haptics.tap(this);
            if (key <= 0) t.skipToPrevious();
            else if (key >= 2) t.skipToNext();
            else if (playing()) t.pause();
            else t.play();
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

    private boolean playing() {
        PlaybackState s = player == null ? null : player.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    /** Takes the player that is playing, or else the first that has a song to show. */
    private void find() {
        if (player != null) player.unregisterCallback(follow);
        player = null;
        try {
            MediaSessionManager msm = (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> all = msm.getActiveSessions(new ComponentName(getContext(), HubService.class));
            allowed = true;
            for (MediaController c : all) {
                PlaybackState s = c.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) {
                    player = c;
                    break;
                }
                if (player == null && c.getMetadata() != null) player = c;
            }
        } catch (SecurityException e) {
            allowed = false;
        } catch (RuntimeException ignored) {
            // No media service on this build.
        }
        if (player != null && isShownNow()) player.registerCallback(follow);
        invalidate();
    }

    @Override
    protected void onShown() {
        try {
            MediaSessionManager msm = (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
            msm.addOnActiveSessionsChangedListener(sessions, new ComponentName(getContext(), HubService.class));
        } catch (RuntimeException ignored) {
            // Without the access to notifications: find() says so.
        }
        find();
    }

    @Override
    protected void onHidden() {
        try {
            MediaSessionManager msm = (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
            msm.removeOnActiveSessionsChangedListener(sessions);
        } catch (RuntimeException ignored) {
            // Never added.
        }
        if (player != null) player.unregisterCallback(follow);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        Context ctx = getContext();
        float pad = Ui.uf(22);
        keysLeft = w;
        tp.setTypeface(Ui.regular);
        tp.setTextSize(Ui.uf(25));
        if (!allowed || player == null) {
            float g = Ui.uf(30);
            paint.setColor(look.textFaint);
            Glyph.draw(c, Glyph.PLAY, pad, h / 2f - g / 2f, g, paint, 0f, scratch);
            paint.setStyle(Paint.Style.FILL);
            tp.setColor(allowed ? look.textDim : look.accent);
            c.drawText(ctx.getString(allowed ? R.string.widget_music_none : R.string.hub_allow_access), pad + g + Ui.uf(16),
                    h / 2f + Ui.uf(9), tp);
            return;
        }
        MediaMetadata m = player.getMetadata();
        String title = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (TextUtils.isEmpty(artist) && m != null) artist = m.getString(MediaMetadata.METADATA_KEY_ALBUM);
        Bitmap art = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (art == null && m != null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (TextUtils.isEmpty(title)) title = ctx.getString(R.string.widget_music);

        float side = Math.min(h - pad * 2, Ui.uf(150));
        rect.set(pad, (h - side) / 2f, pad + side, (h + side) / 2f);
        clip.rewind();
        clip.addRoundRect(rect, Ui.uf(Look.R_SMALL), Ui.uf(Look.R_SMALL), Path.Direction.CW);
        if (art != null) {
            c.save();
            c.clipPath(clip);
            paint.setColor(0xFFFFFFFF);
            // The middle square of the cover.
            int s = Math.min(art.getWidth(), art.getHeight());
            android.graphics.Rect src = new android.graphics.Rect((art.getWidth() - s) / 2, (art.getHeight() - s) / 2,
                    (art.getWidth() + s) / 2, (art.getHeight() + s) / 2);
            c.drawBitmap(art, src, rect, paint);
            c.restore();
        } else {
            paint.setColor(look.key);
            c.drawPath(clip, paint);
            float g = side * 0.4f;
            paint.setColor(look.textFaint);
            Glyph.draw(c, Glyph.PLAY, rect.centerX() - g / 2f, rect.centerY() - g / 2f, g, paint, 0f, scratch);
            paint.setStyle(Paint.Style.FILL);
        }

        // The keys stand at the right on a wide widget, under the words on a narrow one.
        float key = Ui.uf(64);
        boolean wide = w > Ui.uf(520);
        float left = rect.right + Ui.uf(20);
        float wordsRight = wide ? w - pad - key * 3 - Ui.uf(10) : w - pad;
        float ky = wide ? h / 2f : rect.bottom - key / 2f;
        float kx = wide ? w - pad - key * 3 : left - Ui.uf(8);
        keysLeft = wide ? kx : left - Ui.uf(8);
        float ty = wide ? h / 2f - Ui.uf(6) : rect.top + Ui.uf(34);
        tp.setTypeface(Ui.semibold);
        tp.setTextSize(Ui.uf(27));
        tp.setColor(look.text);
        c.drawText(TextUtils.ellipsize(title, tp, wordsRight - left, TextUtils.TruncateAt.END).toString(), left, ty, tp);
        if (!TextUtils.isEmpty(artist)) {
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(22));
            tp.setColor(look.textDim);
            c.drawText(TextUtils.ellipsize(artist, tp, wordsRight - left, TextUtils.TruncateAt.END).toString(), left,
                    ty + Ui.uf(32), tp);
        }
        String[] glyphs = {Glyph.PREVIOUS, playing() ? Glyph.PAUSE : Glyph.PLAY, Glyph.NEXT};
        for (int i = 0; i < 3; i++) {
            float cx = kx + key * (i + 0.5f);
            float g = Ui.uf(i == 1 ? 34 : 28);
            if (i == 1) {
                paint.setColor(look.accentFill);
                c.drawCircle(cx, ky, key * 0.44f, paint);
                look.rim(c, cx, ky, key * 0.44f, paint);
            }
            paint.setColor(i == 1 ? look.onAccent : look.text);
            Glyph.draw(c, glyphs[i], cx - g / 2f, ky - g / 2f, g, paint, 0f, scratch);
            paint.setStyle(Paint.Style.FILL);
        }
        if (!wide) keysLeft = kx;
    }
}
