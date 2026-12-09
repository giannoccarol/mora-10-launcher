/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.testapp;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Shows the conversations kept by {@link Poster}, so a reply sent from the Hub can be checked. */
public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView t = new TextView(this);
        t.setPadding(32, 32, 32, 32);
        t.setTextSize(18);
        setContentView(t);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ((TextView) ((android.view.ViewGroup) findViewById(android.R.id.content)).getChildAt(0))
                .setText(Poster.dump(this));
    }
}
