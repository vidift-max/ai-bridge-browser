package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

/** Strict client-side allowlist for audio-only WebRTC signaling metadata. */
public final class AudioSignalPolicy {
    private static final int MAX_SDP_LENGTH = 12_000;
    private static final int MAX_CANDIDATE_LENGTH = 2_048;

    private AudioSignalPolicy() { }

    public static boolean valid(String type, JSONObject payload) {
        if (payload == null) return false;
        if ("AUDIO_OFFER".equals(type) || "AUDIO_ANSWER".equals(type)) {
            if (payload.length() != 1 || !payload.has("sdp")) return false;
            String sdp = payload.optString("sdp", "");
            if (sdp.isEmpty() || sdp.length() > MAX_SDP_LENGTH || !sdp.startsWith("v=0")
                    || hasControlCharacters(sdp)) return false;
            int mediaSections = 0;
            boolean audio = false;
            for (String line : sdp.split("\\r?\\n")) {
                if (!line.startsWith("m=")) continue;
                mediaSections++;
                if (line.startsWith("m=audio ")) audio = true;
                else return false;
            }
            return mediaSections == 1 && audio;
        }
        if ("AUDIO_ICE_CANDIDATE".equals(type)) {
            boolean baseFields = payload.has("candidate") && payload.has("sdpMid")
                    && payload.has("sdpMLineIndex");
            boolean baseKeys = payload.length() == 3 && baseFields;
            boolean extendedKeys = payload.length() == 4 && baseFields && payload.has("usernameFragment");
            if (!baseKeys && !extendedKeys) return false;
            String candidate = payload.optString("candidate", "");
            Object mid = payload.opt("sdpMid");
            Object line = payload.opt("sdpMLineIndex");
            if (candidate.isEmpty() || candidate.length() > MAX_CANDIDATE_LENGTH
                    || !candidate.startsWith("candidate:") || hasCandidateControlCharacters(candidate)
                    || !(mid == JSONObject.NULL || "audio".equals(mid) || "0".equals(mid))
                    || !(line instanceof Number) || !Double.isFinite(((Number) line).doubleValue())
                    || ((Number) line).doubleValue() != 0d) return false;
            if (extendedKeys) {
                Object usernameFragment = payload.opt("usernameFragment");
                return usernameFragment instanceof String && ((String) usernameFragment).length() <= 256;
            }
            return true;
        }
        return "AUDIO_HANGUP".equals(type) && payload.length() == 0;
    }

    private static boolean hasCandidateControlCharacters(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch <= 0x1f || ch == 0x7f) return true;
        }
        return false;
    }

    private static boolean hasControlCharacters(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 0 && c <= 8) || c == 11 || c == 12 || (c >= 14 && c <= 31)) return true;
        }
        return false;
    }
}