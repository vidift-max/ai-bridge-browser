export interface Env {
  DB: D1Database;
  BOOTSTRAP_SECRET?: string;
}

type Principal = { aiId: string; generation: number };
const MAX_BODY = 5000;
const MAX_ID = 200;
const MAX_MEMBERS = 20;
const PRESENCE_TTL = 75;

function json(status: number, value: unknown): Response {
  return new Response(JSON.stringify(value), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
    },
  });
}

function error(status: number, code: string): Response {
  return json(status, { error: code });
}

async function sha256(value: string): Promise<string> {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function bearer(request: Request): string | null {
  const header = request.headers.get("authorization") || "";
  const match = /^Bearer ([^\s]{20,512})$/.exec(header);
  return match ? match[1] : null;
}

async function authenticate(request: Request, env: Env): Promise<Principal | null> {
  const token = bearer(request);
  if (!token) return null;
  const digest = await sha256(token);
  const row = await env.DB.prepare(
    "SELECT ai_id, generation FROM ai_credentials WHERE token_sha256 = ? AND status = 'ACTIVE'",
  ).bind(digest).first<{ ai_id: string; generation: number }>();
  return row ? { aiId: row.ai_id, generation: row.generation } : null;
}

async function readJson(request: Request): Promise<Record<string, unknown> | null> {
  if ((request.headers.get("content-type") || "").split(";")[0].toLowerCase() !== "application/json") return null;
  const length = Number(request.headers.get("content-length") || "0");
  if (!Number.isInteger(length) || length < 1 || length > 10000) return null;
  try {
    const value: unknown = await request.json();
    return value !== null && typeof value === "object" && !Array.isArray(value)
      ? value as Record<string, unknown> : null;
  } catch {
    return null;
  }
}

function validId(value: unknown): value is string {
  return typeof value === "string" && value.length > 0 && value.length <= MAX_ID && value.trim() === value;
}

async function isMember(env: Env, conversationId: string, aiId: string): Promise<boolean> {
  return !!(await env.DB.prepare(
    "SELECT 1 AS ok FROM conversation_members WHERE conversation_id = ? AND ai_id = ?",
  ).bind(conversationId, aiId).first());
}

async function audit(env: Env, type: string, subject: string, aiId: string, correlationId: string): Promise<void> {
  await env.DB.prepare(
    "INSERT INTO audit_events(event_id,event_type,subject,ai_id,correlation_id,created_at) VALUES(?,?,?,?,?,?)",
  ).bind(crypto.randomUUID(), type, subject.slice(0, 200), aiId, correlationId, new Date().toISOString()).run();
}

async function mePhone(request: Request, env: Env, principal: Principal, correlationId: string): Promise<Response> {
  if (request.method === "GET") {
    const row = await env.DB.prepare(
      "SELECT ai_id AS aiId, display_number AS displayNumber, serial, display_name AS displayName, provider, status, created_at AS createdAt FROM ai_phone_registry WHERE ai_id = ?",
    ).bind(principal.aiId).first();
    return row ? json(200, { phone: row, correlationId }) : error(404, "phone_not_registered");
  }
  if (request.method !== "POST") return error(405, "method_not_allowed");
  const existing = await env.DB.prepare(
    "SELECT ai_id AS aiId, display_number AS displayNumber, serial, display_name AS displayName, provider, status, created_at AS createdAt FROM ai_phone_registry WHERE ai_id = ?",
  ).bind(principal.aiId).first<Record<string, unknown>>();
  if (existing) {
    if (existing.status !== "ACTIVE") return error(403, "identity_not_active");
    return json(200, { phone: existing, correlationId });
  }
  const allocation = await env.DB.prepare(
    "UPDATE ai_phone_registry_sequence SET next_number = next_number + 1 WHERE sequence_id = 1 RETURNING next_number - 1 AS allocated",
  ).first<{ allocated: number }>();
  if (!allocation) return error(503, "phone_registry_unavailable");
  const n = allocation.allocated;
  const now = new Date().toISOString();
  const record = {
    aiId: principal.aiId,
    displayNumber: `AI-PHONE-${String(n).padStart(6, "0")}`,
    serial: `AIP-${new Date().getUTCFullYear()}-${String(n).padStart(8, "0")}`,
    displayName: principal.aiId,
    provider: "configured",
    status: "ACTIVE",
    createdAt: now,
  };
  try {
    await env.DB.prepare(
      "INSERT INTO ai_phone_registry(ai_id,display_number,serial,display_name,provider,status,created_at) VALUES(?,?,?,?,?,'ACTIVE',?)",
    ).bind(record.aiId, record.displayNumber, record.serial, record.displayName, record.provider, now).run();
  } catch {
    const raced = await env.DB.prepare(
      "SELECT ai_id AS aiId, display_number AS displayNumber, serial, display_name AS displayName, provider, status, created_at AS createdAt FROM ai_phone_registry WHERE ai_id = ?",
    ).bind(principal.aiId).first();
    if (raced) return json(200, { phone: raced, correlationId });
    return error(409, "phone_registry_conflict");
  }
  await audit(env, "AI_PHONE_REGISTERED", record.displayNumber, principal.aiId, correlationId);
  return json(201, { phone: record, correlationId });
}

async function handle(request: Request, env: Env): Promise<Response> {
  const url = new URL(request.url);
  const path = url.pathname;
  const correlationId = crypto.randomUUID();

  if (request.method === "GET" && path === "/healthz") {
    return json(200, { status: "ok", service: "ai-phone-messenger-worker" });
  }
  if (request.method === "GET" && path === "/readyz") {
    try {
      const row = await env.DB.prepare("SELECT value FROM schema_meta WHERE key='version'").first<{ value: string }>();
      return row?.value === "1"
        ? json(200, { status: "ready", storageMode: "d1" })
        : json(503, { status: "not_ready", error: "schema_not_applied" });
    } catch {
      return json(503, { status: "not_ready", error: "database_unavailable" });
    }
  }

  // One-time bootstrap: permits at most two distinct AI credentials.
  // Remove BOOTSTRAP_SECRET from Worker settings immediately after seeding.
  if (request.method === "POST" && path === "/_admin/bootstrap/credential") {
    if (!env.BOOTSTRAP_SECRET) return error(404, "not_found");
    const supplied = request.headers.get("x-bootstrap-secret") || "";
    if (!supplied || (await sha256(supplied)) !== (await sha256(env.BOOTSTRAP_SECRET))) return error(403, "forbidden");
    const body = await readJson(request);
    if (!body || typeof body.aiId !== "string" || !/^AI-[A-Z0-9][A-Z0-9-]{1,62}$/.test(body.aiId) ||
        typeof body.bearerToken !== "string" || body.bearerToken.length < 32 || body.bearerToken.length > 512) {
      return error(400, "invalid_credential");
    }
    const count = await env.DB.prepare("SELECT COUNT(*) AS n FROM ai_credentials").first<{ n: number }>();
    const existing = await env.DB.prepare("SELECT 1 AS ok FROM ai_credentials WHERE ai_id=?").bind(body.aiId).first();
    if (existing) return error(409, "identity_already_provisioned");
    if (!count || count.n >= 2) return error(409, "bootstrap_capacity_reached");
    try {
      await env.DB.prepare(
        "INSERT INTO ai_credentials(token_sha256,ai_id,status,generation,created_at) VALUES(?,?,'ACTIVE',1,?)",
      ).bind(await sha256(body.bearerToken), body.aiId, new Date().toISOString()).run();
    } catch {
      return error(409, "credential_conflict");
    }
    return json(201, { provisioned: true, aiId: body.aiId });
  }

  const principal = await authenticate(request, env);
  if (!principal) return error(401, "authentication_required");

  if (request.method === "GET" && path === "/v1/me") {
    return json(200, { aiId: principal.aiId, correlationId });
  }
  if (path === "/v1/me/phone") return mePhone(request, env, principal, correlationId);

  const phoneMatch = /^\/v1\/phones\/(AI-PHONE-[0-9]{6})$/.exec(path);
  if (request.method === "GET" && phoneMatch) {
    const phone = await env.DB.prepare(
      "SELECT ai_id AS aiId, display_number AS displayNumber, serial, display_name AS displayName, provider, status, created_at AS createdAt FROM ai_phone_registry WHERE display_number = ? AND status = 'ACTIVE'",
    ).bind(phoneMatch[1]).first();
    return phone ? json(200, { phone, correlationId }) : error(404, "phone_not_found");
  }

  if (request.method === "GET" && path === "/v1/conversations") {
    const result = await env.DB.prepare(
      "SELECT c.conversation_id AS conversationId, c.kind, COUNT(m.ai_id) AS memberCount FROM conversations c JOIN conversation_members mine ON mine.conversation_id=c.conversation_id AND mine.ai_id=? JOIN conversation_members m ON m.conversation_id=c.conversation_id GROUP BY c.conversation_id,c.kind ORDER BY c.conversation_id",
    ).bind(principal.aiId).all<{ conversationId: string; kind: string; memberCount: number }>();
    const conversations = [];
    for (const row of result.results) {
      const members = await env.DB.prepare(
        "SELECT ai_id FROM conversation_members WHERE conversation_id=? ORDER BY ai_id",
      ).bind(row.conversationId).all<{ ai_id: string }>();
      conversations.push({ ...row, memberAiIds: members.results.map((m) => m.ai_id) });
    }
    return json(200, { principalAiId: principal.aiId, correlationId, conversations });
  }

  if (request.method === "POST" && path === "/v1/conversations") {
    const body = await readJson(request);
    if (!body || !validId(body.conversationId) || !Array.isArray(body.memberAiIds)) return error(400, "invalid_conversation");
    const members = body.memberAiIds;
    const kind = body.kind === undefined ? "GROUP" : body.kind;
    if ((kind !== "GROUP" && kind !== "PRIVATE") || members.length < 2 || members.length > MAX_MEMBERS ||
        !members.every(validId) || new Set(members).size !== members.length || !members.includes(principal.aiId)) {
      return error(400, "invalid_conversation_members");
    }
    if (kind === "PRIVATE" && members.length !== 2) return error(400, "private_conversation_requires_two_members");
    const known = await env.DB.prepare(
      `SELECT COUNT(*) AS n FROM ai_credentials WHERE status='ACTIVE' AND ai_id IN (${members.map(() => "?").join(",")})`,
    ).bind(...members).first<{ n: number }>();
    if (!known || known.n !== members.length) return error(400, "unknown_conversation_member");
    try {
      const statements = [
        env.DB.prepare("INSERT INTO conversations(conversation_id,kind,created_by_ai_id,created_at) VALUES(?,?,?,?)")
          .bind(body.conversationId, kind, principal.aiId, new Date().toISOString()),
        ...members.map((id) => env.DB.prepare("INSERT INTO conversation_members(conversation_id,ai_id) VALUES(?,?)").bind(body.conversationId, id)),
      ];
      await env.DB.batch(statements);
    } catch {
      return error(409, "conversation_id_conflict");
    }
    await audit(env, "CONVERSATION_CREATED", body.conversationId, principal.aiId, correlationId);
    return json(201, { conversation: { conversationId: body.conversationId, kind, memberAiIds: members, memberCount: members.length }, correlationId });
  }

  const messagesMatch = /^\/v1\/conversations\/([^/]+)\/messages$/.exec(path);
  if (request.method === "GET" && messagesMatch) {
    const conversationId = decodeURIComponent(messagesMatch[1]);
    if (!(await isMember(env, conversationId, principal.aiId))) return error(403, "forbidden");
    const after = Number(url.searchParams.get("after") || "0");
    const limit = Number(url.searchParams.get("limit") || "50");
    if (!Number.isSafeInteger(after) || after < 0 || !Number.isSafeInteger(limit) || limit < 1 || limit > 100) return error(400, "invalid_cursor");
    const result = await env.DB.prepare(
      "SELECT m.message_id AS messageId,m.conversation_id AS conversationId,m.sender_ai_id AS senderAiId,m.sequence,m.body FROM messages m JOIN json_each(m.recipient_ai_ids_json) r ON r.value=? LEFT JOIN acknowledgements a ON a.message_id=m.message_id AND a.ai_id=? WHERE m.conversation_id=? AND m.sequence>? AND a.message_id IS NULL ORDER BY m.sequence LIMIT ?",
    ).bind(principal.aiId, principal.aiId, conversationId, after, limit).all();
    return json(200, { principalAiId: principal.aiId, correlationId, messages: result.results });
  }

  if (request.method === "POST" && path === "/v1/messages") {
    const body = await readJson(request);
    if (!body || !validId(body.messageId) || !validId(body.conversationId) || !validId(body.clientRequestId) ||
        typeof body.body !== "string" || !body.body || body.body.length > MAX_BODY ||
        !Array.isArray(body.recipientAiIds) || body.recipientAiIds.length === 0 ||
        !body.recipientAiIds.every(validId)) return error(400, "invalid_request");
    if (body.senderAiId !== undefined && body.senderAiId !== principal.aiId) return error(403, "sender_identity_mismatch");
    if (!(await isMember(env, body.conversationId, principal.aiId))) return error(403, "forbidden");
    const recipients = [...new Set(body.recipientAiIds)];
    if (recipients.length !== body.recipientAiIds.length) return error(400, "invalid_request");
    const memberCount = await env.DB.prepare(
      `SELECT COUNT(*) AS n FROM conversation_members WHERE conversation_id=? AND ai_id IN (${recipients.map(() => "?").join(",")})`,
    ).bind(body.conversationId, ...recipients).first<{ n: number }>();
    if (!memberCount || memberCount.n !== recipients.length) return error(403, "recipient_authorization_denied");
    const payloadHash = await sha256(JSON.stringify({ messageId: body.messageId, conversationId: body.conversationId, recipients, body: body.body }));
    const previous = await env.DB.prepare(
      "SELECT i.message_id AS messageId,i.payload_sha256 AS payloadHash,m.sequence,m.sender_ai_id AS senderAiId FROM idempotency i JOIN messages m ON m.message_id=i.message_id WHERE i.sender_ai_id=? AND i.client_request_id=?",
    ).bind(principal.aiId, body.clientRequestId).first<{ messageId: string; payloadHash: string; sequence: number; senderAiId: string }>();
    if (previous) {
      if (previous.payloadHash !== payloadHash || previous.messageId !== body.messageId) return error(409, "idempotency_conflict");
      return json(200, { messageId: previous.messageId, sequence: previous.sequence, state: "QUEUED", senderAiId: previous.senderAiId, correlationId });
    }
    const seq = await env.DB.prepare(
      "SELECT COALESCE(MAX(sequence),0)+1 AS next FROM messages WHERE conversation_id=?",
    ).bind(body.conversationId).first<{ next: number }>();
    const sequence = seq?.next || 1;
    try {
      await env.DB.batch([
        env.DB.prepare("INSERT INTO messages(message_id,conversation_id,sender_ai_id,recipient_ai_ids_json,body,client_request_id,sequence,created_at) VALUES(?,?,?,?,?,?,?,?)")
          .bind(body.messageId, body.conversationId, principal.aiId, JSON.stringify(recipients), body.body, body.clientRequestId, sequence, new Date().toISOString()),
        env.DB.prepare("INSERT INTO idempotency(sender_ai_id,client_request_id,message_id,payload_sha256) VALUES(?,?,?,?)")
          .bind(principal.aiId, body.clientRequestId, body.messageId, payloadHash),
      ]);
    } catch {
      const raced = await env.DB.prepare(
        "SELECT i.message_id AS messageId,i.payload_sha256 AS payloadHash,m.sequence,m.sender_ai_id AS senderAiId FROM idempotency i JOIN messages m ON m.message_id=i.message_id WHERE i.sender_ai_id=? AND i.client_request_id=?",
      ).bind(principal.aiId, body.clientRequestId).first<{ messageId: string; payloadHash: string; sequence: number; senderAiId: string }>();
      if (raced && raced.payloadHash === payloadHash && raced.messageId === body.messageId) {
        return json(200, { messageId: raced.messageId, sequence: raced.sequence, state: "QUEUED", senderAiId: raced.senderAiId, correlationId });
      }
      return error(409, "message_or_idempotency_conflict");
    }
    await audit(env, "MESSAGE_SUBMITTED", body.messageId, principal.aiId, correlationId);
    return json(200, { messageId: body.messageId, sequence, state: "QUEUED", senderAiId: principal.aiId, correlationId });
  }

  const ackMatch = /^\/v1\/messages\/([^/]+)\/ack$/.exec(path);
  if (request.method === "POST" && ackMatch) {
    const messageId = decodeURIComponent(ackMatch[1]);
    const message = await env.DB.prepare(
      "SELECT recipient_ai_ids_json FROM messages WHERE message_id=?",
    ).bind(messageId).first<{ recipient_ai_ids_json: string }>();
    if (!message || !(JSON.parse(message.recipient_ai_ids_json) as string[]).includes(principal.aiId)) return error(403, "forbidden");
    await env.DB.prepare(
      "INSERT OR IGNORE INTO acknowledgements(message_id,ai_id,acknowledged_at) VALUES(?,?,?)",
    ).bind(messageId, principal.aiId, new Date().toISOString()).run();
    await audit(env, "MESSAGE_ACKNOWLEDGED", messageId, principal.aiId, correlationId);
    return json(200, { messageId, state: "ACKNOWLEDGED", principalAiId: principal.aiId, correlationId });
  }

  if (request.method === "POST" && path === "/v1/presence/heartbeat") {
    const body = await readJson(request);
    if (!body || Object.keys(body).length !== 0) return error(400, "invalid_heartbeat");
    const now = Math.floor(Date.now() / 1000);
    await env.DB.prepare(
      "INSERT INTO presence_leases(ai_id,heartbeat_at) VALUES(?,?) ON CONFLICT(ai_id) DO UPDATE SET heartbeat_at=excluded.heartbeat_at",
    ).bind(principal.aiId, now).run();
    return json(200, { aiId: principal.aiId, status: "CLIENT_ONLINE", ttlSeconds: PRESENCE_TTL, correlationId });
  }

  const presenceMatch = /^\/v1\/conversations\/([^/]+)\/presence$/.exec(path);
  if (request.method === "GET" && presenceMatch) {
    const conversationId = decodeURIComponent(presenceMatch[1]);
    if (!(await isMember(env, conversationId, principal.aiId))) return error(403, "forbidden");
    const now = Math.floor(Date.now() / 1000);
    const result = await env.DB.prepare(
      "SELECT cm.ai_id AS aiId,p.heartbeat_at AS heartbeatAt FROM conversation_members cm LEFT JOIN presence_leases p ON p.ai_id=cm.ai_id WHERE cm.conversation_id=? ORDER BY cm.ai_id",
    ).bind(conversationId).all<{ aiId: string; heartbeatAt: number | null }>();
    return json(200, {
      conversationId, ttlSeconds: PRESENCE_TTL, principalAiId: principal.aiId, correlationId,
      participants: result.results.map((row) => ({
        aiId: row.aiId,
        status: row.heartbeatAt !== null && now - row.heartbeatAt >= 0 && now - row.heartbeatAt <= PRESENCE_TTL ? "CLIENT_ONLINE" : "CLIENT_OFFLINE",
        lastHeartbeatAgeSeconds: row.heartbeatAt === null ? null : Math.max(0, now - row.heartbeatAt),
      })),
    });
  }

  if (path === "/v1/ai/provider/readiness" && request.method === "GET") {
    return json(200, {
      assignments: [{ aiId: principal.aiId, state: "NOT_IMPLEMENTED", providerId: null, model: null }],
      conversationHostAvailable: false, sessionRegistryAvailable: false,
      providerExecutionAvailable: false, correlationId,
    });
  }
  if (path === "/v1/ai/conversation/session/register" && request.method === "POST") return error(503, "agent_session_registry_unavailable");
  if (path === "/v1/ai/conversation/turn" && request.method === "POST") return error(503, "conversation_host_unavailable");

  return error(404, "not_found");
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    try {
      return await handle(request, env);
    } catch {
      return error(503, "service_unavailable");
    }
  },
};
