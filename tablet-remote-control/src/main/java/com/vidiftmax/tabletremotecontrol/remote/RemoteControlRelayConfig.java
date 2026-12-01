package com.vidiftmax.tabletremotecontrol.remote;

import java.net.URI;
import java.util.Locale;

/** Validates an HTTPS-only non-Cloudflare relay origin before any credential is attached. */
public final class RemoteControlRelayConfig {
    private static final String[] BLOCKED_HOST_SUFFIXES = {
            "cloudflare.com",
            "cloudflareaccess.com",
            "workers.dev",
            "pages.dev",
            "trycloudflare.com",
            "cfargotunnel.com"
    };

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
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        for (String suffix : BLOCKED_HOST_SUFFIXES) {
            if (host.equals(suffix) || host.endsWith("." + suffix)) {
                throw new IllegalArgumentException("Cloudflare-hosted relay endpoints are not permitted");
            }
        }
        while (candidate.endsWith("/")) candidate = candidate.substring(0, candidate.length() - 1);
        return candidate;
    }
}
