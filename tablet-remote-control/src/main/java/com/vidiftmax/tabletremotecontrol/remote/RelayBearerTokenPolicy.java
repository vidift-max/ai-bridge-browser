package com.vidiftmax.tabletremotecontrol.remote;

/** Shared fail-closed validation for opaque relay bearer credentials. */
public final class RelayBearerTokenPolicy {
    private RelayBearerTokenPolicy() {}

    public static boolean isValid(String token) {
        if (token == null || token.length() < 20 || token.length() > 512) return false;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            // Bearer credentials are opaque printable ASCII; reject whitespace,
            // control characters and non-ASCII data before HTTP header use.
            if (c < 0x21 || c > 0x7e) return false;
        }
        return true;
    }

    public static void requireValid(String token) {
        if (!isValid(token)) throw new IllegalArgumentException("Invalid bearer credential");
    }
}
