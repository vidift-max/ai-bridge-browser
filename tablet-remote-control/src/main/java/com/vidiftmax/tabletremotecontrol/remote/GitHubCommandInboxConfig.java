package com.vidiftmax.tabletremotecontrol.remote;

/**
 * Immutable configuration for the GitHub command inbox.
 *
 * The companion is read-only: this credential must never be used to create,
 * update, delete, or dispatch GitHub content. The repository should be a
 * private control repository, separate from the public application source.
 */
public final class GitHubCommandInboxConfig {
    public final String owner;
    public final String repository;
    public final String branch;
    public final String path;
    public final String bearerToken;

    public GitHubCommandInboxConfig(String owner, String repository, String branch,
                                    String path, String bearerToken) {
        requireSegment(owner, "owner");
        requireSegment(repository, "repository");
        requireSegment(branch, "branch");
        requirePath(path);
        if (bearerToken == null || bearerToken.trim().isEmpty()) {
            throw new IllegalArgumentException("github bearer token required");
        }
        if (bearerToken.indexOf(' ') >= 0 || bearerToken.indexOf('\n') >= 0
                || bearerToken.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("github bearer token contains whitespace");
        }
        this.owner = owner;
        this.repository = repository;
        this.branch = branch;
        this.path = path;
        this.bearerToken = bearerToken;
    }

    private static void requireSegment(String value, String name) {
        if (value == null || value.isEmpty() || value.indexOf('/') >= 0
                || value.indexOf('\\') >= 0 || value.indexOf(' ') >= 0) {
            throw new IllegalArgumentException(name + " invalid");
        }
    }

    private static void requirePath(String value) {
        if (value == null || value.isEmpty() || value.startsWith("/")
                || value.contains("..") || value.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("path invalid");
        }
    }
}
