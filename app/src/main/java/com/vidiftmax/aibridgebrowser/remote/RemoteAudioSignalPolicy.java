package com.vidiftmax.aibridgebrowser.remote;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.HashSet;
import java.util.Set;

/** Strict client-side allow-list for WebRTC signaling metadata; never accepts media frames. */
public final class RemoteAudioSignalPolicy {
    private static final int MAX_SDP_CHARS = 12_000;
    private static final int MAX_CANDIDATE_CHARS = 2_048;

    private RemoteAudioSignalPolicy() { }

    public static boolean isValid(String type, JSONObject payload) {
        if (type == null || payload == null) return false;
        Set<String> keys = keys(payload);
        try {
            if ("AUDIO_OFFER".equals(type) || "AUDIO_ANSWER".equals(type)) {
                if (!keys.equals(setOf("sdp"))) return false;
                String sdp = payload.getString("sdp");
                return isAudioOnlySdp(sdp);
            }
            if ("AUDIO_ICE_CANDIDATE".equals(type)) {
                Set<String> required = setOf("candidate", "sdpMid", "sdpMLineIndex");
                Set<String> optional = setOf("candidate", "sdpMid", "sdpMLineIndex", "usernameFragment");
                if (!keys.equals(required) && !keys.equals(optional)) return false;
                Object candidateValue = payload.get("candidate");
                if (!(candidateValue instanceof String)) return false;
                String candidate = (String) candidateValue;
                if (candidate.isEmpty() || candidate.length() > MAX_CANDIDATE_CHARS
                        || !candidate.startsWith("candidate:") || hasForbiddenControl(candidate)) return false;
                Object mid = payload.get("sdpMid");
                if (mid != JSONObject.NULL && (!(mid instanceof String) || ((String) mid).length() > 64)) return false;
                Object lineValue = payload.get("sdpMLineIndex");
                if (!(lineValue instanceof Number)) return false;
                double lineNumber = ((Number) lineValue).doubleValue();
                if (lineNumber != Math.rint(lineNumber) || lineNumber < 0 || lineNumber > 32) return false;
                if (keys.contains("usernameFragment")) {
                    Object fragment = payload.get("usernameFragment");
                    if (!(fragment instanceof String) || ((String) fragment).length() > 256) return false;
                }
                return true;
            }
            return "AUDIO_HANGUP".equals(type) && keys.isEmpty();
        } catch (JSONException invalid) {
            return false;
        }
    }

    /** Enforces the media boundary: exactly an audio SDP section, never video/data. */
    public static boolean isAudioOnlySdp(String sdp) {
        if (sdp == null || sdp.isEmpty() || sdp.length() > MAX_SDP_CHARS
                || !sdp.startsWith("v=0") || hasForbiddenControl(sdp)) return false;
        int mediaSections = 0;
        boolean hasAudio = false;
        for (String line : sdp.split("\\r?\\n")) {
            if (!line.startsWith("m=")) continue;
            mediaSections++;
            if (line.startsWith("m=audio ")) hasAudio = true;
            else return false;
        }
        return hasAudio && mediaSections == 1;
    }

    /** A microphone permission prompt is eligible only for a named, active, locally approved pairing. */
    public static boolean isMicrophonePermissionEligible(String pairingId, boolean sessionActive) {
        return pairingId != null && !pairingId.trim().isEmpty() && sessionActive;
    }

    /** The operator may request microphone access only while the relay confirms a live lease. */
    public static boolean isServerApprovalActive(String state, long expiresAtMillis, long nowMillis) {
        return "ACTIVE".equals(state) && expiresAtMillis > nowMillis;
    }

    /** Bind the server approval response to the exact pairing requested by this device. */
    public static boolean isServerApprovalActive(String responsePairingId, String expectedPairingId,
                                                 String state, long expiresAtMillis, long nowMillis) {
        return responsePairingId != null && responsePairingId.equals(expectedPairingId)
                && isServerApprovalActive(state, expiresAtMillis, nowMillis);
    }

    /** Rejects a successful HTTP poll unless its body is bound to this pairing and cursor. */
    public static boolean isValidSignalPollResponse(String responsePairingId, String expectedPairingId,
                                                    boolean hasSignalsArray, long nextSenderSequence) {
        return responsePairingId != null && responsePairingId.equals(expectedPairingId)
                && hasSignalsArray && nextSenderSequence > 0L;
    }

    /** A lost relay heartbeat must fail closed so peer-to-peer media cannot outlive control. */
    public static boolean isSignalHeartbeatExpired(long lastSuccessMillis, long nowMillis,
                                                   long timeoutMillis) {
        if (lastSuccessMillis <= 0L || nowMillis < lastSuccessMillis || timeoutMillis <= 0L) {
            return false;
        }
        return nowMillis - lastSuccessMillis >= timeoutMillis;
    }

    /** Terminal HTTP responses mean the authenticated pairing cannot carry media anymore. */
    public static boolean isTerminalSessionStatus(int status) {
        return status == 401 || status == 403 || status == 404 || status == 410;
    }

    /** Retry the current signal at the server's expected sequence when it is at most one
     * step ahead; a larger gap is ambiguous and must not be replayed automatically.
     */
    public static int resolveSequenceConflict(long attemptedSequence, long serverNextSequence) {
        if (attemptedSequence <= 0 || serverNextSequence <= 0) return 0;
        return serverNextSequence <= attemptedSequence + 1L ? 1 : 0;
    }

    private static Set<String> keys(JSONObject object) {
        Set<String> result = new HashSet<>();
        Iterator<String> iterator = object.keys();
        while (iterator.hasNext()) result.add(iterator.next());
        return result;
    }

    private static Set<String> setOf(String... values) {
        Set<String> result = new HashSet<>();
        for (String value : values) result.add(value);
        return result;
    }

    private static boolean hasForbiddenControl(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if ((ch >= 0x00 && ch <= 0x08) || ch == 0x0B || ch == 0x0C
                    || (ch >= 0x0E && ch <= 0x1F)) return true;
        }
        return false;
    }
}
