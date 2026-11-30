package com.vidiftmax.tabletremotecontrol.remote;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class AudioSignalPolicyTest {
    private static final String AUDIO_SDP =
            "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=mid:audio\r\n";

    @Test public void acceptsOnlyAudioOfferAndAnswer() throws Exception {
        assertTrue(AudioSignalPolicy.valid("AUDIO_OFFER", new JSONObject().put("sdp", AUDIO_SDP)));
        assertTrue(AudioSignalPolicy.valid("AUDIO_ANSWER", new JSONObject().put("sdp", AUDIO_SDP)));
        assertFalse(AudioSignalPolicy.valid("AUDIO_OFFER", new JSONObject().put("sdp",
                AUDIO_SDP + "m=video 9 UDP/TLS/RTP/SAVPF 96\r\n")));
    }

    @Test public void rejectsVideoDataAndMalformedSdp() throws Exception {
        String prefix = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\n";
        assertFalse(AudioSignalPolicy.valid("AUDIO_OFFER", new JSONObject().put("sdp",
                prefix + "m=video 9 UDP/TLS/RTP/SAVPF 96\r\n")));
        assertFalse(AudioSignalPolicy.valid("AUDIO_OFFER", new JSONObject().put("sdp",
                prefix + "m=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\n")));
        assertFalse(AudioSignalPolicy.valid("AUDIO_OFFER", new JSONObject().put("sdp", "not-sdp")));
    }

    @Test public void acceptsOnlyBoundedIceCandidate() throws Exception {
        JSONObject candidate = new JSONObject().put("candidate",
                "candidate:1 1 UDP 2122260223 192.0.2.1 50000 typ host")
                .put("sdpMid", "audio").put("sdpMLineIndex", 0);
        assertTrue(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE", candidate));
        assertTrue(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("usernameFragment", "ufrag")));
        assertFalse(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("unexpected", "field")));
        assertFalse(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMLineIndex", 0.5)));
        assertFalse(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMLineIndex", "0")));
        assertFalse(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMLineIndex", 1)));
        assertFalse(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMLineIndex", 99)));
        assertFalse(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMid", "video")));
        assertFalse(AudioSignalPolicy.valid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("candidate", candidate.optString("candidate") + "\\r\\nm=video 9")));
    }

    @Test public void hangupRequiresEmptyPayload() throws Exception {
        assertTrue(AudioSignalPolicy.valid("AUDIO_HANGUP", new JSONObject()));
        assertFalse(AudioSignalPolicy.valid("AUDIO_HANGUP", new JSONObject().put("audio", "data")));
    }
}