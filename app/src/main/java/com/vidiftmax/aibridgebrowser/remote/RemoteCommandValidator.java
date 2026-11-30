package com.vidiftmax.aibridgebrowser.remote;

import java.util.Set;

public final class RemoteCommandValidator {
    public static final long MAX_CLOCK_SKEW_MS = 30_000L;
    public static final long MAX_COMMAND_TTL_MS = 30_000L;

    private RemoteCommandValidator() {}

    public static boolean isFresh(RemoteCommand command, long now) {
        if (command == null || command.commandId == null || command.commandId.trim().isEmpty()
                || command.commandId.length() > 128 || command.sessionId == null
                || command.sessionId.trim().isEmpty() || command.sessionId.length() > 128
                || command.sequence <= 0) return false;
        if (command.issuedAtMillis > now + MAX_CLOCK_SKEW_MS
                || command.expiresAtMillis < now
                || command.expiresAtMillis <= command.issuedAtMillis) return false;
        return command.expiresAtMillis - command.issuedAtMillis <= MAX_COMMAND_TTL_MS;
    }

    public static boolean isNormalizedCoordinate(double value) {
        return value >= 0 && value <= 1 && !Double.isNaN(value) && !Double.isInfinite(value);
    }

    public static boolean validPayload(RemoteCommand command) {
        if (command == null || command.type == null || command.payload == null) return false;
        switch (command.type) {
            case TAP:
                return hasExactly(command, "x", "y")
                        && coord(command, "x") && coord(command, "y");
            case SWIPE:
                return hasExactly(command, "x1", "y1", "x2", "y2", "duration_ms")
                        && coord(command, "x1") && coord(command, "y1")
                        && coord(command, "x2") && coord(command, "y2")
                        && value(command, "duration_ms") >= 50
                        && value(command, "duration_ms") <= 10_000
                        && Math.floor(value(command, "duration_ms")) == value(command, "duration_ms");
            case BACK:
            case HOME:
            case RECENTS:
            case STOP:
                return command.payload.isEmpty();
            default:
                return false;
        }
    }

    private static boolean hasExactly(RemoteCommand command, String... keys) {
        if (command.payload.size() != keys.length) return false;
        for (String key : keys) if (!command.payload.containsKey(key)) return false;
        return true;
    }

    private static boolean coord(RemoteCommand command, String key) {
        return isNormalizedCoordinate(value(command, key));
    }

    private static double value(RemoteCommand command, String key) {
        Double value = command.payload.get(key);
        return value == null ? Double.NaN : value;
    }
}
