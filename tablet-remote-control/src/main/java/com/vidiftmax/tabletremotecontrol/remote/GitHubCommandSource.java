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
        inbox.getCommands(new GitHubCommandInboxClient.Callback() {
            @Override public void onResult(JSONObject response) {
                callback.onResult(response);
            }
            @Override public void onError(String safeMessage) {
                callback.onError(safeMessage);
            }
        });
    }

    @Override
    public void stop(String pairingId, Callback callback) {
        callback.onResult(new JSONObject());
    }
}
