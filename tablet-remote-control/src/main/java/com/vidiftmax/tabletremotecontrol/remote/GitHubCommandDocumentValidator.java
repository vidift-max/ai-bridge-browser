package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Set;
import java.util.HashSet;

/** Pure validation for the bounded GitHub command document envelope. */
public final class GitHubCommandDocumentValidator {
    private static final int MAX_COMMANDS = 256;

    private GitHubCommandDocumentValidator() { }

    public static boolean valid(JSONObject document) {
        if (document == null || !exactTopLevelKeys(document)) return false;
        Object rawState = document.opt("state");
        Object rawPairingId = document.opt("pairingId");
        if (!(rawState instanceof String) || !(rawPairingId instanceof String)) return false;
        String state = (String) rawState;
        String pairingId = (String) rawPairingId;
        if (!"ACTIVE".equals(state) && !"STOPPED".equals(state)) return false;
        if (!isPairingId(pairingId)) return false;
        JSONArray commands = document.optJSONArray("commands");
        if (commands == null || commands.length() > MAX_COMMANDS) return false;
        if ("STOPPED".equals(state) && commands.length() != 0) return false;

        Set<Long> sequences = new HashSet<>();
        long previousSequence = 0;
        for (int i = 0; i < commands.length(); i++) {
            JSONObject command = commands.optJSONObject(i);
            if (command == null) return false;
            Object rawSequence = command.opt("sequence");
            if (!(rawSequence instanceof Integer) && !(rawSequence instanceof Long)) return false;
            long sequence = ((Number) rawSequence).longValue();
            if (sequence <= previousSequence || !sequences.add(sequence)) return false;
            previousSequence = sequence;
        }
        return true;
    }

    public static boolean belongsToPairing(JSONObject document, String expectedPairingId) {
        return valid(document) && expectedPairingId != null
                && expectedPairingId.equals(document.optString("pairingId", ""));
    }

    private static boolean isPairingId(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{16,128}");
    }

    private static boolean exactTopLevelKeys(JSONObject document) {
        Set<String> keys = new HashSet<>();
        Iterator<String> iterator = document.keys();
        while (iterator.hasNext()) keys.add(iterator.next());
        return keys.size() == 3 && keys.contains("state")
                && keys.contains("pairingId") && keys.contains("commands");
    }
}
