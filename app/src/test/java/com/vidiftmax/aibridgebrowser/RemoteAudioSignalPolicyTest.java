package com.vidiftmax.aibridgebrowser;

import com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalPolicy;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public final class RemoteAudioSignalPolicyTest {
    @Test public void acceptsBoundedOfferAndAnswerOnly() throws Exception {
        JSONObject valid = new JSONObject().put("sdp", "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\n");
        assertTrue(RemoteAudioSignalPolicy.isValid("AUDIO_OFFER", valid));
        assertTrue(RemoteAudioSignalPolicy.isValid("AUDIO_ANSWER", valid));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_OFFER", new JSONObject()
                .put("sdp", "v=0").put("url", "https://example.invalid")));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_OFFER", new JSONObject()
                .put("sdp", "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\nm=video 9 UDP/TLS/RTP/SAVPF 96")));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_OFFER",
                new JSONObject().put("sdp", "x".repeat(12001))));
    }

    @Test public void acceptsStrictIceCandidateOnly() throws Exception {
        JSONObject candidate = new JSONObject().put("candidate", "candidate:1 1 UDP 2122260223 192.0.2.1 50000 typ host")
                .put("sdpMid", "audio").put("sdpMLineIndex", 0);
        assertTrue(RemoteAudioSignalPolicy.isValid("AUDIO_ICE_CANDIDATE", candidate));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("media", "base64")));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMLineIndex", 99)));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("sdpMLineIndex", "0")));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_ICE_CANDIDATE",
                new JSONObject(candidate.toString()).put("candidate", 123)));
    }

    @Test public void microphonePermissionRequiresAnActiveNamedPairing() {
        assertTrue(RemoteAudioSignalPolicy.isMicrophonePermissionEligible("pairing-1", true));
        assertFalse(RemoteAudioSignalPolicy.isMicrophonePermissionEligible("pairing-1", false));
        assertFalse(RemoteAudioSignalPolicy.isMicrophonePermissionEligible(null, true));
        assertFalse(RemoteAudioSignalPolicy.isMicrophonePermissionEligible("  ", true));
    }

    @Test public void serverApprovalMustBeActiveAndUnexpiredAtCurrentTime() {
        long now = 1_000_000L;
        assertTrue(RemoteAudioSignalPolicy.isServerApprovalActive("ACTIVE", now + 1L, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive("PENDING", now + 1L, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive("STOPPED", now + 1L, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive("ACTIVE", now, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive("ACTIVE", 0L, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive(null, now + 1L, now));
    }

    @Test public void signalingPollMustMatchPairingAndContainValidCursor() {
        assertTrue(RemoteAudioSignalPolicy.isValidSignalPollResponse(
                "pairing-1", "pairing-1", true, 1L));
        assertFalse(RemoteAudioSignalPolicy.isValidSignalPollResponse(
                "pairing-2", "pairing-1", true, 1L));
        assertFalse(RemoteAudioSignalPolicy.isValidSignalPollResponse(
                "pairing-1", "pairing-1", false, 1L));
        assertFalse(RemoteAudioSignalPolicy.isValidSignalPollResponse(
                "pairing-1", "pairing-1", true, 0L));
    }

    @Test public void serverApprovalMustMatchExactPairingIdentity() {
        long now = 1_000_000L;
        assertTrue(RemoteAudioSignalPolicy.isServerApprovalActive(
                "pairing-1", "pairing-1", "ACTIVE", now + 1L, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive(
                "pairing-2", "pairing-1", "ACTIVE", now + 1L, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive(
                null, "pairing-1", "ACTIVE", now + 1L, now));
        assertFalse(RemoteAudioSignalPolicy.isServerApprovalActive(
                "pairing-1", "pairing-1", "STOPPED", now + 1L, now));
    }

    @Test public void lostRelayHeartbeatExpiresAndFailsClosed() {
        long lastSuccess = 10_000L;
        long timeout = 15_000L;
        assertFalse(RemoteAudioSignalPolicy.isSignalHeartbeatExpired(0L, 99_000L, timeout));
        assertFalse(RemoteAudioSignalPolicy.isSignalHeartbeatExpired(lastSuccess, 24_999L, timeout));
        assertTrue(RemoteAudioSignalPolicy.isSignalHeartbeatExpired(lastSuccess, 25_000L, timeout));
        assertFalse(RemoteAudioSignalPolicy.isSignalHeartbeatExpired(lastSuccess, 9_999L, timeout));
        assertFalse(RemoteAudioSignalPolicy.isSignalHeartbeatExpired(lastSuccess, 25_000L, 0L));
    }

    @Test public void hangupHasNoPayloadAndNoMediaCanPass() throws Exception {
        assertTrue(RemoteAudioSignalPolicy.isValid("AUDIO_HANGUP", new JSONObject()));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_HANGUP", new JSONObject().put("audio", "base64")));
        assertFalse(RemoteAudioSignalPolicy.isValid("AUDIO_STREAM", new JSONObject()));
    }
}
