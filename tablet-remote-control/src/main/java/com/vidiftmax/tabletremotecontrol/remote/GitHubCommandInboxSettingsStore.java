package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Stores only the non-secret GitHub inbox target. The bearer token is kept
 * exclusively by AndroidKeystoreGitHubCredentials.
 *
 * Saving these settings never starts polling or approves a remote session.
 */
public final class GitHubCommandInboxSettingsStore {
    private static final String STORE = "tablet_github_inbox_settings";
    private static final String OWNER = "owner";
    private static final String REPOSITORY = "repository";
    private static final String BRANCH = "branch";
    private static final String PATH = "path";

    public static final class Settings {
        public final String owner;
        public final String repository;
        public final String branch;
        public final String path;

        Settings(String owner, String repository, String branch, String path) {
            this.owner = owner;
            this.repository = repository;
            this.branch = branch;
            this.path = path;
        }
    }

    private final SharedPreferences preferences;

    public GitHubCommandInboxSettingsStore(Context context) {
        if (context == null) throw new IllegalArgumentException("context required");
        preferences = context.getApplicationContext()
                .getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    public synchronized void save(String owner, String repository, String branch, String path) {
        GitHubCommandInboxConfig.validateTarget(owner, repository, branch, path);
        boolean saved = preferences.edit()
                .putString(OWNER, owner)
                .putString(REPOSITORY, repository)
                .putString(BRANCH, branch)
                .putString(PATH, path)
                .commit();
        if (!saved) throw new IllegalStateException("Inbox settings storage failed");
    }

    public synchronized Settings load() {
        if (!preferences.contains(OWNER) || !preferences.contains(REPOSITORY)
                || !preferences.contains(BRANCH) || !preferences.contains(PATH)) {
            return null;
        }
        try {
            String owner = preferences.getString(OWNER, null);
            String repository = preferences.getString(REPOSITORY, null);
            String branch = preferences.getString(BRANCH, null);
            String path = preferences.getString(PATH, null);
            GitHubCommandInboxConfig.validateTarget(owner, repository, branch, path);
            return new Settings(owner, repository, branch, path);
        } catch (RuntimeException invalid) {
            // Includes wrong persisted value types and malformed target data.
            clear();
            return null;
        }
    }

    public synchronized boolean hasSettings() {
        return load() != null;
    }

    public synchronized void clear() {
        if (!preferences.edit().clear().commit()) {
            throw new IllegalStateException("Inbox settings removal failed");
        }
    }
}
