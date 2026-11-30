import { describe, expect, it } from "vitest";
import { audioSignalPayloadValid, handleAudioSignal } from "../src/audio-signaling";

describe("audio signaling payload policy", () => {
  it("accepts bounded audio-only offer and answer SDP", () => {
    const sdp = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=mid:audio\r\n";
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp })).toBe(true);
    expect(audioSignalPayloadValid("AUDIO_ANSWER", { sdp })).toBe(true);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp, url: "https://evil.invalid" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp: "x".repeat(12_001) })).toBe(false);
  });

  it("rejects video, data, text, and SDP without an audio media section", () => {
    const prefix = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\n";
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp: prefix + "m=video 9 UDP/TLS/RTP/SAVPF 96\r\n" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp: prefix + "m=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\n" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp: prefix + "m=text 9 RTP/AVP 98\r\n" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp: prefix })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_OFFER", { sdp: prefix + "m=audio 9 RTP/AVP 0\r\nm=audio 9 RTP/AVP 8\r\n" })).toBe(false);
  });

  it("accepts bounded ICE candidates with exact fields", () => {
    const candidate = {
      candidate: "candidate:1 1 UDP 2122260223 192.0.2.1 50000 typ host",
      sdpMid: "audio",
      sdpMLineIndex: 0,
    };
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", candidate)).toBe(true);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, password: "x" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, sdpMLineIndex: 1 })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, sdpMLineIndex: 99 })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, sdpMid: "video" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, candidate: "not-a-candidate" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, candidate: "candidate:1" + String.fromCharCode(0) + "bad" })).toBe(false);
    expect(audioSignalPayloadValid("AUDIO_ICE_CANDIDATE", { ...candidate, candidate: "candidate:1\\r\\nm=video 9" })).toBe(false);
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
  it("returns the authenticated sender's next sequence during an active poll", async () => {
    const db = {
      prepare: (sql: string) => ({
        bind: (..._values: unknown[]) => ({
          run: async () => ({ meta: { changes: 1 } }),
          first: async () => sql.includes("remote_rate_limits") ? { attempts: 1 } : { next: 7 },
          all: async () => ({ results: [] }),
        }),
      }),
    };
    const response = await handleAudioSignal(
      new Request("https://worker.invalid/v1/remote/pairings/00000000-0000-4000-8000-000000000001/audio/signals?after=0"),
      { DB: db as never },
      { aiId: "AI-OPERATOR" },
      { pairing_id: "00000000-0000-4000-8000-000000000001", owner_ai_id: "AI-TABLET",
        operator_ai_id: "AI-OPERATOR", status: "ACTIVE", expires_at: Math.floor(Date.now() / 1000) + 300 },
    );
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toMatchObject({ nextSenderSequence: 7, signals: [] });
  });

  it("enforces owner-offerer and operator-answerer roles", async () => {
    let signalInsertCount = 0;
    const db = {
      prepare: (sql: string) => ({
        bind: (..._values: unknown[]) => ({
          run: async () => {
            if (sql.startsWith("INSERT INTO remote_audio_signals")) signalInsertCount++;
            return { meta: { changes: 1 } };
          },
          first: async () => sql.includes("remote_rate_limits") ? { attempts: 1 } : null,
        }),
      }),
    };
    const pairing = {
      pairing_id: "00000000-0000-4000-8000-000000000001",
      owner_ai_id: "AI-TABLET", operator_ai_id: "AI-OPERATOR",
      status: "ACTIVE", expires_at: Math.floor(Date.now() / 1000) + 300,
    };
    const sdp = "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\ns=-\r\nt=0 0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=mid:audio\r\n";
    const post = async (aiId: string, type: string) => handleAudioSignal(
      new Request("https://worker.invalid/v1/remote/pairings/00000000-0000-4000-8000-000000000001/audio/signals", {
        method: "POST", headers: { "content-type": "application/json" },
        body: JSON.stringify({ type, payload: { sdp }, sequence: 1 }),
      }),
      { DB: db as never }, { aiId }, pairing,
    );
    expect((await post("AI-OPERATOR", "AUDIO_OFFER")).status).toBe(403);
    expect((await post("AI-TABLET", "AUDIO_ANSWER")).status).toBe(403);
    expect(signalInsertCount).toBe(0);
    const ownerOffer = await post("AI-TABLET", "AUDIO_OFFER");
    const operatorAnswer = await post("AI-OPERATOR", "AUDIO_ANSWER");
    expect(ownerOffer.status).toBe(202);
    expect(operatorAnswer.status).toBe(202);
    expect(signalInsertCount).toBe(2);
  });

  it("purges expired signaling metadata during an active session", async () => {
    const statements: string[] = [];
    const db = {
      prepare: (sql: string) => ({
        bind: (..._values: unknown[]) => ({
          run: async () => { statements.push(sql); return { meta: { changes: 0 } }; },
          first: async () => sql.includes("remote_rate_limits") ? { attempts: 1 } : { next: 1 },
          all: async () => ({ results: [] }),
        }),
      }),
    };
    const response = await handleAudioSignal(
      new Request("https://worker.invalid/v1/remote/pairings/00000000-0000-4000-8000-000000000001/audio/signals?after=0"),
      { DB: db as never },
      { aiId: "AI-OPERATOR" },
      { pairing_id: "00000000-0000-4000-8000-000000000001", owner_ai_id: "AI-TABLET",
        operator_ai_id: "AI-OPERATOR", status: "ACTIVE", expires_at: Math.floor(Date.now() / 1000) + 300 },
    );
    expect(response.status).toBe(200);
    expect(statements).toContain("DELETE FROM remote_audio_signals WHERE expires_at<=?");
  });

  it("purges signaling metadata on the first request after session termination", async () => {
    const statements: string[] = [];
    const db = {
      prepare: (sql: string) => ({
        bind: (..._values: unknown[]) => ({
          run: async () => { statements.push(sql); return { meta: { changes: 1 } }; },
        }),
      }),
    };
    const response = await handleAudioSignal(
      new Request("https://worker.invalid/v1/remote/pairings/00000000-0000-4000-8000-000000000001/audio/signals"),
      { DB: db as never },
      { aiId: "AI-OPERATOR" },
      { pairing_id: "00000000-0000-4000-8000-000000000001", owner_ai_id: "AI-TABLET",
        operator_ai_id: "AI-OPERATOR", status: "STOPPED", expires_at: 0 },
    );
    expect(response.status).toBe(410);
    expect(statements).toContain("DELETE FROM remote_audio_signals WHERE pairing_id=?");
  });

});
