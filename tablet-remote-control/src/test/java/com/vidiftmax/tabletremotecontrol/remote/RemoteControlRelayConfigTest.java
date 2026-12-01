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

    @Test public void rejectsKnownCloudflareHostedRelayDomains() {
        assertInvalid("https://example.workers.dev");
        assertInvalid("https://nested.example.pages.dev/");
        assertInvalid("https://trycloudflare.com");
        assertInvalid("https://cloudflare.com");
        assertInvalid("https://relay.example.cloudflareaccess.com");
        assertInvalid("https://tunnel.example.cfargotunnel.com");
        assertInvalid("https://EXAMPLE.WORKERS.DEV.");
    }

    private static void assertInvalid(String url) {
        try {
            RemoteControlRelayConfig.normalizeHttpsBaseUrl(url);
            fail("Expected URL to be rejected: " + url);
        } catch (IllegalArgumentException expected) { }
    }
}
