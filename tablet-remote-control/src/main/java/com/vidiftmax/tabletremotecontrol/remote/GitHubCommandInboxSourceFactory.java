package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;

/**
 * Explicit, on-demand composition boundary for the read-only GitHub source.
 *
 * Calling this method decrypts the locally provisioned bearer into memory,
 * but does not poll, approve a pairing/lease, enable remote control, or grant
 * Accessibility. The caller must separately enforce the owner-approved
 * session lifecycle before requesting commands.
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

        GitHubCommandInboxConfig config =
                GitHubCommandInboxConfigFactory.create(settings, bearer);
        return new GitHubCommandSource(new GitHubCommandInboxClient(config));
    }
    /**
     * Creates the GitHub source only for an already owner-approved, active
     * pairing. Merely saving settings or credentials cannot pass this gate.
     */
    public static OwnerApprovedRemoteCommandSource createForPendingOwnerApproval(
            Context context, String pairingId, RemoteSessionGuard guard) throws Exception {
        if (context == null || guard == null || pairingId == null
                || !guard.isWaitingFor(pairingId)) {
            throw new SecurityException("exact pending owner approval required");
        }
        GitHubCommandSource source = create(context);
        // The wrapper will reject every read until RemoteCommandPoller.start()
        // successfully validates local master switch + Accessibility and
        // transitions this exact pairing to ACTIVE after owner confirmation.
        return new OwnerApprovedRemoteCommandSource(source, guard, pairingId,
                () -> System.currentTimeMillis() / 1000L);
    }

}
