package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;
import static org.junit.Assert.*;

public class OwnerApprovedSessionStartPolicyTest {
    private static final String ID = "c6f4d9e1-8b22-4f11-9c21-1e5b4c8d7a90";

    @Test public void requiresExactPendingPairingAndBothLocalPrerequisites() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(ID);
        assertTrue(OwnerApprovedSessionStartPolicy.canPrepare(guard, ID, true, true));
        assertFalse(OwnerApprovedSessionStartPolicy.canPrepare(guard, ID, false, true));
        assertFalse(OwnerApprovedSessionStartPolicy.canPrepare(guard, ID, true, false));
        assertFalse(OwnerApprovedSessionStartPolicy.canPrepare(guard, "other-valid-pairing-id", true, true));
    }

    @Test public void rejectsNullGuardAndPairing() {
        assertFalse(OwnerApprovedSessionStartPolicy.canPrepare(null, ID, true, true));
        RemoteSessionGuard guard = new RemoteSessionGuard();
        assertFalse(OwnerApprovedSessionStartPolicy.canPrepare(guard, null, true, true));
    }

    @Test public void rejectsTerminalAndAlreadyActiveSessions() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(ID);
        assertTrue(guard.approve(ID, 200, 100));
        assertFalse(OwnerApprovedSessionStartPolicy.canPrepare(guard, ID, true, true));
        guard.stop();
        assertFalse(OwnerApprovedSessionStartPolicy.canPrepare(guard, ID, true, true));
    }
}
