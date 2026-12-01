package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONArray;
import org.json.JSONObject;

/** Pure fail-closed normalization policy for GitHub inbox polling responses. */
public final class GitHubCommandSourcePolicy {
    private GitHubCommandSourcePolicy() { }

    /**
     * Validates the complete inbox document, binds it to the approved pairing,
     * and returns only commands newer than the locally accepted sequence.
     */
    public static JSONObject normalize(JSONObject document, String pairingId,
                                        String deviceId, long afterSequence) {
        if (afterSequence < 0
                || !GitHubCommandDocumentValidator.belongsToPairing(document, pairingId, deviceId)) {
            throw new IllegalArgumentException("GitHub inbox document is invalid for this session");
        }

        JSONArray commands = document.optJSONArray("commands");
        if (commands == null) {
            throw new IllegalArgumentException("GitHub inbox commands are unavailable");
        }

        JSONArray fresh = new JSONArray();
        for (int i = 0; i < commands.length(); i++) {
            JSONObject command = commands.optJSONObject(i);
            if (command == null) {
                throw new IllegalArgumentException("GitHub inbox command is invalid");
            }
            Object rawSequence = command.opt("sequence");
            if (!(rawSequence instanceof Integer) && !(rawSequence instanceof Long)) {
                throw new IllegalArgumentException("GitHub inbox sequence is invalid");
            }
            if (((Number) rawSequence).longValue() > afterSequence) {
                fresh.put(command);
            }
        }

        try {
            return new JSONObject()
                    .put("state", document.getString("state"))
                    .put("pairingId", pairingId)
                    .put("deviceId", deviceId)
                    .put("commands", fresh);
        } catch (Exception failure) {
            throw new IllegalArgumentException("GitHub inbox response could not be normalized");
        }
    }
}
