package com.vidiftmax.tabletremotecontrol;

import org.junit.Test;
import static org.junit.Assert.*;

public class OwnerCredentialConfirmationTest {
    private static final String PAIRING = "pairing_123456789012345";

    @Test public void proofIsBoundToExactPairingAndConsumedOnce() {
        OwnerCredentialConfirmation proof =
                OwnerCredentialConfirmation.issueAfterSuccessfulApproval(PAIRING);
        assertTrue(proof.consumeFor(PAIRING));
        assertFalse(proof.consumeFor(PAIRING));
    }

    @Test public void mismatchedPairingConsumesAndRejectsProof() {
        OwnerCredentialConfirmation proof =
                OwnerCredentialConfirmation.issueAfterSuccessfulApproval(PAIRING);
        assertFalse(proof.consumeFor("another_pairing_identifier_123"));
        assertFalse(proof.consumeFor(PAIRING));
    }

    @Test public void rejectsInvalidPairingAtIssuance() {
        try {
            OwnerCredentialConfirmation.issueAfterSuccessfulApproval("../bad");
            fail("invalid pairing must not receive owner proof");
        } catch (IllegalArgumentException expected) {
            assertEquals("pairing_id_required", expected.getMessage());
        }
    }
}
