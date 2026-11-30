package com.vidiftmax.tabletremotecontrol.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public final class GitHubCommandSourcePolicyTest {
    private static final String PAIRING = "pairing_session_123456";
    private static final String DEVICE = "tablet_device_01";

    @Test public void filtersOnlyCommandsAfterAcceptedSequence() throws Exception {
        JSONArray commands = new JSONArray()
                .put(new JSONObject().put("sequence", 1).put("type", "BACK"))
                .put(new JSONObject().put("sequence", 2).put("type", "HOME"))
                .put(new JSONObject().put("sequence", 3).put("type", "RECENTS"));
        JSONObject document = active(commands);

        JSONObject result = GitHubCommandSourcePolicy.normalize(document, PAIRING, DEVICE, 1);

        assertEquals("ACTIVE", result.getString("state"));
        JSONArray fresh = result.getJSONArray("commands");
        assertEquals(2, fresh.length());
        assertEquals(2, fresh.getJSONObject(0).getInt("sequence"));
        assertEquals(3, fresh.getJSONObject(1).getInt("sequence"));
        assertEquals(PAIRING, result.getString("pairingId"));
        assertEquals(DEVICE, result.getString("deviceId"));
    }

    @Test public void acceptsNoNewCommandsWithoutChangingState() throws Exception {
        JSONObject result = GitHubCommandSourcePolicy.normalize(
                active(new JSONArray().put(new JSONObject().put("sequence", 1))),
                PAIRING, DEVICE, 1);
        assertEquals("ACTIVE", result.getString("state"));
        assertEquals(0, result.getJSONArray("commands").length());
    }

    @Test public void acceptsStoppedDocumentWithEmptyCommands() throws Exception {
        JSONObject stopped = new JSONObject()
                .put("state", "STOPPED")
                .put("pairingId", PAIRING)
                .put("deviceId", DEVICE)
                .put("commands", new JSONArray());
        JSONObject result = GitHubCommandSourcePolicy.normalize(stopped, PAIRING, DEVICE, 0);
        assertEquals("STOPPED", result.getString("state"));
        assertEquals(0, result.getJSONArray("commands").length());
    }

    @Test public void rejectsDifferentPairing() throws Exception {
        assertThrows(IllegalArgumentException.class, () ->
                GitHubCommandSourcePolicy.normalize(active(new JSONArray()),
                        "another_pairing_12345", DEVICE, 0));
    }

    @Test public void rejectsMalformedDocumentAndNegativeCursor() throws Exception {
        JSONObject extraField = active(new JSONArray()).put("extra", true);
        assertThrows(IllegalArgumentException.class, () ->
                GitHubCommandSourcePolicy.normalize(extraField, PAIRING, DEVICE, 0));
        assertThrows(IllegalArgumentException.class, () ->
                GitHubCommandSourcePolicy.normalize(active(new JSONArray()), PAIRING, DEVICE, -1));
    }

    @Test public void rejectsNonIntegerSequenceEvenWhenFiltering() throws Exception {
        JSONObject malformed = active(new JSONArray().put(
                new JSONObject().put("sequence", 1.5)));
        assertThrows(IllegalArgumentException.class, () ->
                GitHubCommandSourcePolicy.normalize(malformed, PAIRING, DEVICE, 10));
    }

    @Test public void rejectsStoppedDocumentContainingCommands() throws Exception {
        JSONObject stopped = new JSONObject()
                .put("state", "STOPPED")
                .put("pairingId", PAIRING)
                .put("deviceId", DEVICE)
                .put("commands", new JSONArray().put(new JSONObject().put("sequence", 1)));
        assertFalse(GitHubCommandDocumentValidator.valid(stopped));
        assertThrows(IllegalArgumentException.class, () ->
                GitHubCommandSourcePolicy.normalize(stopped, PAIRING, DEVICE, 0));
    }

    private static JSONObject active(JSONArray commands) throws Exception {
        return new JSONObject()
                .put("state", "ACTIVE")
                .put("pairingId", PAIRING)
                .put("deviceId", DEVICE)
                .put("commands", commands);
    }
}
