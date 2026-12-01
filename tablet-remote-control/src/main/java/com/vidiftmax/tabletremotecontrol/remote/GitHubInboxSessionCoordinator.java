package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;

import com.vidiftmax.tabletremotecontrol.LocalRemoteControlSwitch;
import com.vidiftmax.tabletremotecontrol.OwnerCredentialConfirmation;
import com.vidiftmax.tabletremotecontrol.RemoteAccessibilityService;

/**
 * Composes the GitHub inbox source with the existing local lease/poller.
 *
 * Requires a one-use capability issued by the owner Activity only after the
 * user selected APPROVE and Android returned RESULT_OK for that exact pairing.
 * Credential provisioning/configuration challenges must never issue this proof.
 * This method does not request credentials, grant Accessibility, or enable
 * the master switch.
 */
public final class GitHubInboxSessionCoordinator {
    private GitHubInboxSessionCoordinator() { }

    public static RemoteCommandPoller startWithPrivateReceiptsAfterOwnerConfirmation(
            Context context,
            String pairingId,
            OwnerCredentialConfirmation ownerConfirmation,
            RemoteSessionGuard guard,
            long expiresAtEpochSeconds,
            long expiresInSeconds,
            RemoteCommandPoller.Listener ownerListener) throws Exception {
        GitHubReceiptPublisher publisher = GitHubReceiptPublisherFactory.create(context);
        RemoteCommandPoller.Listener receiptListener =
                new GitHubReceiptCommandListener(pairingId, publisher, ownerListener);
        RemoteCommandPoller poller = startAfterOwnerCredentialConfirmation(
                context, pairingId, ownerConfirmation, guard, expiresAtEpochSeconds,
                expiresInSeconds, receiptListener);
        if (poller == null) publisher.shutdown();
        return poller;
    }

    public static RemoteCommandPoller startAfterOwnerCredentialConfirmation(
            Context context,
            String pairingId,
            OwnerCredentialConfirmation ownerConfirmation,
            RemoteSessionGuard guard,
            long expiresAtEpochSeconds,
            long expiresInSeconds,
            RemoteCommandPoller.Listener listener) throws Exception {
        if (ownerConfirmation == null) {
            throw new SecurityException("fresh owner approval for exact pairing required");
        }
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
            if (!poller.start(expiresAtEpochSeconds, expiresInSeconds, ownerConfirmation)) {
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
