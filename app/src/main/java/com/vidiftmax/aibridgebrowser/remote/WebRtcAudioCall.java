package com.vidiftmax.aibridgebrowser.remote;

import android.Manifest;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;


import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.IceCandidate;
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
 * Audio-only WebRTC call engine. Construct/start only after a visible user action
 * and Android RECORD_AUDIO permission grant. No recording, transcription, camera,
 * background service, or TURN relay is used.
 */
public final class WebRtcAudioCall implements AutoCloseable {
    public interface Listener {
        void onState(String state);
        void onError(String safeMessage);
    }

    private static final String STUN_URI = "stun:stun.l.google.com:19302";
    private static final long POLL_INTERVAL_MS = 900L;
    private static final long SIGNALING_HEARTBEAT_TIMEOUT_MS = 15_000L;
    private static final int MAX_PENDING_ICE_CANDIDATES = 128;
    private static volatile boolean factoryInitialized;

    private final Context appContext;
    private final RemoteSessionManager sessions;
    private final String pairingId;
    private final RemoteAudioSignalingClient signaling;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor();

    private PeerConnectionFactory factory;
    private PeerConnection peer;
    private AudioSource audioSource;
    private AudioTrack localAudio;
    private final List<IceCandidate> pendingCandidates = new ArrayList<>();
    private final AtomicBoolean pollInFlight = new AtomicBoolean(false);
    private volatile boolean closed;
    private volatile long lastSuccessfulSignalPollAtMillis;
    private boolean remoteDescriptionReady;
    private boolean offerStarted;
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private AudioManager.OnAudioFocusChangeListener audioFocusChangeListener;
    private int previousAudioMode = AudioManager.MODE_NORMAL;
    private boolean previousSpeakerphoneState;
    private boolean audioFocusHeld;
    private volatile boolean audioFocusGranted;

    public WebRtcAudioCall(Context context, RemoteSessionManager sessions, String pairingId,
                           RemoteAudioSignalingClient signaling, Listener listener) {
        if (context == null || sessions == null || signaling == null || listener == null) {
            throw new IllegalArgumentException("audio_call_dependencies_required");
        }
        this.appContext = context.getApplicationContext();
        this.sessions = sessions;
        this.pairingId = pairingId;
        this.signaling = signaling;
        this.listener = listener;
    }

    /** Call only after the user taps Start and Android grants RECORD_AUDIO. */
    public synchronized void startAsOfferer() {
        requirePermissionAndSession();
        if (peer != null) throw new IllegalStateException("audio_call_already_started");
        acquireAudioFocus();
        createPeerConnection();
        offerStarted = true;
        emit("CONNECTING");
        peer.createOffer(new SdpObserverAdapter() {
            @Override public void onCreateSuccess(SessionDescription description) {
                if (!isUsable()) return;
                peer.setLocalDescription(new SdpObserverAdapter() {
                    @Override public void onSetSuccess() {
                        sendDescription("AUDIO_OFFER", description);
                    }
                    @Override public void onSetFailure(String error) {
                        fail("Não foi possível preparar a oferta de áudio.");
                    }
                }, description);
            }
            @Override public void onCreateFailure(String error) {
                fail("Não foi possível criar a oferta de áudio.");
            }
        }, new MediaConstraints());
        startPolling();
    }

    /** Call only after the user taps Start and Android grants RECORD_AUDIO. */
    public synchronized void startAsAnswerer() {
        requirePermissionAndSession();
        if (peer != null) throw new IllegalStateException("audio_call_already_started");
        acquireAudioFocus();
        createPeerConnection();
        emit("WAITING_FOR_OFFER");
        startPolling();
    }

    private void requirePermissionAndSession() {
        if (closed) throw new IllegalStateException("audio_call_closed");
        if (appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            throw new SecurityException("Permissão de microfone não concedida.");
        }
        if (!sessions.isActiveForSession(pairingId, System.currentTimeMillis())) {
            throw new SecurityException("A sessão exata não está aprovada e ativa.");
        }
    }

    /** Acquires Android communication focus and restores the previous route on close. */
    private void acquireAudioFocus() {
        audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) throw new IllegalStateException("Android AudioManager indisponível.");
        previousAudioMode = audioManager.getMode();
        previousSpeakerphoneState = audioManager.isSpeakerphoneOn();
        audioFocusChangeListener = change -> main.post(() -> {
            if (closed) return;
            if (change == AudioManager.AUDIOFOCUS_GAIN) {
                // Focus restoration never unmutes the microphone automatically.
                audioFocusGranted = true;
                emit("AUDIO_FOCUS_RESTORED_MIC_STAYS_MUTED");
            } else if (change == AudioManager.AUDIOFOCUS_LOSS
                    || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                audioFocusGranted = false;
                if (localAudio != null) localAudio.setEnabled(false);
                emit("AUDIO_FOCUS_LOST_MIC_MUTED");
            }
        });
        audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
        int result;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();
            audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attributes)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener, main)
                    .setWillPauseWhenDucked(true)
                    .build();
            result = audioManager.requestAudioFocus(audioFocusRequest);
        } else {
            result = audioManager.requestAudioFocus(audioFocusChangeListener,
                    AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        }
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            restoreAudioFocus();
            throw new IllegalStateException("O Android não concedeu foco para a chamada de áudio.");
        }
        audioFocusHeld = true;
        audioFocusGranted = true;
    }

    private void restoreAudioFocus() {
        AudioManager manager = audioManager;
        if (manager == null) return;
        try {
            if (audioFocusHeld) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                    manager.abandonAudioFocusRequest(audioFocusRequest);
                } else if (audioFocusChangeListener != null) {
                    manager.abandonAudioFocus(audioFocusChangeListener);
                }
            }
        } catch (RuntimeException ignored) { }
        audioFocusHeld = false;
        audioFocusGranted = false;
        audioFocusRequest = null;
        audioFocusChangeListener = null;
        try { manager.setSpeakerphoneOn(previousSpeakerphoneState); } catch (RuntimeException ignored) { }
        try { manager.setMode(previousAudioMode); } catch (RuntimeException ignored) { }
        audioManager = null;
    }

    private void createPeerConnection() {
        synchronized (WebRtcAudioCall.class) {
            if (!factoryInitialized) {
                PeerConnectionFactory.initialize(
                        PeerConnectionFactory.InitializationOptions.builder(appContext)
                                .createInitializationOptions());
                factoryInitialized = true;
            }
        }
        factory = PeerConnectionFactory.builder().createPeerConnectionFactory();
        List<PeerConnection.IceServer> iceServers = Collections.singletonList(
                PeerConnection.IceServer.builder(STUN_URI).createIceServer());
        PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(iceServers);
        config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
        peer = factory.createPeerConnection(config, new PeerConnection.Observer() {
            @Override public void onSignalingChange(PeerConnection.SignalingState state) { }
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
                if (state == PeerConnection.IceConnectionState.CONNECTED
                        || state == PeerConnection.IceConnectionState.COMPLETED) emit("CONNECTED");
                else if (state == PeerConnection.IceConnectionState.FAILED) fail(
                        "Conexão direta indisponível. Nenhum relay pago será ativado.");
                else if (state == PeerConnection.IceConnectionState.DISCONNECTED) emit("RECONNECTING");
            }
            @Override public void onIceConnectionReceivingChange(boolean receiving) { }
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState state) { }
            @Override public void onIceCandidate(IceCandidate candidate) {
                if (!isUsable()) return;
                JSONObject payload = new JSONObject();
                try {
                    payload.put("candidate", candidate.sdp);
                    payload.put("sdpMid", candidate.sdpMid == null
                            ? JSONObject.NULL : candidate.sdpMid);
                    payload.put("sdpMLineIndex", candidate.sdpMLineIndex);
                    signaling.send("AUDIO_ICE_CANDIDATE", payload, signalCallback());
                } catch (Exception invalid) {
                    fail("Não foi possível enviar o candidato de conexão.");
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
        if (peer == null) throw new IllegalStateException("peer_connection_creation_failed");

        audioSource = factory.createAudioSource(new MediaConstraints());
        localAudio = factory.createAudioTrack("ai_bridge_audio_" + pairingId, audioSource);
        localAudio.setEnabled(true);
        peer.addTrack(localAudio, Collections.singletonList("ai-bridge-audio"));
    }

    private void startPolling() {
        lastSuccessfulSignalPollAtMillis = System.currentTimeMillis();
        poller.scheduleWithFixedDelay(() -> {
            if (!isUsable()) {
                close();
                return;
            }
            if (RemoteAudioSignalPolicy.isSignalHeartbeatExpired(
                    lastSuccessfulSignalPollAtMillis, System.currentTimeMillis(),
                    SIGNALING_HEARTBEAT_TIMEOUT_MS)) {
                fail("Relay sem resposta por tempo excessivo. Áudio encerrado por segurança.");
                return;
            }
            if (!pollInFlight.compareAndSet(false, true)) return;
            signaling.poll(new RemoteAudioSignalingClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    pollInFlight.set(false);
                    lastSuccessfulSignalPollAtMillis = System.currentTimeMillis();
                    if (!isUsable()) return;
                    JSONArray signals = response.optJSONArray("signals");
                    if (signals == null) return;
                    for (int i = 0; i < signals.length(); i++) {
                        JSONObject signal = signals.optJSONObject(i);
                        if (signal != null) handleSignal(signal);
                    }
                }
                @Override public void onError(String message) {
                    pollInFlight.set(false);
                    if (isUsable()) emit("SIGNALING_RETRY");
                }
                @Override public void onSessionEnded() {
                    pollInFlight.set(false);
                    if (!closed) {
                        sessions.stop();
                        emit("REMOTE_SESSION_ENDED");
                        close();
                    }
                }
            });
        }, 0, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private void handleSignal(JSONObject signal) {
        if (!isUsable()) return;
        String type = signal.optString("type", "");
        JSONObject payload = signal.optJSONObject("payload");
        if (payload == null || !RemoteAudioSignalPolicy.isValid(type, payload)) {
            emit("INVALID_SIGNAL_IGNORED");
            return;
        }
        if ("AUDIO_HANGUP".equals(type)) {
            emit("REMOTE_HANGUP");
            close();
        } else if ("AUDIO_OFFER".equals(type) && !offerStarted) {
            String sdp = payload.optString("sdp", "");
            if (sdp.isEmpty()) return;
            peer.setRemoteDescription(new SdpObserverAdapter() {
                @Override public void onSetSuccess() {
                    remoteDescriptionReady = true;
                    flushCandidates();
                    peer.createAnswer(new SdpObserverAdapter() {
                        @Override public void onCreateSuccess(SessionDescription answer) {
                            peer.setLocalDescription(new SdpObserverAdapter() {
                                @Override public void onSetSuccess() {
                                    sendDescription("AUDIO_ANSWER", answer);
                                }
                                @Override public void onSetFailure(String error) {
                                    fail("Não foi possível preparar a resposta de áudio.");
                                }
                            }, answer);
                        }
                        @Override public void onCreateFailure(String error) {
                            fail("Não foi possível criar a resposta de áudio.");
                        }
                    }, new MediaConstraints());
                }
                @Override public void onSetFailure(String error) {
                    fail("A oferta de áudio recebida é inválida.");
                }
            }, new SessionDescription(SessionDescription.Type.OFFER, sdp));
        } else if ("AUDIO_ANSWER".equals(type) && offerStarted) {
            String sdp = payload.optString("sdp", "");
            if (sdp.isEmpty()) return;
            peer.setRemoteDescription(new SdpObserverAdapter() {
                @Override public void onSetSuccess() {
                    remoteDescriptionReady = true;
                    flushCandidates();
                }
                @Override public void onSetFailure(String error) {
                    fail("A resposta de áudio recebida é inválida.");
                }
            }, new SessionDescription(SessionDescription.Type.ANSWER, sdp));
        } else if ("AUDIO_ICE_CANDIDATE".equals(type)) {
            String candidate = payload.optString("candidate", "");
            if (candidate.isEmpty()) return;
            Object midValue = payload.opt("sdpMid");
            String mid = midValue == JSONObject.NULL ? null : payload.optString("sdpMid", null);
            IceCandidate ice = new IceCandidate(mid, payload.optInt("sdpMLineIndex", 0), candidate);
            if (remoteDescriptionReady) {
                peer.addIceCandidate(ice);
            } else if (pendingCandidates.size() < MAX_PENDING_ICE_CANDIDATES) {
                pendingCandidates.add(ice);
            } else {
                fail("Limite seguro de candidatos ICE excedido.");
            }
        }
    }

    private void flushCandidates() {
        for (IceCandidate candidate : pendingCandidates) peer.addIceCandidate(candidate);
        pendingCandidates.clear();
    }

    private void sendDescription(String type, SessionDescription description) {
        if (!isUsable()) return;
        JSONObject payload = new JSONObject();
        try {
            payload.put("sdp", description.description);
            signaling.send(type, payload, signalCallback());
        } catch (Exception invalid) {
            fail("Não foi possível enviar a descrição da chamada.");
        }
    }

    private RemoteAudioSignalingClient.Callback signalCallback() {
        return new RemoteAudioSignalingClient.Callback() {
            @Override public void onResult(JSONObject response) { }
            @Override public void onError(String message) {
                if (isUsable()) emit("SIGNALING_RETRY");
            }
            @Override public void onSessionEnded() {
                if (!closed) {
                    sessions.stop();
                    emit("REMOTE_SESSION_ENDED");
                    close();
                }
            }
        };
    }

    public synchronized void setMuted(boolean muted) {
        if (!isUsable() || localAudio == null) return;
        localAudio.setEnabled(!muted && audioFocusGranted);
        emit(muted ? "MUTED" : "CONNECTED");
    }

    private boolean isUsable() {
        return !closed
                && appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED
                && sessions.isActiveForSession(pairingId, System.currentTimeMillis());
    }

    private void fail(String safeMessage) {
        emit("FAILED");
        main.post(() -> listener.onError(safeMessage));
        close();
    }

    private void emit(String state) {
        main.post(() -> listener.onState(state));
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        poller.shutdownNow();
        try { signaling.hangUp(signalCallback()); } catch (Exception ignored) { }
        restoreAudioFocus();
        if (localAudio != null) { localAudio.setEnabled(false); localAudio.dispose(); localAudio = null; }
        if (audioSource != null) { audioSource.dispose(); audioSource = null; }
        if (peer != null) { peer.close(); peer.dispose(); peer = null; }
        if (factory != null) { factory.dispose(); factory = null; }
        pendingCandidates.clear();
        emit("ENDED");
    }

    private abstract static class SdpObserverAdapter implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription description) { }
        @Override public void onSetSuccess() { }
        @Override public void onCreateFailure(String error) { }
        @Override public void onSetFailure(String error) { }
    }
}
