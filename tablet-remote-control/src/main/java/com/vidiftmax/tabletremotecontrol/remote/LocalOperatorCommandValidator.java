package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/** Transport-independent validation for an explicitly paired local companion. */
public final class LocalOperatorCommandValidator {
    private static final Pattern UUID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}");
    private static final long MAX_LIFETIME_SECONDS = 10L;
    private static final long CLOCK_SKEW_SECONDS = 5L;
    private LocalOperatorCommandValidator() { }

    public static boolean valid(JSONObject envelope, String suppliedToken,
            String expectedToken, long nowEpochSeconds, long lastAcceptedSequence) {
        if (envelope == null || !strongToken(suppliedToken) || !strongToken(expectedToken)
                || nowEpochSeconds <= 0 || lastAcceptedSequence < 0
                || lastAcceptedSequence == Long.MAX_VALUE
                || nowEpochSeconds > Long.MAX_VALUE - MAX_LIFETIME_SECONDS) return false;
        if (!MessageDigest.isEqual(suppliedToken.getBytes(StandardCharsets.UTF_8),
                expectedToken.getBytes(StandardCharsets.UTF_8))) return false;
        if (!exactKeys(envelope, "commandId", "sessionId", "sequence",
                "issuedAt", "expiresAt", "type", "payload")) return false;

        String commandId = envelope.optString("commandId", "");
        String sessionId = envelope.optString("sessionId", "");
        String type = envelope.optString("type", "");
        long sequence = exactLong(envelope, "sequence");
        long issuedAt = exactLong(envelope, "issuedAt");
        long expiresAt = exactLong(envelope, "expiresAt");
        JSONObject payload = envelope.optJSONObject("payload");
        if (!UUID.matcher(commandId).matches() || !UUID.matcher(sessionId).matches()
                || sequence != lastAcceptedSequence + 1
                || issuedAt <= 0 || issuedAt > nowEpochSeconds + CLOCK_SKEW_SECONDS
                || expiresAt <= nowEpochSeconds || expiresAt <= issuedAt
                || expiresAt - issuedAt > MAX_LIFETIME_SECONDS
                || expiresAt > nowEpochSeconds + MAX_LIFETIME_SECONDS
                || !RemoteCommandEnvelopeValidator.valid(type, payload)) return false;

        // STOP and master-switch lifecycle remain owner/local-only actions.
        return !"STOP".equals(type) && !"ENABLE_CONTROL".equals(type)
                && !"DISABLE_CONTROL".equals(type);
    }

    private static boolean strongToken(String value) {
        return value != null && value.length() >= 32 && value.matches("[A-Za-z0-9_-]+");
    }

    private static long exactLong(JSONObject object, String key) {
        Object value = object.opt(key);
        // org.json parses integral JSON numbers as Integer or Long. Reject Double,
        // including values such as 1.0, to avoid precision loss in security counters.
        if (!(value instanceof Integer) && !(value instanceof Long)) return Long.MIN_VALUE;
        return ((Number) value).longValue();
    }

    private static boolean exactKeys(JSONObject object, String... keys) {
        if (object.length() != keys.length) return false;
        for (String key : keys) if (!object.has(key)) return false;
        return true;
    }
}
