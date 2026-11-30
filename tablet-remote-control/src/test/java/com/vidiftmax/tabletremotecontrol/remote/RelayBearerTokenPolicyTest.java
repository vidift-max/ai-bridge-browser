package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;
import static org.junit.Assert.*;

public class RelayBearerTokenPolicyTest {
    @Test public void acceptsOpaquePrintableAsciiWithinBounds() {
        assertTrue(RelayBearerTokenPolicy.isValid("abcdefghijklmnopqrst"));
        assertTrue(RelayBearerTokenPolicy.isValid("A".repeat(512)));
    }

    @Test public void rejectsMissingShortLongOrWhitespaceCredentials() {
        assertFalse(RelayBearerTokenPolicy.isValid(null));
        assertFalse(RelayBearerTokenPolicy.isValid(""));
        assertFalse(RelayBearerTokenPolicy.isValid("short"));
        assertFalse(RelayBearerTokenPolicy.isValid("A".repeat(513)));
        assertFalse(RelayBearerTokenPolicy.isValid("abcdefghijklmnopqrs\nt"));
        assertFalse(RelayBearerTokenPolicy.isValid("abcdefghijklmnopqrs t"));
        assertFalse(RelayBearerTokenPolicy.isValid("abcdefghijklmnopqrs\tt"));
        assertFalse(RelayBearerTokenPolicy.isValid("abcdefghijklmnopqrsté"));
    }

    @Test public void requireValidRejectsInvalidInput() {
        try {
            RelayBearerTokenPolicy.requireValid("invalid");
            fail("Expected invalid token to be rejected");
        } catch (IllegalArgumentException expected) { }
    }
}
