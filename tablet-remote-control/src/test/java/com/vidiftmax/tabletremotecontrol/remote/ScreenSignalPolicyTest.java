package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class ScreenSignalPolicyTest {
    private static final String VIDEO_SDP =
            "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\nm=video 9 UDP/TLS/RTP/SAVPF 96\r\na=mid:0\r\n";

    @Test public void acceptsOnlyVideoOfferAndAnswer() throws Exception {
        assertTrue(ScreenSignalPolicy.valid("SCREEN_OFFER", new JSONObject().put("sdp", VIDEO_SDP)));
        assertTrue(ScreenSignalPolicy.valid("SCREEN_ANSWER", new JSONObject().put("sdp", VIDEO_SDP)));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_OFFER", new JSONObject()
                .put("sdp", VIDEO_SDP + "m=audio 9 UDP/TLS/RTP/SAVPF 111\r\n")));
    }

    @Test public void rejectsAudioApplicationAndUnknownSdp() throws Exception {
        String prefix = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\n";
        assertFalse(ScreenSignalPolicy.valid("SCREEN_OFFER", new JSONObject()
                .put("sdp", prefix + "m=audio 9 UDP/TLS/RTP/SAVPF 111\r\n")));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_OFFER", new JSONObject()
                .put("sdp", prefix + "m=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\n")));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_OFFER", new JSONObject().put("sdp", "not-sdp")));
    }

    @Test public void acceptsOnlyBoundedVideoIceCandidate() throws Exception {
        JSONObject candidate = new JSONObject().put("candidate",
                "candidate:1 1 UDP 2122260223 192.0.2.1 50000 typ host")
                .put("sdpMid", "0").put("sdpMLineIndex", 0);
        assertTrue(ScreenSignalPolicy.valid("SCREEN_ICE_CANDIDATE", candidate));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMid", "audio")));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMLineIndex", 1)));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("unexpected", "field")));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("candidate", candidate.optString("candidate") + "\\r\\nm=audio 9")));
    }

    @Test public void acceptsStopOnlyWithEmptyPayload() throws Exception {
        assertTrue(ScreenSignalPolicy.valid("SCREEN_STOP", new JSONObject()));
        assertFalse(ScreenSignalPolicy.valid("SCREEN_STOP", new JSONObject().put("reason", "stop")));
    }
}
