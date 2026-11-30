package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;
import static org.junit.Assert.*;

public class RemoteCommandPollGateTest {
    @Test public void allowsOnlyOneRequestPerSession() {
        RemoteCommandPollGate gate = new RemoteCommandPollGate();
        long session = gate.beginSession();
        long request = gate.beginRequest(session);
        assertTrue(request > 0);
        assertEquals(-1, gate.beginRequest(session));
        assertTrue(gate.complete(session, request));
        assertFalse(gate.complete(session, request));
        assertTrue(gate.beginRequest(session) > 0);
    }

    @Test public void ignoresCallbacksFromPreviousSession() {
        RemoteCommandPollGate gate = new RemoteCommandPollGate();
        long firstSession = gate.beginSession();
        long oldRequest = gate.beginRequest(firstSession);
        long secondSession = gate.beginSession();
        assertFalse(gate.isCurrent(firstSession));
        assertTrue(gate.isCurrent(secondSession));
        assertFalse(gate.complete(firstSession, oldRequest));
        long newRequest = gate.beginRequest(secondSession);
        assertTrue(newRequest > 0);
        assertTrue(gate.complete(secondSession, newRequest));
    }

    @Test public void duplicateOrOutOfOrderCompletionCannotReleaseNewRequest() {
        RemoteCommandPollGate gate = new RemoteCommandPollGate();
        long session = gate.beginSession();
        long first = gate.beginRequest(session);
        assertTrue(gate.complete(session, first));
        long second = gate.beginRequest(session);
        assertNotEquals(first, second);
        assertFalse(gate.complete(session, first));
        assertFalse(gate.complete(session, second + 1));
        assertTrue(gate.complete(session, second));
    }

    @Test public void endingSessionInvalidatesOutstandingRequest() {
        RemoteCommandPollGate gate = new RemoteCommandPollGate();
        long session = gate.beginSession();
        long request = gate.beginRequest(session);
        gate.endSession(session);
        assertFalse(gate.isCurrent(session));
        assertFalse(gate.complete(session, request));
        assertEquals(-1, gate.beginRequest(session));
    }
}
