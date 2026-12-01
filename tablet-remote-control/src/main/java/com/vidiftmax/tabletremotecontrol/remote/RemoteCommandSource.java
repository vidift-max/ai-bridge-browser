package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

/** Bounded command transport. Implementations must fail closed and never execute commands. */
public interface RemoteCommandSource {
    interface Callback {
        void onResult(JSONObject response);
        void onError(String safeMessage);
    }

    void getCommands(String pairingId, long afterSequence, Callback callback);

    /** Best-effort remote STOP. Implementations may be read-only and perform local stop only. */
    void stop(String pairingId, Callback callback);
}
