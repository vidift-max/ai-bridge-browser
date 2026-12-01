package com.vidiftmax.tabletremotecontrol.remote;

/**
 * Bridges structured command outcomes from the poller to the dedicated receipt
 * repository while preserving the owner's local status callbacks.
 */
public final class GitHubReceiptCommandListener implements RemoteCommandPoller.Listener {
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final String pairingId;
    private final GitHubReceiptPublisher publisher;
    private final RemoteCommandPoller.Listener delegate;

    public GitHubReceiptCommandListener(String pairingId, GitHubReceiptPublisher publisher,
                                        RemoteCommandPoller.Listener delegate) {
        GitHubReceiptPolicy.requireReceiptId(pairingId);
        if (publisher == null || delegate == null) {
            throw new IllegalArgumentException("receipt listener dependencies required");
        }
        this.pairingId = pairingId;
        this.publisher = publisher;
        this.delegate = delegate;
    }

    @Override public void onStatus(String message) {
        delegate.onStatus(message);
    }

    @Override public void onStopped(String reason) {
        delegate.onStopped(reason);
    }

    @Override public void onFailure(String safeMessage) {
        delegate.onFailure(safeMessage);
    }

    @Override public void onCommandResult(String commandId, long sequence,
                                          String result, String errorCode) {
        long now = System.currentTimeMillis() / 1000L;
        publisher.publishReceipt(pairingId, sequence, commandId, result, errorCode, now,
                new GitHubReceiptPublisher.Callback() {
                    @Override public void onPublished(String path) {
                        mainHandler.post(() -> delegate.onStatus(
                                "Resultado publicado no canal privado: " + path));
                    }
                    @Override public void onError(String safeMessage) {
                        mainHandler.post(() -> delegate.onFailure(
                                "A ação local foi processada, mas o recibo não foi publicado. "
                                        + safeMessage));
                    }
                });
    }
}
