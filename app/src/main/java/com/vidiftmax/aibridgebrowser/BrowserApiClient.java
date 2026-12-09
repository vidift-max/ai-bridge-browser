package com.vidiftmax.aibridgebrowser;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Read-only client for the AI Bridge Browser API foundation.
 * Call from a worker thread. Sends no credentials or device identifiers.
 */
public final class BrowserApiClient {
    private static final int MAX_RESPONSE_BYTES = 16384;
    private final String baseUrl;

    public BrowserApiClient(String baseUrl) {
        this.baseUrl = BrowserApiConfig.normalizeBaseUrl(baseUrl);
    }

    public HealthResult checkHealth() throws BrowserApiException {
        return get("/healthz", false);
    }

    public HealthResult checkReadiness() throws BrowserApiException {
        return get("/readyz", true);
    }

    private HealthResult get(String path, boolean readiness) throws BrowserApiException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = stream == null ? "{}" : readBounded(stream);
            if (status < 200 || status >= 300) {
                throw new BrowserApiException(status, "api_http_" + status);
            }
            JSONObject json = new JSONObject(body);
            if (!json.optBoolean("ok", false)
                    || !"ai-bridge-browser-api".equals(json.optString("service"))) {
                throw new BrowserApiException(status, "invalid_api_response");
            }
            String database = readiness ? json.optString("database", "unknown") : "not_checked";
            if (readiness && !"connected".equals(database)) {
                throw new BrowserApiException(status, "database_not_ready");
            }
            return new HealthResult(true, readiness, database, status);
        } catch (BrowserApiException error) {
            throw error;
        } catch (Exception error) {
            throw new BrowserApiException(-1, "api_unreachable");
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
                if (out.size() > MAX_RESPONSE_BYTES) {
                    throw new IllegalStateException("api_response_too_large");
                }
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static final class HealthResult {
        private final boolean healthy;
        private final boolean readinessChecked;
        private final String database;
        private final int httpStatus;

        HealthResult(boolean healthy, boolean readinessChecked, String database, int httpStatus) {
            this.healthy = healthy;
            this.readinessChecked = readinessChecked;
            this.database = database;
            this.httpStatus = httpStatus;
        }
        public boolean isHealthy() { return healthy; }
        public boolean isReadinessChecked() { return readinessChecked; }
        public String getDatabase() { return database; }
        public int getHttpStatus() { return httpStatus; }
    }

    public static final class BrowserApiException extends Exception {
        private final int httpStatus;
        private final String errorCode;

        BrowserApiException(int httpStatus, String errorCode) {
            super(errorCode);
            this.httpStatus = httpStatus;
            this.errorCode = errorCode;
        }
        public int getHttpStatus() { return httpStatus; }
        public String getErrorCode() { return errorCode; }
    }
}
