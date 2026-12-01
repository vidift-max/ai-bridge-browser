package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;
import static org.junit.Assert.*;

public final class GitHubInboxCredentialPolicyTest {
    @Test public void acceptsBoundedOpaqueGithubTokenCharacters() {
        assertTrue(GitHubInboxCredentialPolicy.isValid("github_pat_12345678901234567890"));
        assertTrue(GitHubInboxCredentialPolicy.isValid("A".repeat(512)));
    }

    @Test public void rejectsMissingShortLongOrWhitespaceTokens() {
        assertFalse(GitHubInboxCredentialPolicy.isValid(null));
        assertFalse(GitHubInboxCredentialPolicy.isValid(""));
        assertFalse(GitHubInboxCredentialPolicy.isValid("too-short"));
        assertFalse(GitHubInboxCredentialPolicy.isValid("A".repeat(513)));
        assertFalse(GitHubInboxCredentialPolicy.isValid("abcdefghijklmnopqrst\n"));
        assertFalse(GitHubInboxCredentialPolicy.isValid("abcdefghijklmnopqrst "));
        assertFalse(GitHubInboxCredentialPolicy.isValid("abcdefghijklmnopqrsté"));
    }

    @Test public void requireValidRejectsInvalidToken() {
        try {
            GitHubInboxCredentialPolicy.requireValid("invalid");
            fail("Expected invalid GitHub token to be rejected");
        } catch (IllegalArgumentException expected) { }
    }
}
