# Remote Control Protocol v1 — relay contract

## Trust boundary

The Android tablet is the authority for local consent. The relay is an untrusted message broker: its database state alone must never cause Android to execute a command. Both participants authenticate with separate existing AI identities. A participant cannot operate its own tablet session as the remote operator.

## Lifecycle

`OFF → PAIRING → WAITING_FOR_LOCAL_APPROVAL → ACTIVE → STOPPED/EXPIRED/REVOKED`

1. Tablet owner requests a pairing. The relay returns a one-use 96-bit random base64url code. Only the owner sees it.
2. Code expires after 120 seconds. The operator submits it using a separately authenticated identity.
3. Tablet polls the pending request and shows the operator fingerprint. No network request can approve on behalf of the tablet owner.
4. A deliberate local tap is required before the Android client calls the approve endpoint.
5. Approved sessions expire after 10 minutes. Individual commands expire within 30 seconds.
6. Either participant can STOP. Only the tablet owner can REVOKE. A new session requires a new code and new local approval.

## Command envelope

```json
{
  "commandId": "UUID",
  "sequence": 1,
  "type": "TAP",
  "payload": { "x": 0.5, "y": 0.5 }
}
```

The server supplies issued/expiry timestamps. Sequences must be contiguous and strictly increasing. Supported commands: TAP, SWIPE, BACK, HOME, RECENTS, STOP. TAP coordinates are normalized 0..1. SWIPE coordinates are normalized 0..1 and duration is an integer from 50 to 10000 ms. Other commands require an empty payload. Unknown keys and command types are rejected.

## Client-side mandatory checks

Before any command execution, Android must verify: local state ACTIVE; exact pairing/session ID; expected next sequence; unexpired command; recognized command type; exact payload schema; and accessibility permission still enabled. Any mismatch, app interruption, screen lock, permission loss, or lease expiry must fail closed and stop execution.

## Revocation and delivery

Server STOP/REVOKE updates D1 state immediately. Polling is not instantaneous delivery. The client must poll frequently while active, use a short lease, and stop if the relay cannot be reached before the lease expires. The server never promises immediate remote revocation while the tablet is offline.

## Screen transport

No screen frames are sent to D1. MediaProjection requires a fresh Android OS consent prompt and a separate explicit user action. The relay's separate `/v1/remote/pairings/{id}/screen/signals` endpoint accepts bounded video-only SDP and video ICE metadata; screen signaling metadata expires after 60 seconds. The endpoint is not a media server and does not transport screen pixels. Android MediaProjection → WebRTC sender and authenticated operator viewer/answerer are implemented in source and pass CI; physical media connectivity and two-device end-to-end behavior remain unverified.

Screen signaling roles: the tablet owner is the offerer and may send `SCREEN_OFFER`; the paired operator may send `SCREEN_ANSWER`; either participant may exchange `SCREEN_ICE_CANDIDATE`; `SCREEN_STOP` is an empty-payload signaling hint. Both sides must also monitor the pairing's authoritative session status and stop media on STOP/REVOKE/expiry. The signaling endpoint does not grant session approval.
