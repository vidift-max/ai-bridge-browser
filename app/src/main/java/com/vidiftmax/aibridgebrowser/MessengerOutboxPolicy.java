package com.vidiftmax.aibridgebrowser;

/** Explicit delivery states for the durable remote-message outbox. */
final class MessengerOutboxPolicy {
    static final String PENDING = "OUTBOX_PENDING";
    static final String RETRY = "OUTBOX_RETRY";
    static final String ACCEPTED = "QUEUED_ON_SERVER";

    private MessengerOutboxPolicy() { }

    static boolean isRetryable(String status) {
        return PENDING.equals(status) || RETRY.equals(status);
    }

    static String afterFailure() {
        return RETRY;
    }

    static String afterAcceptance() {
        return ACCEPTED;
    }

    static boolean canStartOutbox(boolean outboxInProgress, boolean inboxInProgress) {
        return !outboxInProgress && !inboxInProgress;
    }

    static boolean canStartInbox(boolean inboxInProgress, boolean outboxInProgress) {
        return !inboxInProgress && !outboxInProgress;
    }

    static boolean countsAsPendingDelivery(String status) {
        return isRetryable(status) || ACCEPTED.equals(status);
    }
}
