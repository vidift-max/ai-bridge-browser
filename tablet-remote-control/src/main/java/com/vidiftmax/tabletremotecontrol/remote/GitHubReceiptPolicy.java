package com.vidiftmax.tabletremotecontrol.remote;

import java.util.UUID;

/** Pure validation policy for the tablet-to-GPT receipt repository. */
public final class GitHubReceiptPolicy {
    public static final int MAX_RECEIPT_JSON_BYTES = 64 * 1024;
    public static final int MAX_PNG_BYTES = 512 * 1024;

    private GitHubReceiptPolicy() { }

    public static void validateTarget(String owner, String repository, String branch,
                                      String rootPath, String deviceId) {
        GitHubCommandInboxConfig.validateTarget(owner, repository, branch, rootPath);
        if (!"receipts".equals(rootPath) && !rootPath.startsWith("receipts/")) {
            throw new IllegalArgumentException("receipt root must be under receipts/");
        }
        if (deviceId == null || !deviceId.matches("[A-Za-z0-9_-]{8,64}")) {
            throw new IllegalArgumentException("receipt device id invalid");
        }
    }

    public static void validateReceiptFields(String pairingId, long sequence, String commandId,
                                             String result, String errorCode, long createdAtEpochSeconds) {
        requireReceiptId(pairingId);
        if (sequence <= 0 || createdAtEpochSeconds <= 0) {
            throw new IllegalArgumentException("receipt sequence or timestamp invalid");
        }
        if (commandId == null || !commandId.matches("[A-Za-z0-9_-]{8,64}")) {
            throw new IllegalArgumentException("receipt command id invalid");
        }
        if (!("SUCCESS".equals(result) || "REJECTED".equals(result)
                || "FAILED".equals(result) || "STOPPED".equals(result))) {
            throw new IllegalArgumentException("receipt result invalid");
        }
        if (errorCode != null && !errorCode.matches("[A-Z0-9_]{1,48}")) {
            throw new IllegalArgumentException("receipt error code invalid");
        }
        if ("SUCCESS".equals(result) && errorCode != null) {
            throw new IllegalArgumentException("successful receipt cannot contain error code");
        }
        if (!"SUCCESS".equals(result) && errorCode == null) {
            throw new IllegalArgumentException("failed receipt requires a safe error code");
        }
    }

    public static void requireReceiptJson(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_RECEIPT_JSON_BYTES) {
            throw new IllegalArgumentException("receipt JSON size invalid");
        }
    }

    public static void requirePng(byte[] bytes) {
        if (bytes == null || bytes.length < 8 || bytes.length > MAX_PNG_BYTES) {
            throw new IllegalArgumentException("PNG size invalid");
        }
        byte[] signature = new byte[] {
                (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
        };
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != signature[i]) throw new IllegalArgumentException("PNG signature invalid");
        }
    }

    public static String requireReceiptId(String receiptId) {
        if (receiptId == null) throw new IllegalArgumentException("receipt id required");
        try {
            UUID parsed = UUID.fromString(receiptId);
            if (!parsed.toString().equalsIgnoreCase(receiptId)) {
                throw new IllegalArgumentException("receipt id invalid");
            }
            return parsed.toString();
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("receipt id invalid");
        }
    }

    public static boolean isValidBearerToken(String token) {
        return GitHubInboxCredentialPolicy.isValid(token);
    }
}
