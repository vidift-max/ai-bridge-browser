package com.vidiftmax.tabletremotecontrol.remote;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public final class GitHubCommandDocumentValidatorTest {
    private static final String PAIRING = "pairing_session_123456";
    private static final String DEVICE = "tablet_device_01";

    @Test public void acceptsActiveDocument() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray().put(new JSONObject().put("sequence", 1)));
        assertTrue(GitHubCommandDocumentValidator.valid(document));
        assertTrue(GitHubCommandDocumentValidator.belongsToPairing(document, PAIRING, DEVICE));
    }

    @Test public void acceptsStoppedDocumentWithNoCommands() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "STOPPED").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray());
        assertTrue(GitHubCommandDocumentValidator.valid(document));
    }

    @Test public void enforcesMaximumCommandCount() throws Exception {
        JSONArray maximum = new JSONArray();
        for (int i = 1; i <= 256; i++) {
            maximum.put(new JSONObject().put("sequence", i));
        }
        assertTrue(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE).put("commands", maximum)));
        maximum.put(new JSONObject().put("sequence", 257));
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE).put("commands", maximum)));
    }

    @Test public void rejectsStoppedDocumentContainingCommands() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "STOPPED").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray().put(new JSONObject().put("sequence", 1)));
        assertFalse(GitHubCommandDocumentValidator.valid(document));
    }

    @Test public void rejectsUnknownState() throws Exception {
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "WAITING").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray())));
    }

    @Test public void rejectsDuplicateSequence() throws Exception {
        JSONArray commands = new JSONArray()
                .put(new JSONObject().put("sequence", 1))
                .put(new JSONObject().put("sequence", 1));
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE).put("commands", commands)));
    }

    @Test public void rejectsOutOfOrderSequence() throws Exception {
        JSONArray commands = new JSONArray()
                .put(new JSONObject().put("sequence", 2))
                .put(new JSONObject().put("sequence", 1));
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE).put("commands", commands)));
    }

    @Test public void rejectsExtraTopLevelField() throws Exception {
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray()).put("unexpected", true)));
    }

    @Test public void rejectsNonStringStateAndPairingId() throws Exception {
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", 7).put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray())));
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", 1234567890123456789L).put("deviceId", DEVICE)
                .put("commands", new JSONArray())));
    }

    @Test public void rejectsMissingOrMalformedPairingId() throws Exception {
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("deviceId", DEVICE).put("commands", new JSONArray())));
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", "../other").put("deviceId", DEVICE)
                .put("commands", new JSONArray())));
    }

    @Test public void rejectsDocumentForDifferentPairing() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray());
        assertFalse(GitHubCommandDocumentValidator.belongsToPairing(
                document, "another_pairing_12345", DEVICE));
    }

    @Test public void rejectsDifferentDeviceIdentity() throws Exception {
        JSONObject document = new JSONObject().put("state", "ACTIVE")
                .put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray());
        assertFalse(GitHubCommandDocumentValidator.belongsToPairing(
                document, PAIRING, "another_device_02"));
    }

    @Test public void rejectsMalformedDeviceIdentity() throws Exception {
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING)
                .put("deviceId", "../tablet").put("commands", new JSONArray())));
    }

    @Test public void rejectsFractionalSequence() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray().put(new JSONObject().put("sequence", 1.5)));
        assertFalse(GitHubCommandDocumentValidator.valid(document));
    }

    @Test public void rejectsStringSequence() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "ACTIVE").put("pairingId", PAIRING).put("deviceId", DEVICE)
                .put("commands", new JSONArray().put(new JSONObject().put("sequence", "1")));
        assertFalse(GitHubCommandDocumentValidator.valid(document));
    }
}
