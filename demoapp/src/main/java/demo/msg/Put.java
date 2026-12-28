/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package demo.msg;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Installs an app the way a store does: a session with a name and a picture, that goes on.
 *
 *   am start -n demo.msg.chat/demo.msg.Put --es pkg demo.msg.mail --es label Mail --ef to 0.3
 *   am start -n demo.msg.chat/demo.msg.Put --ef to 0.7
 *   am start -n demo.msg.chat/demo.msg.Put --es end drop          it is given up
 *   am start -n demo.msg.chat/demo.msg.Put --es end /data/local/tmp/mail.apk   it is installed
 *
 * For the last one: appops set demo.msg.chat REQUEST_INSTALL_PACKAGES allow, and yes to the question.
 */
public final class Put extends Activity {
    private static int id;
    private static PackageInstaller.Session session;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        go(getIntent());
    }

    @Override
    protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        go(in);
    }

    private void go(Intent in) {
        try {
            run(in);
        } catch (Exception e) {
            Log.w("demo.msg", "put", e);
        }
        // What the system answers may only be shown by an app that is on screen: wait for it here.
        if (in.getStringExtra("end") == null || "drop".equals(in.getStringExtra("end"))) finish();
    }

    private void run(Intent in) throws Exception {
        PackageInstaller pi = getPackageManager().getPackageInstaller();
        if (in.hasExtra(PackageInstaller.EXTRA_STATUS)) {
            Log.i("demo.msg", "put: status " + in.getIntExtra(PackageInstaller.EXTRA_STATUS, -99) + " "
                    + in.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        }
        Intent ask = in.getParcelableExtra(Intent.EXTRA_INTENT);
        if (ask != null) {
            startActivity(ask);
            return;
        }
        String label = in.getStringExtra("label");
        if (label != null) {
            PackageInstaller.SessionParams p =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(in.getStringExtra("pkg"));
            p.setAppLabel(label);
            p.setAppIcon(picture(label));
            p.setInstallReason(PackageManager.INSTALL_REASON_USER);
            id = pi.createSession(p);
            session = pi.openSession(id);
        }
        if (session == null) return;
        if (in.hasExtra("to")) session.setStagingProgress(in.getFloatExtra("to", 0f));
        String end = in.getStringExtra("end");
        Log.i("demo.msg", "put " + id + " to " + in.getFloatExtra("to", -1f) + " end " + end);
        if ("drop".equals(end)) {
            session.abandon();
            session = null;
        } else if (end != null) {
            File apk = new File(end);
            try (InputStream from = new FileInputStream(apk); OutputStream to = session.openWrite("a", 0, apk.length())) {
                byte[] b = new byte[65536];
                for (int n; (n = from.read(b)) > 0; ) to.write(b, 0, n);
                session.fsync(to);
            }
            session.commit(PendingIntent.getActivity(this, 1, new Intent(this, Put.class)
                            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
            session.close();
            session = null;
        }
    }

    private static Bitmap picture(String name) {
        int side = 192;
        Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFE0703A);
        c.drawRoundRect(0, 0, side, side, 32, 32, p);
        p.setColor(0xFFFFFFFF);
        p.setTextSize(side * 0.5f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(name.substring(0, 1), side / 2f, side / 2f - (p.ascent() + p.descent()) / 2f, p);
        return b;
    }
}
