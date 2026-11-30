package com.vidiftmax.tabletremotecontrol.remote;

/**
 * Supplies an existing, separately provisioned AI bearer credential.
 * Implementations must keep secrets in Android Keystore-backed storage and
 * must never expose credentials to logs, UI text, intents, or URLs.
 */
public interface RelayCredentials {
    String getBearerToken() throws Exception;
}
