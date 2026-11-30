package com.vidiftmax.tabletremotecontrol.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** HTTPS-only audio signaling metadata client. Audio media never passes through the relay. */
public final class AudioSignalingClient {
    public interface Callback {
        void onResult(JSONObject response);
        void onError(String safeMessage);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int TIMEOUT_MS = 8000;
    // Covers 50 bounded 16 KiB relay signals plus JSON envelope overhead.
    private static final int MAX_RESPONSE_BYTES = 1_000_000;

    private final String endpoint;
    private final String pairingId;
    private final RelayCredentials credentials;
    private final SharedPreferences preferences;
    private final String sendKey;
    private final String cursorKey;

    public AudioSignalingClient(Context context, String relayUrl,
                                RelayCredentials credentials, String pairingId) {
        if (context == null || credentials == null) {
            throw new IllegalArgumentException("audio_signal_dependencies_required");
        }
        String base = RemoteControlRelayConfig.normalizeHttpsBaseUrl(relayUrl);
        if (pairingId == null || !pairingId.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")) {
            throw new IllegalArgumentException("invalid_pairing_id");
        }
        this.endpoint = base + "/v1/remote/pairings/" + pairingId + "/audio/signals";
        this.pairingId = pairingId;
        this.credentials = credentials;
        this.preferences = context.getApplicationContext()
                .getSharedPreferences("tablet_remote_audio_signaling", Context.MODE_PRIVATE);
        this.sendKey = "send_" + pairingId;
        this.cursorKey = "cursor_" + pairingId;
    }

    public void send(String type, JSONObject payload, Callback callback) {
        if (callback == null || !AudioSignalPolicy.valid(type, payload)) {
            throw new IllegalArgumentException("invalid_audio_signal");
        }
        final JSONObject safePayload;
        try { safePayload = new JSONObject(payload.toString()); }
        catch (Exception invalid) { throw new IllegalArgumentException("invalid_audio_signal"); }
        EXECUTOR.execute(() -> {
            try {
                long sequence = preferences.getLong(sendKey, 0L) + 1L;
                JSONObject body = new JSONObject();
                body.put("type", type);
                body.put("payload", safePayload);
                body.put("sequence", sequence);
                JSONObject response = request("POST", endpoint, body);
                int status = response.optInt("_httpStatus", 0);
                if (status != 202) {
                    postError(callback, status == 410
                            ? "Sessão de áudio encerrada pelo relay."
                            : "Relay recusou a sinalização de áudio (HTTP " + status + ").");
                    return;
                }
                if (!preferences.edit().putLong(sendKey, sequence).commit()) {
                    postError(callback, "Não foi possível confirmar a sequência local de áudio.");
                    return;
                }
                postResult(callback, response);
            } catch (Exception failure) {
                postError(callback, "Sinalização de áudio indisponível.");
            }
        });
    }

    public void poll(Callback callback) {
        if (callback == null) throw new IllegalArgumentException("callback_required");
        EXECUTOR.execute(() -> {
            try {
                long after = preferences.getLong(cursorKey, 0L);
                JSONObject response = request("GET", endpoint + "?after=" + after, null);
                int status = response.optInt("_httpStatus", 0);
                if (status != 200 || response.optBoolean("_invalidJson", false)
                        || !pairingId.equals(response.optString("pairingId", null))) {
                    postError(callback, status == 410
                            ? "Sessão de áudio encerrada pelo relay."
                            : "Resposta de sinalização de áudio inválida.");
                    return;
                }
                JSONArray signals = response.optJSONArray("signals");
                if (signals == null) {
                    postError(callback, "Fila de sinalização de áudio inválida.");
                    return;
                }
                long nextCursor = after;
                for (int i = 0; i < signals.length(); i++) {
                    JSONObject signal = signals.optJSONObject(i);
                    if (signal == null || signal.optLong("signalId", -1) <= nextCursor
                            || !AudioSignalPolicy.valid(signal.optString("type", ""),
                            signal.optJSONObject("payload"))) {
                        postError(callback, "Sinalização de áudio inválida ou repetida.");
                        return;
                    }
                    nextCursor = signal.optLong("signalId");
                }
                long nextSenderSequence = response.optLong("nextSenderSequence", -1L);
                if (nextSenderSequence <= 0 || nextSenderSequence > Long.MAX_VALUE - 1) {
                    postError(callback, "Sequência do emissor de áudio inválida.");
                    return;
                }
                SharedPreferences.Editor editor = preferences.edit()
                        .putLong(sendKey, nextSenderSequence - 1L);
                if (nextCursor > after) editor.putLong(cursorKey, nextCursor);
                if (!editor.commit()) {
                    postError(callback, "Não foi possível confirmar o cursor/sequência de áudio.");
                    return;
                }
                postResult(callback, response);
            } catch (Exception failure) {
                postError(callback, "Não foi possível consultar a sinalização de áudio.");
            }
        });
    }

    private JSONObject request(String method, String url, JSONObject body) throws Exception {
        HttpURLConnection connection = null;
        try {
            String bearer = credentials.getBearerToken();
            if (!RelayBearerTokenPolicy.isValid(bearer)) throw new SecurityException("credential_unavailable");
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Authorization", "Bearer " + bearer);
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
            try { response = new JSONObject(text); }
            catch (Exception malformed) { response = new JSONObject(); response.put("_invalidJson", true); }
            response.put("_httpStatus", status);
            return response;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String readBounded(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048];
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
}