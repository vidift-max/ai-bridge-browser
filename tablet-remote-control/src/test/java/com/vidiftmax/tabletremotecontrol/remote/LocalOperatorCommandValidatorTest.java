package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class LocalOperatorCommandValidatorTest {
    private static final String TOKEN = "0123456789abcdefghijklmnopqrstuvwxyzABCD";
    private static final long NOW = 1_800_000_000L;
    private static final String CID = "123e4567-e89b-12d3-a456-426614174000";
    private static final String SID = "123e4567-e89b-42d3-a456-426614174001";

    private JSONObject tap(long seq, long issued, long expires) throws Exception {
        return new JSONObject("{\"commandId\":\"" + CID + "\",\"sessionId\":\"" + SID
                + "\",\"sequence\":" + seq + ",\"issuedAt\":" + issued
                + ",\"expiresAt\":" + expires
                + ",\"type\":\"TAP\",\"payload\":{\"x\":0.5,\"y\":0.5}}");
    }

    @Test public void acceptsAuthorizedFreshNextCommand() throws Exception {
        assertTrue(LocalOperatorCommandValidator.valid(tap(8, NOW - 1, NOW + 5), TOKEN, TOKEN, NOW, 7));
    }
    @Test public void rejectsWrongOrWeakBearer() throws Exception {
        assertFalse(LocalOperatorCommandValidator.valid(tap(1, NOW, NOW + 5), TOKEN,
                "different-token-value-0123456789", NOW, 0));
        assertFalse(LocalOperatorCommandValidator.valid(tap(1, NOW, NOW + 5), "short", TOKEN, NOW, 0));
    }
    @Test public void rejectsExpiredLongLivedAndFutureCommands() throws Exception {
        assertFalse(LocalOperatorCommandValidator.valid(tap(1, NOW - 20, NOW - 1), TOKEN, TOKEN, NOW, 0));
        assertFalse(LocalOperatorCommandValidator.valid(tap(1, NOW, NOW + 11), TOKEN, TOKEN, NOW, 0));
        assertFalse(LocalOperatorCommandValidator.valid(tap(1, NOW + 6, NOW + 8), TOKEN, TOKEN, NOW, 0));
    }
    @Test public void rejectsReplayAndSequenceGap() throws Exception {
        assertFalse(LocalOperatorCommandValidator.valid(tap(7, NOW, NOW + 5), TOKEN, TOKEN, NOW, 7));
        assertFalse(LocalOperatorCommandValidator.valid(tap(9, NOW, NOW + 5), TOKEN, TOKEN, NOW, 7));
    }
    @Test public void rejectsLifecycleCommandsAndUnexpectedKeys() throws Exception {
        JSONObject stop = tap(1, NOW, NOW + 5); stop.put("type", "STOP");
        assertFalse(LocalOperatorCommandValidator.valid(stop, TOKEN, TOKEN, NOW, 0));
        JSONObject toggle = tap(1, NOW, NOW + 5);
        toggle.put("type", "ENABLE_CONTROL"); toggle.put("payload", new JSONObject());
        assertFalse(LocalOperatorCommandValidator.valid(toggle, TOKEN, TOKEN, NOW, 0));
        JSONObject extra = tap(1, NOW, NOW + 5); extra.put("unexpected", true);
        assertFalse(LocalOperatorCommandValidator.valid(extra, TOKEN, TOKEN, NOW, 0));
    }
    @Test public void rejectsFloatingPointSequenceAndSequenceOverflow() throws Exception {
        JSONObject fractional = tap(1, NOW, NOW + 5);
        fractional.put("sequence", 1.0d);
        assertFalse(LocalOperatorCommandValidator.valid(fractional, TOKEN, TOKEN, NOW, 0));
        assertFalse(LocalOperatorCommandValidator.valid(tap(1, NOW, NOW + 5), TOKEN,
                TOKEN, NOW, Long.MAX_VALUE));
    }
}
