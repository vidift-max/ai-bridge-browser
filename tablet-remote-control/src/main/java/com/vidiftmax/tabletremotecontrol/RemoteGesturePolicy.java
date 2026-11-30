package com.vidiftmax.tabletremotecontrol;

/** Strict coordinate validation shared by the future authenticated command dispatcher. */
public final class RemoteGesturePolicy {
    private RemoteGesturePolicy() {}

    public static boolean validNormalizedPoint(float x, float y) {
        return Float.isFinite(x) && Float.isFinite(y)
                && x >= 0f && x <= 1f && y >= 0f && y <= 1f;
    }

    public static float clampNormalized(float value) {
        if (!Float.isFinite(value)) return Float.NaN;
        return Math.max(0f, Math.min(1f, value));
    }
}
