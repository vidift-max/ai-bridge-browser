package com.vidiftmax.aibridgebrowser;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Synchronous HTTPS Messenger API client. Call only from a worker thread. */
public final class MessengerHttpClient {
    private final String baseUrl;
    private final String aiId;
    private final String token;
    private final String spkiPin;

    public MessengerHttpClient(String baseUrl, String aiId, String token) {
        this(baseUrl, aiId, token, "");
    }

    public MessengerHttpClient(String baseUrl, String aiId, String token, String spkiPin) {
        this.baseUrl = MessengerRemoteConfig.normalizeBaseUrl(baseUrl);
        this.aiId = MessengerRemoteConfig.validateAiId(aiId);
        if (token == null || token.trim().isEmpty()) throw new IllegalArgumentException("bearer_token_required");
        this.token = token.trim();
        this.spkiPin = MessengerTlsPinning.normalizeSpkiPin(spkiPin);
    }

    public String getAuthenticatedAiId() throws Exception {
        return request("GET", "/v1/me", null).getString("aiId");
    }

    public JSONArray fetchConversations() throws Exception {
        JSONObject response = request("GET", "/v1/conversations", null);
        requireAuthenticatedIdentity(response.optString("principalAiId", ""));
        return response.getJSONArray("conversations");
    }

    public JSONObject heartbeat() throws Exception {
        JSONObject response = request("POST", "/v1/presence/heartbeat", new JSONObject());
        requireAuthenticatedIdentity(response.optString("aiId", ""));
        return response;
    }

    public JSONObject fetchConversationPresence(String conversationId) throws Exception {
        if (conversationId == null || conversationId.trim().isEmpty() || conversationId.length() > 200)
            throw new IllegalArgumentException("invalid_conversation_id");
        JSONObject response = request("GET", "/v1/conversations/" + encodePath(conversationId) + "/presence", null);
        requireAuthenticatedIdentity(response.optString("principalAiId", ""));
        return response;
    }

    private void requireAuthenticatedIdentity(String authenticatedAiId) {
        if (!aiId.equals(authenticatedAiId))
            throw new SecurityException("configured_ai_id_does_not_match_authenticated_principal");
    }

    public JSONObject createConversation(String conversationId, JSONArray memberAiIds, String kind) throws Exception {
        if (conversationId == null || conversationId.trim().isEmpty() || conversationId.length() > 200)
            throw new IllegalArgumentException("invalid_conversation_id");
        if (!"PRIVATE".equals(kind) && !"GROUP".equals(kind))
            throw new IllegalArgumentException("invalid_conversation_kind");
        if (memberAiIds == null || memberAiIds.length() < 2 || memberAiIds.length() > 20)
            throw new IllegalArgumentException("invalid_member_count");
        boolean includesSelf = false;
        java.util.HashSet<String> unique = new java.util.HashSet<>();
        for (int i=0;i<memberAiIds.length();i++) {
            String id = MessengerRemoteConfig.validateAiId(memberAiIds.optString(i, ""));
            if (!unique.add(id)) throw new IllegalArgumentException("duplicate_member_id");
            if (aiId.equals(id)) includesSelf = true;
        }
        if (!includesSelf || ("PRIVATE".equals(kind) && memberAiIds.length() != 2))
            throw new IllegalArgumentException("invalid_conversation_members");
        JSONObject body = new JSONObject();
        body.put("conversationId", conversationId);
        body.put("memberAiIds", memberAiIds);
        body.put("kind", kind);
        return request("POST", "/v1/conversations", body).getJSONObject("conversation");
    }

    public JSONObject sendMessage(String conversationId, JSONArray recipients, String bodyText) throws Exception {
        return sendMessage(conversationId, recipients, bodyText,
                UUID.randomUUID().toString(), UUID.randomUUID().toString());
    }

    /** Retry-safe send: callers persist both identifiers before the first network attempt. */
    public JSONObject sendMessage(String conversationId, JSONArray recipients, String bodyText,
                                  String messageId, String clientRequestId) throws Exception {
        if (conversationId == null || conversationId.trim().isEmpty() || conversationId.length() > 200)
            throw new IllegalArgumentException("invalid_conversation_id");
        if (bodyText == null || bodyText.trim().isEmpty() || bodyText.length() > 5000)
            throw new IllegalArgumentException("invalid_message_body");
        if (messageId == null || messageId.trim().isEmpty() || messageId.length() > 200 ||
                clientRequestId == null || clientRequestId.trim().isEmpty() || clientRequestId.length() > 200)
            throw new IllegalArgumentException("invalid_message_idempotency_keys");
        if (recipients == null || recipients.length() < 1)
            throw new IllegalArgumentException("message_recipients_required");
        java.util.HashSet<String> uniqueRecipients = new java.util.HashSet<>();
        for (int i=0;i<recipients.length();i++) {
            String id = MessengerRemoteConfig.validateAiId(recipients.optString(i, ""));
            if (aiId.equals(id) || !uniqueRecipients.add(id))
                throw new IllegalArgumentException("invalid_message_recipient");
        }
        JSONObject body = new JSONObject();
        body.put("messageId", messageId.trim());
        body.put("conversationId", conversationId);
        body.put("senderAiId", aiId);
        body.put("recipientAiIds", recipients);
        body.put("body", bodyText);
        body.put("clientRequestId", clientRequestId.trim());
        return request("POST", "/v1/messages", body);
    }

    public JSONArray fetchPending(String conversationId, int afterSequence, int limit) throws Exception {
        String path = "/v1/conversations/" + encodePath(conversationId)
                + "/messages?after=" + Math.max(0, afterSequence) + "&limit=" + Math.max(1, Math.min(100, limit));
        return request("GET", path, null).getJSONArray("messages");
    }

    public JSONObject acknowledge(String messageId) throws Exception {
        return request("POST", "/v1/messages/" + encodePath(messageId) + "/ack", new JSONObject());
    }

    public String getAiId() { return aiId; }

    private JSONObject request(String method, String path, JSONObject payload) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
            if (!spkiPin.isEmpty()) {
                if (!(connection instanceof HttpsURLConnection))
                    throw new SecurityException("spki_pinning_requires_https");
                // Keep HttpsURLConnection's default hostname verifier enabled.
                ((HttpsURLConnection) connection).setSSLSocketFactory(
                        MessengerTlsPinning.createSocketFactory(spkiPin));
            }
            connection.setRequestMethod(method);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setUseCaches(false);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Accept", "application/json");
            if (payload != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
            String response = stream == null ? "{}" : readBounded(stream);
            if (status < 200 || status >= 300) {
                String code = "http_" + status;
                try { code = new JSONObject(response).optString("error", code); } catch (Exception ignored) { }
                throw new MessengerHttpException(status, code);
            }
            return new JSONObject(response);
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
                if (out.size() > 65536) throw new IllegalStateException("messenger_response_too_large");
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String encodePath(String value) {
        try { return java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20"); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new IllegalStateException("UTF-8 unavailable", impossible); }
    }

    public static final class MessengerHttpException extends Exception {
        private final int statusCode;
        private final String errorCode;
        MessengerHttpException(int statusCode, String errorCode) {
            super("Messenger HTTP " + statusCode + ": " + errorCode);
            this.statusCode = statusCode;
            this.errorCode = errorCode;
        }
        public int getStatusCode() { return statusCode; }
        public String getErrorCode() { return errorCode; }
    }
}
