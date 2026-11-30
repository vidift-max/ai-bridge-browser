package com.vidiftmax.tabletremotecontrol;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/**
 * Explicitly user-enabled gesture executor. It has no relay client and accepts
 * no network input in this milestone. Remote commands remain disabled.
 */
public final class RemoteAccessibilityService extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Window contents are not inspected or collected.
    }

    @Override public void onInterrupt() {
        // No queued or background command loop exists in this build.
    }

    public boolean dispatchApprovedTap(float normalizedX, float normalizedY) {
        if (!Float.isFinite(normalizedX) || !Float.isFinite(normalizedY)
                || normalizedX < 0f || normalizedX > 1f
                || normalizedY < 0f || normalizedY > 1f) return false;
        float x = normalizedized(normalizedX) * getResources().getDisplayMetrics().widthPixels;
        float y = normalizedized(normalizedY) * getResources().getDisplayMetrics().heightPixels;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 80))
                .build();
        return dispatchGesture(gesture, null, null);
    }

    private float normalizedized(float value) { return Math.max(0f, Math.min(1f, value)); }
}
