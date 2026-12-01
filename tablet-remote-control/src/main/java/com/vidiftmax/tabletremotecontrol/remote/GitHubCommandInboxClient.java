package com.vidiftmax.tabletremotecontrol.remote;

import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Read-only GitHub command inbox.
 *
 * This is a transport adapter for the supported GitHub connector path:
 * GPT-6 can publish a bounded command document through the GitHub connector,
 * while the tablet companion reads that document with a read-only credential.
 *
 * It never writes to GitHub and never accepts an arbitrary URL, which keeps
 * the adapter from becoming a generic network proxy.
 */
public final class GitHubCommandInboxClient {
    public interface Callback {
        void onResult(JSONObject response);
        void onError(String safeMessage);
    }

    private static final String API_ROOT = "https://api.github.com/repos/";
    private static final String API_VERSION = "2026-03-10";
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 8000;
    private static final int MAX_DOCUMENT_BYTES = 128 * 1024;
    // GitHub's base64 Contents response is about 4/3 the decoded document size.
    private static final int MAX_API_RESPONSE_BYTES = 192 * 1024;

    private final GitHubCommandInboxConfig config;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public GitHubCommandInboxClient(GitHubCommandInboxConfig config) {
        if (config == null) throw new IllegalArgumentException("config required");
        this.config = config;
    }

    public void getCommands(Callback callback) {
        if (callback == null) throw new IllegalArgumentException("callback required");
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String path = encodePath(config.path);
                String branch = URLEncoder.encode(config.branch, "UTF-8").replace("+", "%20");
                URL url = new URL(API_ROOT + encodeSegment(config.owner) + "/"
                        + encodeSegment(config.repository) + "/contents/" + path
                        + "?ref=" + branch);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
                connection.setReadTimeout(READ_TIMEOUT_MS);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("Accept", "application/vnd.github.object+json");
                connection.setRequestProperty("Authorization", "Bearer " + config.bearerToken);
                connection.setRequestProperty("X-GitHub-Api-Version", API_VERSION);
                connection.setRequestProperty("User-Agent", "AI-Bridge-Tablet-Companion");

                int status = connection.getResponseCode();
                if (status != HttpURLConnection.HTTP_OK) {
                    callback.onError("GitHub inbox unavailable (HTTP " + status + ").");
                    return;
                }

                String body = readBounded(connection.getInputStream());
                JSONObject document = new JSONObject(body);
                if (!"file".equals(document.optString("type", ""))) {
                    callback.onError("GitHub inbox response is not a file.");
                    return;
                }
                String encoding = document.optString("encoding", "");
                String content = document.optString("content", "");
                if (!"base64".equalsIgnoreCase(encoding) || content.isEmpty()) {
                    callback.onError("GitHub inbox content is unavailable.");
                    return;
                }

                byte[] decoded = Base64.decode(content.replaceAll("\\s", ""), Base64.DEFAULT);
                if (decoded.length > MAX_DOCUMENT_BYTES) {
                    callback.onError("GitHub inbox command document is too large.");
                    return;
                }
                callback.onResult(new JSONObject(new String(decoded, StandardCharsets.UTF_8)));
            } catch (Exception ignored) {
                callback.onError("GitHub inbox read failed.");
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private static String encodeSegment(String value) throws Exception {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
    }

    private static String encodePath(String value) throws Exception {
        String[] segments = value.split("/");
        StringBuilder out = new StringBuilder();
        for (String segment : segments) {
            if (segment.isEmpty()) throw new IllegalArgumentException("empty path segment");
            if (out.length() > 0) out.append('/');
            out.append(encodeSegment(segment));
        }
        return out.toString();
    }

    private static String readBounded(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_API_RESPONSE_BYTES) throw new IllegalArgumentException("response too large");
                out.write(buffer, 0, read);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
