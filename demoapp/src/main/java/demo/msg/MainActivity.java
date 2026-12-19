/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package demo.msg;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

/**
 * Shows the conversations kept by {@link Poster}, so a reply sent from the Hub can be checked.
 *
 * It also asks the home for a shortcut, the way a browser does with "Add to Home screen":
 *
 *   am start -n demo.msg.chat/demo.msg.MainActivity --es pin "Train times"
 *
 * The shortcut opens this screen again, which then says which shortcut it was opened from.
 */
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
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        String page = getIntent().getStringExtra("page");
        ((TextView) ((android.view.ViewGroup) findViewById(android.R.id.content)).getChildAt(0))
                .setText((page == null ? "" : "Opened from the shortcut: " + page + "\n\n") + Poster.dump(this));
        String pin = getIntent().getStringExtra("pin");
        if (pin != null) {
            getIntent().removeExtra("pin");
            pin(pin);
        }
    }

    private void pin(String name) {
        ShortcutManager sm = getSystemService(ShortcutManager.class);
        boolean can = sm != null && sm.isRequestPinShortcutSupported();
        Log.i("demo.msg", "pin \"" + name + "\": the home takes shortcuts = " + can);
        if (!can) return;
        // A picture of its own, as a page saved from a browser has: its initial on a colour.
        int side = 432;
        Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float[] hsv = {Math.abs(name.hashCode()) % 360, 0.55f, 0.78f};
        c.drawColor(android.graphics.Color.HSVToColor(hsv));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setTextSize(side * 0.34f);
        p.setFakeBoldText(true);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(name.substring(0, 1).toUpperCase(), side / 2f, side / 2f - (p.ascent() + p.descent()) / 2f, p);
        ShortcutInfo s = new ShortcutInfo.Builder(this, "page-" + name.toLowerCase().replace(' ', '-'))
                .setShortLabel(name)
                .setIcon(Icon.createWithAdaptiveBitmap(b))
                .setIntent(new Intent(this, MainActivity.class).setAction(Intent.ACTION_VIEW).putExtra("page", name)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                .build();
        sm.requestPinShortcut(s, null);
    }
}
