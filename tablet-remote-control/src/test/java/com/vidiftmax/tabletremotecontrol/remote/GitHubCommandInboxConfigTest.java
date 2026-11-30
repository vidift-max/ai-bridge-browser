package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public final class GitHubCommandInboxConfigTest {
    @Test public void acceptsPrivateInboxShape() {
        GitHubCommandInboxConfig config = new GitHubCommandInboxConfig(
                "owner", "control-repo", "main", "inbox/AI-01.json",
                "github-token-value");
        assertEquals("control-repo", config.repository);
        assertEquals("inbox/AI-01.json", config.path);
    }

    @Test public void rejectsTraversalAndArbitraryHostInputs() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "../command.json", "token"));
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner/x", "repo", "main", "command.json", "token"));
    }

    @Test public void rejectsMissingCredential() {
        assertThrows(IllegalArgumentException.class, () ->
                new GitHubCommandInboxConfig("owner", "repo", "main", "command.json", " "));
    }
}
