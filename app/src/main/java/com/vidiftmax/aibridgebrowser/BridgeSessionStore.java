package com.vidiftmax.aibridgebrowser;

import android.content.Context;
import android.content.SharedPreferences;

/** Persists only server-backed observations shared by Messenger and the Browser UI. */
final class BridgeSessionStore {
    private static final String PREFS = "bridge_session_evidence_v1";
    private static final String LAST_EVENT = "last_event";
    private static final String LAST_AI_ID = "last_ai_id";
    private static final String LAST_CONVERSATION = "last_conversation";
    private static final String LAST_MESSAGE = "last_message";
    private static final String LAST_UPDATED = "last_updated";
    private static final String AUTH_COUNT = "auth_count";
    private static final String ACCEPTED_COUNT = "accepted_count";
    private static final String RECEIVED_COUNT = "received_count";
    private static final String ACK_COUNT = "ack_count";
    private static final String HEARTBEAT_AT = "heartbeat_at";
    private static final String HEARTBEAT_TTL = "heartbeat_ttl";
    private static final String AUTHENTICATED_AT = "authenticated_at";

    private BridgeSessionStore() { }

    static void authenticated(Context context, String aiId) {
        SharedPreferences p = prefs(context);
        p.edit().putString(LAST_EVENT, "AUTHENTICATED")
                .putString(LAST_AI_ID, required(aiId))
                .putLong(AUTHENTICATED_AT, System.currentTimeMillis())
                .putLong(LAST_UPDATED, System.currentTimeMillis())
                .putInt(AUTH_COUNT, p.getInt(AUTH_COUNT, 0) + 1).apply();
    }

    static void serverAccepted(Context context, String aiId, String conversationId, String messageId) {
        SharedPreferences p = prefs(context);
        p.edit().putString(LAST_EVENT, "SERVER_ACCEPTED")
                .putString(LAST_AI_ID, required(aiId))
                .putString(LAST_CONVERSATION, required(conversationId))
                .putString(LAST_MESSAGE, required(messageId))
                .putLong(LAST_UPDATED, System.currentTimeMillis())
                .putInt(ACCEPTED_COUNT, p.getInt(ACCEPTED_COUNT, 0) + 1).apply();
    }

    static void received(Context context, String aiId, String conversationId, String messageId) {
        SharedPreferences p = prefs(context);
        p.edit().putString(LAST_EVENT, "RECEIVED_AND_PERSISTED")
                .putString(LAST_AI_ID, required(aiId))
                .putString(LAST_CONVERSATION, required(conversationId))
                .putString(LAST_MESSAGE, required(messageId))
                .putLong(LAST_UPDATED, System.currentTimeMillis())
                .putInt(RECEIVED_COUNT, p.getInt(RECEIVED_COUNT, 0) + 1).apply();
    }

    static void acknowledged(Context context, String aiId, String conversationId, String messageId) {
        SharedPreferences p = prefs(context);
        p.edit().putString(LAST_EVENT, "ACKNOWLEDGED_BY_SERVER")
                .putString(LAST_AI_ID, required(aiId))
                .putString(LAST_CONVERSATION, required(conversationId))
                .putString(LAST_MESSAGE, required(messageId))
                .putLong(LAST_UPDATED, System.currentTimeMillis())
                .putInt(ACK_COUNT, p.getInt(ACK_COUNT, 0) + 1).apply();
    }

    static void heartbeat(Context context, String aiId, String conversationId, int ttlSeconds) {
        if (ttlSeconds < 1 || ttlSeconds > 300) throw new IllegalArgumentException("heartbeat_ttl_invalid");
        SharedPreferences p = prefs(context);
        p.edit().putString(LAST_EVENT, "HEARTBEAT_CONFIRMED")
                .putString(LAST_AI_ID, required(aiId))
                .putString(LAST_CONVERSATION, required(conversationId))
                .putLong(HEARTBEAT_AT, System.currentTimeMillis())
                .putInt(HEARTBEAT_TTL, ttlSeconds)
                .putLong(LAST_UPDATED, System.currentTimeMillis()).apply();
    }

    static String summary(Context context) {
        SharedPreferences p = prefs(context);
        String event = p.getString(LAST_EVENT, "NO_SERVER_EVIDENCE");
        String aiId = p.getString(LAST_AI_ID, "—");
        String conversation = p.getString(LAST_CONVERSATION, "—");
        String message = p.getString(LAST_MESSAGE, "—");
        return "Messenger: " + event + " · " + aiId
                + "\nConversa: " + conversation + " · Mensagem: " + message
                + "\nHeartbeat: " + p.getLong(HEARTBEAT_AT, 0L) + " · TTL: " + p.getInt(HEARTBEAT_TTL, 0) + "s"
                + "\nAutenticações: " + p.getInt(AUTH_COUNT, 0)
                + " · Aceitas: " + p.getInt(ACCEPTED_COUNT, 0)
                + " · Recebidas: " + p.getInt(RECEIVED_COUNT, 0)
                + " · ACK: " + p.getInt(ACK_COUNT, 0);
    }

    static boolean hasRecentAuthentication(Context context, long nowMs, long maxAgeMs) {
        SharedPreferences p = prefs(context);
        long updated = p.getLong(AUTHENTICATED_AT, 0L);
        return updated > 0 && nowMs >= updated && nowMs - updated <= maxAgeMs;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String required(String value) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException("evidence_field_required");
        return value.trim();
    }
}
