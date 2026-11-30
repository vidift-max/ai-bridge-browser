package com.vidiftmax.aibridgebrowser.remote;

import android.os.Handler;
import android.os.Looper;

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
 * Authenticated HTTPS client for the remote-control pairing relay.
 *
 * This class only exchanges relay metadata. It never executes commands,
 * enables Accessibility, captures the screen, or approves a pairing itself.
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
    private final String bearerToken;

    public RemoteControlRelayClient(String relayBaseUrl, String bearerToken) {
        this.baseUrl = normalizeHttpsBaseUrl(relayBaseUrl);
        if (bearerToken == null || bearerToken.trim().isEmpty()) {
            throw new IllegalArgumentException("Credencial de autenticação obrigatória.");
        }
        this.bearerToken = bearerToken.trim();
    }

    public void createPairing(Callback callback) {
        post("/v1/remote/pairings", new JSONObject(), callback);
    }

    public void claimPairingCode(String code, Callback callback) {
        if (code == null || !code.matches("[A-Za-z0-9_-]{16}")) {
            throw new IllegalArgumentException("Código de pareamento inválido.");
        }
        JSONObject body = new JSONObject();
        try { body.put("pairingCode", code); }
        catch (Exception impossible) { throw new IllegalStateException(impossible); }
        post("/v1/remote/pairings/claim", body, callback);
    }

    public void pollApproval(String pairingId, Callback callback) {
        request("GET", pairingPath(pairingId) + "/request", null, callback);
    }

    public void approveLocallyAfterConfirmation(String pairingId, Callback callback) {
        // Caller must invoke this only from the positive action of a local confirmation dialog.
        post(pairingPath(pairingId) + "/approve", new JSONObject(), callback);
    }

    public void getStatus(String pairingId, Callback callback) {
        request("GET", pairingPath(pairingId), null, callback);
    }

    public void getCommands(String pairingId, long afterSequence, Callback callback) {
        if (afterSequence < 0) throw new IllegalArgumentException("Cursor inválido.");
        request("GET", pairingPath(pairingId) + "/commands?after=" + afterSequence,
                null, callback);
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
            throw new IllegalArgumentException("Identificador de pareamento inválido.");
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
                URL endpoint = new URL(baseUrl + path);
                connection = (HttpURLConnection) endpoint.openConnection();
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
                    try (OutputStream output = connection.getOutputStream()) {
                        output.write(bytes);
                    }
                }
                int status = connection.getResponseCode();
                InputStream stream = status >= 400
                        ? connection.getErrorStream() : connection.getInputStream();
                String responseText = stream == null ? "{}" : readBounded(stream);
                JSONObject response = new JSONObject(responseText);
                if (status < 200 || status >= 300) {
                    String error = response.optString("error", "");
                    String message = safeError(status, error);
                    MAIN.post(() -> callback.onError(message));
                    return;
                }
                MAIN.post(() -> callback.onResult(response));
            } catch (Exception error) {
                MAIN.post(() -> callback.onError(
                        "Relay indisponível ou resposta inválida. Nenhuma ação remota foi executada."));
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
                if (out.size() > MAX_RESPONSE_BYTES) {
                    throw new IllegalStateException("Resposta do relay excedeu o limite.");
                }
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String normalizeHttpsBaseUrl(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Endereço HTTPS do relay obrigatório.");
        }
        String candidate = value.trim();
        final java.net.URI uri;
        try { uri = new java.net.URI(candidate); }
        catch (Exception invalid) { throw new IllegalArgumentException("Endereço do relay inválido."); }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Use HTTPS válido, sem usuário, senha ou parâmetros.");
        }
        while (candidate.endsWith("/")) candidate = candidate.substring(0, candidate.length() - 1);
        return candidate;
    }

    private static String safeError(int status, String error) {
        if (status == 401) return "Credencial não autenticada no relay.";
        if (status == 403) return "Esta identidade não tem autorização para essa operação.";
        if (status == 404 || status == 410) return "Pareamento inexistente ou expirado.";
        if (status == 409) return "Estado do pareamento mudou. Atualize o painel.";
        if (status == 429) return "Limite temporário de solicitações atingido.";
        if (status >= 500) return "Relay temporariamente indisponível.";
        return "Solicitação recusada pelo relay (HTTP " + status + ").";
    }
}
