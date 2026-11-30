package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

/** Adapter that exposes the legacy relay through the generic command-source boundary. */
public final class RelayCommandSource implements RemoteCommandSource {
    private final RemoteControlRelayClient relay;

    public RelayCommandSource(RemoteControlRelayClient relay) {
        if (relay == null) throw new IllegalArgumentException("relay required");
        this.relay = relay;
    }

    @Override
    public void getCommands(String pairingId, long afterSequence, Callback callback) {
        relay.getCommands(pairingId, afterSequence, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) { callback.onResult(response); }
            @Override public void onError(String safeMessage) { callback.onError(safeMessage); }
        });
    }

    @Override
    public void stop(String pairingId, Callback callback) {
        relay.stop(pairingId, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) { callback.onResult(response); }
            @Override public void onError(String safeMessage) { callback.onError(safeMessage); }
        });
    }
}
