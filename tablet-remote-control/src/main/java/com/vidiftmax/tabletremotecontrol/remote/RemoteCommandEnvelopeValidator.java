package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

import java.util.regex.Pattern;

/** Fail-closed validation matching the GitHub inbox command envelope. */
public final class RemoteCommandEnvelopeValidator {
    private static final Pattern UUID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}");
    private static final int MAX_TYPE_TEXT_LENGTH = 2000;
    public static final int MAX_SWIPE_DURATION_MS = 2000;

    private RemoteCommandEnvelopeValidator() {}

    public static boolean validEnvelope(JSONObject command) {
        if (command == null || !exactKeys(command, "commandId", "type", "sequence",
                "issuedAt", "expiresAt", "expired", "payload")) return false;
        Object id = command.opt("commandId");
        Object type = command.opt("type");
        Object sequence = command.opt("sequence");
        Object issuedAt = command.opt("issuedAt");
        Object expiresAt = command.opt("expiresAt");
        Object expired = command.opt("expired");
        Object payload = command.opt("payload");
        if (!(id instanceof String) || !UUID.matcher((String) id).matches()
                || !(type instanceof String)
                || !positiveInteger(sequence)
                || !nonNegativeInteger(issuedAt)
                || !positiveInteger(expiresAt)
                || !(expired instanceof Boolean) || (Boolean) expired
                || !(payload instanceof JSONObject)) return false;
        long issued = ((Number) issuedAt).longValue();
        long expiry = ((Number) expiresAt).longValue();
        return expiry > issued && expiry - issued <= 30
                && valid((String) type, (JSONObject) payload);
    }

    public static boolean valid(String type, JSONObject payload) {
        if (type == null || payload == null) return false;
        if ("GET_DEVICE_STATUS".equals(type)) return payload.length() == 0;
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
                    && ((Number) duration).intValue() <= MAX_SWIPE_DURATION_MS;
        }
        if ("TYPE".equals(type)) {
            Object text = payload.opt("text");
            return exactKeys(payload, "text")
                    && text instanceof String
                    && !((String) text).isEmpty()
                    && ((String) text).length() <= MAX_TYPE_TEXT_LENGTH;
        }
        if ("SCROLL".equals(type)) {
            String direction = payload.optString("direction", "");
            return exactKeys(payload, "direction")
                    && ("FORWARD".equals(direction) || "BACKWARD".equals(direction));
        }
        return ("BACK".equals(type) || "HOME".equals(type)
                || "RECENTS".equals(type) || "STOP".equals(type))
                && payload.length() == 0;
    }

    private static boolean positiveInteger(Object value) {
        return (value instanceof Integer || value instanceof Long)
                && ((Number) value).longValue() > 0;
    }

    private static boolean nonNegativeInteger(Object value) {
        return (value instanceof Integer || value instanceof Long)
                && ((Number) value).longValue() >= 0;
    }

    private static boolean coordinate(Object value) {
        if (!(value instanceof Number)) return false;
        double number = ((Number) value).doubleValue();
        return Double.isFinite(number) && number >= 0d && number <= 1d;
    }

    private static boolean exactKeys(JSONObject object, String... keys) {
        if (object == null || object.length() != keys.length) return false;
        for (String key : keys) if (!object.has(key)) return false;
        return true;
    }
}
