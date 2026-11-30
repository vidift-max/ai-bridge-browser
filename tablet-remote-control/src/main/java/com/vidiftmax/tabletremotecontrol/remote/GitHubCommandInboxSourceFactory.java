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

    public static GitHubCommandSource create(Context context) throws Exception {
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
}
