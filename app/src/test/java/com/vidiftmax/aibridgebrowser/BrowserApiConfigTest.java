package com.vidiftmax.aibridgebrowser;

import org.junit.Test;
import static org.junit.Assert.*;

public class BrowserApiConfigTest {
    @Test public void normalizesHttpsOrigin() {
        assertEquals("https://api.example.workers.dev",
                BrowserApiConfig.normalizeBaseUrl(" https://api.example.workers.dev/// "));
    }

    @Test public void acceptsRootSlash() {
        assertEquals("https://api.example.workers.dev",
                BrowserApiConfig.normalizeBaseUrl("https://api.example.workers.dev/"));
    }

    @Test public void rejectsHttp() {
        assertThrows(IllegalArgumentException.class,
                () -> BrowserApiConfig.normalizeBaseUrl("http://api.example.com"));
    }

    @Test public void rejectsCredentials() {
        assertThrows(IllegalArgumentException.class,
                () -> BrowserApiConfig.normalizeBaseUrl("https://user:pass@example.com"));
    }

    @Test public void rejectsPathAndQuery() {
        assertThrows(IllegalArgumentException.class,
                () -> BrowserApiConfig.normalizeBaseUrl("https://example.com/api"));
        assertThrows(IllegalArgumentException.class,
                () -> BrowserApiConfig.normalizeBaseUrl("https://example.com?token=x"));
    }

    @Test public void rejectsBlankAndMalformedValues() {
        assertThrows(IllegalArgumentException.class,
                () -> BrowserApiConfig.normalizeBaseUrl(" "));
        assertThrows(IllegalArgumentException.class,
                () -> BrowserApiConfig.normalizeBaseUrl("not a url"));
    }
}
