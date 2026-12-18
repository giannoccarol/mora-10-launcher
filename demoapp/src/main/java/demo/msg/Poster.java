/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package demo.msg;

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
    static final String POST = "demo.msg.POST";
    static final String REPLY = "demo.msg.REPLY";
    static final String READ = "demo.msg.READ";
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
            add(c, chat, from == null ? "Anna" : from, text == null ? "Hello" : text,
                    System.currentTimeMillis() - intent.getIntExtra("ago", 0) * 60000L);
            show(c, chat);
        } else if (REPLY.equals(action)) {
            Bundle results = RemoteInput.getResultsFromIntent(intent);
            CharSequence text = results == null ? null : results.getCharSequence(KEY_REPLY);
            if (text != null) {
                add(c, chat, "", text.toString(), System.currentTimeMillis());
                show(c, chat);
            }
        } else if (READ.equals(action)) {
            c.getSystemService(NotificationManager.class).cancel(chat, 1);
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("chats", Context.MODE_PRIVATE);
    }

    private static void add(Context c, String chat, String from, String text, long time) {
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(chat, "[]"));
            JSONObject o = new JSONObject();
            o.put("from", from);
            o.put("text", text);
            o.put("time", time);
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
        if (c.getPackageName().endsWith(".mail")) {
            String from = chat, text = "";
            long when = System.currentTimeMillis();
            try {
                JSONArray arr = new JSONArray(prefs(c).getString(chat, "[]"));
                JSONObject o = arr.getJSONObject(arr.length() - 1);
                from = o.getString("from");
                text = o.getString("text");
                when = o.getLong("time");
            } catch (JSONException ignored) {
                // Show what we have.
            }
            Notification m = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_notify_more)
                    .setWhen(when).setShowWhen(true)
                    .setContentTitle(from)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setCategory(Notification.CATEGORY_EMAIL)
                    .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                            PendingIntent.FLAG_IMMUTABLE))
                    .build();
            nm.notify(chat, 1, m);
            return;
        }
        Person me = new Person.Builder().setName("Me").build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(me);
        String title = chat;
        long last = System.currentTimeMillis();
        try {
            JSONArray arr = new JSONArray(prefs(c).getString(chat, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String from = o.getString("from");
                Person sender = from.isEmpty() ? null : new Person.Builder().setName(from).build();
                if (!from.isEmpty()) title = from;
                last = o.getLong("time");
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
                .setWhen(last).setShowWhen(true)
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
