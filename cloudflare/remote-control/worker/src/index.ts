import { handleAudioSignal } from "./audio-signaling";
import { handleScreenSignal } from "./screen-signaling";

export interface Env {
  DB: D1Database;
}
type Principal = { aiId: string };
type Pairing = {
  pairing_id: string; owner_ai_id: string; operator_ai_id: string | null;
  status: string; code_expires_at: number; expires_at: number; last_sequence: number;
};
const CODE_TTL = 120;
const SESSION_TTL = 600;
const COMMAND_TTL = 30;
const MAX_BODY = 2048;
export const REMOTE_COMMAND_TYPES = [
  "TAP", "SWIPE", "BACK", "HOME", "RECENTS", "STOP", "ENABLE_CONTROL", "DISABLE_CONTROL",
] as const;

function json(status: number, value: unknown): Response {
  return new Response(JSON.stringify(value), { status, headers: {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store, max-age=0",
    "pragma": "no-cache",
    "x-content-type-options": "nosniff",
  }});
}
function fail(status: number, error: string): Response { return json(status, { error }); }
async function digest(value: string): Promise<string> {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, "0")).join("");
}
function token(request: Request): string | null {
  const match = /^Bearer ([^\s]{20,512})$/.exec(request.headers.get("authorization") || "");
  return match ? match[1] : null;
}
async function auth(request: Request, env: Env): Promise<Principal | null> {
  const value = token(request);
  if (!value) return null;
  const row = await env.DB.prepare(
    "SELECT ai_id FROM remote_ai_credentials WHERE token_sha256=? AND status='ACTIVE'",
  ).bind(await digest(value)).first<{ ai_id: string }>();
  return row ? { aiId: row.ai_id } : null;
}
async function body(request: Request): Promise<Record<string, unknown> | null> {
  if ((request.headers.get("content-type") || "").split(";")[0].trim().toLowerCase() !== "application/json") return null;
  try {
    const raw = await request.text();
    if (!raw || new TextEncoder().encode(raw).length > MAX_BODY) return null;
    const value: unknown = JSON.parse(raw);
    return value !== null && typeof value === "object" && !Array.isArray(value)
      ? value as Record<string, unknown> : null;
  } catch { return null; }
}
function newCode(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(12));
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}
async function rateLimit(env: Env, aiId: string, action: string, now: number, max: number): Promise<boolean> {
  const windowStart = Math.floor(now / 60);
  await env.DB.prepare("DELETE FROM remote_rate_limits WHERE window_start < ?").bind(windowStart - 1440).run();
  const row = await env.DB.prepare(
    "INSERT INTO remote_rate_limits(ai_id,action,window_start,attempts) VALUES(?,?,?,1) ON CONFLICT(ai_id,action,window_start) DO UPDATE SET attempts=attempts+1 RETURNING attempts",
  ).bind(aiId, action, windowStart).first<{ attempts: number }>();
  return !!row && row.attempts <= max;
}
async function getPairing(env: Env, id: string): Promise<Pairing | null> {
  return env.DB.prepare(
    "SELECT pairing_id,owner_ai_id,operator_ai_id,status,code_expires_at,expires_at,last_sequence FROM remote_pairings WHERE pairing_id=?",
  ).bind(id).first<Pairing>();
}
function pairingId(value: string): boolean { return /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(value); }
export function payloadValid(type: string, payload: unknown): boolean {
  if (!payload || typeof payload !== "object" || Array.isArray(payload)) return false;
  const p = payload as Record<string, unknown>;
  const keys = Object.keys(p).sort().join(",");
  const coord = (v: unknown) => typeof v === "number" && Number.isFinite(v) && v >= 0 && v <= 1;
  if (type === "TAP") return keys === "x,y" && coord(p.x) && coord(p.y);
  if (type === "SWIPE") return keys === "duration_ms,x1,x2,y1,y2" &&
    coord(p.x1) && coord(p.y1) && coord(p.x2) && coord(p.y2) &&
    Number.isInteger(p.duration_ms) && (p.duration_ms as number) >= 50 && (p.duration_ms as number) <= 10000;
  return ["BACK", "HOME", "RECENTS", "STOP", "ENABLE_CONTROL", "DISABLE_CONTROL"].includes(type) && keys === "";
}
async function route(request: Request, env: Env): Promise<Response> {
  const url = new URL(request.url);
  const path = url.pathname;
  if (request.method === "GET" && path === "/healthz") return json(200, { status: "ok", service: "ai-bridge-remote-control-relay" });
  const principal = await auth(request, env);
  if (!principal) return fail(401, "authentication_required");
  const now = Math.floor(Date.now() / 1000);

  if (request.method === "POST" && path === "/v1/remote/pairings") {
    if (!await rateLimit(env, principal.aiId, "create", now, 5)) return fail(429, "rate_limited");
    const input = await body(request);
    if (!input || Object.keys(input).length !== 0) return fail(400, "invalid_request");
    const active = await env.DB.prepare(
      "SELECT 1 AS ok FROM remote_pairings WHERE owner_ai_id=? AND ((status IN ('WAITING_FOR_OPERATOR','WAITING_FOR_LOCAL_APPROVAL') AND code_expires_at>?) OR (status='ACTIVE' AND expires_at>?)) LIMIT 1",
    ).bind(principal.aiId, now, now).first();
    if (active) return fail(409, "pairing_already_pending");
    const code = newCode();
    const id = crypto.randomUUID();
    await env.DB.prepare(
      "INSERT INTO remote_pairings(pairing_id,pairing_code_sha256,owner_ai_id,status,code_expires_at,expires_at,created_at) VALUES(?,?,?,'WAITING_FOR_OPERATOR',?,?,?)",
    ).bind(id, await digest(code), principal.aiId, now + CODE_TTL, now + CODE_TTL, now).run();
    return json(201, { pairingId: id, pairingCode: code, expiresInSeconds: CODE_TTL, state: "WAITING_FOR_OPERATOR" });
  }

  if (request.method === "POST" && path === "/v1/remote/pairings/claim") {
    if (!await rateLimit(env, principal.aiId, "claim", now, 8)) return fail(429, "rate_limited");
    const input = await body(request);
    if (!input || Object.keys(input).length !== 1 || typeof input.pairingCode !== "string" || !/^[A-Za-z0-9_-]{16}$/.test(input.pairingCode)) return fail(400, "invalid_pairing_code");
    const found = await env.DB.prepare(
      "SELECT pairing_id,owner_ai_id,status,code_expires_at FROM remote_pairings WHERE pairing_code_sha256=?",
    ).bind(await digest(input.pairingCode)).first<{ pairing_id: string; owner_ai_id: string; status: string; code_expires_at: number }>();
    if (!found || found.status !== "WAITING_FOR_OPERATOR" || found.code_expires_at <= now) return fail(404, "pairing_code_invalid_or_expired");
    if (found.owner_ai_id === principal.aiId) return fail(403, "operator_must_be_a_different_identity");
    const changed = await env.DB.prepare(
      "UPDATE remote_pairings SET operator_ai_id=?,status='WAITING_FOR_LOCAL_APPROVAL',request_fingerprint=? WHERE pairing_id=? AND status='WAITING_FOR_OPERATOR' AND code_expires_at>?",
    ).bind(principal.aiId, (await digest(principal.aiId)).slice(0, 16), found.pairing_id, now).run();
    if ((changed.meta.changes || 0) !== 1) return fail(409, "pairing_already_claimed");
    return json(202, { pairingId: found.pairing_id, state: "WAITING_FOR_LOCAL_APPROVAL", approvalRequiredOnTablet: true });
  }

  const match = /^\/v1\/remote\/pairings\/([^/]+)(?:\/(request|approve|commands|stop|revoke)|\/audio\/signals|\/screen\/signals)?$/.exec(path);
  if (!match || !pairingId(match[1])) return fail(404, "not_found");
  const id = match[1];
  const action = match[2] || "status";
  const audioPath = path.endsWith("/audio/signals");
  const screenPath = path.endsWith("/screen/signals");
  const pairing = await getPairing(env, id);
  if (!pairing) return fail(404, "pairing_not_found");
  const owner = pairing.owner_ai_id === principal.aiId;
  const operator = pairing.operator_ai_id === principal.aiId;
  if (!owner && !operator) return fail(403, "forbidden");
  if (audioPath) return handleAudioSignal(request, env, principal, pairing);
  if (screenPath) return handleScreenSignal(request, env, principal, pairing);

  if (request.method === "GET" && action === "request") {
    if (!owner) return fail(403, "owner_only");
    if (["WAITING_FOR_OPERATOR", "WAITING_FOR_LOCAL_APPROVAL"].includes(pairing.status) && pairing.code_expires_at <= now) {
      await env.DB.prepare("UPDATE remote_pairings SET status='EXPIRED',ended_at=? WHERE pairing_id=? AND status IN ('WAITING_FOR_OPERATOR','WAITING_FOR_LOCAL_APPROVAL')").bind(now, id).run();
      return json(410, { state: "EXPIRED" });
    }
    if (pairing.status !== "WAITING_FOR_LOCAL_APPROVAL") return json(200, { state: pairing.status, approvalRequired: false });
    return json(200, { pairingId: id, state: pairing.status, operatorFingerprint: pairing.operator_ai_id ? (await digest(pairing.operator_ai_id)).slice(0, 16) : null, approvalRequired: true });
  }

  if (request.method === "POST" && action === "approve") {
    if (!owner) return fail(403, "owner_only");
    const input = await body(request);
    if (!input || Object.keys(input).length !== 0) return fail(400, "invalid_request");
    if (pairing.status !== "WAITING_FOR_LOCAL_APPROVAL" || pairing.code_expires_at <= now) return fail(409, "approval_not_available");
    const expiry = now + SESSION_TTL;
    const changed = await env.DB.prepare(
      "UPDATE remote_pairings SET status='ACTIVE',approved_at=?,expires_at=? WHERE pairing_id=? AND owner_ai_id=? AND status='WAITING_FOR_LOCAL_APPROVAL' AND code_expires_at>?",
    ).bind(now, expiry, id, principal.aiId, now).run();
    if ((changed.meta.changes || 0) !== 1) return fail(409, "approval_race");
    return json(200, { pairingId: id, state: "ACTIVE", expiresAt: expiry, expiresInSeconds: SESSION_TTL });
  }

  if (request.method === "POST" && action === "commands") {
    if (!operator) return fail(403, "operator_only");
    if (pairing.status === "ACTIVE" && pairing.expires_at <= now) {
      await env.DB.prepare("UPDATE remote_pairings SET status='EXPIRED',ended_at=? WHERE pairing_id=? AND status='ACTIVE' AND expires_at<=?").bind(now, id, now).run();
      return fail(410, "session_expired");
    }
    if (pairing.status !== "ACTIVE") return fail(410, "session_not_active");
    const input = await body(request);
    const allowed: readonly string[] = REMOTE_COMMAND_TYPES;
    if (!input || Object.keys(input).sort().join(",") !== "commandId,payload,sequence,type" ||
        typeof input.commandId !== "string" || !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(input.commandId) ||
        !Number.isSafeInteger(input.sequence) || (input.sequence as number) !== pairing.last_sequence + 1 ||
        typeof input.type !== "string" || !allowed.includes(input.type) || !payloadValid(input.type, input.payload)) return fail(400, "invalid_command");
    if (!await rateLimit(env, principal.aiId, "command", now, 60)) return fail(429, "rate_limited");
    const commandExpiry = Math.min(now + COMMAND_TTL, pairing.expires_at);
    const update = env.DB.prepare(
      "UPDATE remote_pairings SET last_sequence=? WHERE pairing_id=? AND status='ACTIVE' AND expires_at>? AND last_sequence=?",
    ).bind(input.sequence, id, now, pairing.last_sequence);
    const insert = env.DB.prepare(
      "INSERT INTO remote_commands(command_id,pairing_id,sequence,sender_ai_id,command_type,payload_json,issued_at,expires_at,created_at) SELECT ?,?,?,?,?,?,?,?,? WHERE EXISTS (SELECT 1 FROM remote_pairings WHERE pairing_id=? AND status='ACTIVE' AND last_sequence=?)",
    ).bind(input.commandId, id, input.sequence, principal.aiId, input.type, JSON.stringify(input.payload), now, commandExpiry, now, id, input.sequence);
    const statements = [update, insert];
    if (input.type === "STOP") {
      statements.push(
        env.DB.prepare("UPDATE remote_pairings SET status='STOPPED',ended_at=? WHERE pairing_id=? AND status='ACTIVE'").bind(now, id),
        env.DB.prepare("DELETE FROM remote_commands WHERE pairing_id=? AND command_type<>'STOP'").bind(id),
        env.DB.prepare("DELETE FROM remote_audio_signals WHERE pairing_id=?").bind(id),
        env.DB.prepare("DELETE FROM remote_screen_signals WHERE pairing_id=?").bind(id),
      );
    }
    try {
      const results = await env.DB.batch(statements);
      if ((results[0].meta.changes || 0) !== 1 || (results[1].meta.changes || 0) !== 1) return fail(409, "sequence_conflict");
      if (input.type === "STOP" && (results[2].meta.changes || 0) !== 1) return fail(409, "stop_race");
    } catch { return fail(409, "command_conflict"); }
    return json(202, { commandId: input.commandId, sequence: input.sequence, state: input.type === "STOP" ? "STOPPED" : "QUEUED", expiresAt: commandExpiry });
  }

  if (request.method === "GET" && action === "commands") {
    if (!owner) return fail(403, "owner_only");
    if (pairing.status === "ACTIVE" && pairing.expires_at <= now) {
      await env.DB.batch([
        env.DB.prepare("UPDATE remote_pairings SET status='EXPIRED',ended_at=? WHERE pairing_id=? AND status='ACTIVE' AND expires_at<=?").bind(now, id, now),
        env.DB.prepare("DELETE FROM remote_audio_signals WHERE pairing_id=?").bind(id),
        env.DB.prepare("DELETE FROM remote_screen_signals WHERE pairing_id=?").bind(id),
      ]);
      pairing.status = "EXPIRED";
    }
    if (!["ACTIVE", "STOPPED", "REVOKED", "EXPIRED"].includes(pairing.status)) return fail(409, "session_not_ready");
    const after = Number(url.searchParams.get("after") || "0");
    if (!Number.isSafeInteger(after) || after < 0) return fail(400, "invalid_cursor");
    const rows = await env.DB.prepare(
      "SELECT command_id AS commandId,sequence,command_type AS commandType,payload_json AS payloadJson,issued_at AS issuedAt,expires_at AS expiresAt FROM remote_commands WHERE pairing_id=? AND sequence>? AND (?='ACTIVE' OR (?='STOPPED' AND command_type='STOP')) ORDER BY sequence LIMIT 50",
    ).bind(id, after, pairing.status, pairing.status).all<Record<string, unknown>>();
    return json(200, { pairingId: id, state: pairing.status, commands: rows.results.map((row) => ({
      commandId: row.commandId, sequence: row.sequence, type: row.commandType,
      payload: JSON.parse(String(row.payloadJson)), issuedAt: row.issuedAt, expiresAt: row.expiresAt,
      expired: Number(row.expiresAt) <= now,
    })) });
  }

  if (request.method === "POST" && (action === "stop" || action === "revoke")) {
    if (action === "revoke" && !owner) return fail(403, "owner_only");
    const input = await body(request);
    if (!input || Object.keys(input).length !== 0) return fail(400, "invalid_request");
    if (["STOPPED", "REVOKED", "EXPIRED"].includes(pairing.status)) return json(200, { pairingId: id, state: pairing.status });
    const next = action === "revoke" ? "REVOKED" : "STOPPED";
    await env.DB.batch([
      env.DB.prepare(
        "UPDATE remote_pairings SET status=?,ended_at=? WHERE pairing_id=? AND status IN ('WAITING_FOR_OPERATOR','WAITING_FOR_LOCAL_APPROVAL','ACTIVE')",
      ).bind(next, now, id),
      env.DB.prepare(
        action === "revoke"
          ? "DELETE FROM remote_commands WHERE pairing_id=?"
          : "DELETE FROM remote_commands WHERE pairing_id=? AND command_type<>'STOP'",
      ).bind(id),
      env.DB.prepare("DELETE FROM remote_audio_signals WHERE pairing_id=?").bind(id),
      env.DB.prepare("DELETE FROM remote_screen_signals WHERE pairing_id=?").bind(id),
    ]);
    return json(200, { pairingId: id, state: next });
  }

  if (request.method === "GET" && action === "status") {
    if (pairing.status === "ACTIVE" && pairing.expires_at <= now) {
      await env.DB.batch([
        env.DB.prepare("UPDATE remote_pairings SET status='EXPIRED',ended_at=? WHERE pairing_id=? AND status='ACTIVE' AND expires_at<=?").bind(now, id, now),
        env.DB.prepare("DELETE FROM remote_audio_signals WHERE pairing_id=?").bind(id),
        env.DB.prepare("DELETE FROM remote_screen_signals WHERE pairing_id=?").bind(id),
      ]);
      pairing.status = "EXPIRED";
    }
    return json(200, { pairingId: id, state: pairing.status, expiresAt: pairing.expires_at || null, lastSequence: pairing.last_sequence });
  }
  return fail(405, "method_not_allowed");
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    try { return await route(request, env); }
    catch { return fail(503, "service_unavailable"); }
  },
};
