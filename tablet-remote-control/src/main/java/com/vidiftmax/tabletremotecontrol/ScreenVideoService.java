package com.vidiftmax.tabletremotecontrol;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import com.vidiftmax.tabletremotecontrol.remote.AndroidKeystoreRelayCredentials;
import com.vidiftmax.tabletremotecontrol.remote.RemoteSessionGuardRegistry;
import com.vidiftmax.tabletremotecontrol.remote.ScreenWebRtcSender;

/** Foreground service that owns the consented WebRTC screen stream lifecycle. */
public final class ScreenVideoService extends Service {
    public static final String EXTRA_CONSENT = "screen_video_consent";
    public static final String EXTRA_RELAY_URL = "screen_video_relay_url";
    public static final String EXTRA_PAIRING_ID = "screen_video_pairing_id";
    public static final String EXTRA_EXPIRES_AT = "screen_video_expires_at";
    public static final String EXTRA_EXPIRES_IN = "screen_video_expires_in";
    private static final String CHANNEL_ID = "tablet_remote_screen_video";
    private static final int NOTIFICATION_ID = 7201;

    private ScreenWebRtcSender sender;
    private NotificationManager notifications;
    private static volatile ScreenVideoService activeInstance;
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    public static void stopActiveTransmission() {
        ScreenVideoService service = activeInstance;
        if (service != null) {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                service.stopTransmissionLocally();
            } else {
                service.mainHandler.post(service::stopTransmissionLocally);
            }
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        activeInstance = this;
    }

    private void stopTransmissionLocally() {
        if (sender != null) {
            sender.stop();
            sender = null;
        }
        stopSelf();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Intent consent = intent.getParcelableExtra(EXTRA_CONSENT);
        String relayUrl = intent.getStringExtra(EXTRA_RELAY_URL);
        String pairingId = intent.getStringExtra(EXTRA_PAIRING_ID);
        long expiresAt = intent.getLongExtra(EXTRA_EXPIRES_AT, 0);
        long expiresIn = intent.getLongExtra(EXTRA_EXPIRES_IN, 0);
        if (consent == null || relayUrl == null || pairingId == null
                || expiresAt <= 0 || expiresIn <= 0) {
            stopSelf();
            return START_NOT_STICKY;
        }

        createChannel();
        Notification notification = buildNotification("Aguardando inicialização segura do vídeo");
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }

        try {
            sender = new ScreenWebRtcSender(this, relayUrl,
                    new AndroidKeystoreRelayCredentials(this), pairingId,
                    RemoteSessionGuardRegistry.shared(), new ScreenWebRtcSender.Listener() {
                @Override public void onState(String state) {
                    updateNotification("Vídeo de tela: " + state);
                }
                @Override public void onError(String safeMessage) {
                    updateNotification("Transmissão encerrada: " + safeMessage);
                    stopSelf();
                }
            });
            sender.start(consent, expiresAt, expiresIn);
        } catch (Exception failure) {
            updateNotification("Transmissão bloqueada. Verifique a sessão e a autorização do Android.");
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        if (sender != null) {
            sender.stop();
            sender = null;
        }
        if (activeInstance == this) activeInstance = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        if (sender != null) sender.stop();
        stopSelf();
        super.onTaskRemoved(rootIntent);
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void createChannel() {
        notifications = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Transmissão de tela", NotificationManager.IMPORTANCE_LOW);
            notifications.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String message) {
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Tablet Remote Control")
                .setContentText(message)
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String message) {
        if (notifications != null) notifications.notify(NOTIFICATION_ID, buildNotification(message));
    }
}
