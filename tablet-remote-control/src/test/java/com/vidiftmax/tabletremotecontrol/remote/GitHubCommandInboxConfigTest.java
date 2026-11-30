package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public final class GitHubCommandInboxConfigTest {
    private static final String TEST_TOKEN = "github-token-value-1234567890";

    @Test public void acceptsPrivateInboxShape() {
        GitHubCommandInboxConfig config = new GitHubCommandInboxConfig(
                "owner", "control-repo", "main", "inbox/AI-01.json", TEST_TOKEN);
        assertEquals("control-repo", config.repository);
        assertEquals("inbox/AI-01.json", config.path);
    }

    @Test public void acceptsNestedBranchAndInboxPathSegments() {
        GitHubCommandInboxConfig config = new GitHubCommandInboxConfig(
                "owner", "control-repo", "feature/phone-02-control",
                "commands/AI-01/active.json", TEST_TOKEN);
        assertEquals("feature/phone-02-control", config.branch);
        assertEquals("commands/AI-01/active.json", config.path);
    }

    @Test public void rejectsTraversalAndArbitraryHostInputs() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "../command.json", TEST_TOKEN));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner/x", "repo", "main", "command.json", TEST_TOKEN));
    }

    @Test public void rejectsMissingCredential() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "command.json", " "));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "command.json", null));
    }

    @Test public void rejectsWhitespaceAndControlCharactersInCredential() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "command.json",
                        "github-token-value-123456789\t"));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "command.json",
                        "github-token-value-123456789\n"));
    }

    @Test public void rejectsEmptyAndRepeatedPathSegments() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "inbox//AI-01.json", TEST_TOKEN));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "/inbox/AI-01.json", TEST_TOKEN));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "inbox/AI-01.json/", TEST_TOKEN));
    }

    @Test public void rejectsUnsafeBranchRefCharacters() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "../main", "command.json", TEST_TOKEN));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main?x=1", "command.json", TEST_TOKEN));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main//other", "command.json", TEST_TOKEN));
    }

    @Test public void rejectsQueryAndFragmentCharactersInPath() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "inbox/file.json?ref=other", TEST_TOKEN));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "inbox/file.json#fragment", TEST_TOKEN));
    }

    @Test public void rejectsTooShortCredential() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "command.json", "short-token"));
    }
}
