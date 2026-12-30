/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.Frequent;

/**
 * What the Hub is shown in: the home, or the page of its own that it has over another app
 * ({@link HubActivity}). It is all that the Hub knows of either.
 */
public abstract class HubHost extends Activity {
    public static final int REQ_CONTACTS = 1;
    public static final int REQ_CALENDAR = 2;
    public static final int REQ_SMS = 5;

    /** What the menus come into. */
    public abstract MenuRoot root();

    /** The Hub sends itself away. */
    public abstract void closeHub(boolean fromKeys);

    /**
     * @param owner the app's package in its profile ({@link AppInfo#owner}); the package alone
     *     for an app of the user's own profile
     */
    public void noteExternalLaunch(String owner) {
        App.get().tasks().noteLaunch(owner);
        AppInfo a = App.get().apps().forOwner(owner);
        if (a != null) Frequent.used(this, a.key);
    }

    /** The same for something opened from the Hub, which knows the profile by its serial number. */
    public void noteExternalLaunch(String pkg, long serial) {
        noteExternalLaunch(App.get().apps().ownerOf(pkg, serial));
    }

    public boolean startSafely(Intent intent, View source) {
        try {
            boolean own = intent.getComponent() != null
                    && getPackageName().equals(intent.getComponent().getPackageName());
            if (!own) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent, launchOptions(source));
            // A screen of the launcher itself rises over the home, which stays where it is.
            if (own) overridePendingTransition(R.anim.rise_enter, R.anim.stay);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Haptics.refuse(root());
            toast(R.string.app_not_found);
            return false;
        }
    }

    /** How what is started grows out of this view; null for the system's own way. */
    Bundle launchOptions(View source) {
        return null;
    }

    void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }

    public void showKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        v.post(() -> imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT));
    }

    public void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }
}
