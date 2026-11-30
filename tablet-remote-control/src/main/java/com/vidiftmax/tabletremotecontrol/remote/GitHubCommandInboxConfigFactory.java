package com.vidiftmax.tabletremotecontrol.remote;

/**
 * Composes validated, non-secret target settings with an in-memory bearer.
 * The returned config is intended only for a read-only GitHub inbox client.
 * This class performs no I/O and never persists or logs the credential.
 */
public final class GitHubCommandInboxConfigFactory {
    private GitHubCommandInboxConfigFactory() { }

    public static GitHubCommandInboxConfig create(
            GitHubCommandInboxSettingsStore.Settings settings, String bearerToken) {
        if (settings == null) {
            throw new IllegalArgumentException("inbox target settings required");
        }
        GitHubInboxCredentialPolicy.requireValid(bearerToken);
        return new GitHubCommandInboxConfig(settings.owner, settings.repository,
                settings.branch, settings.path, bearerToken);
    }
}
