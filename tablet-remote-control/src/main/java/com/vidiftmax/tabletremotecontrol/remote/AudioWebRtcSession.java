package com.vidiftmax.tabletremotecontrol.remote;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.audio.AudioDeviceModule;
import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.IceCandidate;
import org.webrtc.audio.JavaAudioDeviceModule;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RtpReceiver;
import org.webrtc.RtpTransceiver;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Two-way, audio-only WebRTC session. Both participants must explicitly grant
 * Android microphone permission and start the call. The relay carries SDP/ICE
 * metadata only; audio media flows peer-to-peer using free STUN only.
 */
public final class AudioWebRtcSession implements AutoCloseable {
    public interface Listener {
        void onState(String state);
        void onError(String safeMessage);
    }

    private static final String STUN_URI = "stun:stun.l.google.com:19302";
    private static final long POLL_INTERVAL_MS = 900L;
    private static final long HEARTBEAT_TIMEOUT_MS = 15000L;
    private static final long ICE_DISCONNECT_GRACE_MS = 15000L;
    private static final long ICE_CONNECT_TIMEOUT_MS = 60000L;
    private static final int MAX_PENDING_ICE = 128;
    private static volatile boolean factoryInitialized;

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AudioSignalingClient signaling;
    private final Listener listener;
    private final boolean offerer;
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean pollInFlight = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final List<IceCandidate> pendingCandidates = new ArrayList<>();

    private PeerConnectionFactory factory;
    private PeerConnection peer;
    private AudioDeviceModule audioDeviceModule;
    private AudioSource audioSource;
    private AudioTrack localAudioTrack;
    private AudioManager audioManager;
    private int previousAudioMode;
    private boolean previousSpeakerphone;
    private boolean audioRouteChanged;
    private boolean remoteDescriptionReady;
    private boolean answerCreated;
    private boolean offerCreated;
    private volatile long lastSuccessfulPollElapsedMillis;
    private volatile boolean iceDisconnected;
    private volatile boolean everConnected;
    private final Runnable iceConnectTimeout = () -> {
        if (!everConnected && !closed.get()) {
            closeWithError("Conexão de áudio não estabelecida no prazo. Chamada encerrada.");
        }
    };
    private final Runnable iceDisconnectTimeout = () -> {
        if (iceDisconnected && !closed.get()) {
            closeWithError("Conexão direta de áudio não foi restabelecida; chamada encerrada.");
        }
    };

    public AudioWebRtcSession(Context context, String relayUrl, RelayCredentials credentials,
                              String pairingId, boolean offerer, Listener listener) {
        if (context == null || credentials == null || listener == null) {
            throw new IllegalArgumentException("audio_session_dependencies_required");
        }
        this.appContext = context.getApplicationContext();
        this.signaling = new AudioSignalingClient(context, relayUrl, credentials, pairingId);
        this.offerer = offerer;
        this.listener = listener;
    }

    /** Must be called only after the user explicitly grants RECORD_AUDIO. */
    public synchronized void start() {
        if (closed.get()) throw new IllegalStateException("audio_session_closed");
        if (appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            throw new SecurityException("Permissão de microfone não concedida.");
        }
        try {
            configureAudioRoute();
            initializePeer();
            lastSuccessfulPollElapsedMillis = SystemClock.elapsedRealtime();
            startSignalPolling();
            mainHandler.postDelayed(iceConnectTimeout, ICE_CONNECT_TIMEOUT_MS);
            emit("AUDIO_CONNECTING");
        } catch (RuntimeException failure) {
            closeWithError("Não foi possível iniciar a chamada de áudio.");
            throw failure;
        }
    }

    private void configureAudioRoute() {
        audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) throw new IllegalStateException("audio_manager_unavailable");
        previousAudioMode = audioManager.getMode();
        previousSpeakerphone = audioManager.isSpeakerphoneOn();
        audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
        audioManager.setSpeakerphoneOn(true);
        audioRouteChanged = true;
    }

    private void initializePeer() {
        synchronized (AudioWebRtcSession.class) {
            if (!factoryInitialized) {
                PeerConnectionFactory.initialize(
                        PeerConnectionFactory.InitializationOptions.builder(appContext)
                                .createInitializationOptions());
                factoryInitialized = true;
            }
        }
        audioDeviceModule = JavaAudioDeviceModule.builder(appContext).createAudioDeviceModule();
        factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioDeviceModule)
                .createPeerConnectionFactory();
        PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(
                Collections.singletonList(PeerConnection.IceServer.builder(STUN_URI).createIceServer()));
        config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
        peer = factory.createPeerConnection(config, new PeerConnection.Observer() {
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                if (state == PeerConnection.IceConnectionState.CONNECTED
                        || state == PeerConnection.IceConnectionState.COMPLETED) {
                    everConnected = true;
                    iceDisconnected = false;
                    mainHandler.removeCallbacks(iceConnectTimeout);
                    mainHandler.removeCallbacks(iceDisconnectTimeout);
                    emit("AUDIO_CONNECTED");
                } else if (state == PeerConnection.IceConnectionState.FAILED) {
                    mainHandler.removeCallbacks(iceConnectTimeout);
                    mainHandler.removeCallbacks(iceDisconnectTimeout);
                    closeWithError("Conexão direta de áudio falhou. Nenhum TURN pago será ativado.");
                } else if (state == PeerConnection.IceConnectionState.DISCONNECTED) {
                    if (!iceDisconnected) {
                        iceDisconnected = true;
                        mainHandler.postDelayed(iceDisconnectTimeout, ICE_DISCONNECT_GRACE_MS);
                    }
                    emit("AUDIO_RECONNECTING");
                }
            }
            @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
            @Override public void onIceConnectionReceivingChange(boolean receiving) { }
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) { }
            @Override public void onIceCandidate(IceCandidate candidate) {
                if (closed.get()) return;
                try {
                    JSONObject payload = new JSONObject();
                    payload.put("candidate", candidate.sdp);
                    payload.put("sdpMid", candidate.sdpMid == null ? JSONObject.NULL : candidate.sdpMid);
                    payload.put("sdpMLineIndex", candidate.sdpMLineIndex);
                    signaling.send("AUDIO_ICE_CANDIDATE", payload, signalingCallback());
                } catch (Exception invalid) {
                    closeWithError("Candidato ICE de áudio inválido.");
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
        if (peer == null) throw new IllegalStateException("audio_peer_creation_failed");

        audioSource = factory.createAudioSource(new MediaConstraints());
        if (audioSource == null) throw new IllegalStateException("audio_source_creation_failed");
        localAudioTrack = factory.createAudioTrack("tablet-remote-audio", audioSource);
        if (localAudioTrack == null) throw new IllegalStateException("audio_track_creation_failed");
        localAudioTrack.setEnabled(true);
        if (peer.addTrack(localAudioTrack, Collections.singletonList("tablet-remote-audio")) == null) {
            throw new IllegalStateException("audio_track_add_failed");
        }
    }

    private void createOffer() {
        peer.createOffer(new SdpObserverAdapter() {
            @Override public void onCreateSuccess(SessionDescription offer) {
                if (closed.get()) return;
                peer.setLocalDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() { sendDescription("AUDIO_OFFER", offer); }
                    @Override public void onSetFailure(String error) { closeWithError("Não foi possível configurar a oferta de áudio."); }
                }, offer);
            }
            @Override public void onCreateFailure(String error) { closeWithError("Não foi possível criar a oferta de áudio."); }
        }, new MediaConstraints());
    }

    private void createAnswer() {
        if (answerCreated || closed.get()) return;
        answerCreated = true;
        peer.createAnswer(new SdpObserverAdapter() {
            @Override public void onCreateSuccess(SessionDescription answer) {
                if (closed.get()) return;
                peer.setLocalDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() { sendDescription("AUDIO_ANSWER", answer); }
                    @Override public void onSetFailure(String error) { closeWithError("Não foi possível configurar a resposta de áudio."); }
                }, answer);
            }
            @Override public void onCreateFailure(String error) { closeWithError("Não foi possível criar a resposta de áudio."); }
        }, new MediaConstraints());
    }

    private void sendDescription(String type, SessionDescription description) {
        try {
            signaling.send(type, new JSONObject().put("sdp", description.description),
                    new AudioSignalingClient.Callback() {
                        @Override public void onResult(JSONObject response) { emit(type + "_SENT"); }
                        @Override public void onError(String safeMessage) { closeWithError(safeMessage); }
                    });
        } catch (Exception invalid) {
            closeWithError("Não foi possível preparar a sinalização de áudio.");
        }
    }

    private void startSignalPolling() {
        poller.scheduleWithFixedDelay(() -> {
            if (closed.get()) return;
            if (SystemClock.elapsedRealtime() - lastSuccessfulPollElapsedMillis > HEARTBEAT_TIMEOUT_MS) {
                closeWithError("Relay de áudio sem resposta. Chamada encerrada.");
                return;
            }
            if (!pollInFlight.compareAndSet(false, true)) return;
            signaling.poll(new AudioSignalingClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    pollInFlight.set(false);
                    lastSuccessfulPollElapsedMillis = SystemClock.elapsedRealtime();
                    if (closed.get()) return;
                    if (offerer && !offerCreated) {
                        offerCreated = true;
                        createOffer();
                    }
                    JSONArray signals = response.optJSONArray("signals");
                    if (signals == null) { closeWithError("Fila de sinalização de áudio inválida."); return; }
                    for (int i = 0; i < signals.length(); i++) {
                        JSONObject signal = signals.optJSONObject(i);
                        if (signal == null || !handleSignal(signal)) return;
                    }
                }
                @Override public void onError(String safeMessage) {
                    pollInFlight.set(false);
                    if (!closed.get()) emit("AUDIO_SIGNAL_RETRY");
                }
            });
        }, 0, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private boolean handleSignal(JSONObject signal) {
        if (closed.get()) return false;
        String type = signal.optString("type", "");
        JSONObject payload = signal.optJSONObject("payload");
        if (!AudioSignalPolicy.valid(type, payload)) {
            closeWithError("Sinalização de áudio inválida.");
            return false;
        }
        if ("AUDIO_HANGUP".equals(type)) {
            emit("AUDIO_REMOTE_HANGUP");
            close();
            return false;
        }
        if ("AUDIO_OFFER".equals(type)) {
            if (offerer || remoteDescriptionReady || answerCreated) {
                closeWithError("Oferta de áudio inesperada ou duplicada.");
                return false;
            }
            peer.setRemoteDescription(new SdpObserverAdapter() {
                @Override public void onSetSuccess() {
                    remoteDescriptionReady = true;
                    flushCandidates();
                    createAnswer();
                }
                @Override public void onSetFailure(String error) { closeWithError("Oferta SDP de áudio inválida."); }
            }, new SessionDescription(SessionDescription.Type.OFFER, payload.optString("sdp", "")));
            return true;
        }
        if ("AUDIO_ANSWER".equals(type)) {
            if (!offerer || remoteDescriptionReady) {
                closeWithError("Resposta de áudio inesperada ou duplicada.");
                return false;
            }
            peer.setRemoteDescription(new SdpObserverAdapter() {
                @Override public void onSetSuccess() {
                    remoteDescriptionReady = true;
                    flushCandidates();
                    emit("AUDIO_REMOTE_ANSWER_SET");
                }
                @Override public void onSetFailure(String error) { closeWithError("Resposta SDP de áudio inválida."); }
            }, new SessionDescription(SessionDescription.Type.ANSWER, payload.optString("sdp", "")));
            return true;
        }
        if ("AUDIO_ICE_CANDIDATE".equals(type)) {
            Object midValue = payload.opt("sdpMid");
            String mid = midValue == null || midValue == JSONObject.NULL
                    ? null : payload.optString("sdpMid", null);
            IceCandidate candidate = new IceCandidate(mid, payload.optInt("sdpMLineIndex", 0),
                    payload.optString("candidate", ""));
            if (remoteDescriptionReady) peer.addIceCandidate(candidate);
            else if (pendingCandidates.size() < MAX_PENDING_ICE) pendingCandidates.add(candidate);
            else { closeWithError("Limite de candidatos ICE de áudio excedido."); return false; }
            return true;
        }
        closeWithError("Tipo de sinalização inesperado na chamada de áudio.");
        return false;
    }

    private void flushCandidates() {
        for (IceCandidate candidate : pendingCandidates) peer.addIceCandidate(candidate);
        pendingCandidates.clear();
    }

    private AudioSignalingClient.Callback signalingCallback() {
        return new AudioSignalingClient.Callback() {
            @Override public void onResult(JSONObject response) { }
            @Override public void onError(String safeMessage) {
                if (!closed.get()) closeWithError(safeMessage);
            }
        };
    }

    private void emit(String state) {
        if (!closed.get()) mainHandler.post(() -> {
            if (!closed.get()) listener.onState(state);
        });
    }

    private void closeWithError(String safeMessage) {
        if (closed.compareAndSet(false, true)) {
            signaling.send("AUDIO_HANGUP", new JSONObject(), signalingCallback());
            mainHandler.post(() -> listener.onError(safeMessage));
            releaseResources();
        }
    }

    public void hangup() {
        if (closed.compareAndSet(false, true)) {
            signaling.send("AUDIO_HANGUP", new JSONObject(), signalingCallback());
            releaseResources();
        }
    }

    @Override public void close() {
        if (closed.compareAndSet(false, true)) releaseResources();
    }

    private synchronized void releaseResources() {
        poller.shutdownNow();
        iceDisconnected = false;
        mainHandler.removeCallbacks(iceConnectTimeout);
        mainHandler.removeCallbacks(iceDisconnectTimeout);
        if (localAudioTrack != null) { localAudioTrack.setEnabled(false); localAudioTrack.dispose(); localAudioTrack = null; }
        if (peer != null) { peer.close(); peer.dispose(); peer = null; }
        if (audioSource != null) { audioSource.dispose(); audioSource = null; }
        if (factory != null) { factory.dispose(); factory = null; }
        if (audioDeviceModule != null) { audioDeviceModule.release(); audioDeviceModule = null; }
        if (audioRouteChanged && audioManager != null) {
            audioManager.setSpeakerphoneOn(previousSpeakerphone);
            audioManager.setMode(previousAudioMode);
            audioRouteChanged = false;
        }
    }

    private abstract static class SdpObserverAdapter implements SdpObserver {
        @Override public void onSetSuccess() { }
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }
}
