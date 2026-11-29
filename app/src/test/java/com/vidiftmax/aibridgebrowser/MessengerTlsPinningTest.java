package com.vidiftmax.aibridgebrowser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import org.junit.Test;

public class MessengerTlsPinningTest {
    @Test public void acceptsCanonicalSha256SpkiPin() {
        String encoded = Base64.getEncoder().encodeToString(new byte[32]);
        String pin = "sha256/" + encoded;
        assertEquals(pin, MessengerTlsPinning.normalizeSpkiPin(pin));
    }

    @Test public void emptyPinKeepsPlatformTrustAsDefault() {
        assertEquals("", MessengerTlsPinning.normalizeSpkiPin(""));
        assertEquals("", MessengerTlsPinning.normalizeSpkiPin(null));
    }

    @Test public void rejectsMalformedOrNonSha256Pins() {
        assertThrows(IllegalArgumentException.class,
                () -> MessengerTlsPinning.normalizeSpkiPin("sha256/not-base64"));
        assertThrows(IllegalArgumentException.class,
                () -> MessengerTlsPinning.normalizeSpkiPin("sha1/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="));
        assertThrows(IllegalArgumentException.class,
                () -> MessengerTlsPinning.normalizeSpkiPin("sha256/" + Base64.getEncoder().encodeToString(new byte[31])));
    }

    @Test public void matchesOnlyExactSubjectPublicKeyInfoDigest() throws Exception {
        byte[] spki = "test public key encoding".getBytes(StandardCharsets.UTF_8);
        String digest = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(spki));
        String pin = "sha256/" + digest;
        assertTrue(MessengerTlsPinning.matchesSpkiPin(pin, spki));
        assertFalse(MessengerTlsPinning.matchesSpkiPin(pin,
                "different public key".getBytes(StandardCharsets.UTF_8)));
    }

    @Test public void malformedPinCannotBeUsedToCreateSocketFactory() {
        assertThrows(IllegalArgumentException.class,
                () -> MessengerTlsPinning.createSocketFactory("not-a-pin"));
    }

    @Test public void validPinCreatesDedicatedTlsSocketFactory() throws Exception {
        String pin = "sha256/" + Base64.getEncoder().encodeToString(new byte[32]);
        org.junit.Assert.assertNotNull(MessengerTlsPinning.createSocketFactory(pin));
    }
}
