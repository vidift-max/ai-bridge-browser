package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;
import static org.junit.Assert.*;

public class RemoteControlRelayConfigTest {
    @Test public void normalizesHttpsOrigin() {
        assertEquals("https://relay.example",
                RemoteControlRelayConfig.normalizeHttpsBaseUrl("https://relay.example/"));
    }

    @Test public void rejectsHttpAndCredentialBearingUrls() {
        assertInvalid("http://relay.example");
        assertInvalid("https://user:pass@relay.example");
        assertInvalid("https://relay.example?token=secret");
        assertInvalid("https://relay.example/#fragment");
    }

    private static void assertInvalid(String url) {
        try {
            RemoteControlRelayConfig.normalizeHttpsBaseUrl(url);
            fail("Expected URL to be rejected: " + url);
        } catch (IllegalArgumentException expected) { }
    }
}
