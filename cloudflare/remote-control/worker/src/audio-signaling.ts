export interface AudioSignalEnv { DB: D1Database }
type AudioPairing = { pairing_id: string; owner_ai_id: string; operator_ai_id: string | null; status: string; expires_at: number };
type AudioPrincipal = { aiId: string };

const SIGNAL_TTL_SECONDS = 60;
const MAX_SDP_LENGTH = 12_000;
const MAX_CANDIDATE_LENGTH = 2_048;
const MAX_SIGNAL_BODY_BYTES = 16_384;

function response(status: number, value: unknown): Response {
  return new Response(JSON.stringify(value), { status, headers: {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store, max-age=0",
    "x-content-type-options": "nosniff",
  }});
}
function error(status: number, code: string): Response { return response(status, { error: code }); }

export function audioSignalPayloadValid(type: string, payload: unknown): boolean {
  if (!payload || typeof payload !== "object" || Array.isArray(payload)) return false;
  const p = payload as Record<string, unknown>;
  const keys = Object.keys(p).sort().join(",");
  if (type === "AUDIO_OFFER" || type === "AUDIO_ANSWER") {
    if (keys !== "sdp" || typeof p.sdp !== "string" ||
        p.sdp.length === 0 || p.sdp.length > MAX_SDP_LENGTH ||
        !p.sdp.startsWith("v=0") || /[\u0000-\u0008\u000b\u000c\u000e-\u001f]/.test(p.sdp)) return false;
    let mediaSections = 0;
    let hasAudio = false;
    for (const line of p.sdp.split(/\r?\n/)) {
      if (!line.startsWith("m=")) continue;
      mediaSections++;
      if (line.startsWith("m=audio ")) hasAudio = true;
      else return false;
    }
    return hasAudio && mediaSections === 1;
  }
  if (type === "AUDIO_ICE_CANDIDATE") {
    const allowed = ["candidate,sdpMLineIndex,sdpMid", "candidate,sdpMLineIndex,sdpMid,usernameFragment"];
    return allowed.includes(keys) &&
      typeof p.candidate === "string" && p.candidate.length > 0 && p.candidate.length <= MAX_CANDIDATE_LENGTH &&
      p.candidate.startsWith("candidate:") && !/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/.test(p.candidate) &&
      (p.sdpMid === null || typeof p.sdpMid === "string" && p.sdpMid.length <= 64) &&
      Number.isInteger(p.sdpMLineIndex) && (p.sdpMLineIndex as number) >= 0 && (p.sdpMLineIndex as number) <= 32 &&
      (p.usernameFragment === undefined || typeof p.usernameFragment === "string" && p.usernameFragment.length <= 256);
  }
  return type === "AUDIO_HANGUP" && keys === "";
}

async function allowSignalRate(env: AudioSignalEnv, aiId: string, now: number): Promise<boolean> {
  const windowStart = Math.floor(now / 60);
  await env.DB.prepare("DELETE FROM remote_rate_limits WHERE window_start < ?").bind(windowStart - 1440).run();
  const row = await env.DB.prepare(
    "INSERT INTO remote_rate_limits(ai_id,action,window_start,attempts) VALUES(?,?,?,1) " +
    "ON CONFLICT(ai_id,action,window_start) DO UPDATE SET attempts=attempts+1 RETURNING attempts",
  ).bind(aiId, "audio_signal", windowStart).first<{ attempts: number }>();
  return !!row && row.attempts <= 120;
}

async function readJson(request: Request): Promise<Record<string, unknown> | null> {
  if ((request.headers.get("content-type") || "").split(";")[0].trim().toLowerCase() !== "application/json") return null;
  try {
    const raw = await request.text();
    if (!raw || new TextEncoder().encode(raw).length > MAX_SIGNAL_BODY_BYTES) return null;
    const value: unknown = JSON.parse(raw);
    return value && typeof value === "object" && !Array.isArray(value) ? value as Record<string, unknown> : null;
  } catch { return null; }
}

export async function handleAudioSignal(
  request: Request, env: AudioSignalEnv, principal: AudioPrincipal, pairing: AudioPairing,
): Promise<Response> {
  const now = Math.floor(Date.now() / 1000);
  if (pairing.status !== "ACTIVE" || pairing.expires_at <= now) {
    // No further sequence reconciliation is needed after termination; remove all
    // signaling metadata for this pairing on its first terminal audio request.
    await env.DB.prepare("DELETE FROM remote_audio_signals WHERE pairing_id=?")
      .bind(pairing.pairing_id).run();
    return error(410, "audio_session_not_active");
  }
  if (request.method === "POST") {
    if (!await allowSignalRate(env, principal.aiId, now)) return error(429, "audio_signal_rate_limited");
    const input = await readJson(request);
    if (!input || Object.keys(input).sort().join(",") !== "payload,sequence,type" ||
        !Number.isSafeInteger(input.sequence) || (input.sequence as number) <= 0 ||
        typeof input.type !== "string" ||
        !["AUDIO_OFFER", "AUDIO_ANSWER", "AUDIO_ICE_CANDIDATE", "AUDIO_HANGUP"].includes(input.type) ||
        !audioSignalPayloadValid(input.type, input.payload)) return error(400, "invalid_audio_signal");
    // The tablet owner is the only offerer; the paired operator is the answerer.
    // ICE candidates and hangup remain valid from either authenticated participant.
    if ((input.type === "AUDIO_OFFER" && principal.aiId !== pairing.owner_ai_id) ||
        (input.type === "AUDIO_ANSWER" && principal.aiId !== pairing.operator_ai_id)) {
      return error(403, "audio_signal_role_forbidden");
    }

    const sequence = input.sequence as number;
    const inserted = await env.DB.prepare(
      "INSERT INTO remote_audio_signals(pairing_id,sender_ai_id,sender_sequence,signal_type,payload_json,created_at,expires_at) " +
      "SELECT ?,?,?,?,?,?,? WHERE EXISTS (SELECT 1 FROM remote_pairings WHERE pairing_id=? AND status='ACTIVE' AND expires_at>?) " +
      "AND ? = COALESCE((SELECT MAX(sender_sequence)+1 FROM remote_audio_signals WHERE pairing_id=? AND sender_ai_id=?),1)",
    ).bind(pairing.pairing_id, principal.aiId, sequence, input.type, JSON.stringify(input.payload), now,
      now + SIGNAL_TTL_SECONDS, pairing.pairing_id, now, sequence, pairing.pairing_id, principal.aiId).run();
    if ((inserted.meta.changes || 0) !== 1) return error(409, "audio_signal_sequence_conflict");
    return response(202, { state: "QUEUED", sequence, expiresAt: now + SIGNAL_TTL_SECONDS });
  }
  if (request.method === "GET") {
    if (!await allowSignalRate(env, principal.aiId, now)) return error(429, "audio_signal_rate_limited");
    const url = new URL(request.url);
    const after = Number(url.searchParams.get("after") || "0");
    if (!Number.isSafeInteger(after) || after < 0) return error(400, "invalid_audio_cursor");
    // Enforce the advertised 60-second retention even while a pairing remains ACTIVE.
    // Expired rows are no longer needed for delivery or sequence recovery.
    await env.DB.prepare("DELETE FROM remote_audio_signals WHERE expires_at<=?").bind(now).run();
    const rows = await env.DB.prepare(
      "SELECT signal_id AS signalId,sender_ai_id AS senderAiId,sender_sequence AS sequence,signal_type AS type,payload_json AS payloadJson,created_at AS createdAt,expires_at AS expiresAt " +
      "FROM remote_audio_signals WHERE pairing_id=? AND signal_id>? AND sender_ai_id<>? AND expires_at>? ORDER BY signal_id LIMIT 50",
    ).bind(pairing.pairing_id, after, principal.aiId, now).all<Record<string, unknown>>();
    const senderSequence = await env.DB.prepare(
      "SELECT COALESCE(MAX(sender_sequence),0)+1 AS next FROM remote_audio_signals WHERE pairing_id=? AND sender_ai_id=?",
    ).bind(pairing.pairing_id, principal.aiId).first<{ next: number }>();
    return response(200, { pairingId: pairing.pairing_id,
      nextSenderSequence: senderSequence?.next || 1,
      signals: rows.results.map(row => ({
      signalId: row.signalId, senderAiId: row.senderAiId, sequence: row.sequence, type: row.type,
      payload: JSON.parse(String(row.payloadJson)), createdAt: row.createdAt, expiresAt: row.expiresAt,
    })) });
  }
  return error(405, "method_not_allowed");
}
