package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

/** Strict client-side policy for the dedicated screen signaling channel. */
public final class ScreenSignalPolicy {
    private ScreenSignalPolicy() {}

    public static boolean valid(String type, JSONObject payload) {
        if (type == null || payload == null) return false;
        if ("SCREEN_OFFER".equals(type) || "SCREEN_ANSWER".equals(type)) {
            if (payload.length() != 1 || !payload.has("sdp")) return false;
            Object value = payload.opt("sdp");
            if (!(value instanceof String)) return false;
            String sdp = (String) value;
            if (sdp.isEmpty() || sdp.length() > 12000 || !sdp.startsWith("v=0")
                    || hasForbiddenControl(sdp)) return false;
            int mediaSections = 0;
            boolean video = false;
            for (String line : sdp.split("\\r?\\n")) {
                if (!line.startsWith("m=")) continue;
                mediaSections++;
                if (line.startsWith("m=video ")) video = true;
                else return false;
            }
            return video && mediaSections == 1;
        }
        if ("SCREEN_ICE_CANDIDATE".equals(type)) {
            Object candidate = payload.opt("candidate");
            Object mid = payload.opt("sdpMid");
            Object index = payload.opt("sdpMLineIndex");
            if (!(candidate instanceof String) || ((String) candidate).isEmpty()
                    || ((String) candidate).length() > 2048
                    || !((String) candidate).startsWith("candidate:")
                    || hasCandidateControl((String) candidate)
                    || !(mid == JSONObject.NULL || "video".equals(mid) || "0".equals(mid))
                    || !(index instanceof Number) || ((Number) index).intValue() != 0
                    || ((Number) index).doubleValue() != 0d) return false;
            if (payload.has("usernameFragment")) {
                Object ufrag = payload.opt("usernameFragment");
                if (!(ufrag instanceof String) || ((String) ufrag).length() > 256) return false;
            }
            return exactKeys(payload, "candidate", "sdpMid", "sdpMLineIndex")
                    || exactKeys(payload, "candidate", "sdpMid", "sdpMLineIndex", "usernameFragment");
        }
        return "SCREEN_STOP".equals(type) && payload.length() == 0;
    }

    private static boolean exactKeys(JSONObject value, String... keys) {
        if (value.length() != keys.length) return false;
        for (String key : keys) if (!value.has(key)) return false;
        return true;
    }

    private static boolean hasCandidateControl(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch <= 0x1f || ch == 0x7f) return true;
        }
        return false;
    }

    private static boolean hasForbiddenControl(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 0 && c <= 8) || c == 11 || c == 12 || (c >= 14 && c <= 31)) return true;
        }
        return false;
    }
}
