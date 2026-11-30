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
 * Stores the relay bearer token encrypted with an AES-256-GCM key held by
 * Android Keystore. The plaintext token is never persisted or logged.
 *
 * Provisioning must be initiated by an explicit, authenticated owner flow.
 */
public final class AndroidKeystoreRelayCredentials implements RelayCredentials {
    private static final String STORE = "tablet_remote_secure";
    private static final String TOKEN = "relay_token_v1";
    private static final String KEY_ALIAS = "tablet_remote_relay_aes_v1";
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final int GCM_TAG_BITS = 128;
    private final SharedPreferences preferences;

    public AndroidKeystoreRelayCredentials(Context context) {
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    /** Call only after the owner explicitly provisions a credential over a trusted UI. */
    public synchronized void storeBearerToken(String token) throws Exception {
        RelayBearerTokenPolicy.requireValid(token);
        byte[] iv;
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        String packed = Base64.getEncoder().encodeToString(iv) + "."
                + Base64.getEncoder().encodeToString(encrypted);
        if (!preferences.edit().putString(TOKEN, packed).commit()) {
            throw new IllegalStateException("Credential storage failed");
        }
    }

    @Override
    public synchronized String getBearerToken() throws Exception {
        String packed = preferences.getString(TOKEN, null);
        if (packed == null) return null;
        String[] parts = packed.split("\\.", -1);
        if (parts.length != 2) {
            clear();
            throw new SecurityException("Stored credential is malformed");
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[0]);
            byte[] encrypted = Base64.getDecoder().decode(parts[1]);
            if (iv.length != 12 || encrypted.length < 16) {
                throw new SecurityException("Stored credential is invalid");
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            String token = new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
            if (!RelayBearerTokenPolicy.isValid(token)) {
                throw new SecurityException("Stored credential failed validation");
            }
            return token;
        } catch (Exception invalidStoredCredential) {
            clear();
            throw new SecurityException("Stored credential could not be verified");
        }
    }

    public synchronized void clear() throws Exception {
        if (!preferences.edit().remove(TOKEN).commit()) {
            throw new IllegalStateException("Credential removal failed");
        }
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS);
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return ((KeyStore.SecretKeyEntry) keyStore.getEntry(KEY_ALIAS, null)).getSecretKey();
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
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
