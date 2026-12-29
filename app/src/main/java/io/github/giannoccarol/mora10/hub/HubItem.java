/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

/** One row of the Hub: a conversation, a call or a plain notification. */
public final class HubItem {
    public static final int KIND_NOTIFICATION = 0;
    public static final int KIND_MESSAGE = 1;
    public static final int KIND_EMAIL = 2;
    public static final int KIND_CALL = 3;
    public static final int KIND_SOCIAL = 4;

    /** Where a row comes from: a notification, the phone's text messages, the call log. */
    public static final int SRC_NOTIFICATION = 0;
    public static final int SRC_SMS = 1;
    public static final int SRC_CALL = 2;

    public long id;
    /** Key of the notification behind this row while it is still posted. */
    public String key;
    public String pkg;
    public int kind;
    /** Conversation id for messaging rows (one row per conversation), null otherwise. */
    public String conv;
    public String title;
    public String text;
    public long time;
    public boolean unread;
    /** The notification is still in the status bar. */
    public boolean active;

    public int source;
    /** Marked by the user: it is kept past the days the Hub keeps and shows under "Flagged". */
    public boolean flagged;
    /** Put off until this time, when it comes back as unread; 0 when it was not. */
    public long later;
    /** Serial number of the profile (personal, work) whose app posted it. */
    public long user;
    /** Android treats this conversation as a priority one. */
    public boolean important;
    /** The app's own id for the conversation: it opens the chat when the notification is gone. */
    public String shortcut;
    /** What the app said about who wrote: a contact, a "tel:" or a "mailto:" address. */
    public String person;
    /** The line some apps put under the title: for mail, usually the account it arrived on. */
    public String sub;
    /** File of the sender's picture kept by {@link Faces}, or null. */
    public String face;
    /** File of the picture the notification carried, or null. */
    public String pic;
    /** The newest line of the conversation is the user's own. */
    public boolean lastOut;
    /** When the entry was last read: what came after is new when it is opened. */
    public long seen;

    /**
     * The user's words for priority were in a line before the last one, which had not been read
     * when the next came: the entry stays a priority until something is said after it is read.
     */
    public boolean held;

    // What those words say of the line it shows: worked out by HubStore when it is asked, and again
    // when the entry or the words change. Not kept in the database.
    int judged;
    String judgedTitle;
    String judgedText;
    boolean byWords;

    /** One message of a conversation. */
    public static final class Msg {
        public String sender;
        public String text;
        public long time;
        public boolean outgoing;
        /** File of the sender's picture, in group conversations. */
        public String face;
        /** File of the picture sent with the message. */
        public String pic;
        /** Sent from the Hub and not yet shown back by the app. */
        public boolean pending;
        /** Android kept its words back (see {@link Hidden}): they can be read in the app alone. */
        public boolean hidden;
    }
}
