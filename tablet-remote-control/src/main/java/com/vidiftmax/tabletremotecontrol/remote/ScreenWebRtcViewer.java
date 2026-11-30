package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;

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
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoTrack;
import org.webrtc.VideoFrame;
import org.webrtc.VideoSink;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Authenticated operator-side WebRTC screen viewer. No microphone or camera tracks are created. */
public final class ScreenWebRtcViewer implements AutoCloseable {
    public interface Listener {
        void onState(String state);
        void onError(String safeMessage);
        default void onVideoSizeChanged(int width, int height) { }
    }

    private static final String STUN_URI = "stun:stun.l.google.com:19302";
    private static final long POLL_INTERVAL_MS = 900L;
    private static final long HEARTBEAT_TIMEOUT_MS = 15000L;
    private static final int MAX_PENDING_ICE = 128;
    private static volatile boolean factoryInitialized;

    private final Context appContext;
    private final String pairingId;
    private final SurfaceViewRenderer renderer;
    private final RemoteScreenSignalingClient signaling;
    private final Listener listener;
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean pollInFlight = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicBoolean videoSinkAttached = new AtomicBoolean(false);
    private final Handler main = new Handler(Looper.getMainLooper());
    private VideoTrack remoteVideoTrack;
    private volatile int lastVideoWidth = -1;
    private volatile int lastVideoHeight = -1;
    private final VideoSink screenSink;
    private final List<IceCandidate> pendingCandidates = new ArrayList<>();

    private EglBase eglBase;
    private PeerConnectionFactory factory;
    private PeerConnection peer;
    private boolean remoteDescriptionReady;
    private boolean answerCreated;
    private volatile long lastSuccessfulPollElapsedMillis;

    public ScreenWebRtcViewer(Context context, String relayUrl, RelayCredentials credentials,
                              String pairingId, SurfaceViewRenderer renderer, Listener listener) {
        if (context == null || credentials == null || renderer == null || listener == null) {
            throw new IllegalArgumentException("screen_viewer_dependencies_required");
        }
        this.appContext = context.getApplicationContext();
        this.pairingId = pairingId;
        this.renderer = renderer;
        this.listener = listener;
        this.screenSink = frame -> {
            int width = frame.getRotatedWidth();
            int height = frame.getRotatedHeight();
            if (width != lastVideoWidth || height != lastVideoHeight) {
                lastVideoWidth = width;
                lastVideoHeight = height;
                main.post(() -> this.listener.onVideoSizeChanged(width, height));
            }
            this.renderer.onFrame(frame);
        };
        this.signaling = new RemoteScreenSignalingClient(context, relayUrl, credentials, pairingId);
    }

    /** Start only after the relay reports this exact pairing ACTIVE. */
    public synchronized void start() {
        if (closed.get()) throw new IllegalStateException("screen_viewer_closed");
        eglBase = EglBase.create();
        renderer.init(eglBase.getEglBaseContext(), null);
        renderer.setMirror(false);
        renderer.setEnableHardwareScaler(true);
        synchronized (ScreenWebRtcViewer.class) {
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
                        || state == PeerConnection.IceConnectionState.COMPLETED) emit("SCREEN_VIEW_CONNECTED");
                else if (state == PeerConnection.IceConnectionState.FAILED) {
                    fail("Conexão direta de vídeo falhou. Nenhum TURN pago será ativado.");
                } else if (state == PeerConnection.IceConnectionState.DISCONNECTED) {
                    emit("SCREEN_VIEW_RECONNECTING");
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
                    fail("Candidato ICE do visualizador inválido.");
                }
            }
            @Override public void onIceCandidatesRemoved(IceCandidate[] candidates) { }
            @Override public void onAddStream(org.webrtc.MediaStream stream) {
                if (stream.videoTracks != null && !stream.videoTracks.isEmpty()) attachVideo(stream.videoTracks.get(0));
            }
            @Override public void onRemoveStream(org.webrtc.MediaStream stream) { }
            @Override public void onDataChannel(org.webrtc.DataChannel channel) { }
            @Override public void onRenegotiationNeeded() { }
            @Override public void onAddTrack(RtpReceiver receiver, org.webrtc.MediaStream[] streams) {
                if (receiver.track() instanceof VideoTrack) attachVideo((VideoTrack) receiver.track());
            }
            @Override public void onTrack(RtpTransceiver transceiver) {
                if (transceiver.getReceiver().track() instanceof VideoTrack) {
                    attachVideo((VideoTrack) transceiver.getReceiver().track());
                }
            }
        });
        if (peer == null) throw new IllegalStateException("screen_viewer_peer_creation_failed");
        lastSuccessfulPollElapsedMillis = SystemClock.elapsedRealtime();
        startSignalPolling();
        emit("WAITING_FOR_TABLET_SCREEN_OFFER");
    }

    private void attachVideo(VideoTrack track) {
        if (closed.get() || !videoSinkAttached.compareAndSet(false, true)) return;
        remoteVideoTrack = track;
        track.addSink(screenSink);
        emit("SCREEN_VIDEO_TRACK_RECEIVED");
    }

    private void startSignalPolling() {
        poller.scheduleWithFixedDelay(() -> {
            if (closed.get()) return;
            if (SystemClock.elapsedRealtime() - lastSuccessfulPollElapsedMillis > HEARTBEAT_TIMEOUT_MS) {
                fail("Relay de sinalização sem resposta. Visualização encerrada.");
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
                        fail("Fila de sinalização do operador inválida.");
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
            fail("Sinalização de vídeo inválida.");
            return false;
        }
        if ("SCREEN_STOP".equals(type)) {
            emit("TABLET_STOPPED_SCREEN_SHARE");
            close();
            return false;
        }
        if ("SCREEN_OFFER".equals(type)) {
            if (remoteDescriptionReady || answerCreated) {
                fail("Oferta de vídeo duplicada.");
                return false;
            }
            String sdp = payload.optString("sdp", "");
            peer.setRemoteDescription(new SdpObserverAdapter() {
                @Override public void onSetSuccess() {
                    remoteDescriptionReady = true;
                    flushCandidates();
                    createAnswer();
                }
                @Override public void onSetFailure(String error) {
                    fail("Oferta SDP do tablet inválida.");
                }
            }, new SessionDescription(SessionDescription.Type.OFFER, sdp));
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
                fail("Limite de candidatos ICE excedido.");
                return false;
            }
            return true;
        }
        fail("Tipo de sinalização inesperado no operador.");
        return false;
    }

    private void createAnswer() {
        if (answerCreated || closed.get()) return;
        answerCreated = true;
        peer.createAnswer(new SdpObserverAdapter() {
            @Override public void onCreateSuccess(SessionDescription answer) {
                if (closed.get()) return;
                peer.setLocalDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() {
                        JSONObject payload = new JSONObject();
                        try {
                            payload.put("sdp", answer.description);
                            signaling.send("SCREEN_ANSWER", payload, new RemoteScreenSignalingClient.Callback() {
                                @Override public void onResult(JSONObject response) { emit("SCREEN_ANSWER_SENT"); }
                                @Override public void onError(String safeMessage) { fail(safeMessage); }
                            });
                        } catch (Exception invalid) {
                            fail("Não foi possível preparar a resposta de vídeo.");
                        }
                    }
                    @Override public void onSetFailure(String error) {
                        fail("Não foi possível configurar a resposta de vídeo.");
                    }
                }, answer);
            }
            @Override public void onCreateFailure(String error) {
                fail("Não foi possível criar a resposta de vídeo.");
            }
        }, new MediaConstraints());
    }

    private void flushCandidates() {
        for (IceCandidate candidate : pendingCandidates) peer.addIceCandidate(candidate);
        pendingCandidates.clear();
    }

    private RemoteScreenSignalingClient.Callback signalingCallback() {
        return new RemoteScreenSignalingClient.Callback() {
            @Override public void onResult(JSONObject response) { }
            @Override public void onError(String safeMessage) {
                if (!closed.get()) fail(safeMessage);
            }
        };
    }

    private void emit(String state) {
        if (!closed.get()) main.post(() -> {
            if (!closed.get()) listener.onState(state);
        });
    }

    private void fail(String safeMessage) {
        if (closed.compareAndSet(false, true)) {
            main.post(() -> listener.onError(safeMessage));
            releaseResources();
        }
    }

    @Override public void close() {
        if (closed.compareAndSet(false, true)) releaseResources();
    }

    private synchronized void releaseResources() {
        poller.shutdownNow();
        if (remoteVideoTrack != null) { remoteVideoTrack.removeSink(screenSink); remoteVideoTrack = null; }
        if (peer != null) { peer.close(); peer.dispose(); peer = null; }
        if (factory != null) { factory.dispose(); factory = null; }
        if (renderer != null) {
            try { renderer.clearImage(); } catch (RuntimeException ignored) { }
            try { renderer.release(); } catch (RuntimeException ignored) { }
        }
        if (eglBase != null) { eglBase.release(); eglBase = null; }
    }

    private abstract static class SdpObserverAdapter implements SdpObserver {
        @Override public void onSetSuccess() { }
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }
}
