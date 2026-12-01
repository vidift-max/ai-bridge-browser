# GitHub Tablet Inbox Protocol — v1

## Purpose

This document defines the read-only command mailbox consumed by the Android tablet companion. GitHub is the command mailbox transport; Cloudflare is only a website the browser may visit after an explicitly approved session.

The current implementation also has a separate private receipt repository for bounded command results and on-demand PNG capture. That receipt channel is independent from the read-only command repository and is not a live video stream.

## Storage boundary

- Use a dedicated **private control repository**, separate from the application source repository.
- The tablet command credential is a fine-grained GitHub token with **Contents: Read-only** for that one private repository only.
- The tablet client makes HTTPS GET requests only to the GitHub Contents API and never writes to the command repository.
- Receipt publication uses a separate credential and a separate private receipt repository.
- Never place credentials in the inbox JSON, command payloads, commit messages, URLs, logs, or screenshots.
- Do not reuse the command token with Contents: write, Actions: write, Administration, or organization permissions.
- Saving target/token settings on the tablet does not start polling or approve a session.

## Document shape

The JSON file must contain exactly four top-level keys:

```json
{
  "state": "ACTIVE",
  "pairingId": "pairing_session_123456",
  "deviceId": "tablet01",
  "commands": []
}
```

- `state`: exactly `ACTIVE` or `STOPPED`.
- `pairingId`: string matching `[A-Za-z0-9_-]{16,128}`, equal to the locally approved pairing.
- `deviceId`: string matching `[A-Za-z0-9_-]{8,64}`, equal to the locally configured receipt device identity.
- `commands`: array with at most 256 command objects, strictly increasing positive integer `sequence` values.
- `STOPPED` must have an empty command array.
- Unknown top-level fields and invalid `state`, `pairingId` or `deviceId` are rejected.

## Command envelope

Every command must contain exactly:

```json
{
  "commandId": "123e4567-e89b-12d3-a456-426614174000",
  "type": "TAP",
  "sequence": 1,
  "issuedAt": 1790000000,
  "expiresAt": 1790000010,
  "expired": false,
  "payload": { "x": 0.5, "y": 0.5 }
}
```

Supported types and exact payloads:

| Type | Payload |
|---|---|
| GET_DEVICE_STATUS | `{}` |
| TAP | `{"x":0.0,"y":0.0}` — normalized coordinates 0..1 |
| SWIPE | `{"x1":0.0,"y1":0.0,"x2":1.0,"y2":1.0,"duration_ms":500}` |
| TYPE | `{"text":"..." }` — maximum 2000 characters; only for non-sensitive text |
| SCROLL | `{"direction":"FORWARD"}` or `{"direction":"BACKWARD"}` |
| BACK, HOME, RECENTS, STOP | empty object `{}` |

Additional envelope rules:
- `commandId` is a UUID.
- `sequence`, `issuedAt` and `expiresAt` are integer JSON numbers, not strings/fractions.
- `expiresAt` must be later than `issuedAt`; a command lifetime cannot exceed 30 seconds.
- `expired` must be Boolean `false`.
- Payload keys must match the command type exactly.
- No URLs, scripts, shell commands or arbitrary executable instructions are accepted.
- `TYPE` must never be used for passwords, OTPs, tokens, API keys or other sensitive credentials.
- The tablet independently checks pairing, device identity, sequence replay, issue/expiry times, local lease, local master switch and live Accessibility service.

## Owner/session boundary

1. The owner configures the private command repository target and read-only credential locally.
2. The owner configures the separate private receipt repository and device identity locally.
3. A pending pairing is created and identified by the local owner flow.
4. The owner explicitly approves that exact pairing and confirms with the Android device credential.
5. A short-lived, one-use capability is required at poller start.
6. The local master switch must be enabled by the owner.
7. Accessibility must be locally enabled before gesture commands can execute.
8. STOP, expiry, revocation, loss of Accessibility, malformed data, transport errors or a disabled master switch close the local session.

The implementation now contains an owner-session coordinator for the GitHub command source and separate receipt publisher. This does not prove physical activation.

## Receipt and screen-return boundary

Command results are published to the separate private receipt repository using a separate receipt credential. Receipts are bounded and allow-listed.

The Android capture service supports an **explicitly consented one-shot PNG upload** to the configured private receipt repository. It is not live video and does not operate silently.

Screen capture remains gated by Android MediaProjection consent. No screenshot is captured without the owner's local authorization.

GitHub repository storage is therefore an interim bounded receipt/snapshot mechanism, not a realtime screen-stream transport.

## Current decision

This protocol is an implementation contract and security boundary. It does not by itself prove operational control.

The remaining proof gates are:

1. configure both private channels on the physical tablet;
2. approve one exact pairing locally;
3. publish a real command;
4. verify the tablet executes it;
5. verify a real receipt returns;
6. verify an explicitly authorized screen capture returns;
7. verify a real TAP/TYPE/SCROLL operation;
8. verify STOP/revoke/expiry behavior physically.

Until those gates are demonstrated on the Android device, classify the overall feature as **BLOCKED**, not PASS.
