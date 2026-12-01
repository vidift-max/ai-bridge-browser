package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public final class GitHubCommandInboxConfigFactoryTest {
    private static final String TOKEN = "github-token-value-1234567890";

    private GitHubCommandInboxSettingsStore.Settings settings() {
        return new GitHubCommandInboxSettingsStore.Settings(
                "owner", "private-control", "main", "inbox/AI-01.json");
    }

    @Test public void composesValidatedTargetAndBearerInMemory() {
        GitHubCommandInboxConfig config =
                GitHubCommandInboxConfigFactory.create(settings(), TOKEN);
        assertEquals("owner", config.owner);
        assertEquals("private-control", config.repository);
        assertEquals("main", config.branch);
        assertEquals("inbox/AI-01.json", config.path);
        assertEquals(TOKEN, config.bearerToken);
    }

    @Test public void rejectsMissingTarget() {
        assertThrows(IllegalArgumentException.class,
                () -> GitHubCommandInboxConfigFactory.create(null, TOKEN));
    }

    @Test public void rejectsMissingOrMalformedBearer() {
        assertThrows(IllegalArgumentException.class,
                () -> GitHubCommandInboxConfigFactory.create(settings(), null));
        assertThrows(IllegalArgumentException.class,
                () -> GitHubCommandInboxConfigFactory.create(settings(), "short"));
        assertThrows(IllegalArgumentException.class,
                () -> GitHubCommandInboxConfigFactory.create(settings(), "token with spaces 123456"));
    }

    @Test public void rejectsUnsafePersistedTargetAtCompositionBoundary() {
        GitHubCommandInboxSettingsStore.Settings unsafe =
                new GitHubCommandInboxSettingsStore.Settings(
                        "owner", "private-control", "main", "../outside.json");
        assertThrows(IllegalArgumentException.class,
                () -> GitHubCommandInboxConfigFactory.create(unsafe, TOKEN));
    }
}
