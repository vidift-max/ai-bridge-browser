package com.vidiftmax.aibridgebrowser.remote;

public final class RemoteSessionManager {
    private static final long MAX_SESSION_TTL_MS = 10 * 60_000L;

    private RemoteSessionState state = RemoteSessionState.OFF;
    private String sessionId;
    private long lastSequence = 0;
    private long expiresAt;

    public synchronized RemoteSessionState state() {
        return state;
    }

    /** Confirms that the exact pairing UUID is locally approved and not expired. */
    public synchronized boolean isActiveForSession(String id, long now) {
        if (state != RemoteSessionState.ACTIVE || sessionId == null || !sessionId.equals(id)) return false;
        if (now >= expiresAt) {
            clearSession();
            state = RemoteSessionState.EXPIRED;
            return false;
        }
        return true;
    }

    public synchronized void beginPairing() {
        require(RemoteSessionState.OFF, RemoteSessionState.EXPIRED,
                RemoteSessionState.REVOKED, RemoteSessionState.STOPPED);
        clearSession();
        state = RemoteSessionState.PAIRING;
    }

    public synchronized void requestLocalApproval(String id, long expiry) {
        require(RemoteSessionState.PAIRING);
        long now = System.currentTimeMillis();
        if (id == null || !id.matches("[A-Za-z0-9_-]{8,128}")
                || expiry <= now || expiry - now > MAX_SESSION_TTL_MS) {
            throw new IllegalArgumentException("invalid session request");
        }
        sessionId = id;
        expiresAt = expiry;
        lastSequence = 0;
        state = RemoteSessionState.WAITING_FOR_LOCAL_APPROVAL;
    }

    public synchronized void approveLocally() {
        require(RemoteSessionState.WAITING_FOR_LOCAL_APPROVAL);
        if (System.currentTimeMillis() >= expiresAt) {
            clearSession();
            state = RemoteSessionState.EXPIRED;
            throw new IllegalStateException("session request expired");
        }
        state = RemoteSessionState.ACTIVE;
    }

    public synchronized boolean accept(RemoteCommand command, long now) {
        if (state != RemoteSessionState.ACTIVE || command == null) return false;

        if (now >= expiresAt) {
            clearSession();
            state = RemoteSessionState.EXPIRED;
            return false;
        }

        // Invalid or foreign commands must not be able to terminate a valid local session.
        if (sessionId == null || !sessionId.equals(command.sessionId)) return false;
        if (!RemoteCommandValidator.isFresh(command, now)
                || command.expiresAtMillis > expiresAt
                || !RemoteCommandValidator.validPayload(command)
                || command.sequence <= lastSequence) return false;

        lastSequence = command.sequence;
        if (command.type == RemoteCommand.Type.STOP) stop();
        return true;
    }

    public synchronized void stop() {
        clearSession();
        state = RemoteSessionState.STOPPED;
    }

    public synchronized void revoke() {
        clearSession();
        state = RemoteSessionState.REVOKED;
    }

    private void clearSession() {
        sessionId = null;
        expiresAt = 0;
        lastSequence = 0;
    }

    private void require(RemoteSessionState... allowed) {
        for (RemoteSessionState candidate : allowed) {
            if (state == candidate) return;
        }
        throw new IllegalStateException("invalid state transition from " + state);
    }
}
