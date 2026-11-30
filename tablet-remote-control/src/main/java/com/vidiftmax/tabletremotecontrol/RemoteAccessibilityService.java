package com.vidiftmax.tabletremotecontrol;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/**
 * User-enabled gesture executor. Network commands are accepted only by the
 * foreground session poller after local approval and strict envelope checks.
 */
public final class RemoteAccessibilityService extends AccessibilityService {
    private static volatile RemoteAccessibilityService connectedInstance;

    public static RemoteAccessibilityService getConnectedInstance() {
        return connectedInstance;
    }

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        connectedInstance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Window contents are not inspected or collected.
    }

    @Override public void onInterrupt() {
        // Accessibility interruption is a hard local fail-closed boundary.
        failClosed();
    }

    public void setRemoteControlEnabled(boolean enabled) {
        LocalRemoteControlSwitch.setEnabled(enabled);
        if (!enabled) {
            stopService(new android.content.Intent(this, ScreenCaptureService.class));
            stopService(new android.content.Intent(this, ScreenVideoService.class));
        }
    }

    public boolean dispatchApprovedTap(float normalizedX, float normalizedY) {
        if (!LocalRemoteControlSwitch.isEnabled()
                || !RemoteGesturePolicy.validNormalizedPoint(normalizedX, normalizedY)) return false;
        float x = RemoteGesturePolicy.clampNormalized(normalizedX) * getResources().getDisplayMetrics().widthPixels;
        float y = RemoteGesturePolicy.clampNormalized(normalizedY) * getResources().getDisplayMetrics().heightPixels;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 80))
                .build();
        return dispatchGesture(gesture, null, null);
    }

    public boolean dispatchApprovedSwipe(float x1, float y1, float x2, float y2, int durationMs) {
        if (!LocalRemoteControlSwitch.isEnabled()
                || !RemoteGesturePolicy.validNormalizedPoint(x1, y1)
                || !RemoteGesturePolicy.validNormalizedPoint(x2, y2)
                || durationMs < 50 || durationMs > 10000) return false;
        float width = getResources().getDisplayMetrics().widthPixels;
        float height = getResources().getDisplayMetrics().heightPixels;
        Path path = new Path();
        path.moveTo(RemoteGesturePolicy.clampNormalized(x1) * width,
                RemoteGesturePolicy.clampNormalized(y1) * height);
        path.lineTo(RemoteGesturePolicy.clampNormalized(x2) * width,
                RemoteGesturePolicy.clampNormalized(y2) * height);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, durationMs))
                .build();
        return dispatchGesture(gesture, null, null);
    }

    public boolean performApprovedGlobalAction(int action) {
        if (!LocalRemoteControlSwitch.isEnabled()
                || (action != GLOBAL_ACTION_BACK && action != GLOBAL_ACTION_HOME
                && action != GLOBAL_ACTION_RECENTS)) return false;
        return performGlobalAction(action);
    }

    private void failClosed() {
        LocalRemoteControlSwitch.setEnabled(false);
        stopService(new android.content.Intent(this, ScreenCaptureService.class));
        stopService(new android.content.Intent(this, ScreenVideoService.class));
        if (connectedInstance == this) connectedInstance = null;
    }

    @Override public boolean onUnbind(android.content.Intent intent) {
        failClosed();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        failClosed();
        super.onDestroy();
    }
}
