package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;
import static org.junit.Assert.*;

public class RemoteSessionGuardTest {
    private static final String ID = "c6f4d9e1-8b22-4f11-9c21-1e5b4c8d7a90";

    @Test public void requiresLocalApprovalAndExactPairing() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(ID);
        assertFalse(guard.accept(ID, 1, 120, 100));
        assertFalse(guard.approve("different", 200, 100));
        assertTrue(guard.approve(ID, 200, 100));
        assertTrue(guard.accept(ID, 1, 120, 100));
    }

    @Test public void rejectsLeaseLongerThanTenMinutes() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(ID);
        assertFalse(guard.approve(ID, 701, 100));
        assertTrue(guard.approve(ID, 700, 100));
    }

    @Test public void pendingApprovalIsVisibleOnlyForExactPairingAndEndsAfterApproval() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(ID);
        assertTrue(guard.isWaitingFor(ID));
        assertFalse(guard.isWaitingFor("different"));
        assertTrue(guard.approve(ID, 200, 100));
        assertFalse(guard.isWaitingFor(ID));
    }

    @Test public void activeLeaseRequiresExactPairingAndExpires() {
        RemoteSessionGuard guard = active();
        assertTrue(guard.isActiveFor(ID, 150));
        assertFalse(guard.isActiveFor("different", 150));
        assertFalse(guard.isActiveFor(ID, 200));
        assertEquals(RemoteSessionGuard.State.EXPIRED, guard.state());
    }

    @Test public void rejectsReplayAndOutOfOrderCommands() {
        RemoteSessionGuard guard = active();
        assertTrue(guard.accept(ID, 1, 120, 100));
        assertFalse(guard.accept(ID, 1, 120, 100));
        assertFalse(guard.accept(ID, 3, 120, 100));
        assertEquals(1, guard.lastSequence());
    }

    @Test public void rejectsExpiredAndOverlongCommandLease() {
        RemoteSessionGuard guard = active();
        assertFalse(guard.accept(ID, 1, 99, 100));
        assertFalse(guard.accept(ID, 1, 131, 100));
    }

    @Test public void expiresSessionAndFailsClosed() {
        RemoteSessionGuard guard = active();
        assertFalse(guard.accept(ID, 1, 201, 200));
        assertEquals(RemoteSessionGuard.State.EXPIRED, guard.state());
        RemoteSessionGuard second = active();
        second.failClosed();
        assertEquals(RemoteSessionGuard.State.STOPPED, second.state());
    }

    @Test public void stopAndRevokeAreTerminalForCurrentSession() {
        RemoteSessionGuard guard = active();
        guard.stop();
        assertFalse(guard.accept(ID, 1, 120, 100));
        RemoteSessionGuard revoked = active();
        revoked.revoke();
        assertEquals(RemoteSessionGuard.State.REVOKED, revoked.state());
    }


    @Test public void cannotReplaceActiveOrPendingPairing() {
        RemoteSessionGuard guard = active();
        try {
            guard.beginPairing("another-valid-pairing-id");
            fail("active pairing must not be silently replaced");
        } catch (IllegalStateException expected) {
            assertEquals(RemoteSessionGuard.State.ACTIVE, guard.state());
            assertTrue(guard.isActiveFor(ID, 150));
        }

        RemoteSessionGuard waiting = new RemoteSessionGuard();
        waiting.beginPairing(ID);
        try {
            waiting.beginPairing("another-valid-pairing-id");
            fail("pending pairing must not be silently replaced");
        } catch (IllegalStateException expected) {
            assertEquals(RemoteSessionGuard.State.WAITING_APPROVAL, waiting.state());
        }
    }

    @Test public void allowsNewPairingOnlyAfterTerminalState() {
        RemoteSessionGuard guard = active();
        guard.stop();
        guard.beginPairing("another-valid-pairing-id");
        assertEquals(RemoteSessionGuard.State.WAITING_APPROVAL, guard.state());
        assertFalse(guard.isActiveFor(ID, 150));
    }

    @Test public void rejectsInvalidPairingIdsAndNegativeTime() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        try {
            guard.beginPairing("../unsafe");
            fail("invalid pairing ID must be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals(RemoteSessionGuard.State.IDLE, guard.state());
        }
        guard.beginPairing(ID);
        assertFalse(guard.approve(ID, 200, -1));
    }

    @Test public void revokedAndExpiredPairingsCannotBeResumed() {
        RemoteSessionGuard revoked = active();
        revoked.revoke();
        assertFalse(revoked.isActiveFor(ID, 150));
        revoked.beginPairing("new-pairing-identifier-1234");
        assertEquals(RemoteSessionGuard.State.WAITING_APPROVAL, revoked.state());
        assertFalse(revoked.accept(ID, 1, 120, 100));

        RemoteSessionGuard expired = active();
        assertFalse(expired.isActiveFor(ID, 200));
        assertEquals(RemoteSessionGuard.State.EXPIRED, expired.state());
        expired.beginPairing("another-pairing-identifier-5678");
        assertEquals(RemoteSessionGuard.State.WAITING_APPROVAL, expired.state());
        assertFalse(expired.isActiveFor(ID, 150));
    }

    @Test public void stoppedPairingCannotBeResumedByApproval() {
        RemoteSessionGuard guard = active();
        guard.stop();
        assertFalse(guard.approve(ID, 300, 150));
        assertEquals(RemoteSessionGuard.State.STOPPED, guard.state());
    }

    private static RemoteSessionGuard active() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(ID);
        assertTrue(guard.approve(ID, 200, 100));
        return guard;
    }
}
