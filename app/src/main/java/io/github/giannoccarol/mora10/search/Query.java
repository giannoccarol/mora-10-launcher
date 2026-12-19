/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.search;

import io.github.giannoccarol.mora10.apps.AppInfo;

/** What was typed, as the sources read it: as it stands, and in lower case without accents. */
public final class Query {
    /** The text, trimmed. */
    public final String text;
    /** Lower case, no accents: what names are compared with. */
    public final String folded;
    /** The folded words, in the order typed. */
    public final String[] words;
    /** One of the kinds of result, to look only there; {@link SearchEngine#ALL} for everything. */
    public final int scope;

    public Query(String raw, int scope) {
        text = raw == null ? "" : raw.trim();
        folded = AppInfo.fold(text);
        words = folded.isEmpty() ? new String[0] : folded.split("\\s+");
        this.scope = scope;
    }
}
