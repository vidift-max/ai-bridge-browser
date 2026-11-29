package com.vidiftmax.aibridgebrowser;

import java.net.Socket;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * Optional, exact SubjectPublicKeyInfo SHA-256 pinning for private-LAN HTTPS.
 *
 * The pin is an explicit trust anchor for the leaf public key. Certificate
 * validity and serverAuth EKU are checked here; HttpsURLConnection's default
 * hostname verifier remains enabled and must still match the URL host/IP SAN.
 * No trust-all mode is provided.
 */
public final class MessengerTlsPinning {
    private static final String SERVER_AUTH_EKU = "1.3.6.1.5.5.7.3.1";

    private MessengerTlsPinning() { }

    public static String normalizeSpkiPin(String value) {
        if (value == null || value.trim().isEmpty()) return "";
        String pin = value.trim();
        if (!pin.matches("sha256/[A-Za-z0-9+/]{43}="))
            throw new IllegalArgumentException("invalid_spki_sha256_pin");
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(pin.substring("sha256/".length()));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("invalid_spki_sha256_pin", invalid);
        }
        if (decoded.length != 32) throw new IllegalArgumentException("invalid_spki_sha256_pin");
        String canonical = "sha256/" + Base64.getEncoder().encodeToString(decoded);
        if (!canonical.equals(pin)) throw new IllegalArgumentException("invalid_spki_sha256_pin");
        return canonical;
    }

    public static boolean matchesSpkiPin(String normalizedPin, byte[] subjectPublicKeyInfo) {
        if (normalizedPin == null || subjectPublicKeyInfo == null) return false;
        try {
            String pin = normalizeSpkiPin(normalizedPin);
            if (pin.isEmpty()) return false;
            byte[] expected = Base64.getDecoder().decode(pin.substring("sha256/".length()));
            byte[] actual = MessageDigest.getInstance("SHA-256").digest(subjectPublicKeyInfo);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception invalid) {
            return false;
        }
    }

    public static SSLSocketFactory createSocketFactory(String configuredPin)
            throws java.security.GeneralSecurityException {
        final String pin = normalizeSpkiPin(configuredPin);
        if (pin.isEmpty()) throw new IllegalArgumentException("spki_pin_required");
        X509TrustManager pinnedTrustManager = new X509TrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                throw new CertificateException("client_certificate_not_accepted");
            }

            @Override public void checkServerTrusted(X509Certificate[] chain, String authType)
                    throws CertificateException {
                if (chain == null || chain.length == 0 || chain[0] == null)
                    throw new CertificateException("server_certificate_missing");
                X509Certificate leaf = chain[0];
                leaf.checkValidity();
                if (leaf.getBasicConstraints() >= 0)
                    throw new CertificateException("server_leaf_certificate_required");
                List<String> eku = leaf.getExtendedKeyUsage();
                if (eku != null && !eku.contains(SERVER_AUTH_EKU))
                    throw new CertificateException("server_auth_eku_required");
                boolean[] keyUsage = leaf.getKeyUsage();
                if (keyUsage != null && (keyUsage.length == 0 || (!keyUsage[0]
                        && (keyUsage.length < 3 || !keyUsage[2]))))
                    throw new CertificateException("server_key_usage_required");
                if (!matchesSpkiPin(pin, leaf.getPublicKey().getEncoded()))
                    throw new CertificateException("server_spki_pin_mismatch");
            }

            @Override public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        };
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[]{pinnedTrustManager}, new SecureRandom());
        return context.getSocketFactory();
    }
}
