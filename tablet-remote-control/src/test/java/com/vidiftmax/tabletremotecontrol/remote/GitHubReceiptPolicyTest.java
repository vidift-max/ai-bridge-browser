package com.vidiftmax.tabletremotecontrol.remote;

import org.junit.Test;
import static org.junit.Assert.*;

public final class GitHubReceiptPolicyTest {
    private static final String PAIRING = "123e4567-e89b-12d3-a456-426614174000";

    @Test public void acceptsDedicatedReceiptTarget() {
        GitHubReceiptPolicy.validateTarget("owner", "tablet-receipts", "main",
                "receipts", "tablet-02");
    }

    @Test public void rejectsTargetOutsideReceiptsRootAndUnsafeDeviceId() {
        assertInvalid(() -> GitHubReceiptPolicy.validateTarget(
                "owner", "repo", "main", "inbox", "tablet-02"));
        assertInvalid(() -> GitHubReceiptPolicy.validateTarget(
                "owner", "repo", "main", "receipts", "../tablet"));
        assertInvalid(() -> GitHubReceiptPolicy.validateTarget(
                "vidift-max", "ai-bridge-browser", "main", "receipts", "tablet-02"));
    }

    @Test public void acceptsOnlyKnownReceiptStatesAndSafeIdentifiers() {
        GitHubReceiptPolicy.validateReceiptFields(PAIRING, 1, "command_0001",
                "SUCCESS", null, 1_800_000_000L);
        GitHubReceiptPolicy.validateReceiptFields(PAIRING, 2, "command_0002",
                "FAILED", "ACCESSIBILITY_UNAVAILABLE", 1_800_000_001L);
        GitHubReceiptPolicy.validateReceiptFields("pairing_device_00002", 3, "command_0003",
                "SUCCESS", null, 1_800_000_002L);
    }

    @Test public void rejectsFreeFormOrSensitiveReceiptFields() {
        assertInvalid(() -> GitHubReceiptPolicy.validateReceiptFields(PAIRING, 1,
                "command_0001", "SUCCESS", "password=secret", 1_800_000_000L));
        assertInvalid(() -> GitHubReceiptPolicy.validateReceiptFields(PAIRING, 1,
                "command_0001", "UNKNOWN", null, 1_800_000_000L));
        assertInvalid(() -> GitHubReceiptPolicy.validateReceiptFields(PAIRING, 0,
                "command_0001", "SUCCESS", null, 1_800_000_000L));
        assertInvalid(() -> GitHubReceiptPolicy.validateReceiptFields(PAIRING, 1,
                "command_0001", "FAILED", null, 1_800_000_000L));
    }

    @Test public void rejectsOversizedReceiptAndNonPngPayload() {
        assertInvalid(() -> GitHubReceiptPolicy.requireReceiptJson(
                new byte[GitHubReceiptPolicy.MAX_RECEIPT_JSON_BYTES + 1]));
        assertInvalid(() -> GitHubReceiptPolicy.requirePng(new byte[] {1,2,3,4,5,6,7,8}));
    }

    @Test public void acceptsPngWithBoundedDimensions() {
        byte[] png = new byte[24];
        byte[] signature = new byte[] {(byte) 0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a};
        System.arraycopy(signature, 0, png, 0, signature.length);
        png[19] = 2; // width = 2
        png[23] = 2; // height = 2
        GitHubReceiptPolicy.requirePng(png);
    }

    @Test public void rejectsOversizedPngDimensions() {
        byte[] png = new byte[24];
        byte[] signature = new byte[] {(byte) 0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a};
        System.arraycopy(signature, 0, png, 0, signature.length);
        png[16] = 0; png[17] = 0; png[18] = 0x05; png[19] = 1; // 1281
        png[23] = 1;
        assertInvalid(() -> GitHubReceiptPolicy.requirePng(png));
    }

    private static void assertInvalid(Runnable action) {
        try {
            action.run();
            fail("Expected invalid receipt input to be rejected");
        } catch (IllegalArgumentException expected) { }
    }
}
