package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;

/**
 * Read-only GitHub-backed command source.
 *
 * GitHub is the supported connector transport; Cloudflare remains only a
 * destination website. STOP is local-only because this source has no write
 * credential and must not turn the tablet into a GitHub writer.
 */
public final class GitHubCommandSource implements RemoteCommandSource {
    private final GitHubCommandInboxClient inbox;

    public GitHubCommandSource(GitHubCommandInboxClient inbox) {
        if (inbox == null) throw new IllegalArgumentException("inbox required");
        this.inbox = inbox;
    }

    @Override
    public void getCommands(String pairingId, long afterSequence, Callback callback) {
        if (pairingId == null || !pairingId.matches("[A-Za-z0-9_-]{16,128}")
                || afterSequence < 0 || callback == null) {
            if (callback != null) callback.onError("GitHub inbox request is invalid.");
            return;
        }
        inbox.getCommands(new GitHubCommandInboxClient.Callback() {
            @Override public void onResult(JSONObject response) {
                try {
                    callback.onResult(GitHubCommandSourcePolicy.normalize(
                            response, pairingId, afterSequence));
                } catch (IllegalArgumentException invalid) {
                    callback.onError("GitHub inbox document is invalid for this session.");
                }
            }
            @Override public void onError(String safeMessage) {
                callback.onError(safeMessage);
            }
        });
    }

    @Override
    public void stop(String pairingId, Callback callback) {
        if (callback != null) callback.onResult(new JSONObject());
    }

    public void shutdown() {
        inbox.shutdown();
    }
}
