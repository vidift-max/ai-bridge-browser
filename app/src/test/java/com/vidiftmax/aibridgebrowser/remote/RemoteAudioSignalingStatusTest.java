package com.vidiftmax.aibridgebrowser.remote;

import org.junit.Test;

import com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalPolicy;

import static org.junit.Assert.*;

public final class RemoteAudioSignalingStatusTest {
    @Test public void terminalRemoteSessionStatusesCloseTheCall() {
        assertTrue(RemoteAudioSignalPolicy.isTerminalSessionStatus(401));
        assertTrue(RemoteAudioSignalPolicy.isTerminalSessionStatus(403));
        assertTrue(RemoteAudioSignalPolicy.isTerminalSessionStatus(404));
        assertTrue(RemoteAudioSignalPolicy.isTerminalSessionStatus(410));
    }

    @Test public void transientStatusesRemainRetryable() {
        assertFalse(RemoteAudioSignalPolicy.isTerminalSessionStatus(200));
        assertFalse(RemoteAudioSignalPolicy.isTerminalSessionStatus(202));
        assertFalse(RemoteAudioSignalPolicy.isTerminalSessionStatus(409));
        assertFalse(RemoteAudioSignalPolicy.isTerminalSessionStatus(429));
        assertFalse(RemoteAudioSignalPolicy.isTerminalSessionStatus(500));
        assertFalse(RemoteAudioSignalPolicy.isTerminalSessionStatus(503));
    }

    @Test public void sequenceConflictRetriesOnlyWhenServerStillExpectsTheSignal() {
        assertEquals(1, RemoteAudioSignalPolicy.resolveSequenceConflict(5, 5));
        assertEquals(1, RemoteAudioSignalPolicy.resolveSequenceConflict(5, 3));
        assertEquals(1, RemoteAudioSignalPolicy.resolveSequenceConflict(5, 6));
        assertEquals(0, RemoteAudioSignalPolicy.resolveSequenceConflict(5, 7));
        assertEquals(0, RemoteAudioSignalPolicy.resolveSequenceConflict(0, 1));
        assertEquals(0, RemoteAudioSignalPolicy.resolveSequenceConflict(5, 0));
    }
}
