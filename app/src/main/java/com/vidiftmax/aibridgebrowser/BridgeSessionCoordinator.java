package com.vidiftmax.aibridgebrowser;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Local, evidence-oriented coordinator for the first two AI Bridge participants.
 * It records observations only; it does not claim network connectivity or send messages.
 */
final class BridgeSessionCoordinator {
    static final int MAX_ACTIVE_PARTICIPANTS = 2;
    static final long DEFAULT_PRESENCE_TTL_MS = 60_000L;

    enum Connectivity { UNKNOWN, AUTHENTICATED, SERVICE_REACHABLE, ONLINE }
    enum Delivery { CREATED, SERVER_ACCEPTED, RECEIVED, ACKNOWLEDGED }

    static final class Participant {
        final String aiId;
        final String providerSubject;
        final boolean identityRegistered;
        final Connectivity connectivity;
        final long lastVerifiedAtMs;

        Participant(String aiId, String providerSubject, boolean identityRegistered,
                    Connectivity connectivity, long lastVerifiedAtMs) {
            this.aiId = aiId;
            this.providerSubject = providerSubject;
            this.identityRegistered = identityRegistered;
            this.connectivity = connectivity;
            this.lastVerifiedAtMs = lastVerifiedAtMs;
        }

        boolean isOnline(long nowMs, long ttlMs) {
            return connectivity == Connectivity.ONLINE && lastVerifiedAtMs > 0
                    && nowMs >= lastVerifiedAtMs && nowMs - lastVerifiedAtMs <= ttlMs;
        }
    }

    static final class MessageReceipt {
        final String messageId;
        final String conversationId;
        final String senderAiId;
        final String recipientAiId;
        final Delivery delivery;

        MessageReceipt(String messageId, String conversationId, String senderAiId,
                       String recipientAiId, Delivery delivery) {
            this.messageId = messageId;
            this.conversationId = conversationId;
            this.senderAiId = senderAiId;
            this.recipientAiId = recipientAiId;
            this.delivery = delivery;
        }
    }

    private final Map<String, Participant> participants = new LinkedHashMap<>();
    private final Map<String, MessageReceipt> messages = new LinkedHashMap<>();

    synchronized boolean registerParticipant(String aiId, String providerSubject,
                                               boolean identityRegistered) {
        require(aiId, "aiId");
        require(providerSubject, "providerSubject");
        if (participants.containsKey(aiId) || participants.size() >= MAX_ACTIVE_PARTICIPANTS) {
            return false;
        }
        participants.put(aiId, new Participant(aiId, providerSubject, identityRegistered,
                Connectivity.UNKNOWN, 0L));
        return true;
    }

    synchronized boolean observeConnectivity(String aiId, Connectivity connectivity, long verifiedAtMs) {
        require(aiId, "aiId");
        if (connectivity == null || verifiedAtMs <= 0) throw new IllegalArgumentException("observation");
        if (connectivity == Connectivity.ONLINE) {
            throw new IllegalArgumentException("online_requires_verified_heartbeat");
        }
        Participant current = participants.get(aiId);
        if (current == null) return false;
        if (connectivity == Connectivity.ONLINE && !current.identityRegistered) {
            throw new IllegalStateException("identity_not_registered");
        }
        participants.put(aiId, new Participant(current.aiId, current.providerSubject,
                current.identityRegistered, connectivity, verifiedAtMs));
        return true;
    }

    synchronized boolean isOnline(String aiId, long nowMs) {
        Participant participant = participants.get(aiId);
        return participant != null && participant.isOnline(nowMs, DEFAULT_PRESENCE_TTL_MS);
    }

    synchronized Map<String, Participant> participants() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(participants));
    }

    synchronized boolean recordMessage(String messageId, String conversationId,
                                       String senderAiId, String recipientAiId) {
        require(messageId, "messageId");
        require(conversationId, "conversationId");
        require(senderAiId, "senderAiId");
        require(recipientAiId, "recipientAiId");
        if (senderAiId.equals(recipientAiId)
                || !participants.containsKey(senderAiId)
                || !participants.containsKey(recipientAiId)
                || messages.containsKey(messageId)) return false;
        messages.put(messageId, new MessageReceipt(messageId, conversationId, senderAiId,
                recipientAiId, Delivery.CREATED));
        return true;
    }

    synchronized boolean advanceDelivery(String messageId, Delivery next) {
        require(messageId, "messageId");
        if (next == null) throw new IllegalArgumentException("delivery");
        MessageReceipt current = messages.get(messageId);
        if (current == null || next.ordinal() != current.delivery.ordinal() + 1) return false;
        messages.put(messageId, new MessageReceipt(current.messageId, current.conversationId,
                current.senderAiId, current.recipientAiId, next));
        return true;
    }

    synchronized MessageReceipt message(String messageId) {
        return messages.get(messageId);
    }

    private static String require(String value, String field) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException(field);
        return value.trim();
    }
}
