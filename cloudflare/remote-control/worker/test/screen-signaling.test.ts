import { describe, expect, it } from "vitest";
import { screenSignalPayloadValid } from "../src/screen-signaling";

describe("screen signaling payload policy", () => {
  const videoSdp = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\nm=video 9 UDP/TLS/RTP/SAVPF 96\r\na=mid:video\r\n";

  it("accepts bounded video-only offer and answer SDP", () => {
    expect(screenSignalPayloadValid("SCREEN_OFFER", { sdp: videoSdp })).toBe(true);
    expect(screenSignalPayloadValid("SCREEN_ANSWER", { sdp: videoSdp })).toBe(true);
    expect(screenSignalPayloadValid("SCREEN_OFFER", { sdp: videoSdp, extra: true })).toBe(false);
    expect(screenSignalPayloadValid("SCREEN_OFFER", { sdp: "x".repeat(12001) })).toBe(false);
  });

  it("rejects audio, data and multiple media sections", () => {
    const prefix = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\n";
    expect(screenSignalPayloadValid("SCREEN_OFFER", { sdp: prefix + "m=audio 9 UDP/TLS/RTP/SAVPF 111\r\n" })).toBe(false);
    expect(screenSignalPayloadValid("SCREEN_OFFER", { sdp: prefix + "m=video 9 UDP/TLS/RTP/SAVPF 96\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\n" })).toBe(false);
    expect(screenSignalPayloadValid("SCREEN_OFFER", { sdp: prefix + "m=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\n" })).toBe(false);
  });

  it("accepts only bounded video ICE candidates", () => {
    const candidate = {
      candidate: "candidate:1 1 UDP 2122260223 192.0.2.1 50000 typ host",
      sdpMid: "video",
      sdpMLineIndex: 0,
    };
    expect(screenSignalPayloadValid("SCREEN_ICE_CANDIDATE", candidate)).toBe(true);
    expect(screenSignalPayloadValid("SCREEN_ICE_CANDIDATE", { ...candidate, sdpMid: "0" })).toBe(true);
    expect(screenSignalPayloadValid("SCREEN_ICE_CANDIDATE", { ...candidate, sdpMid: "audio" })).toBe(false);
    expect(screenSignalPayloadValid("SCREEN_ICE_CANDIDATE", { ...candidate, sdpMLineIndex: 1 })).toBe(false);
    expect(screenSignalPayloadValid("SCREEN_ICE_CANDIDATE", { ...candidate, password: "secret" })).toBe(false);
  });

  it("accepts screen stop only with an empty payload", () => {
    expect(screenSignalPayloadValid("SCREEN_STOP", {})).toBe(true);
    expect(screenSignalPayloadValid("SCREEN_STOP", { reason: "stop" })).toBe(false);
  });

  it("rejects unknown and non-object payloads", () => {
    expect(screenSignalPayloadValid("SCREEN_AUDIO", {})).toBe(false);
    expect(screenSignalPayloadValid("SCREEN_OFFER", null)).toBe(false);
    expect(screenSignalPayloadValid("SCREEN_OFFER", [])).toBe(false);
  });
});
