package com.vidiftmax.aibridgebrowser.remote;

import org.junit.Test;

import com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalPolicy;

import static org.junit.Assert.*;

public final class RemoteAudioSignalingStatusTest {
    @Test public void terminalRemoteSessionStatusesCloseTheCall() {
        assertTrue(RemoteAudioSignalPolicy.isTerminalSessionStatus(401));
        assertTrue(RemoteAudioSignalingClient.isTerminalSessionStatus(403));
        assertTrue(RemoteAudioSignalingClient.isTerminalSessionStatus(404));
        assertTrue(RemoteAudioSignalingClient.isTerminalSessionStatus(410));
    }

    @Test public void transientStatusesRemainRetryable() {
        assertFalse(RemoteAudioSignalingClient.isTerminalSessionStatus(200));
        assertFalse(RemoteAudioSignalingClient.isTerminalSessionStatus(202));
        assertFalse(RemoteAudioSignalingClient.isTerminalSessionStatus(409));
        assertFalse(RemoteAudioSignalingClient.isTerminalSessionStatus(429));
        assertFalse(RemoteAudioSignalingClient.isTerminalSessionStatus(500));
        assertFalse(RemoteAudioSignalingClient.isTerminalSessionStatus(503));
    }
}
