package com.vidiftmax.aibridgebrowser.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Authenticated, session-bound WebRTC signaling metadata client.
 * It does not request microphone permission, create a peer connection, or transport media.
 */
public final class RemoteAudioSignalingClient {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int TIMEOUT_MS = 8000;
    private static final int MAX_RESPONSE_BYTES = 131072;
    private static final String PREFS = "remote_audio_signal_v1";

    public interface Callback {
        void onResult(JSONObject response);
        void onError(String safeMessage);
        default void onSessionEnded() { }
    }

    private final String baseUrl;
    private final String bearerToken;
    private final String pairingId;
    private final RemoteSessionManager sessionManager;
    private final SharedPreferences preferences;
    private final String sendSequenceKey;
    private final String receiveCursorKey;

    public RemoteAudioSignalingClient(Context context, String relayBaseUrl,
                                      String bearerToken, String pairingId,
                                      RemoteSessionManager sessionManager) {
        if (context == null) throw new IllegalArgumentException("context_required");
        this.baseUrl = RemoteControlRelayConfig.normalizeHttpsBaseUrl(relayBaseUrl);
        if (bearerToken == null || bearerToken.trim().isEmpty()) {
            throw new IllegalArgumentException("Credencial de autenticação obrigatória.");
        }
        if (pairingId == null || !pairingId.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")) {
            throw new IllegalArgumentException("Identificador de sessão inválido.");
        }
        if (sessionManager == null || !sessionManager.isActiveForSession(pairingId, System.currentTimeMillis())) {
            throw new IllegalStateException("A sessão exata precisa estar aprovada localmente e ativa.");
        }
        this.bearerToken = bearerToken.trim();
        this.pairingId = pairingId;
        this.sessionManager = sessionManager;
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.sendSequenceKey = "send_sequence_" + pairingId;
        this.receiveCursorKey = "receive_cursor_" + pairingId;
    }

    /** Sends one bounded offer, answer, ICE candidate, or explicit hang-up. */
    public void send(String type, JSONObject payload, Callback callback) {
        if (callback == null) throw new IllegalArgumentException("callback_required");
        final JSONObject safePayload;
        try { safePayload = new JSONObject(payload.toString()); }
        catch (Exception invalid) { throw new IllegalArgumentException("Metadado de áudio inválido."); }
        if (!RemoteAudioSignalPolicy.isValid(type, safePayload)) {
            throw new IllegalArgumentException("Metadado de áudio inválido ou fora da lista permitida.");
        }
        EXECUTOR.execute(() -> {
            if (!sessionManager.isActiveForSession(pairingId, System.currentTimeMillis())) {
                postError(callback, "Sessão local parada, revogada ou expirada. Sinalização bloqueada.");
                return;
            }
            long sequence = preferences.getLong(sendSequenceKey, 0L) + 1L;
            JSONObject body = new JSONObject();
            try {
                body.put("type", type);
                body.put("payload", safePayload);
                body.put("sequence", sequence);
                JSONObject response = request("POST", endpoint(), body);
                int status = response.optInt("_httpStatus", 0);
                if (status == 409) {
                    reconcileSequenceConflict(callback, body, sequence);
                    return;
                }
                if (status != 202) {
                    if (RemoteAudioSignalPolicy.isTerminalSessionStatus(status)) postSessionEnded(callback);
                    else postError(callback, "O relay não aceitou o sinal de áudio.");
                    return;
                }
                preferences.edit().putLong(sendSequenceKey, sequence).apply();
                postResult(callback, response);
            } catch (Exception failure) {
                postError(callback, "Sinalização indisponível. Nenhum áudio foi transmitido.");
            }
        });
    }

    private void reconcileSequenceConflict(Callback callback, JSONObject body, long attemptedSequence) {
        try {
            long after = preferences.getLong(receiveCursorKey, 0L);
            JSONObject state = request("GET", endpoint() + "?after=" + after, null);
            int pollStatus = state.optInt("_httpStatus", 0);
            if (RemoteAudioSignalPolicy.isTerminalSessionStatus(pollStatus)) {
                postSessionEnded(callback);
                return;
            }
            long expected = state.optLong("nextSenderSequence", 0L);
            if (pollStatus != 200 || state.optBoolean("_invalidJson", false)
                    || !RemoteAudioSignalPolicy.isValidSignalPollResponse(
                            state.optString("pairingId", null), pairingId,
                            state.optJSONArray("signals") != null, expected)) {
                postError(callback, "Não foi possível reconciliar a sequência do relay.");
                return;
            }
            int resolution = RemoteAudioSignalPolicy.resolveSequenceConflict(attemptedSequence, expected);
            if (resolution == 1) {
                body.put("sequence", expected);
                JSONObject retry = request("POST", endpoint(), body);
                int retryStatus = retry.optInt("_httpStatus", 0);
                if (retryStatus == 202) {
                    preferences.edit().putLong(sendSequenceKey, expected).apply();
                    postResult(callback, retry);
                } else if (RemoteAudioSignalPolicy.isTerminalSessionStatus(retryStatus)) {
                    postSessionEnded(callback);
                } else {
                    postError(callback, "O relay não aceitou o sinal após reconciliar a sequência.");
                }
                return;
            }
            if (expected > attemptedSequence + 1L) {
                preferences.edit().putLong(sendSequenceKey, expected - 1L).apply();
            }
            postError(callback, "Conflito de sequência reconciliado; o sinal atual não foi reenviado.");
        } catch (Exception failure) {
            postError(callback, "Não foi possível reconciliar a sequência do relay.");
        }
    }

    /** Polls only the other participant's signaling metadata. */
    public void poll(Callback callback) {
        if (callback == null) throw new IllegalArgumentException("callback_required");
        EXECUTOR.execute(() -> {
            if (!sessionManager.isActiveForSession(pairingId, System.currentTimeMillis())) {
                postError(callback, "Sessão local parada, revogada ou expirada. Sinalização bloqueada.");
                return;
            }
            long after = preferences.getLong(receiveCursorKey, 0L);
            try {
                JSONObject response = request("GET", endpoint() + "?after=" + after, null);
                int status = response.optInt("_httpStatus", 0);
                if (status != 200) {
                    if (RemoteAudioSignalPolicy.isTerminalSessionStatus(status)) postSessionEnded(callback);
                    else postError(callback, "Não foi possível consultar a sinalização do áudio.");
                    return;
                }
                if (response.optBoolean("_invalidJson", false)) {
                    postError(callback, "O relay retornou uma resposta de sinalização inválida.");
                    return;
                }
                JSONArray signals = response.optJSONArray("signals");
                long serverNextSequence = response.optLong("nextSenderSequence", 0L);
                if (!RemoteAudioSignalPolicy.isValidSignalPollResponse(
                        response.optString("pairingId", null), pairingId,
                        signals != null, serverNextSequence)) {
                    postError(callback, "O relay retornou sinalização de outra sessão ou estrutura inválida.");
                    return;
                }
                long nextCursor = after;
                if (signals != null) {
                    for (int i = 0; i < signals.length(); i++) {
                        JSONObject signal = signals.optJSONObject(i);
                        if (signal != null) nextCursor = Math.max(nextCursor, signal.optLong("signalId", after));
                    }
                }
                SharedPreferences.Editor editor = preferences.edit();
                if (nextCursor > after) editor.putLong(receiveCursorKey, nextCursor);
                if (serverNextSequence > 0) {
                    long serverLastAccepted = serverNextSequence - 1L;
                    long localLastAccepted = preferences.getLong(sendSequenceKey, 0L);
                    if (serverLastAccepted > localLastAccepted) editor.putLong(sendSequenceKey, serverLastAccepted);
                }
                editor.apply();
                postResult(callback, response);
            } catch (Exception failure) {
                postError(callback, "Sinalização indisponível. A sessão de áudio permanece inativa.");
            }
        });
    }

    public void hangUp(Callback callback) {
        try { send("AUDIO_HANGUP", new JSONObject(), callback); }
        catch (IllegalArgumentException invalid) {
            if (callback != null) postError(callback, "Não foi possível encerrar a sinalização.");
        }
    }

    private String endpoint() {
        return baseUrl + "/v1/remote/pairings/" + pairingId + "/audio/signals";
    }

    private JSONObject request(String method, String endpoint, JSONObject body) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setUseCaches(false);
            connection.setRequestProperty("Authorization", "Bearer " + bearerToken);
            connection.setRequestProperty("Accept", "application/json");
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = stream == null ? "{}" : readBounded(stream);
            JSONObject response;
            try {
                response = new JSONObject(text);
            } catch (JSONException malformed) {
                response = new JSONObject();
                response.put("_invalidJson", true);
            }
            response.put("_httpStatus", status);
            return response;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readBounded(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                if (out.size() > MAX_RESPONSE_BYTES) throw new IllegalStateException("response_too_large");
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void postResult(Callback callback, JSONObject response) {
        MAIN.post(() -> callback.onResult(response));
    }

    private static void postError(Callback callback, String message) {
        MAIN.post(() -> callback.onError(message));
    }

    private static void postSessionEnded(Callback callback) {
        MAIN.post(callback::onSessionEnded);
    }
}
