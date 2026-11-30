package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;
import android.content.SharedPreferences;

/** Non-secret relay settings and the current pairing reference. */
public final class RelaySetupStore {
    private static final String PREFS = "tablet_remote_setup";
    private static final String RELAY_URL = "relay_https_url";
    private static final String PAIRING_ID = "current_pairing_id";
    private final SharedPreferences preferences;

    public RelaySetupStore(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void saveRelayUrl(String value) {
        String normalized = RemoteControlRelayConfig.normalizeHttpsBaseUrl(value);
        if (!preferences.edit().putString(RELAY_URL, normalized).commit()) {
            throw new IllegalStateException("Relay URL storage failed");
        }
    }

    public String getRelayUrl() {
        return preferences.getString(RELAY_URL, "");
    }

    public void savePairingId(String value) {
        if (value == null || !value.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")) {
            throw new IllegalArgumentException("Invalid pairing identifier");
        }
        if (!preferences.edit().putString(PAIRING_ID, value).commit()) {
            throw new IllegalStateException("Pairing reference storage failed");
        }
    }

    public String getPairingId() {
        return preferences.getString(PAIRING_ID, null);
    }

    public void clearPairingId() {
        if (!preferences.edit().remove(PAIRING_ID).commit()) {
            throw new IllegalStateException("Pairing reference removal failed");
        }
    }
}
