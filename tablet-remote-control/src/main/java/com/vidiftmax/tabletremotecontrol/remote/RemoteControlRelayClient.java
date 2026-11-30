package com.vidiftmax.tabletremotecontrol.remote;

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
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * HTTPS relay metadata client. It never approves a pairing by itself and never
 * executes remote commands. Callers must keep all commands inert until local
 * consent, session state, lease, sequence and payload checks have passed.
 */
public final class RemoteControlRelayClient {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int MAX_RESPONSE_BYTES = 32768;
    private static final int TIMEOUT_MS = 8000;

    public interface Callback {
        void onResult(JSONObject response);
        void onError(String safeMessage);
    }

    private final String baseUrl;
    private final RelayCredentials credentials;

    public RemoteControlRelayClient(String relayBaseUrl, RelayCredentials credentials) {
        this.baseUrl = RemoteControlRelayConfig.normalizeHttpsBaseUrl(relayBaseUrl);
        if (credentials == null) throw new IllegalArgumentException("Credential provider required");
        this.credentials = credentials;
    }

    public void createPairing(Callback callback) {
        post("/v1/remote/pairings", new JSONObject(), callback);
    }

    public void claimPairingCode(String code, Callback callback) {
        if (code == null || !code.matches("[A-Za-z0-9_-]{16}")) {
            throw new IllegalArgumentException("Invalid pairing code");
        }
        JSONObject body = new JSONObject();
        try { body.put("pairingCode", code); }
        catch (Exception impossible) { throw new IllegalStateException(impossible); }
        post("/v1/remote/pairings/claim", body, callback);
    }

    public void pollApproval(String pairingId, Callback callback) {
        request("GET", pairingPath(pairingId) + "/request", null, callback);
    }

    /** Invoke only from the positive action of a visible local confirmation UI. */
    public void approveAfterLocalConfirmation(String pairingId, Callback callback) {
        post(pairingPath(pairingId) + "/approve", new JSONObject(), callback);
    }

    public void getStatus(String pairingId, Callback callback) {
        request("GET", pairingPath(pairingId), null, callback);
    }

    public void getCommands(String pairingId, long afterSequence, Callback callback) {
        if (afterSequence < 0) throw new IllegalArgumentException("Invalid sequence cursor");
        request("GET", pairingPath(pairingId) + "/commands?after=" + afterSequence, null, callback);
    }

    public void enqueueCommand(String pairingId, long sequence, String type,
                               JSONObject payload, Callback callback) {
        if (sequence < 1 || type == null || payload == null) {
            throw new IllegalArgumentException("Invalid command envelope");
        }
        JSONObject body = new JSONObject();
        try {
            body.put("commandId", UUID.randomUUID().toString());
            body.put("sequence", sequence);
            body.put("type", type);
            body.put("payload", payload);
        } catch (Exception impossible) { throw new IllegalStateException(impossible); }
        post(pairingPath(pairingId) + "/commands", body, callback);
    }

    public void stop(String pairingId, Callback callback) {
        post(pairingPath(pairingId) + "/stop", new JSONObject(), callback);
    }

    public void revoke(String pairingId, Callback callback) {
        post(pairingPath(pairingId) + "/revoke", new JSONObject(), callback);
    }

    private static String pairingPath(String pairingId) {
        if (pairingId == null || !pairingId.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")) {
            throw new IllegalArgumentException("Invalid pairing identifier");
        }
        return "/v1/remote/pairings/" + pairingId;
    }

    private void post(String path, JSONObject body, Callback callback) {
        request("POST", path, body, callback);
    }

    private void request(String method, String path, JSONObject body, Callback callback) {
        if (callback == null) throw new IllegalArgumentException("callback_required");
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String bearer = credentials.getBearerToken();
                if (bearer == null || !bearer.matches("[^\\s]{20,512}")) {
                    throw new IllegalStateException("Credential unavailable");
                }
                URL endpoint = new URL(baseUrl + path);
                connection = (HttpURLConnection) endpoint.openConnection();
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
                JSONObject response = new JSONObject(text);
                if (status < 200 || status >= 300) {
                    MAIN.post(() -> callback.onError(safeError(status)));
                } else {
                    MAIN.post(() -> callback.onResult(response));
                }
            } catch (Exception ignored) {
                MAIN.post(() -> callback.onError(
                        "Relay indisponível ou credencial não configurada. Nenhum comando foi executado."));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private static String readBounded(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                if (out.size() > MAX_RESPONSE_BYTES) throw new IllegalStateException("Response too large");
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String safeError(int status) {
        if (status == 401) return "Credencial não autenticada no relay.";
        if (status == 403) return "Identidade sem autorização para esta operação.";
        if (status == 404 || status == 410) return "Pareamento inexistente ou expirado.";
        if (status == 409) return "Estado do pareamento mudou; atualize o painel.";
        if (status == 429) return "Limite temporário de solicitações atingido.";
        if (status >= 500) return "Relay temporariamente indisponível.";
        return "Solicitação recusada pelo relay (HTTP " + status + ").";
    }
}
