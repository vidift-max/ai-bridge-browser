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
        validateTarget(owner, repository, branch, path);
        if (bearerToken == null || !bearerToken.matches("[A-Za-z0-9_-]{20,512}")) {
            throw new IllegalArgumentException("github bearer token invalid");
        }
        this.owner = owner;
        this.repository = repository;
        this.branch = branch;
        this.path = path;
        this.bearerToken = bearerToken;
    }

    public static void validateTarget(String owner, String repository, String branch, String path) {
        requireSegment(owner, "owner");
        requireSegment(repository, "repository");
        requireBranch(branch);
        requirePath(path);
    }

    private static void requireSegment(String value, String name) {
        if (value == null || !value.matches("[A-Za-z0-9_.-]{1,100}")
                || ".".equals(value) || "..".equals(value)) {
            throw new IllegalArgumentException(name + " invalid");
        }
    }

    private static void requireBranch(String value) {
        if (value == null || value.isEmpty() || value.length() > 200
                || value.startsWith("/") || value.endsWith("/") || value.contains("..")
                || value.contains("//") || value.endsWith(".") || value.contains("@{")
                || value.indexOf('\\') >= 0 || value.indexOf(' ') >= 0) {
            throw new IllegalArgumentException("branch invalid");
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x21 || c > 0x7e || c == '~' || c == '^' || c == ':' || c == '?'
                    || c == '*' || c == '[' || c == ']') {
                throw new IllegalArgumentException("branch invalid");
            }
        }
    }

    private static void requirePath(String value) {
        if (value == null || value.isEmpty() || value.length() > 512
                || value.startsWith("/") || value.endsWith("/") || value.contains("..")
                || value.contains("//") || value.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("path invalid");
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c > 0x7e || c == '?' || c == '#') {
                throw new IllegalArgumentException("path invalid");
            }
        }
    }
}
