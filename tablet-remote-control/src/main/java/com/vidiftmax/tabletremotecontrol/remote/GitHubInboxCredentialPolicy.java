package com.vidiftmax.tabletremotecontrol.remote;

/** Fail-closed syntax policy for opaque GitHub bearer credentials. */
public final class GitHubInboxCredentialPolicy {
    private GitHubInboxCredentialPolicy() {}

    public static boolean isValid(String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{20,512}");
    }

    public static void requireValid(String token) {
        if (!isValid(token)) throw new IllegalArgumentException("Invalid GitHub inbox credential");
    }
}
