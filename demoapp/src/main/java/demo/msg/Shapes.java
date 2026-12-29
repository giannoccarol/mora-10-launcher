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
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.net.Uri;

/**
 * Posts one notification of each shape real apps use, for tools/hub-check.sh:
 *
 *   am broadcast -n demo.msg.chat/demo.msg.Shapes -a demo.msg.SHAPE -e shape group
 *
 * group: a group chat with a picture for each sender and answers to choose from; photo: a chat
 * with a picture sent in it; mail: a letter
 * with its account under the title, a picture of the sender and "Archive" and "Delete"; call: a
 * missed call with "Call back"; picture: a notification with a large picture; plain: a notice;
 * progress and silent: things the Hub leaves out; timeout: a notice that goes away by itself;
 * gone: takes the notification of the shape named in "what" away, as an app does when it is read.
 */
public final class Shapes extends BroadcastReceiver {
    private static final String CHANNEL = "shapes";
    private static final String QUIET = "quiet";

    @Override
    public void onReceive(Context c, Intent intent) {
        String shape = intent.getStringExtra("shape");
        if (shape == null) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Shapes", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel(QUIET, "Quiet", NotificationManager.IMPORTANCE_LOW));
        long when = System.currentTimeMillis() - intent.getIntExtra("ago", 0) * 60000L;
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_more).setWhen(when).setShowWhen(true)
                .setContentIntent(open);
        switch (shape) {
            case "group": {
                Person me = new Person.Builder().setName("Me").build();
                Person sara = person("Sara Villa", 0xFF2E7D6B);
                Person paolo = person("Paolo Neri", 0xFF8E4EC6);
                Notification.MessagingStyle style = new Notification.MessagingStyle(me)
                        .setConversationTitle("Saturday hike").setGroupConversation(true)
                        .addMessage("Who brings the map?", when - 120000, sara)
                        .addMessage("I do", when - 60000, (Person) null)
                        .addMessage("Meet at 8 at the station", when, paolo);
                PendingIntent reply = PendingIntent.getBroadcast(c, 7,
                        new Intent(c, Shapes.class).setAction("demo.msg.SHAPE").putExtra("shape", "none"),
                        PendingIntent.FLAG_UPDATE_CURRENT);
                b.setStyle(style).setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("Saturday hike")
                        .setLargeIcon(disc("S", 0xFF37474F))
                        .addAction(new Notification.Action.Builder(Icon.createWithResource(c,
                                android.R.drawable.stat_notify_chat), "Reply", reply)
                                .addRemoteInput(new RemoteInput.Builder("reply_text").setLabel("Reply")
                                        .setChoices(new CharSequence[] {"OK", "On my way"}).build())
                                .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).build());
                break;
            }
            case "photo": {
                // A chat in which a picture was sent: the message points to it, as chat apps do.
                Person me = new Person.Builder().setName("Me").build();
                Person nora = person("Nora Sala", 0xFFEF6C00);
                Uri pic = Uri.parse("content://" + c.getPackageName() + ".pics/lake.png");
                Notification.MessagingStyle style = new Notification.MessagingStyle(me)
                        .addMessage("Look where we are", when - 60000, nora)
                        .addMessage(new Notification.MessagingStyle.Message("", when, nora).setData("image/png", pic));
                b.setStyle(style).setCategory(Notification.CATEGORY_MESSAGE).setContentTitle("Nora Sala")
                        .setShortcutId("nora");
                break;
            }
            case "mail":
                b.setContentTitle("Elena Greco").setContentText("Invoice for November")
                        .setStyle(new Notification.BigTextStyle().bigText("Invoice for November\nHello, the invoice "
                                + "is attached. The total is 240 euro, due by the end of the month."))
                        .setSubText("me@example.com").setCategory(Notification.CATEGORY_EMAIL)
                        .setLargeIcon(disc("E", 0xFFC2185B))
                        .addPerson(new Person.Builder().setName("Elena Greco").setUri("mailto:elena@example.com").build())
                        .addAction(action(c, "Archive", 11)).addAction(action(c, "Delete", 12));
                break;
            case "call":
                b.setContentTitle("Missed call").setContentText("Davide Riva").setCategory("missed_call")
                        .addPerson(new Person.Builder().setName("Davide Riva").setUri("tel:+12025550143").build())
                        .addAction(action(c, "Call back", 13)).addAction(action(c, "Message", 14));
                break;
            case "picture": {
                Bitmap pic = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(pic);
                cv.drawColor(0xFF1565C0);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xFFFFD54F);
                cv.drawCircle(360, 90, 50, p);
                b.setContentTitle("Photos").setContentText("3 new photos from the lake")
                        .setStyle(new Notification.BigPictureStyle().bigPicture(pic));
                break;
            }
            case "plain":
                b.setContentTitle("Update installed").setContentText("Version 2.1 is ready to use");
                break;
            case "progress":
                b.setContentTitle("Downloading").setContentText("map.zip").setProgress(100, 40, false);
                break;
            case "silent":
                b = new Notification.Builder(c, QUIET).setSmallIcon(android.R.drawable.stat_notify_more)
                        .setWhen(when).setContentTitle("Tip of the day").setContentText("Swipe to see more");
                break;
            case "hidden": {
                // What Android 15 and later hand the launcher in place of a chat message with a code
                // in it: the app's name, words of Android's own, and nobody who wrote them. Before
                // that nothing was hidden, and there are no such words.
                int id = c.getResources().getIdentifier("redacted_notification_message", "string", "android");
                if (id == 0) return;
                Notification.MessagingStyle style = new Notification.MessagingStyle(
                        new Person.Builder().setName("Me").build());
                if (intent.hasExtra("title")) {
                    // The message before it, that could be read.
                    style.addMessage(intent.getStringExtra("text"), when, person(intent.getStringExtra("title"), 0xFF00838F));
                    b.setContentTitle(intent.getStringExtra("title"));
                } else {
                    style.addMessage(c.getString(id), when, (Person) null);
                    b.setContentTitle(c.getApplicationInfo().loadLabel(c.getPackageManager()));
                }
                b.setStyle(style).setCategory(Notification.CATEGORY_MESSAGE).setShortcutId("codes");
                break;
            }
            case "timeout":
                b.setContentTitle("Code 482913").setContentText("Your code is 482913. It expires in 5 minutes.")
                        .setTimeoutAfter(intent.getIntExtra("after", 3) * 1000L);
                break;
            case "note": {
                // A plain notification with words, a tag and a time of its own. Three from one app
                // make a pile in the Hub; the same words and time under another tag are one
                // notification posted again. "gone" with the tag takes it away, as its app would.
                long at = intent.getLongExtra("at", 0);
                if (at > 0) b.setWhen(at);
                b.setContentTitle(intent.getStringExtra("title")).setContentText(intent.getStringExtra("text"));
                String tag = intent.getStringExtra("tag");
                nm.notify(tag == null ? "note" : tag, 2, b.build());
                return;
            }
            case "gone":
                nm.cancel(intent.getStringExtra("what"), 2);
                return;
            default:
                return;
        }
        nm.notify(shape, 2, b.build());
    }

    private static Notification.Action action(Context c, String title, int code) {
        PendingIntent pi = PendingIntent.getBroadcast(c, code,
                new Intent(c, Shapes.class).setAction("demo.msg.SHAPE").putExtra("shape", "none")
                        .setData(Uri.parse("shape://" + code)), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(Icon.createWithResource(c, android.R.drawable.stat_notify_more),
                title, pi).build();
    }

    private static Person person(String name, int colour) {
        return new Person.Builder().setName(name).setIcon(disc(name.substring(0, 1), colour)).build();
    }

    /** A coloured disc with a letter: a picture that is easy to tell from another. */
    private static Icon disc(String letter, int colour) {
        Bitmap bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(colour);
        cv.drawCircle(48, 48, 48, p);
        p.setColor(0xFFFFFFFF);
        p.setTextSize(48);
        p.setTextAlign(Paint.Align.CENTER);
        cv.drawText(letter, 48, 64, p);
        return Icon.createWithBitmap(bmp);
    }
}
