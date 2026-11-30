package com.vidiftmax.tabletremotecontrol.remote;

/** Pure policy gate for preparing a command poller after local owner confirmation. */
public final class OwnerApprovedSessionStartPolicy {
    private OwnerApprovedSessionStartPolicy() { }

    public static boolean canPrepare(RemoteSessionGuard guard, String pairingId,
                                     boolean localMasterEnabled,
                                     boolean accessibilityConnected) {
        // The first GitHub handshake is a read-only status query and must not
        // require Accessibility. Individual gesture commands still require a
        // live Accessibility service at dispatch time.
        return guard != null
                && pairingId != null
                && guard.isWaitingFor(pairingId)
                && localMasterEnabled;
    }
}