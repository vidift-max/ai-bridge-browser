package com.vidiftmax.tabletremotecontrol.remote;

/**
 * Credential boundary for the dedicated private receipt repository.
 *
 * Implementations must use a separate owner-provisioned credential and
 * Android Keystore namespace; never reuse the read-only command-inbox token.
 */
public interface GitHubReceiptCredentials {
    String getBearerToken() throws Exception;
}
