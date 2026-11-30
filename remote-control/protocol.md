# Remote Control Protocol v0

## Session states

OFF
PAIRING
WAITING_FOR_LOCAL_APPROVAL
ACTIVE
STOPPED
EXPIRED
REVOKED

## Pairing

The tablet creates a single-use pairing request:

`POST /v1/remote/pairing/request`

The relay returns:

- pairing_id
- short_code
- expires_at

The short code is displayed locally on the tablet. The remote operator enters it in the control panel.

The relay must never return an Android credential, Cloudflare credential, or password.

## Approval

After the code is accepted, the tablet shows:

"Remote control request from <session fingerprint>. Allow?"

Only a local user action can transition the session to ACTIVE.

## Allowed command envelope

```json
{
  "command_id": "uuid",
  "session_id": "uuid",
  "type": "TAP",
  "issued_at": "ISO-8601",
  "expires_at": "ISO-8601",
  "sequence": 1,
  "payload": {
    "x": 0.5,
    "y": 0.5
  }
}
```

Coordinates are normalized 0..1. The agent rejects:

- expired commands;
- commands from another session;
- duplicate sequence numbers;
- unknown command types;
- malformed payloads;
- commands after STOPPED/REVOKED.

## Initial command allow-list

- TAP
- SWIPE
- BACK
- HOME
- RECENTS
- STOP

Later additions require a separate review.

## Screen transport

Screen frames are not sent through D1. D1 stores session metadata and audit events only.

A future WebRTC channel may transport the screen after MediaProjection approval. No screen recording is persisted by default.

## Emergency stop

The tablet must expose a local STOP action that:

1. immediately disables command execution;
2. closes the active session;
3. invalidates the session token;
4. records the stop event;
5. requires a new local approval before another session.

## Threat model

Assume the relay is compromised. The relay must not be sufficient to obtain unrestricted control.

The Android agent must independently validate session authenticity, command freshness, sequence, allow-list, and local approval state.
