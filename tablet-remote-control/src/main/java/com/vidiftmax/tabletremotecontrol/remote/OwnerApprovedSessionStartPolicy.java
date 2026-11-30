package com.vidiftmax.tabletremotecontrol.remote;

/** Pure policy gate for preparing a command poller after local owner confirmation. */
public final class OwnerApprovedSessionStartPolicy {
    private OwnerApprovedSessionStartPolicy() { }

    public static boolean canPrepare(RemoteSessionGuard guard, String pairingId,
                                     boolean localMasterEnabled,
                                     boolean accessibilityConnected) {
        return guard != null
                && pairingId != null
                && guard.isWaitingFor(pairingId)
                && localMasterEnabled
                && accessibilityConnected;
    }
}
