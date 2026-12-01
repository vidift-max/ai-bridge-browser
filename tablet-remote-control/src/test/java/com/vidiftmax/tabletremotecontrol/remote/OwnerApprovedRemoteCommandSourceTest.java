package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class OwnerApprovedRemoteCommandSourceTest {
    private static final String PAIRING = "pairing_123456789012345";

    private static final class FakeSource implements RemoteCommandSource {
        int reads;
        int stops;
        @Override public void getCommands(String pairingId, long afterSequence, Callback callback) {
            reads++;
            if (callback != null) callback.onResult(new JSONObject());
        }
        @Override public void stop(String pairingId, Callback callback) {
            stops++;
            if (callback != null) callback.onResult(new JSONObject());
        }
    }

    private static RemoteCommandSource.Callback callback() {
        return new RemoteCommandSource.Callback() {
            @Override public void onResult(JSONObject response) { }
            @Override public void onError(String message) { }
        };
    }

    private static RemoteSessionGuard activeGuard() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(PAIRING);
        assertTrue(guard.approve(PAIRING, 1500, 1000));
        return guard;
    }

    @Test public void blocksReadsBeforeOwnerApproval() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(PAIRING);
        FakeSource delegate = new FakeSource();
        OwnerApprovedRemoteCommandSource source = new OwnerApprovedRemoteCommandSource(
                delegate, guard, PAIRING, () -> 1001L);
        final boolean[] rejected = {false};
        source.getCommands(PAIRING, 0, new RemoteCommandSource.Callback() {
            @Override public void onResult(JSONObject response) { fail("must not read"); }
            @Override public void onError(String message) { rejected[0] = true; }
        });
        assertTrue(rejected[0]);
        assertEquals(0, delegate.reads);
    }

    @Test public void preparedSourceBecomesReadableOnlyAfterPollerLeaseApproval() {
        RemoteSessionGuard guard = new RemoteSessionGuard();
        guard.beginPairing(PAIRING);
        FakeSource delegate = new FakeSource();
        OwnerApprovedRemoteCommandSource source = new OwnerApprovedRemoteCommandSource(
                delegate, guard, PAIRING, () -> 1001L);
        source.getCommands(PAIRING, 0, callback());
        assertEquals(0, delegate.reads);
        assertTrue(guard.approve(PAIRING, 1500, 1000));
        source.getCommands(PAIRING, 0, callback());
        assertEquals(1, delegate.reads);
    }

    @Test public void readsOnlyForExactActivePairingAndCursor() {
        RemoteSessionGuard guard = activeGuard();
        FakeSource delegate = new FakeSource();
        OwnerApprovedRemoteCommandSource source = new OwnerApprovedRemoteCommandSource(
                delegate, guard, PAIRING, () -> 1001L);
        source.getCommands("pairing_123456789012346", 0, null);
        source.getCommands(PAIRING, 1, null);
        assertEquals(0, delegate.reads);
        source.getCommands(PAIRING, 0, callback());
        assertEquals(1, delegate.reads);
    }

    @Test public void mismatchedStopCannotTerminateOrCleanUpAnotherPairing() {
        RemoteSessionGuard guard = activeGuard();
        FakeSource delegate = new FakeSource();
        OwnerApprovedRemoteCommandSource source = new OwnerApprovedRemoteCommandSource(
                delegate, guard, PAIRING, () -> 1001L);
        final boolean[] rejected = {false};
        source.stop("different_pairing_identifier_123", new RemoteCommandSource.Callback() {
            @Override public void onResult(JSONObject response) { fail("mismatched STOP must not delegate"); }
            @Override public void onError(String message) { rejected[0] = true; }
        });
        assertTrue(rejected[0]);
        assertEquals(RemoteSessionGuard.State.ACTIVE, guard.state());
        assertEquals(0, delegate.stops);
    }

    @Test public void rejectsReadsAfterLeaseExpiry() {
        RemoteSessionGuard guard = activeGuard();
        FakeSource delegate = new FakeSource();
        OwnerApprovedRemoteCommandSource source = new OwnerApprovedRemoteCommandSource(
                delegate, guard, PAIRING, () -> 1500L);
        source.getCommands(PAIRING, 0, callback());
        assertEquals(0, delegate.reads);
        assertEquals(RemoteSessionGuard.State.EXPIRED, guard.state());
    }

    @Test public void localStopInvalidatesLeaseBeforeDelegateCleanup() {
        RemoteSessionGuard guard = activeGuard();
        FakeSource delegate = new FakeSource();
        OwnerApprovedRemoteCommandSource source = new OwnerApprovedRemoteCommandSource(
                delegate, guard, PAIRING, () -> 1001L);
        source.stop(PAIRING, null);
        assertEquals(RemoteSessionGuard.State.STOPPED, guard.state());
        source.getCommands(PAIRING, 0, callback());
        assertEquals(0, delegate.reads);
        assertEquals(1, delegate.stops);
    }
}
