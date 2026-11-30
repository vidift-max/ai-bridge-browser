package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;

import com.vidiftmax.tabletremotecontrol.LocalRemoteControlSwitch;
import com.vidiftmax.tabletremotecontrol.RemoteAccessibilityService;

/**
 * Composes the GitHub inbox source with the existing local lease/poller.
 *
 * Call only from the owner flow after successful Android device-credential
 * confirmation. This method does not request credentials, grant Accessibility,
 * enable the master switch, or start a session from a cold/terminal pairing.
 */
public final class GitHubInboxSessionCoordinator {
    private GitHubInboxSessionCoordinator() { }

    public static RemoteCommandPoller startAfterOwnerCredentialConfirmation(
            Context context,
            String pairingId,
            RemoteSessionGuard guard,
            long expiresAtEpochSeconds,
            long expiresInSeconds,
            RemoteCommandPoller.Listener listener) throws Exception {
        if (context == null || listener == null
                || !OwnerApprovedSessionStartPolicy.canPrepare(
                        guard, pairingId, LocalRemoteControlSwitch.isEnabled(),
                        RemoteAccessibilityService.getConnectedInstance() != null)) {
            throw new SecurityException("exact pending owner pairing and local prerequisites required");
        }

        try {
            OwnerApprovedRemoteCommandSource source =
                    GitHubCommandInboxSourceFactory.createForPendingOwnerApproval(
                            context, pairingId, guard);
            RemoteCommandPoller poller =
                    new RemoteCommandPoller(source, pairingId, guard, listener);
            if (!poller.start(expiresAtEpochSeconds, expiresInSeconds)) {
                guard.failClosed();
                return null;
            }
            return poller;
        } catch (Exception failure) {
            // Credential/config/source preparation failures must not leave a
            // pending pairing available for an accidental retry or stale UI.
            guard.failClosed();
            throw failure;
        }
    }
}
