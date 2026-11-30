package com.vidiftmax.tabletremotecontrol.remote;

/**
 * Tracks one in-flight command read per session and invalidates callbacks
 * when a session ends or restarts. Pure Java so the concurrency policy is testable.
 */
public final class RemoteCommandPollGate {
    private long generation;
    private long nextRequestId;
    private long inFlightRequestId;

    public synchronized long beginSession() {
        generation++;
        inFlightRequestId = 0;
        return generation;
    }

    /** Returns a request ID, or -1 when this session already has a read in flight. */
    public synchronized long beginRequest(long session) {
        if (session != generation || session <= 0 || inFlightRequestId != 0) return -1;
        if (nextRequestId == Long.MAX_VALUE) nextRequestId = 0;
        nextRequestId++;
        if (nextRequestId == 0) nextRequestId++;
        inFlightRequestId = nextRequestId;
        return inFlightRequestId;
    }

    /** True exactly once for the currently outstanding request in this session. */
    public synchronized boolean complete(long session, long requestId) {
        if (session != generation || requestId <= 0 || requestId != inFlightRequestId) return false;
        inFlightRequestId = 0;
        return true;
    }

    public synchronized void endSession(long session) {
        if (session == generation) {
            generation++;
            inFlightRequestId = 0;
        }
    }

    public synchronized boolean isCurrent(long session) {
        return session > 0 && session == generation;
    }
}
