package com.vidiftmax.aibridgebrowser;

import android.app.Activity;
import android.os.Bundle;

/** Compatibility host for the reusable native Messenger panel. */
public final class MessengerActivity extends Activity {
    private MessengerPanel panel;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        panel = new MessengerPanel(this);
        setContentView(panel);
    }

    @Override protected void onResume() {
        super.onResume();
        if (panel != null) panel.onHostResume();
    }

    @Override protected void onPause() {
        if (panel != null) panel.onHostPause();
        super.onPause();
    }
}
