package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RemoteCommandEnvelopeValidatorTest {
    private static JSONObject validTap() throws Exception {
        return new JSONObject()
                .put("commandId", "123e4567-e89b-12d3-a456-426614174000")
                .put("type", "TAP")
                .put("sequence", 1)
                .put("issuedAt", 1000L)
                .put("expiresAt", 1010L)
                .put("expired", false)
                .put("payload", new JSONObject().put("x", 0.5).put("y", 0.5));
    }

    @Test public void acceptsExactValidTapEnvelope() throws Exception {
        assertTrue(RemoteCommandEnvelopeValidator.validEnvelope(validTap()));
    }

    @Test public void rejectsUnexpectedEnvelopeField() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(validTap().put("debug", true)));
    }

    @Test public void rejectsMissingEnvelopeField() throws Exception {
        JSONObject command = validTap();
        command.remove("expired");
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(command));
    }

    @Test public void rejectsStringSequence() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(validTap().put("sequence", "1")));
    }

    @Test public void rejectsFractionalTimestamp() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(validTap().put("issuedAt", 1000.5)));
    }

    @Test public void rejectsExpiredFlag() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(validTap().put("expired", true)));
    }

    @Test public void rejectsInvalidCommandId() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(validTap().put("commandId", "not-a-uuid")));
    }

    @Test public void rejectsOverlongCommandLifetime() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(validTap().put("expiresAt", 1031L)));
    }

    @Test public void rejectsPayloadWithExtraField() throws Exception {
        JSONObject command = validTap();
        command.put("payload", new JSONObject()
                .put("x", 0.5).put("y", 0.5).put("url", "https://example.invalid"));
        assertFalse(RemoteCommandEnvelopeValidator.validEnvelope(command));
    }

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

    @Test public void acceptsReadOnlyDeviceStatusWithEmptyPayload() throws Exception {
        assertTrue(RemoteCommandEnvelopeValidator.valid("GET_DEVICE_STATUS", new JSONObject()));
        JSONObject status = validTap().put("type", "GET_DEVICE_STATUS")
                .put("payload", new JSONObject());
        assertTrue(RemoteCommandEnvelopeValidator.validEnvelope(status));
    }

    @Test public void rejectsDeviceStatusWithAnyPayloadField() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.valid("GET_DEVICE_STATUS",
                new JSONObject().put("includeScreen", true)));
    }

    @Test public void acceptsTypeAndScrollPayloads() throws Exception {
        assertTrue(RemoteCommandEnvelopeValidator.valid("TYPE",
                new JSONObject().put("text", "Cloudflare")));
        assertTrue(RemoteCommandEnvelopeValidator.valid("SCROLL",
                new JSONObject().put("direction", "FORWARD")));
        assertTrue(RemoteCommandEnvelopeValidator.valid("SCROLL",
                new JSONObject().put("direction", "BACKWARD")));
    }

    @Test public void rejectsUnsafeTypeAndScrollPayloads() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.valid("TYPE", new JSONObject()));
        assertFalse(RemoteCommandEnvelopeValidator.valid("TYPE",
                new JSONObject().put("text", "").put("extra", true)));
        assertFalse(RemoteCommandEnvelopeValidator.valid("TYPE",
                new JSONObject().put("text", "x".repeat(2001))));
        assertFalse(RemoteCommandEnvelopeValidator.valid("SCROLL",
                new JSONObject().put("direction", "UP")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("SCROLL",
                new JSONObject().put("direction", "FORWARD").put("amount", 2)));
    }

    @Test public void acceptsRemoteStopWithEmptyPayload() throws Exception {
        JSONObject stop = validTap()
                .put("type", "STOP")
                .put("payload", new JSONObject());
        assertTrue(RemoteCommandEnvelopeValidator.validEnvelope(stop));
    }

    @Test public void rejectsRemoteStopWithUnexpectedPayload() throws Exception {
        assertFalse(RemoteCommandEnvelopeValidator.valid("STOP",
                new JSONObject().put("force", true)));
    }

    @Test public void systemCommandsRequireEmptyPayload() throws Exception {
        assertTrue(RemoteCommandEnvelopeValidator.valid("BACK", new JSONObject()));
        assertFalse(RemoteCommandEnvelopeValidator.valid("BACK", new JSONObject("{\"x\":0}")));
        assertFalse(RemoteCommandEnvelopeValidator.valid("UNKNOWN", new JSONObject()));
    }
}
