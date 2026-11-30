package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Dedicated Android Keystore storage for the read-only GitHub inbox token.
 * This store is separate from legacy relay credentials and must only be
 * provisioned by a future explicit owner-authenticated local flow.
 */
public final class AndroidKeystoreGitHubCredentials {
    private static final String STORE = "tablet_github_inbox_secure";
    private static final String TOKEN = "github_inbox_token_v1";
    private static final String KEY_ALIAS = "tablet_github_inbox_aes_v1";
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final int TAG_BITS = 128;

    private final SharedPreferences preferences;

    public AndroidKeystoreGitHubCredentials(Context context) {
        if (context == null) throw new IllegalArgumentException("context required");
        preferences = context.getApplicationContext()
                .getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    /** Returns presence only; never decrypts or exposes the stored token. */
    public synchronized boolean hasStoredCredential() {
        return preferences.contains(TOKEN);
    }

    /** Stores only after the caller's owner-consent flow has authenticated locally. */
    public synchronized void storeBearerToken(String token) throws Exception {
        GitHubInboxCredentialPolicy.requireValid(token);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        String packed = Base64.getEncoder().encodeToString(cipher.getIV()) + "."
                + Base64.getEncoder().encodeToString(encrypted);
        if (!preferences.edit().putString(TOKEN, packed).commit()) {
            throw new IllegalStateException("Credential storage failed");
        }
    }

    public synchronized String getBearerToken() throws Exception {
        String packed = preferences.getString(TOKEN, null);
        if (packed == null) return null;
        try {
            String[] parts = packed.split("\\.", -1);
            if (parts.length != 2) throw new SecurityException("Malformed encrypted credential");
            byte[] iv = Base64.getDecoder().decode(parts[0]);
            byte[] ciphertext = Base64.getDecoder().decode(parts[1]);
            if (iv.length != 12 || ciphertext.length < 16) {
                throw new SecurityException("Invalid encrypted credential");
            }
            SecretKey key = getExistingKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            String token = new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
            GitHubInboxCredentialPolicy.requireValid(token);
            return token;
        } catch (Exception invalid) {
            clear();
            throw new SecurityException("Stored GitHub credential could not be verified");
        }
    }

    public synchronized void clear() throws Exception {
        if (!preferences.edit().remove(TOKEN).commit()) {
            throw new IllegalStateException("Credential removal failed");
        }
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS);
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return ((KeyStore.SecretKeyEntry) keyStore.getEntry(KEY_ALIAS, null)).getSecretKey();
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private SecretKey getExistingKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            throw new SecurityException("GitHub credential key is missing");
        }
        return ((KeyStore.SecretKeyEntry) keyStore.getEntry(KEY_ALIAS, null)).getSecretKey();
    }
}
