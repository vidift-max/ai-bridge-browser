package com.vidiftmax.tabletremotecontrol.remote;

/**
 * Local fail-closed lease and sequence guard. This is a policy primitive,
 * not an executor: a caller must still require local Android consent and
 * Accessibility availability before dispatching any gesture.
 */
public final class RemoteSessionGuard {
    private static final long MAX_LEASE_SECONDS = 600;

    public enum State { IDLE, WAITING_APPROVAL, ACTIVE, STOPPED, REVOKED, EXPIRED }

    private State state = State.IDLE;
    private String pairingId;
    private long expiresAtEpochSeconds;
    private long lastSequence;

    public synchronized void beginPairing(String id) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{16,128}")) {
            throw new IllegalArgumentException("pairing id invalid");
        }
        if (state == State.WAITING_APPROVAL || state == State.ACTIVE) {
            throw new IllegalStateException("existing session must be stopped before new pairing");
        }
        state = State.WAITING_APPROVAL;
        pairingId = id;
        expiresAtEpochSeconds = 0;
        lastSequence = 0;
    }

    public synchronized boolean approve(String id, long expiresAt, long now) {
        if (state != State.WAITING_APPROVAL || !samePairing(id)
                || now < 0 || expiresAt <= now || expiresAt <= 0) return false;
        if (expiresAt - now > MAX_LEASE_SECONDS) return false;
        state = State.ACTIVE;
        expiresAtEpochSeconds = expiresAt;
        return true;
    }

    public synchronized boolean accept(String id, long sequence, long commandExpiry, long now) {
        if (state != State.ACTIVE || !samePairing(id) || now < 0) return false;
        if (sequence <= 0 || lastSequence == Long.MAX_VALUE) return false;
        if (expiresAtEpochSeconds <= now) {
            state = State.EXPIRED;
            return false;
        }
        if (sequence != lastSequence + 1 || commandExpiry <= now
                || commandExpiry > expiresAtEpochSeconds || commandExpiry - now > 30) return false;
        lastSequence = sequence;
        return true;
    }

    public synchronized void stop() {
        if (state == State.ACTIVE || state == State.WAITING_APPROVAL) state = State.STOPPED;
    }

    public synchronized void revoke() {
        if (state != State.IDLE) state = State.REVOKED;
    }

    public synchronized void failClosed() {
        if (state == State.ACTIVE || state == State.WAITING_APPROVAL) state = State.STOPPED;
    }

    public synchronized boolean isWaitingFor(String id) {
        return state == State.WAITING_APPROVAL && samePairing(id);
    }

    public synchronized boolean isActiveFor(String id, long now) {
        if (state != State.ACTIVE || !samePairing(id) || now < 0) return false;
        if (expiresAtEpochSeconds <= now) {
            state = State.EXPIRED;
            return false;
        }
        return true;
    }

    public synchronized State state() { return state; }
    public synchronized long lastSequence() { return lastSequence; }

    private boolean samePairing(String id) {
        return pairingId != null && pairingId.equals(id);
    }
}
