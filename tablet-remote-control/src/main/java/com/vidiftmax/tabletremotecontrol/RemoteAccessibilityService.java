package com.vidiftmax.tabletremotecontrol;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * User-enabled interaction executor. Network commands are accepted only by the
 * foreground session poller after local approval and strict envelope checks.
 */
public final class RemoteAccessibilityService extends AccessibilityService {
    private static volatile RemoteAccessibilityService connectedInstance;

    public static RemoteAccessibilityService getConnectedInstance() {
        return connectedInstance;
    }

    /** Cancels any in-flight gesture as soon as the local or remote STOP is processed. */
    public static void cancelPendingGestures() {
        RemoteAccessibilityService service = connectedInstance;
        if (service != null) {
            service.cancelAllGestures();
        }
    }

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        connectedInstance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Window contents are not inspected or collected.
    }

    @Override public void onInterrupt() {
        connectedInstance = null;
    }

    public boolean dispatchApprovedTap(float normalizedX, float normalizedY) {
        if (!RemoteGesturePolicy.validNormalizedPoint(normalizedX, normalizedY)) return false;
        float x = RemoteGesturePolicy.clampNormalized(normalizedX)
                * getResources().getDisplayMetrics().widthPixels;
        float y = RemoteGesturePolicy.clampNormalized(normalizedY)
                * getResources().getDisplayMetrics().heightPixels;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 80))
                .build();
        return dispatchGesture(gesture, null, null);
    }

    public boolean dispatchApprovedSwipe(float x1, float y1, float x2, float y2, int durationMs) {
        if (!RemoteGesturePolicy.validNormalizedPoint(x1, y1)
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

    /** Types only into the currently focused editable node; text is never logged or read back. */
    public boolean dispatchApprovedType(String text) {
        if (text == null || text.length() > 2000) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        AccessibilityNodeInfo focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focused == null || !focused.isEditable()) {
            if (focused != null) focused.recycle();
            root.recycle();
            return false;
        }
        try {
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        } finally {
            focused.recycle();
            root.recycle();
        }
    }

    /** Scrolls the active accessibility view without inspecting its contents. */
    public boolean dispatchApprovedScroll(String direction) {
        if (!"FORWARD".equals(direction) && !"BACKWARD".equals(direction)) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        try {
            int action = "FORWARD".equals(direction)
                    ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
            return root.performAction(action);
        } finally {
            root.recycle();
        }
    }

    public boolean performApprovedGlobalAction(int action) {
        if (action != GLOBAL_ACTION_BACK && action != GLOBAL_ACTION_HOME
                && action != GLOBAL_ACTION_RECENTS) return false;
        return performGlobalAction(action);
    }

    @Override public boolean onUnbind(android.content.Intent intent) {
        if (connectedInstance == this) connectedInstance = null;
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        if (connectedInstance == this) connectedInstance = null;
        super.onDestroy();
    }
}
