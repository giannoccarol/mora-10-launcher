package demo.msg;

import android.app.Activity;
import android.app.SearchManager;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

/**
 * Takes words from another app and shows them, with the way they came: for trying the launcher's
 * "search in apps". Chat takes text shared with it or picked out for it; Mail has a search of its
 * own, declared the way most apps do (no default category), and takes shared text too.
 *
 * It also opens the lines these apps keep in a contact, as a messaging app opens its chat with
 * someone from the contacts: Chat a chat and a call, Mail a chat (tools/store/scene.sh ways).
 */
public final class Ask extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        show(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        show(intent);
    }

    private void show(Intent i) {
        String how = i.getAction();
        CharSequence words = i.getStringExtra(SearchManager.QUERY);
        if (words == null) words = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (words == null) words = i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        // A line of a contact: its kind says what is wanted, its address which line it is.
        if (words == null && i.getData() != null) words = i.getType() + " " + i.getDataString();
        TextView t = new TextView(this);
        t.setTextSize(22);
        t.setPadding(40, 120, 40, 40);
        t.setText(getString(R.string.label) + " got, by " + how + ":\n\n" + words);
        setContentView(t);
        Log.i("demo.msg", "ask by " + how + ": " + words);
    }
}
