package com.vidiftmax.tabletremotecontrol;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.TextView;

/** User-controlled, draggable floating master switch. It never grants pairing or Android permissions. */
public final class FloatingControlService extends Service {
    private WindowManager windowManager;
    private TextView button;
    private WindowManager.LayoutParams params;
    private float downX, downY;
    private int startX, startY;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable stateRefresh = new Runnable() {
        @Override public void run() {
            if (button != null) refresh();
            uiHandler.postDelayed(this, 400);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        button = new TextView(this);
        button.setTextSize(12);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);
        button.setPadding(18, 12, 18, 12);
        button.setElevation(12f);
        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = 24;
        params.y = 180;
        button.setOnTouchListener((view, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX(); downY = event.getRawY();
                    startX = params.x; startY = params.y;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    params.x = Math.max(0, startX + (int) (downX - event.getRawX()));
                    params.y = Math.max(0, startY + (int) (event.getRawY() - downY));
                    try { windowManager.updateViewLayout(button, params); } catch (Exception ignored) { }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (Math.abs(event.getRawX() - downX) < 12
                            && Math.abs(event.getRawY() - downY) < 12) toggle();
                    return true;
                default: return true;
            }
        });
        refresh();
        try {
            windowManager.addView(button, params);
            uiHandler.postDelayed(stateRefresh, 400);
        } catch (Exception denied) { stopSelf(); }
    }

    private void toggle() {
        boolean enable = !LocalRemoteControlSwitch.isEnabled();
        LocalRemoteControlSwitch.setEnabled(enable);
        if (!enable) {
            // Immediately remove screen capture. The authenticated command channel
            // remains alive so the remote operator can later re-enable gestures.
            stopService(new Intent(this, ScreenCaptureService.class));
            stopService(new Intent(this, ScreenVideoService.class));
        }
        refresh();
    }

    private void refresh() {
        boolean active = LocalRemoteControlSwitch.isEnabled();
        button.setText(active ? "● CONTROLE\nATIVADO" : "○ CONTROLE\nDESATIVADO");
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(active ? Color.rgb(24, 132, 86) : Color.rgb(145, 48, 48));
        bg.setCornerRadius(28f);
        bg.setStroke(2, Color.WHITE);
        button.setBackground(bg);
        button.setContentDescription(active
                ? "Desativar controle remoto" : "Ativar controle remoto");
    }

    @Override public void onDestroy() {
        uiHandler.removeCallbacks(stateRefresh);
        LocalRemoteControlSwitch.setEnabled(false);
        if (button != null && windowManager != null) {
            try { windowManager.removeView(button); } catch (Exception ignored) { }
        }
        stopService(new Intent(this, ScreenCaptureService.class));
        stopService(new Intent(this, ScreenVideoService.class));
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
