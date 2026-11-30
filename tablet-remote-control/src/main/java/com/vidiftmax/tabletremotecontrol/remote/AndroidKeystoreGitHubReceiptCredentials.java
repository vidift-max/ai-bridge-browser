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
 * Separate AES-256-GCM Keystore store for the dedicated receipt-repository
 * write token. It does not share preferences or key aliases with the inbox.
 */
public final class AndroidKeystoreGitHubReceiptCredentials implements GitHubReceiptCredentials {
    private static final String STORE = "tablet_github_receipts_secure";
    private static final String TOKEN = "github_receipts_token_v1";
    private static final String KEY_ALIAS = "tablet_github_receipts_aes_v1";
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final int TAG_BITS = 128;
    private final SharedPreferences preferences;

    public AndroidKeystoreGitHubReceiptCredentials(Context context) {
        if (context == null) throw new IllegalArgumentException("context required");
        preferences = context.getApplicationContext()
                .getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    public synchronized boolean hasStoredCredential() {
        return preferences.contains(TOKEN);
    }

    /** Caller must have completed explicit local owner authentication. */
    public synchronized void storeBearerToken(String token) throws Exception {
        if (!GitHubReceiptPolicy.isValidBearerToken(token)) {
            throw new IllegalArgumentException("receipt token invalid");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        String packed = Base64.getEncoder().encodeToString(cipher.getIV()) + "."
                + Base64.getEncoder().encodeToString(encrypted);
        if (!preferences.edit().putString(TOKEN, packed).commit()) {
            throw new IllegalStateException("receipt credential storage failed");
        }
    }

    @Override
    public synchronized String getBearerToken() throws Exception {
        String packed = preferences.getString(TOKEN, null);
        if (packed == null) return null;
        try {
            String[] parts = packed.split("\\.", -1);
            if (parts.length != 2) throw new SecurityException("malformed receipt credential");
            byte[] iv = Base64.getDecoder().decode(parts[0]);
            byte[] encrypted = Base64.getDecoder().decode(parts[1]);
            if (iv.length != 12 || encrypted.length < 16) {
                throw new SecurityException("invalid receipt credential");
            }
            KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
            keyStore.load(null);
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                throw new SecurityException("receipt credential key missing");
            }
            SecretKey key = ((KeyStore.SecretKeyEntry) keyStore.getEntry(KEY_ALIAS, null)).getSecretKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            String token = new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
            if (!GitHubReceiptPolicy.isValidBearerToken(token)) {
                throw new SecurityException("receipt token failed validation");
            }
            return token;
        } catch (Exception invalid) {
            clear();
            throw new SecurityException("stored receipt credential could not be verified");
        }
    }

    public synchronized void clear() throws Exception {
        if (!preferences.edit().remove(TOKEN).commit()) {
            throw new IllegalStateException("receipt credential removal failed");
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
}
