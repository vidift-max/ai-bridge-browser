package com.vidiftmax.aibridgebrowser.remote;

import org.junit.Test;

import static org.junit.Assert.*;

public final class RemoteAudioSdpPolicyTest {
    private static final String AUDIO_SDP =
            "v=0\\r\\no=- 1 1 IN IP4 127.0.0.1\\r\\ns=-\\r\\nt=0 0\\r\\n"
            + "m=audio 9 UDP/TLS/RTP/SAVPF 111\\r\\na=ice-ufrag:abcd\\r\\n";

    @Test public void acceptsAudioOnlySdp() {
        assertTrue(RemoteAudioSignalPolicy.isAudioOnlySdp(AUDIO_SDP));
    }

    @Test public void rejectsVideoAndDataSections() {
        assertFalse(RemoteAudioSignalPolicy.isAudioOnlySdp(AUDIO_SDP
                + "m=video 9 UDP/TLS/RTP/SAVPF 96\\r\\n"));
        assertFalse(RemoteAudioSignalPolicy.isAudioOnlySdp(AUDIO_SDP
                + "m=application 9 UDP/DTLS/SCTP webrtc-datachannel\\r\\n"));
        assertFalse(RemoteAudioSignalPolicy.isAudioOnlySdp(AUDIO_SDP
                + "m=text 9 RTP/AVP 98\\r\\n"));
    }

    @Test public void rejectsMissingOrOversizedSdp() {
        assertFalse(RemoteAudioSignalPolicy.isAudioOnlySdp("v=0\\r\\ns=-\\r\\n"));
        assertFalse(RemoteAudioSignalPolicy.isAudioOnlySdp(null));
        assertFalse(RemoteAudioSignalPolicy.isAudioOnlySdp("v=0\\r\\nm=audio "
                + repeat('x', 12_001)));
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }
}
