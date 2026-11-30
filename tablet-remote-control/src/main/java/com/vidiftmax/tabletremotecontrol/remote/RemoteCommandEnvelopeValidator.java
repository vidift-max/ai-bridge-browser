package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

/** Fail-closed validation matching relay protocol v1 command payload shapes. */
public final class RemoteCommandEnvelopeValidator {
    private RemoteCommandEnvelopeValidator() {}

    public static boolean valid(String type, JSONObject payload) {
        if (type == null || payload == null) return false;
        if ("TAP".equals(type)) {
            return exactKeys(payload, "x", "y")
                    && coordinate(payload.opt("x")) && coordinate(payload.opt("y"));
        }
        if ("SWIPE".equals(type)) {
            Object duration = payload.opt("duration_ms");
            return exactKeys(payload, "duration_ms", "x1", "x2", "y1", "y2")
                    && coordinate(payload.opt("x1")) && coordinate(payload.opt("y1"))
                    && coordinate(payload.opt("x2")) && coordinate(payload.opt("y2"))
                    && duration instanceof Number
                    && ((Number) duration).doubleValue() == ((Number) duration).intValue()
                    && ((Number) duration).intValue() >= 50
                    && ((Number) duration).intValue() <= 10000;
        }
        return ("BACK".equals(type) || "HOME".equals(type)
                || "RECENTS".equals(type) || "STOP".equals(type)
                || "ENABLE_CONTROL".equals(type) || "DISABLE_CONTROL".equals(type))
                && payload.length() == 0;
    }

    private static boolean coordinate(Object value) {
        if (!(value instanceof Number)) return false;
        double number = ((Number) value).doubleValue();
        return Double.isFinite(number) && number >= 0d && number <= 1d;
    }

    private static boolean exactKeys(JSONObject object, String... keys) {
        if (object.length() != keys.length) return false;
        for (String key : keys) if (!object.has(key)) return false;
        return true;
    }
}
