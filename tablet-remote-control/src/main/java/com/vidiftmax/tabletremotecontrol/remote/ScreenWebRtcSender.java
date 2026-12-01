package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpReceiver;
import org.webrtc.RtpTransceiver;
import org.webrtc.ScreenCapturerAndroid;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.VideoCapturer;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Tablet-owner WebRTC screen sender. MediaProjection is created only from the
 * one-use Android consent result. Only a video track is added; no microphone,
 * camera, recording, file persistence, or TURN service is used.
 */
public final class ScreenWebRtcSender implements AutoCloseable {
    public interface Listener {
        void onState(String state);
        void onError(String safeMessage);
    }

    private static final String STUN_URI = "stun:stun.l.google.com:19302";
    private static final long POLL_INTERVAL_MS = 900L;
    private static final long HEARTBEAT_TIMEOUT_MS = 15000L;
    private static final int MAX_PENDING_ICE = 128;
    private static volatile boolean factoryInitialized;

    private final Context appContext;
    private final String pairingId;
    private final RemoteSessionGuard sessionGuard;
    private final RemoteScreenSignalingClient signaling;
    private final Listener listener;
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean pollInFlight = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final List<IceCandidate> pendingCandidates = new ArrayList<>();

    private EglBase eglBase;
    private SurfaceTextureHelper textureHelper;
    private PeerConnectionFactory factory;
    private PeerConnection peer;
    private VideoCapturer capturer;
    private VideoSource videoSource;
    private VideoTrack videoTrack;
    private boolean remoteDescriptionReady;
    private long serverTimeAnchorEpochSeconds;
    private long elapsedAnchorMillis;
    private long leaseDeadlineElapsedMillis;
    private volatile long lastSuccessfulPollElapsedMillis;

    public ScreenWebRtcSender(Context context, String relayUrl, RelayCredentials credentials,
                              String pairingId, RemoteSessionGuard guard, Listener listener) {
        if (context == null || credentials == null || guard == null || listener == null) {
            throw new IllegalArgumentException("screen_sender_dependencies_required");
        }
        this.appContext = context.getApplicationContext();
        this.pairingId = pairingId;
        this.sessionGuard = guard;
        this.listener = listener;
        this.signaling = new RemoteScreenSignalingClient(context, relayUrl, credentials, pairingId);
    }

    /** Start only after local owner approval and a fresh Android MediaProjection consent result. */
    public synchronized void start(Intent mediaProjectionConsent, long expiresAtEpochSeconds,
                                   long expiresInSeconds) {
        if (closed.get() || mediaProjectionConsent == null) {
            throw new IllegalStateException("screen_capture_consent_required");
        }
        if (expiresInSeconds <= 0 || expiresInSeconds > 600) {
            throw new SecurityException("Prazo da sessão inválido.");
        }
        long serverNow = expiresAtEpochSeconds - expiresInSeconds;
        if (!sessionGuard.isActiveFor(pairingId, serverNow)) {
            throw new SecurityException("Sessão exata não está aprovada e ativa.");
        }
        serverTimeAnchorEpochSeconds = serverNow;
        elapsedAnchorMillis = SystemClock.elapsedRealtime();
        leaseDeadlineElapsedMillis = elapsedAnchorMillis + expiresInSeconds * 1000L;
        initializePeer();
        initializeScreenCapturer(mediaProjectionConsent);
        VideoTrack track = factory.createVideoTrack("tablet-screen-" + pairingId, videoSource);
        if (track == null) throw new IllegalStateException("screen_video_track_creation_failed");
        videoTrack = track;
        videoTrack.setEnabled(true);
        peer.addTrack(videoTrack, Collections.singletonList("tablet-screen"));
        try {
            capturer.startCapture(
                    appContext.getResources().getDisplayMetrics().widthPixels,
                    appContext.getResources().getDisplayMetrics().heightPixels,
                    15);
        } catch (Exception failure) {
            closeWithError("Android não iniciou a captura de tela.");
            return;
        }
        lastSuccessfulPollElapsedMillis = SystemClock.elapsedRealtime();
        startSignalPolling();
        createOffer();
        emit("SCREEN_CONNECTING");
    }

    private void initializePeer() {
        eglBase = EglBase.create();
        synchronized (ScreenWebRtcSender.class) {
            if (!factoryInitialized) {
                PeerConnectionFactory.initialize(
                        PeerConnectionFactory.InitializationOptions.builder(appContext)
                                .createInitializationOptions());
                factoryInitialized = true;
            }
        }
        factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(
                        eglBase.getEglBaseContext(), true, true))
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(eglBase.getEglBaseContext()))
                .createPeerConnectionFactory();
        PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(
                Collections.singletonList(PeerConnection.IceServer.builder(STUN_URI).createIceServer()));
        config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
        peer = factory.createPeerConnection(config, new PeerConnection.Observer() {
            @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                if (state == PeerConnection.IceConnectionState.CONNECTED
                        || state == PeerConnection.IceConnectionState.COMPLETED) emit("SCREEN_CONNECTED");
                else if (state == PeerConnection.IceConnectionState.FAILED) {
                    closeWithError("Conexão direta de vídeo falhou. Nenhum TURN pago será ativado.");
                } else if (state == PeerConnection.IceConnectionState.DISCONNECTED) {
                    emit("SCREEN_RECONNECTING");
                }
            }
            @Override public void onIceConnectionReceivingChange(boolean receiving) { }
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) { }
            @Override public void onIceCandidate(IceCandidate candidate) {
                if (closed.get()) return;
                JSONObject payload = new JSONObject();
                try {
                    payload.put("candidate", candidate.sdp);
                    payload.put("sdpMid", candidate.sdpMid == null ? JSONObject.NULL : candidate.sdpMid);
                    payload.put("sdpMLineIndex", candidate.sdpMLineIndex);
                    signaling.send("SCREEN_ICE_CANDIDATE", payload, signalingCallback());
                } catch (Exception invalid) {
                    closeWithError("Candidato ICE de vídeo inválido.");
                }
            }
            @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) { }
            @Override public void onAddStream(org.webrtc.MediaStream stream) { }
            @Override public void onRemoveStream(org.webrtc.MediaStream stream) { }
            @Override public void onDataChannel(org.webrtc.DataChannel channel) { }
            @Override public void onRenegotiationNeeded() { }
            @Override public void onAddTrack(RtpReceiver receiver, org.webrtc.MediaStream[] streams) { }
            @Override public void onTrack(RtpTransceiver transceiver) { }
        });
        if (peer == null) throw new IllegalStateException("screen_peer_connection_creation_failed");
    }

    private void initializeScreenCapturer(Intent consent) {
        videoSource = factory.createVideoSource(true);
        if (videoSource == null) throw new IllegalStateException("screen_video_source_creation_failed");
        capturer = new ScreenCapturerAndroid(consent, new android.media.projection.MediaProjection.Callback() {
            @Override public void onStop() {
                closeWithError("Android encerrou a autorização de captura de tela.");
            }
        });
        textureHelper = SurfaceTextureHelper.create("TabletRemoteScreenCapture", eglBase.getEglBaseContext());
        if (textureHelper == null) throw new IllegalStateException("screen_texture_helper_creation_failed");
        capturer.initialize(textureHelper, appContext, videoSource.getCapturerObserver());
    }

    private void createOffer() {
        peer.createOffer(new SdpObserverAdapter() {
            @Override public void onCreateSuccess(SessionDescription offer) {
                if (closed.get()) return;
                peer.setLocalDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() {
                        JSONObject payload = new JSONObject();
                        try {
                            payload.put("sdp", offer.description);
                            signaling.send("SCREEN_OFFER", payload, new RemoteScreenSignalingClient.Callback() {
                                @Override public void onResult(JSONObject response) { emit("SCREEN_OFFER_SENT"); }
                                @Override public void onError(String safeMessage) { closeWithError(safeMessage); }
                            });
                        } catch (Exception invalid) {
                            closeWithError("Não foi possível preparar a oferta de vídeo.");
                        }
                    }
                    @Override public void onSetFailure(String error) {
                        closeWithError("Não foi possível configurar a oferta de vídeo.");
                    }
                }, offer);
            }
            @Override public void onCreateFailure(String error) {
                closeWithError("Não foi possível criar a oferta de vídeo.");
            }
        }, new MediaConstraints());
    }

    private void startSignalPolling() {
        poller.scheduleWithFixedDelay(() -> {
            if (closed.get()) return;
            if (SystemClock.elapsedRealtime() >= leaseDeadlineElapsedMillis
                    || !sessionGuard.isActiveFor(pairingId, estimatedServerTimeSeconds())) {
                closeWithError("Sessão remota expirou ou foi encerrada.");
                return;
            }
            if (SystemClock.elapsedRealtime() - lastSuccessfulPollElapsedMillis > HEARTBEAT_TIMEOUT_MS) {
                closeWithError("Relay de vídeo sem resposta. Captura encerrada por segurança.");
                return;
            }
            if (!pollInFlight.compareAndSet(false, true)) return;
            signaling.poll(new RemoteScreenSignalingClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    pollInFlight.set(false);
                    lastSuccessfulPollElapsedMillis = SystemClock.elapsedRealtime();
                    if (closed.get()) return;
                    JSONArray signals = response.optJSONArray("signals");
                    if (signals == null) {
                        closeWithError("Fila de sinalização de vídeo inválida.");
                        return;
                    }
                    for (int i = 0; i < signals.length(); i++) {
                        JSONObject signal = signals.optJSONObject(i);
                        if (signal == null || !handleSignal(signal)) return;
                    }
                }
                @Override public void onError(String safeMessage) {
                    pollInFlight.set(false);
                    if (!closed.get()) emit("SCREEN_SIGNAL_RETRY");
                }
            });
        }, 0, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private boolean handleSignal(JSONObject signal) {
        if (closed.get()) return false;
        String type = signal.optString("type", "");
        JSONObject payload = signal.optJSONObject("payload");
        if (!ScreenSignalPolicy.valid(type, payload)) {
            closeWithError("Sinalização de vídeo inválida.");
            return false;
        }
        if ("SCREEN_STOP".equals(type)) {
            close();
            emit("SCREEN_STOPPED_BY_OPERATOR");
            return false;
        }
        if ("SCREEN_ANSWER".equals(type)) {
            if (remoteDescriptionReady) {
                closeWithError("Resposta SDP duplicada.");
                return false;
            }
            String sdp = payload.optString("sdp", "");
            peer.setRemoteDescription(new SdpObserverAdapter() {
                @Override public void onSetSuccess() {
                    remoteDescriptionReady = true;
                    flushCandidates();
                    emit("SCREEN_REMOTE_ANSWER_SET");
                }
                @Override public void onSetFailure(String error) {
                    closeWithError("Resposta SDP do operador inválida.");
                }
            }, new SessionDescription(SessionDescription.Type.ANSWER, sdp));
            return true;
        }
        if ("SCREEN_ICE_CANDIDATE".equals(type)) {
            Object midValue = payload.opt("sdpMid");
            String mid = midValue == null || midValue == JSONObject.NULL
                    ? null : payload.optString("sdpMid", null);
            IceCandidate candidate = new IceCandidate(
                    mid, payload.optInt("sdpMLineIndex", 0), payload.optString("candidate", ""));
            if (remoteDescriptionReady) peer.addIceCandidate(candidate);
            else if (pendingCandidates.size() < MAX_PENDING_ICE) pendingCandidates.add(candidate);
            else {
                closeWithError("Limite de candidatos ICE excedido.");
                return false;
            }
            return true;
        }
        closeWithError("Tipo de sinalização inesperado para o tablet.");
        return false;
    }

    private void flushCandidates() {
        for (IceCandidate candidate : pendingCandidates) peer.addIceCandidate(candidate);
        pendingCandidates.clear();
    }

    private RemoteScreenSignalingClient.Callback signalingCallback() {
        return new RemoteScreenSignalingClient.Callback() {
            @Override public void onResult(JSONObject response) { }
            @Override public void onError(String safeMessage) {
                if (!closed.get()) closeWithError(safeMessage);
            }
        };
    }

    private long estimatedServerTimeSeconds() {
        long elapsed = SystemClock.elapsedRealtime() - elapsedAnchorMillis;
        return serverTimeAnchorEpochSeconds + Math.max(0L, elapsed / 1000L);
    }

    private void emit(String state) {
        if (!closed.get()) listener.onState(state);
    }

    private void closeWithError(String safeMessage) {
        if (closed.compareAndSet(false, true)) {
            signaling.send("SCREEN_STOP", new JSONObject(), signalingCallback());
            listener.onError(safeMessage);
            releaseResources();
        }
    }

    /** Stops local capture first, then best-effort notifies the paired operator. */
    public void stop() {
        if (closed.compareAndSet(false, true)) {
            releaseResources();
            try {
                signaling.send("SCREEN_STOP", new JSONObject(), new RemoteScreenSignalingClient.Callback() {
                    @Override public void onResult(JSONObject response) { }
                    @Override public void onError(String ignored) { }
                });
            } catch (RuntimeException ignored) {
                // Local capture has already stopped; network notification is best-effort only.
            }
        }
    }

    @Override public void close() {
        if (closed.compareAndSet(false, true)) releaseResources();
    }

    private synchronized void releaseResources() {
        poller.shutdownNow();
        if (capturer != null) {
            try { capturer.stopCapture(); } catch (Exception ignored) { }
            try { capturer.dispose(); } catch (RuntimeException ignored) { }
            capturer = null;
        }
        if (videoTrack != null) { videoTrack.setEnabled(false); videoTrack.dispose(); videoTrack = null; }
        if (peer != null) { peer.close(); peer.dispose(); peer = null; }
        if (videoSource != null) { videoSource.dispose(); videoSource = null; }
        if (factory != null) { factory.dispose(); factory = null; }
        if (textureHelper != null) { textureHelper.dispose(); textureHelper = null; }
        if (eglBase != null) { eglBase.release(); eglBase = null; }
    }

    private abstract static class SdpObserverAdapter implements SdpObserver {
        @Override public void onSetSuccess() { }
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }
}
