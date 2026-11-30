package com.vidiftmax.tabletremotecontrol.remote;

import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Write-only publisher for a dedicated private receipt repository.
 *
 * This client has no arbitrary URL, GET, update, delete, or command-dispatch
 * method. It must use a separate credential restricted to Contents: write
 * on a repository dedicated exclusively to tablet receipts.
 */
public final class GitHubReceiptPublisher {
    public interface Callback {
        void onPublished(String path);
        void onError(String safeMessage);
    }

    private static final String API_ROOT = "https://api.github.com/repos/";
    private static final String API_VERSION = "2026-03-10";
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 8000;
    private static final int MAX_RESPONSE_BYTES = 8192;

    private final String owner;
    private final String repository;
    private final String branch;
    private final String rootPath;
    private final String deviceId;
    private final GitHubReceiptCredentials credentials;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public GitHubReceiptPublisher(String owner, String repository, String branch,
                                  String rootPath, String deviceId,
                                  GitHubReceiptCredentials credentials) {
        GitHubReceiptPolicy.validateTarget(owner, repository, branch, rootPath, deviceId);
        if (credentials == null) throw new IllegalArgumentException("receipt credentials required");
        this.owner = owner;
        this.repository = repository;
        this.branch = branch;
        this.rootPath = rootPath;
        this.deviceId = deviceId;
        this.credentials = credentials;
    }

    /** Publishes only allow-listed, non-sensitive command status fields. */
    public void publishReceipt(String pairingId, long sequence, String commandId,
                               String result, String errorCode, long createdAtEpochSeconds,
                               Callback callback) {
        if (callback == null) throw new IllegalArgumentException("callback required");
        GitHubReceiptPolicy.validateReceiptFields(pairingId, sequence, commandId,
                result, errorCode, createdAtEpochSeconds);
        try {
            JSONObject receipt = new JSONObject();
            receipt.put("schemaVersion", 1);
            receipt.put("deviceId", deviceId);
            receipt.put("pairingId", pairingId);
            receipt.put("sequence", sequence);
            receipt.put("commandId", commandId);
            receipt.put("result", result);
            receipt.put("errorCode", errorCode == null ? JSONObject.NULL : errorCode);
            receipt.put("createdAtEpochSeconds", createdAtEpochSeconds);
            byte[] bytes = receipt.toString().getBytes(StandardCharsets.UTF_8);
            GitHubReceiptPolicy.requireReceiptJson(bytes);
            publish("json", bytes, callback);
        } catch (Exception invalid) {
            throw new IllegalArgumentException("receipt could not be encoded");
        }
    }

    /** Publishes one PNG frame only with a fresh, one-use Android consent capability. */
    public void publishPng(byte[] png, OwnerApprovedScreenCapture consent, Callback callback) {
        if (callback == null || consent == null) {
            throw new IllegalArgumentException("screen capture consent and callback required");
        }
        if (!consent.consume()) throw new SecurityException("screen capture consent already consumed");
        GitHubReceiptPolicy.requirePng(png);
        publish("png", png, callback);
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private void publish(String extension, byte[] bytes, Callback callback) {
        final byte[] snapshot = bytes.clone();
        executor.execute(() -> {
            HttpURLConnection connection = null;
            String path = rootPath + "/" + deviceId + "/"
                    + System.currentTimeMillis() + "-" + UUID.randomUUID() + "." + extension;
            try {
                String token = credentials.getBearerToken();
                if (!GitHubReceiptPolicy.isValidBearerToken(token)) {
                    throw new SecurityException("receipt credential unavailable");
                }
                String encodedPath = encodePath(path);
                URL url = new URL(API_ROOT + encodeSegment(owner) + "/"
                        + encodeSegment(repository) + "/contents/" + encodedPath);
                JSONObject request = new JSONObject();
                request.put("message", "tablet receipt " + deviceId);
                request.put("content", Base64.encodeToString(snapshot, Base64.NO_WRAP));
                request.put("branch", branch);

                byte[] requestBytes = request.toString().getBytes(StandardCharsets.UTF_8);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("PUT");
                connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                connection.setReadTimeout(READ_TIMEOUT_MS);
                connection.setUseCaches(false);
                connection.setInstanceFollowRedirects(false);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(requestBytes.length);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.setRequestProperty("X-GitHub-Api-Version", API_VERSION);
                connection.setRequestProperty("User-Agent", "AI-Bridge-Tablet-Receipt");
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(requestBytes);
                }

                int status = connection.getResponseCode();
                InputStream response = status >= 400
                        ? connection.getErrorStream() : connection.getInputStream();
                if (response != null) readBounded(response);
                if (status != HttpURLConnection.HTTP_CREATED) {
                    callback.onError("Receipt repository rejected upload (HTTP " + status + ").");
                    return;
                }
                callback.onPublished(path);
            } catch (Exception failure) {
                callback.onError("Receipt upload failed; no command credential was used.");
            } finally {
                if (connection != null) connection.disconnect();
                java.util.Arrays.fill(snapshot, (byte) 0);
            }
        });
    }

    private static String encodeSegment(String value) throws Exception {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
    }

    private static String encodePath(String value) throws Exception {
        String[] segments = value.split("/");
        StringBuilder out = new StringBuilder();
        for (String segment : segments) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                throw new IllegalArgumentException("receipt path invalid");
            }
            if (out.length() > 0) out.append('/');
            out.append(encodeSegment(segment));
        }
        return out.toString();
    }

    private static void readBounded(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                if (out.size() + read > MAX_RESPONSE_BYTES) {
                    throw new IllegalStateException("receipt response too large");
                }
                out.write(buffer, 0, read);
            }
        }
    }
}
