package com.vidiftmax.aibridgebrowser.remote;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

public final class RemoteAccessibilityService extends AccessibilityService {
    private static final RemoteSessionManager SESSION = new RemoteSessionManager();

    public static RemoteSessionManager sessionManager() {
        return SESSION;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // No screen content is read or transmitted by this service.
    }

    @Override
    public void onInterrupt() {
        SESSION.stop();
    }

    @Override
    public void onDestroy() {
        SESSION.stop();
        super.onDestroy();
    }

    public boolean execute(RemoteCommand command, int screenWidth, int screenHeight, long now) {
        if (screenWidth <= 0 || screenHeight <= 0 || !SESSION.accept(command, now)) return false;

        switch (command.type) {
            case STOP:
                return true;
            case BACK:
                return performGlobalAction(GLOBAL_ACTION_BACK);
            case HOME:
                return performGlobalAction(GLOBAL_ACTION_HOME);
            case RECENTS:
                return performGlobalAction(GLOBAL_ACTION_RECENTS);
            case TAP:
                return gesture(command, screenWidth, screenHeight, 80);
            case SWIPE:
                return gesture(command, screenWidth, screenHeight,
                        Math.round(command.payload.get("duration_ms")));
            default:
                return false;
        }
    }

    private boolean gesture(RemoteCommand command, int width, int height, long duration) {
        Path path = new Path();
        double x1 = command.type == RemoteCommand.Type.TAP
                ? command.payload.get("x") : command.payload.get("x1");
        double y1 = command.type == RemoteCommand.Type.TAP
                ? command.payload.get("y") : command.payload.get("y1");
        path.moveTo((float) (x1 * width), (float) (y1 * height));
        if (command.type == RemoteCommand.Type.SWIPE) {
            path.lineTo((float) (command.payload.get("x2") * width),
                    (float) (command.payload.get("y2") * height));
        }
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, duration))
                .build();
        return dispatchGesture(gesture, null, null);
    }
}
