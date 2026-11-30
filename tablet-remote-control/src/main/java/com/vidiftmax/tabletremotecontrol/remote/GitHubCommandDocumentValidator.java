package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/** Pure validation for the bounded GitHub command document envelope. */
public final class GitHubCommandDocumentValidator {
    private static final int MAX_COMMANDS = 256;

    private GitHubCommandDocumentValidator() { }

    public static boolean valid(JSONObject document) {
        if (document == null || !exactTopLevelKeys(document)) return false;
        String state = document.optString("state", "");
        if (!"ACTIVE".equals(state) && !"STOPPED".equals(state)) return false;
        JSONArray commands = document.optJSONArray("commands");
        if (commands == null || commands.length() > MAX_COMMANDS) return false;

        Set<Long> sequences = new HashSet<>();
        for (int i = 0; i < commands.length(); i++) {
            JSONObject command = commands.optJSONObject(i);
            if (command == null) return false;
            long sequence = command.optLong("sequence", -1);
            if (sequence <= 0 || !sequences.add(sequence)) return false;
        }
        return true;
    }

    private static boolean exactTopLevelKeys(JSONObject document) {
        Set<String> keys = new HashSet<>();
        Iterator<String> iterator = document.keys();
        while (iterator.hasNext()) keys.add(iterator.next());
        return keys.size() == 2 && keys.contains("state") && keys.contains("commands");
    }
}
