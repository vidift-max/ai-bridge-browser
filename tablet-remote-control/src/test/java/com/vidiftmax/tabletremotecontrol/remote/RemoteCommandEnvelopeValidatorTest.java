package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class RemoteCommandEnvelopeValidatorTest {
    @Test public void acceptsExactTapPayload() throws Exception {
        assertTrue(RemoteCommandEnvelopeValidator.valid("TAP",
                new JSONObject("{\"x\":0.5,\"y\":1}")));
    }

    @Test public void rejectsExtraKeysAndOutOfRangeCoordinates() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.valid("TAP",
                new JSONObject("{\"x\":0.5,\"y\":0.5,\"extra\":1}")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("TAP",
                new JSONObject("{\"x\":1.1,\"y\":0.5}")));
    }

    @Test public void validatesSwipeDurationBounds() throws Exception {
        String prefix = "{\"x1\":0,\"y1\":0,\"x2\":1,\"y2\":1,\"duration_ms\":";
        assertTrue(RemoteCommandEnvelopeValidator.valid("SWIPE", new JSONObject(prefix + "50}")));
        assertTrue(RemoteCommandEnvelopeValidator.valid("SWIPE", new JSONObject(prefix + "10000}")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("SWIPE", new JSONObject(prefix + "49}")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("SWIPE", new JSONObject(prefix + "10001}")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("SWIPE", new JSONObject(prefix + "50.5}")));
    }

    @Test public void systemCommandsRequireEmptyPayload() throws Exception {
        assertTrue(RemoteCommandEnvelopeValidator.valid("BACK", new JSONObject()));
        assertTrue(RemoteCommandEnvelopeValidator.valid("ENABLE_CONTROL", new JSONObject()));
        assertTrue(RemoteCommandEnvelopeValidator.valid("DISABLE_CONTROL", new JSONObject()));
        assertFalse(RemoteCommandEnvelopeValidator.valid("ENABLE_CONTROL", new JSONObject("{\"x\":0}")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("BACK", new JSONObject("{\"x\":0}")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("UNKNOWN", new JSONObject()));
    }
}
