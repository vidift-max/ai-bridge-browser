package com.vidiftmax.tabletremotecontrol;

/**
 * One-use in-process capability proving the owner completed the Android
 * device-credential challenge for one exact pairing after choosing APPROVE.
 *
 * The constructor and issuer are package-private. Do not issue this for
 * credential provisioning, target configuration, or any unrelated keyguard
 * challenge. The proof expires after one minute and is consumed exactly once.
 */
public final class OwnerCredentialConfirmation {
    private static final long VALIDITY_NANOS = 60_000_000_000L;

    private final String pairingId;
    private final long issuedAtNanos;
    private boolean consumed;

    OwnerCredentialConfirmation(String pairingId) {
        if (pairingId == null || !pairingId.matches("[A-Za-z0-9_-]{16,128}")) {
            throw new IllegalArgumentException("pairing_id_required");
        }
        this.pairingId = pairingId;
        this.issuedAtNanos = System.nanoTime();
    }

    /** Issue only in the owner approval callback after RESULT_OK for this pairing. */
    static OwnerCredentialConfirmation issueAfterSuccessfulApproval(String pairingId) {
        return new OwnerCredentialConfirmation(pairingId);
    }

    /** Public only so the remote package can consume the unforgeable capability. */
    public synchronized boolean consumeFor(String expectedPairingId) {
        if (consumed) return false;
        consumed = true;
        long age = System.nanoTime() - issuedAtNanos;
        return pairingId.equals(expectedPairingId)
                && age >= 0
                && age <= VALIDITY_NANOS;
    }
}
