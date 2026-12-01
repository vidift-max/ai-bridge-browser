package com.vidiftmax.tabletremotecontrol;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

import com.vidiftmax.tabletremotecontrol.remote.GitHubReceiptPublisher;
import com.vidiftmax.tabletremotecontrol.remote.GitHubReceiptPublisherFactory;
import com.vidiftmax.tabletremotecontrol.remote.GitHubReceiptPolicy;
import com.vidiftmax.tabletremotecontrol.remote.OwnerApprovedScreenCapture;

/**
 * Consent-gated local screen capture. Optional one-shot upload is available
 * only when explicitly requested by the owner and configured for a private
 * receipt repository. Frames are never persisted locally.
 */
public final class ScreenCaptureService extends Service {
    public static final String EXTRA_RESULT_CODE = "capture_result_code";
    public static final String EXTRA_RESULT_DATA = "capture_result_data";
    public static final String EXTRA_UPLOAD_ONE_FRAME = "upload_one_frame";
    private static final String CHANNEL_ID = "tablet_remote_screen_capture";
    private static final int NOTIFICATION_ID = 7102;

    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private final AtomicBoolean stopping = new AtomicBoolean(false);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean frameHandled = new AtomicBoolean(false);
    private boolean uploadOneFrame;
    private OwnerApprovedScreenCapture captureConsent;
    private GitHubReceiptPublisher receiptPublisher;
    private static volatile ScreenCaptureService activeInstance;

    /** Stops the active MediaProjection capture without requiring network access. */
    public static void stopActiveCapture() {
        ScreenCaptureService service = activeInstance;
        if (service != null) {
            if (Looper.myLooper() == Looper.getMainLooper()) service.stopCapture();
            else service.mainHandler.post(service::stopCapture);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        activeInstance = this;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || !intent.hasExtra(EXTRA_RESULT_DATA)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Intent consent = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        if (consent == null || resultCode != android.app.Activity.RESULT_OK) {
            stopSelf();
            return START_NOT_STICKY;
        }
        uploadOneFrame = intent.getBooleanExtra(EXTRA_UPLOAD_ONE_FRAME, false);
        if (uploadOneFrame) {
            try {
                captureConsent = OwnerApprovedScreenCapture.fromMediaProjectionConsent(resultCode, consent);
                receiptPublisher = GitHubReceiptPublisherFactory.create(this);
            } catch (Exception unavailable) {
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        createChannel();
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Tablet Remote Control")
                .setContentText("Captura de tela autorizada está ativa neste dispositivo")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        startCapture(resultCode, consent);
        return START_NOT_STICKY;
    }

    private void startCapture(int resultCode, Intent consent) {
        try {
            MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, consent);
            if (projection == null) throw new IllegalStateException("MediaProjection indisponível");
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { stopCapture(); }
            }, null);

            int width = getResources().getDisplayMetrics().widthPixels;
            int height = getResources().getDisplayMetrics().heightPixels;
            int density = getResources().getDisplayMetrics().densityDpi;
            if (width <= 0 || height <= 0 || density <= 0) throw new IllegalStateException("Display inválido");

            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
            imageReader.setOnImageAvailableListener(reader -> {
                Image image = null;
                try {
                    image = reader.acquireLatestImage();
                    if (image != null && uploadOneFrame && frameHandled.compareAndSet(false, true)) {
                        byte[] png = encodeBoundedPng(image);
                        if (png == null) {
                            stopCapture();
                        } else {
                            receiptPublisher.publishPng(png, captureConsent,
                                    new GitHubReceiptPublisher.Callback() {
                                        @Override public void onPublished(String path) {
                                            mainHandler.post(ScreenCaptureService.this::stopCapture);
                                        }
                                        @Override public void onError(String safeMessage) {
                                            mainHandler.post(ScreenCaptureService.this::stopCapture);
                                        }
                                    });
                        }
                    }
                } catch (RuntimeException ignored) {
                    stopCapture();
                } finally {
                    if (image != null) image.close();
                }
            }, null);
            virtualDisplay = projection.createVirtualDisplay(
                    "TabletRemoteControlCapture", width, height, density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    imageReader.getSurface(), null, null);
            if (virtualDisplay == null) throw new IllegalStateException("VirtualDisplay não criado");
        } catch (Exception failure) {
            stopCapture();
        }
    }

    private void stopCapture() {
        if (!stopping.compareAndSet(false, true)) return;
        if (virtualDisplay != null) { virtualDisplay.release(); virtualDisplay = null; }
        if (imageReader != null) { imageReader.close(); imageReader = null; }
        if (projection != null) {
            try { projection.stop(); } catch (RuntimeException ignored) { }
            projection = null;
        }
        if (receiptPublisher != null) {
            receiptPublisher.shutdown();
            receiptPublisher = null;
        }
        captureConsent = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public void onDestroy() {
        stopCapture();
        if (activeInstance == this) activeInstance = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private byte[] encodeBoundedPng(Image image) {
        Bitmap base = null;
        Bitmap scaled = null;
        try {
            Image.Plane[] planes = image.getPlanes();
            if (planes == null || planes.length != 1) return null;
            Image.Plane plane = planes[0];
            int pixelStride = plane.getPixelStride();
            int rowStride = plane.getRowStride();
            int sourceWidth = image.getWidth();
            int sourceHeight = image.getHeight();
            if (pixelStride < 4 || rowStride < sourceWidth * pixelStride
                    || sourceWidth <= 0 || sourceHeight <= 0) return null;

            float initialScale = Math.min(1f, Math.min(1280f / sourceWidth, 1280f / sourceHeight));
            int width = Math.max(1, Math.round(sourceWidth * initialScale));
            int height = Math.max(1, Math.round(sourceHeight * initialScale));
            int[] pixels = new int[width * height];
            ByteBuffer buffer = plane.getBuffer();
            int limit = buffer.limit();
            for (int y = 0; y < height; y++) {
                int sourceY = Math.min(sourceHeight - 1, (int) (y / initialScale));
                for (int x = 0; x < width; x++) {
                    int sourceX = Math.min(sourceWidth - 1, (int) (x / initialScale));
                    int offset = sourceY * rowStride + sourceX * pixelStride;
                    if (offset < 0 || offset + 3 >= limit) return null;
                    int red = buffer.get(offset) & 0xff;
                    int green = buffer.get(offset + 1) & 0xff;
                    int blue = buffer.get(offset + 2) & 0xff;
                    int alpha = buffer.get(offset + 3) & 0xff;
                    pixels[y * width + x] = (alpha << 24) | (red << 16) | (green << 8) | blue;
                }
            }
            base = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            base.setPixels(pixels, 0, width, 0, 0, width, height);

            float scale = 1f;
            while (scale >= 0.10f) {
                int targetWidth = Math.max(1, Math.round(width * scale));
                int targetHeight = Math.max(1, Math.round(height * scale));
                if (scaled != null) { scaled.recycle(); scaled = null; }
                scaled = (targetWidth == width && targetHeight == height)
                        ? base : Bitmap.createScaledBitmap(base, targetWidth, targetHeight, true);
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, output)) return null;
                byte[] bytes = output.toByteArray();
                if (bytes.length <= GitHubReceiptPolicy.MAX_PNG_BYTES) {
                    GitHubReceiptPolicy.requirePng(bytes);
                    return bytes;
                }
                scale *= 0.80f;
            }
            return null;
        } catch (Exception invalidFrame) {
            return null;
        } finally {
            if (scaled != null && scaled != base) scaled.recycle();
            if (base != null) base.recycle();
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Captura de tela", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }
}
