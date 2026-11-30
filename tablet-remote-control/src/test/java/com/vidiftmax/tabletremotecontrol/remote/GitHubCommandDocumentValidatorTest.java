package com.vidiftmax.tabletremotecontrol.remote;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public final class GitHubCommandDocumentValidatorTest {
    @Test public void acceptsActiveDocument() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "ACTIVE")
                .put("commands", new JSONArray().put(new JSONObject().put("sequence", 1)));
        assertTrue(GitHubCommandDocumentValidator.valid(document));
    }

    @Test public void acceptsStoppedDocumentWithNoCommands() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "STOPPED")
                .put("commands", new JSONArray());
        assertTrue(GitHubCommandDocumentValidator.valid(document));
    }

    @Test public void rejectsUnknownState() throws Exception {
        JSONObject document = new JSONObject()
                .put("state", "WAITING")
                .put("commands", new JSONArray());
        assertFalse(GitHubCommandDocumentValidator.valid(document));
    }

    @Test public void rejectsDuplicateSequence() throws Exception {
        JSONArray commands = new JSONArray()
                .put(new JSONObject().put("sequence", 1))
                .put(new JSONObject().put("sequence", 1));
        assertFalse(GitHubCommandDocumentValidator.valid(
                new JSONObject().put("state", "ACTIVE").put("commands", commands)));
    }

    @Test public void rejectsExtraTopLevelField() throws Exception {
        assertFalse(GitHubCommandDocumentValidator.valid(new JSONObject()
                .put("state", "ACTIVE")
                .put("commands", new JSONArray())
                .put("unexpected", true)));
    }
}
