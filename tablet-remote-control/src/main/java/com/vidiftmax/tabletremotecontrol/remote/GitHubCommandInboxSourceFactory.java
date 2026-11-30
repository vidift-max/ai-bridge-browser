package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;

/**
 * Explicit, on-demand composition boundary for the read-only GitHub source.
 *
 * The pending-session composition method is package-private and called only
 * by GitHubInboxSessionCoordinator. It decrypts the locally provisioned
 * bearer into memory but does not poll, approve a pairing/lease, enable remote
 * control, or grant Accessibility.
 */
public final class GitHubCommandInboxSourceFactory {
    private GitHubCommandInboxSourceFactory() { }

    private static GitHubCommandSource create(Context context) throws Exception {
        if (context == null) throw new IllegalArgumentException("context required");
        GitHubCommandInboxSettingsStore settingsStore =
                new GitHubCommandInboxSettingsStore(context);
        GitHubCommandInboxSettingsStore.Settings settings = settingsStore.load();
        if (settings == null) {
            throw new SecurityException("GitHub inbox target is not configured");
        }

        AndroidKeystoreGitHubCredentials credentials =
                new AndroidKeystoreGitHubCredentials(context);
        String bearer = credentials.getBearerToken();
        if (bearer == null) {
            throw new SecurityException("GitHub inbox credential is not configured");
        }

        GitHubReceiptSettingsStore.Settings receipt =
                new GitHubReceiptSettingsStore(context).load();
        if (receipt == null) {
            throw new SecurityException("private receipt destination and device identity are not configured");
        }
        if (settings.owner.equalsIgnoreCase(receipt.owner)
                && settings.repository.equalsIgnoreCase(receipt.repository)) {
            throw new SecurityException("command inbox and receipt repository must be separate");
        }

        GitHubCommandInboxConfig config =
                GitHubCommandInboxConfigFactory.create(settings, bearer);
        return new GitHubCommandSource(new GitHubCommandInboxClient(config), receipt.deviceId);
    }
    /**
     * Prepares the GitHub source only for the exact pairing awaiting local
     * owner approval. This does not activate the lease or permit a read;
     * the returned wrapper rejects reads until the poller activates the lease.
     */
    static OwnerApprovedRemoteCommandSource createForPendingOwnerApproval(
            Context context, String pairingId, RemoteSessionGuard guard) throws Exception {
        if (context == null || guard == null || pairingId == null
                || !guard.isWaitingFor(pairingId)) {
            throw new SecurityException("exact pending owner approval required");
        }
        GitHubCommandSource source = create(context);
        // The wrapper rejects every read until RemoteCommandPoller.start()
        // validates the one-use owner proof and local master switch, then
        // transitions this exact pairing to ACTIVE. Accessibility is checked
        // only when a gesture command is dispatched.
        return new OwnerApprovedRemoteCommandSource(source, guard, pairingId,
                () -> System.currentTimeMillis() / 1000L);
    }

}
