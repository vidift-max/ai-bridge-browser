import { describe, expect, it } from "vitest";
import { audioSignalPayloadValid } from "../src/audio-signaling";

describe("audio signaling payload policy", () => {
  it("accepts bounded offer and answer SDP only", () => {
    const sdp = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0";
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp })).toBe(true);
    expect(audioSignalPayloadValid("AUDIO_ANSWER", { sdp })).toBe(true);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp, url: "https://evil.invalid" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp: "x".repeat(12_001) })).toBe(false);
  });

  it("accepts bounded ICE candidates with exact fields", () => {
    const candidate = {
      candidate: "candidate:1 1 UDP 2122260223 192.0.2.1 50000 typ host",
      sdpMid: "audio",
      sdpMLineIndex: 0,
    };
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", candidate)).toBe(true);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, password: "x" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, sdpMLineIndex: 99 })).toBe(false);
  });

  it("accepts hangup only with an empty object", () => {
    expect(audioSignalPayloadValid("AUDIO_HANGUP", {})).toBe(true);
    expect(audioSignalPayloadValid("AUDIO_HANGUP", { audio: "base64" })).toBe(false);
  });

  it("rejects binary-like, malformed, unknown and non-object payloads", () => {
    expect(audioSignalPayloadValid("AUDIO_OFFER", null)).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_OFFER", [])).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_STREAM", {})).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { candidate: "", sdpMid: null, sdpMLineIndex: 0 })).toBe(false);
  });
});
