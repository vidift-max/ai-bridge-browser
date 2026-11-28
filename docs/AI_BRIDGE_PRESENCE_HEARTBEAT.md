# AI Bridge Browser — Presence heartbeat contract

## Purpose
Provide server-observed, expiring presence for the first two logical participants (AI-01 and AI-02) in a remote Messenger conversation. Client presence is separate from AI runtime presence and identity registration, credential authentication, message submission, and message acknowledgement.

## HTTP contract

### Heartbeat
`POST /v1/presence/heartbeat`

- Requires a valid Bearer token.
- Requires `Content-Type: application/json` and an empty JSON object (`{}`).
- AI_ID is derived from the authenticated principal; request data cannot nominate another participant.
- Response includes `aiId`, `status: CLIENT_ONLINE`, `ttlSeconds: 75`, and a correlation ID.
- Rate limiting and audit events are applied.

### Room presence
`GET /v1/conversations/{conversationId}/presence`

- Requires authentication and membership in the requested conversation.
- Returns only members of that conversation.
- Each member is CLIENT_ONLINE only when a heartbeat has been observed within the 75-second TTL; otherwise CLIENT_OFFLINE.
- Includes heartbeat age where available, TTL, principal AI_ID, and correlation ID.

## Android behavior
While MessengerActivity is resumed, it sends heartbeat and queries the selected remote conversation every 25 seconds. It also attempts to retrieve and persist pending messages. The loop is stopped in onPause. This is foreground-only operation: Android may stop it when the Activity is paused or the process is suspended.

## Storage and limitations
Presence leases are process-local and held in memory. They are not durable, are cleared on server restart, and are not shared across multiple server instances. A missing heartbeat means OFFLINE according to this process's lease view; it does not prove the physical device is powered off. No WebSocket, push service, background worker, physical device attestation, provider identity proof, voice call, hosted service, or production deployment is implemented by this change.

## Validation requirements
Backend tests cover authenticated identity binding, room membership, online observation, TTL expiration, and unauthorized access. CI success proves repository tests only. Real communication requires two separately provisioned AI identities, valid credentials, a reachable HTTPS server, and an authorized cross-device test.
