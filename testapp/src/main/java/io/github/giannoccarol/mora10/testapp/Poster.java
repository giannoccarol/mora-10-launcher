/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.testapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Behaves like a small chat app: an incoming message is posted as a MessagingStyle notification
 * with "Reply" and "Mark as read" actions, and a reply is appended to the conversation and shown
 * back in the notification, as real messaging apps do.
 */
public final class Poster extends BroadcastReceiver {
    static final String POST = "io.github.giannoccarol.mora10.testapp.POST";
    static final String REPLY = "io.github.giannoccarol.mora10.testapp.REPLY";
    static final String READ = "io.github.giannoccarol.mora10.testapp.READ";
    private static final String CHANNEL = "chat";
    private static final String KEY_REPLY = "reply_text";

    @Override
    public void onReceive(Context c, Intent intent) {
        String chat = intent.getStringExtra("chat");
        if (chat == null) chat = "anna";
        String action = intent.getAction();
        if (POST.equals(action)) {
            String from = intent.getStringExtra("from");
            String text = intent.getStringExtra("text");
            add(c, chat, from == null ? "Anna" : from, text == null ? "Hello" : text);
            show(c, chat);
        } else if (REPLY.equals(action)) {
            Bundle results = RemoteInput.getResultsFromIntent(intent);
            CharSequence text = results == null ? null : results.getCharSequence(KEY_REPLY);
            if (text != null) {
                add(c, chat, "", text.toString());
                show(c, chat);
            }
        } else if (READ.equals(action)) {
            c.getSystemService(NotificationManager.class).cancel(chat, 1);
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("chats", Context.MODE_PRIVATE);
    }

    private static void add(Context c, String chat, String from, String text) {
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(chat, "[]"));
            JSONObject o = new JSONObject();
            o.put("from", from);
            o.put("text", text);
            o.put("time", System.currentTimeMillis());
            arr.put(o);
            prefs(c).edit().putString(chat, arr.toString()).apply();
        } catch (JSONException ignored) {
            // Test helper: nothing to recover.
        }
    }

    static String dump(Context c) {
        StringBuilder b = new StringBuilder();
        for (String chat : prefs(c).getAll().keySet()) {
            b.append(chat).append('\n');
            try {
                JSONArray arr = new JSONArray(prefs(c).getString(chat, "[]"));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String from = o.getString("from");
                    b.append("  ").append(from.isEmpty() ? "me" : from).append(": ").append(o.getString("text")).append('\n');
                }
            } catch (JSONException ignored) {
                // Skip.
            }
        }
        return b.length() == 0 ? "No conversations yet." : b.toString();
    }

    private static void show(Context c, String chat) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Chats", NotificationManager.IMPORTANCE_HIGH));
        Person me = new Person.Builder().setName("Me").build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(me);
        String title = chat;
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(chat, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String from = o.getString("from");
                Person sender = from.isEmpty() ? null : new Person.Builder().setName(from).build();
                if (!from.isEmpty()) title = from;
                style.addMessage(o.getString("text"), o.getLong("time"), sender);
            }
        } catch (JSONException ignored) {
            // Show what we have.
        }
        Uri data = Uri.parse("morachat://" + chat);
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).setData(data), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent reply = PendingIntent.getBroadcast(c, 0,
                new Intent(c, Poster.class).setAction(REPLY).setData(data).putExtra("chat", chat),
                PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent read = PendingIntent.getBroadcast(c, 0,
                new Intent(c, Poster.class).setAction(READ).setData(data).putExtra("chat", chat),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Icon icon = Icon.createWithResource(c, android.R.drawable.stat_notify_chat);
        Notification.Action replyAction = new Notification.Action.Builder(icon, "Reply", reply)
                .addRemoteInput(new RemoteInput.Builder(KEY_REPLY).setLabel("Reply").build())
                .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).build();
        Notification.Action readAction = new Notification.Action.Builder(icon, "Mark as read", read)
                .setSemanticAction(Notification.Action.SEMANTIC_ACTION_MARK_AS_READ).build();
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(title)
                .setStyle(style)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setShortcutId(chat)
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(replyAction)
                .addAction(readAction)
                .build();
        nm.notify(chat, 1, n);
    }
}
