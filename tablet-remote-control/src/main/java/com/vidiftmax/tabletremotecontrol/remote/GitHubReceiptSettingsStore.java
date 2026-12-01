package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores only the receipt destination; its write credential is stored separately in Keystore. */
public final class GitHubReceiptSettingsStore {
    private static final String STORE = "tablet_github_receipt_settings";
    private static final String OWNER = "owner";
    private static final String REPOSITORY = "repository";
    private static final String BRANCH = "branch";
    private static final String ROOT = "root_path";
    private static final String DEVICE = "device_id";

    public static final class Settings {
        public final String owner;
        public final String repository;
        public final String branch;
        public final String rootPath;
        public final String deviceId;

        Settings(String owner, String repository, String branch, String rootPath, String deviceId) {
            this.owner = owner;
            this.repository = repository;
            this.branch = branch;
            this.rootPath = rootPath;
            this.deviceId = deviceId;
        }
    }

    private final SharedPreferences preferences;

    public GitHubReceiptSettingsStore(Context context) {
        if (context == null) throw new IllegalArgumentException("context required");
        preferences = context.getApplicationContext()
                .getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    public synchronized void save(String owner, String repository, String branch,
                                   String rootPath, String deviceId) {
        GitHubReceiptPolicy.validateTarget(owner, repository, branch, rootPath, deviceId);
        if (!preferences.edit().putString(OWNER, owner).putString(REPOSITORY, repository)
                .putString(BRANCH, branch).putString(ROOT, rootPath)
                .putString(DEVICE, deviceId).commit()) {
            throw new IllegalStateException("receipt settings storage failed");
        }
    }

    public synchronized Settings load() {
        if (!preferences.contains(OWNER) || !preferences.contains(REPOSITORY)
                || !preferences.contains(BRANCH) || !preferences.contains(ROOT)
                || !preferences.contains(DEVICE)) return null;
        try {
            String owner = preferences.getString(OWNER, null);
            String repository = preferences.getString(REPOSITORY, null);
            String branch = preferences.getString(BRANCH, null);
            String root = preferences.getString(ROOT, null);
            String device = preferences.getString(DEVICE, null);
            GitHubReceiptPolicy.validateTarget(owner, repository, branch, root, device);
            return new Settings(owner, repository, branch, root, device);
        } catch (RuntimeException invalid) {
            clear();
            return null;
        }
    }

    public synchronized void clear() {
        if (!preferences.edit().clear().commit()) {
            throw new IllegalStateException("receipt settings removal failed");
        }
    }
}
