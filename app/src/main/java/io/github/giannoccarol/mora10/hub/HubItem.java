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

    /** One message of a conversation. */
    public static final class Msg {
        public String sender;
        public String text;
        public long time;
        public boolean outgoing;
    }
}
