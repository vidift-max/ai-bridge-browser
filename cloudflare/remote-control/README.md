# AI Bridge Browser — Remote Control Relay (pre-release)

This is an isolated Cloudflare Worker relay for the Android remote-control safety console.

## Current scope

- Authenticates both participants with existing AI Bridge bearer credentials by checking SHA-256 digests in the existing D1 `ai_credentials` table.
- Creates a high-entropy, one-use pairing code (12 random bytes, base64url), returned only to the tablet owner.
- Expires unclaimed codes after 120 seconds.
- Requires a different authenticated AI identity to claim the code.
- Leaves the pairing in `WAITING_FOR_LOCAL_APPROVAL`; the tablet owner must explicitly call the approval endpoint after a local confirmation UI.
- Limits an approved session to 10 minutes and each queued command to at most 30 seconds.
- Enforces a command allow-list, strict payload keys, normalized coordinates, monotonic contiguous sequence numbers, and per-minute request limits.
- Supports server-side STOP and owner-only REVOKE.
- Stores command metadata and small JSON payloads in D1; it does not transport screen frames.

## Endpoints

All endpoints except `GET /healthz` require `Authorization: Bearer <existing AI credential>`.

| Method | Path | Role |
|---|---|---|
| POST | `/v1/remote/pairings` | Tablet owner creates a one-time code |
| POST | `/v1/remote/pairings/claim` | Different AI identity claims code |
| GET | `/v1/remote/pairings/{id}/request` | Tablet polls for a pending approval request |
| POST | `/v1/remote/pairings/{id}/approve` | Tablet owner approves locally |
| GET | `/v1/remote/pairings/{id}` | Either participant reads state |
| POST | `/v1/remote/pairings/{id}/commands` | Operator queues one command |
| GET | `/v1/remote/pairings/{id}/commands?after=N` | Tablet polls commands |
| POST | `/v1/remote/pairings/{id}/stop` | Either participant stops |
| POST | `/v1/remote/pairings/{id}/revoke` | Tablet owner revokes |\n| POST | `/v1/remote/pairings/{id}/audio/signals` | Active participant sends short-lived WebRTC signaling metadata |\n| GET | `/v1/remote/pairings/{id}/audio/signals?after=N` | Active participant polls the other participant’s signaling metadata |

Pairing creation and claim bodies are JSON. Creation requires `{}`; claim requires `{"pairingCode":"..."}`. Approval/stop/revoke require `{}`. Command bodies contain `commandId` (UUID), `sequence` (next integer), `type`, and `payload`.

## D1 setup

Apply both migrations to the existing `ai-phone-messenger-db` D1 database, in order, using each config's own migration directory:

1. Set the same real D1 database ID in `cloudflare/wrangler.toml` and `cloudflare/remote-control/wrangler.toml`.
2. From `cloudflare/`, apply the existing AI Phone/Messenger schema with `wrangler d1 migrations apply ai-phone-messenger-db --config wrangler.toml`.
3. From `cloudflare/`, apply the relay schema with `wrangler d1 migrations apply ai-phone-messenger-db --config remote-control/wrangler.toml`.

Do not create a second database. The ID remains a placeholder in this PR, and no migration has been applied by this change.

## Important safety gates

- This Worker is not deployed. No public relay URL exists from this PR.
- The Android app is not yet wired to these endpoints.
- The local approval UI must be implemented and tested before pairing can become ACTIVE.
- The relay does not capture or stream the tablet screen or audio media. WebRTC signaling routes store only bounded offer/answer/ICE/hang-up metadata for 60 seconds; expired SDP/ICE payloads are erased during polling while sequence tombstones remain until the pairing ends. STOP, REVOKE, and detected lease expiry delete all signaling rows. Audio frames must remain DTLS-SRTP peer-to-peer.
- A relay-side approval is not a substitute for Android-side validation. The Android agent must independently verify active local approval, expiry, session identity, sequence, and command payload before executing anything.
- The relay currently stores a bounded command queue in D1; this is control metadata, not a screen transport.
- STOP/REVOKE invalidate server state, but a disconnected tablet cannot receive revocation instantly. The Android client must fail closed on short polling/lease expiry and never execute stale queued commands.
- No paid service, plan upgrade, deploy, credential creation, or device permission activation is part of this change.
