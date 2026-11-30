package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;

/** On-demand composition of the private receipt destination and its separate Keystore token. */
public final class GitHubReceiptPublisherFactory {
    private GitHubReceiptPublisherFactory() { }

    public static GitHubReceiptPublisher create(Context context) throws Exception {
        if (context == null) throw new IllegalArgumentException("context required");
        GitHubReceiptSettingsStore.Settings settings =
                new GitHubReceiptSettingsStore(context).load();
        if (settings == null) throw new IllegalStateException("receipt destination is not configured");
        AndroidKeystoreGitHubReceiptCredentials credentials =
                new AndroidKeystoreGitHubReceiptCredentials(context);
        if (!credentials.hasStoredCredential()) {
            throw new IllegalStateException("receipt credential is not provisioned");
        }
        // Decryption is deferred until the bounded upload operation actually runs.
        // The publisher receives the credential provider, never a plaintext token field.
        return new GitHubReceiptPublisher(settings.owner, settings.repository, settings.branch,
                settings.rootPath, settings.deviceId, credentials);
    }
}
