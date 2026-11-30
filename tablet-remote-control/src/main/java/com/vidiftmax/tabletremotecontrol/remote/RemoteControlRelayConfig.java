package com.vidiftmax.tabletremotecontrol.remote;

import java.net.URI;

/** Validates an HTTPS-only relay origin before any credential is attached. */
public final class RemoteControlRelayConfig {
    private RemoteControlRelayConfig() {}

    public static String normalizeHttpsBaseUrl(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Relay HTTPS URL is required");
        }
        String candidate = value.trim();
        final URI uri;
        try { uri = new URI(candidate); }
        catch (Exception invalid) { throw new IllegalArgumentException("Invalid relay URL"); }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Relay must be HTTPS without userinfo, query or fragment");
        }
        while (candidate.endsWith("/")) candidate = candidate.substring(0, candidate.length() - 1);
        return candidate;
    }
}
