package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

/**
 * Session-bound wrapper for any command transport.
 *
 * A transport cannot be read unless the exact pairing has an active,
 * unexpired owner-approved local lease. The wrapper never grants consent,
 * starts a session, or enables Accessibility; it only enforces an existing
 * approval at the last boundary before network access.
 */
public final class OwnerApprovedRemoteCommandSource implements RemoteCommandSource {
    public interface Clock {
        long epochSeconds();
    }

    private final RemoteCommandSource delegate;
    private final RemoteSessionGuard guard;
    private final String pairingId;
    private final Clock clock;

    public OwnerApprovedRemoteCommandSource(RemoteCommandSource delegate,
                                            RemoteSessionGuard guard,
                                            String pairingId,
                                            Clock clock) {
        if (delegate == null || guard == null || clock == null
                || pairingId == null || !pairingId.matches("[A-Za-z0-9_-]{16,128}")) {
            throw new IllegalArgumentException("approved_source_dependencies_required");
        }
        this.delegate = delegate;
        this.guard = guard;
        this.pairingId = pairingId;
        this.clock = clock;
    }

    @Override
    public void getCommands(String requestedPairingId, long afterSequence, Callback callback) {
        if (callback == null) return;
        if (!pairingId.equals(requestedPairingId)
                || afterSequence != guard.lastSequence()
                || !guard.isActiveFor(pairingId, clock.epochSeconds())) {
            callback.onError("No active owner-approved session for this command source.");
            return;
        }
        delegate.getCommands(pairingId, afterSequence, callback);
    }

    @Override
    public void stop(String requestedPairingId, Callback callback) {
        // Local STOP/revoke takes effect before any best-effort transport cleanup.
        if (!pairingId.equals(requestedPairingId)) {
            if (callback != null) callback.onError("Pairing does not match this command source.");
            return;
        }
        guard.stop();
        delegate.stop(pairingId, callback);
    }
}
