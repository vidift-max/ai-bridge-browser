package com.vidiftmax.aibridgebrowser.remote;

import static org.junit.Assert.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class RemoteControlTest {
    private static final String SESSION = "session_123456";

    private static RemoteCommand command(String session, long sequence) {
        long now = System.currentTimeMillis();
        return new RemoteCommand("command_" + sequence, session, RemoteCommand.Type.BACK,
                now, now + 5_000, sequence, Collections.emptyMap());
    }

    private static RemoteSessionManager activeManager() {
        RemoteSessionManager manager = new RemoteSessionManager();
        manager.beginPairing();
        manager.requestLocalApproval(SESSION, System.currentTimeMillis() + 60_000);
        manager.approveLocally();
        return manager;
    }

    @Test public void relayUrlRequiresHttpsAndRejectsEmbeddedCredentials() {
        assertEquals("https://relay.example",
                RemoteControlRelayConfig.normalizeHttpsBaseUrl("https://relay.example/"));
        try {
            RemoteControlRelayConfig.normalizeHttpsBaseUrl("http://relay.example");
            fail("cleartext HTTP must be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            RemoteControlRelayConfig.normalizeHttpsBaseUrl("https://user:pass@relay.example");
            fail("embedded credentials must be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            RemoteControlRelayConfig.normalizeHttpsBaseUrl("https://relay.example?token=secret");
            fail("query parameters must be rejected");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void audioSessionGuardRequiresExactActivePairing() {
        RemoteSessionManager manager = activeManager();
        assertTrue(manager.isActiveForSession(SESSION, System.currentTimeMillis()));
        assertFalse(manager.isActiveForSession("session_foreign", System.currentTimeMillis()));
        manager.stop();
        assertFalse(manager.isActiveForSession(SESSION, System.currentTimeMillis()));
    }

    @Test public void audioSessionGuardExpiresAndClearsSession() {
        RemoteSessionManager manager = new RemoteSessionManager();
        manager.beginPairing();
        long expiry = System.currentTimeMillis() + 60_000;
        manager.requestLocalApproval(SESSION, expiry);
        manager.approveLocally();
        assertFalse(manager.isActiveForSession(SESSION, expiry + 1));
        assertEquals(RemoteSessionState.EXPIRED, manager.state());
    }

    @Test public void approvalRequired() {
        RemoteSessionManager manager = new RemoteSessionManager();
        manager.beginPairing();
        manager.requestLocalApproval(SESSION, System.currentTimeMillis() + 60_000);
        assertFalse(manager.accept(command(SESSION, 1), System.currentTimeMillis()));
        manager.approveLocally();
        assertTrue(manager.accept(command(SESSION, 1), System.currentTimeMillis()));
    }

    @Test public void replayRejected() {
        RemoteSessionManager manager = activeManager();
        assertTrue(manager.accept(command(SESSION, 1), System.currentTimeMillis()));
        assertFalse(manager.accept(command(SESSION, 1), System.currentTimeMillis()));
    }

    @Test public void outOfOrderSequenceRejected() {
        RemoteSessionManager manager = activeManager();
        assertTrue(manager.accept(command(SESSION, 2), System.currentTimeMillis()));
        assertFalse(manager.accept(command(SESSION, 1), System.currentTimeMillis()));
    }

    @Test public void foreignSessionCannotTerminateActiveSession() {
        RemoteSessionManager manager = activeManager();
        assertFalse(manager.accept(command("attacker_123", 1), System.currentTimeMillis()));
        assertEquals(RemoteSessionState.ACTIVE, manager.state());
        assertTrue(manager.accept(command(SESSION, 1), System.currentTimeMillis()));
    }

    @Test public void expiredCommandRejected() {
        long now = System.currentTimeMillis();
        RemoteCommand expired = new RemoteCommand("command_1", SESSION,
                RemoteCommand.Type.BACK, now - 10_000, now - 1, 1, Collections.emptyMap());
        assertFalse(RemoteCommandValidator.isFresh(expired, now));
    }

    @Test public void excessiveCommandTtlRejected() {
        long now = System.currentTimeMillis();
        RemoteCommand longLived = new RemoteCommand("command_1", SESSION,
                RemoteCommand.Type.BACK, now, now + 60_000, 1, Collections.emptyMap());
        assertFalse(RemoteCommandValidator.isFresh(longLived, now));
    }

    @Test public void malformedCommandIdentityRejected() {
        long now = System.currentTimeMillis();
        RemoteCommand missingId = new RemoteCommand("", SESSION,
                RemoteCommand.Type.BACK, now, now + 1_000, 1, Collections.emptyMap());
        assertFalse(RemoteCommandValidator.isFresh(missingId, now));
    }

    @Test public void coordinatesMustBeNormalizedAndExact() {
        long now = System.currentTimeMillis();
        Map<String, Double> outOfRange = new HashMap<>();
        outOfRange.put("x", 1.1);
        outOfRange.put("y", 0.5);
        assertFalse(RemoteCommandValidator.validPayload(new RemoteCommand("command_1", SESSION,
                RemoteCommand.Type.TAP, now, now + 1_000, 1, outOfRange)));

        Map<String, Double> extraField = new HashMap<>();
        extraField.put("x", 0.5);
        extraField.put("y", 0.5);
        extraField.put("unexpected", 1.0);
        assertFalse(RemoteCommandValidator.validPayload(new RemoteCommand("command_2", SESSION,
                RemoteCommand.Type.TAP, now, now + 1_000, 2, extraField)));
    }

    @Test public void payloadIsDefensivelyCopied() {
        long now = System.currentTimeMillis();
        Map<String, Double> source = new HashMap<>();
        source.put("x", 0.5);
        source.put("y", 0.5);
        RemoteCommand command = new RemoteCommand("command_1", SESSION,
                RemoteCommand.Type.TAP, now, now + 1_000, 1, source);
        source.put("x", 9.0);
        assertEquals(Double.valueOf(0.5), command.payload.get("x"));
    }

    @Test public void stopTerminatesSession() {
        RemoteSessionManager manager = activeManager();
        RemoteCommand stop = new RemoteCommand("command_stop", SESSION,
                RemoteCommand.Type.STOP, System.currentTimeMillis(),
                System.currentTimeMillis() + 1_000, 1, Collections.emptyMap());
        assertTrue(manager.accept(stop, System.currentTimeMillis()));
        assertEquals(RemoteSessionState.STOPPED, manager.state());
        assertFalse(manager.accept(command(SESSION, 2), System.currentTimeMillis()));
    }

    @Test public void revokeTerminatesSession() {
        RemoteSessionManager manager = activeManager();
        manager.revoke();
        assertEquals(RemoteSessionState.REVOKED, manager.state());
        assertFalse(manager.accept(command(SESSION, 1), System.currentTimeMillis()));
    }
}
