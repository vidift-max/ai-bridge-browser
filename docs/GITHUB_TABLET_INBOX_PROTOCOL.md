# GitHub Tablet Inbox Protocol — v1

## Purpose

This document defines the read-only command mailbox consumed by the Android tablet companion. GitHub is the mailbox transport; Cloudflare is only a website the browser may visit after an explicitly approved session. This protocol does not provide a screen-return or acknowledgement channel.

## Storage boundary

- Use a dedicated **private control repository**, separate from the application source repository.
- The tablet credential is a fine-grained GitHub token with **Contents: Read-only** for that one private repository only.
- The tablet client makes HTTPS GET requests only to the GitHub Contents API, disables redirects, bounds timeouts and response size, and never writes to GitHub.
- Never place credentials in the inbox JSON, command payloads, commit messages, URLs, logs, or screenshots.
- Do not reuse a token with Contents: write, Actions: write, Administration, or organization permissions.
- Saving the target/token on the tablet does not start polling or approve a session.

## Document shape

The JSON file must contain exactly three top-level keys:

```json
{
  "state": "ACTIVE",
  "pairingId": "pairing_session_123456",
  "commands": []
}
```

- `state`: exactly the string `ACTIVE` or `STOPPED`.
- `pairingId`: string matching `[A-Za-z0-9_-]{16,128}`, equal to the locally approved pairing.
- `commands`: array with at most 256 command objects, strictly increasing positive integer `sequence` values.
- `STOPPED` must have an empty command array.
- Unknown top-level fields and non-string `state` / `pairingId` are rejected.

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
| TAP | `{"x":0.0,"y":0.0}` — normalized coordinates 0..1 |
| SWIPE | `{"x1":0.0,"y1":0.0,"x2":1.0,"y2":1.0,"duration_ms":500}` |
| BACK, HOME, RECENTS, STOP | empty object `{}` |

Additional envelope rules:
- `commandId` is a UUID.
- `sequence`, `issuedAt`, and `expiresAt` are integer JSON numbers, not strings/fractions.
- `expiresAt` must be later than `issuedAt`; a command lifetime cannot exceed 30 seconds.
- `expired` must be the Boolean `false`.
- Payload keys must match the command type exactly. No URLs, scripts, shell commands, arbitrary text, or extra parameters are accepted.
- The tablet independently checks pairing, sequence replay, issue/expiry times, local lease, local master switch and live Accessibility service.

## Owner/session boundary

1. The owner configures the private repository target and a read-only token locally.
2. A pending pairing must be created and identified by the local owner flow.
3. The owner explicitly approves that exact pairing and confirms with the Android device credential.
4. A short-lived, one-use capability is required at poller start; local master switch and Accessibility must also be active.
5. STOP, expiry, revocation, loss of Accessibility, malformed data, transport errors or a disabled master switch close the local session.

The current GitHub inbox adapter is **not wired to the Android owner UI**. Do not infer that saving settings or credentials starts a session. The detailed three-plane architecture and acceptance gates are recorded in [TABLET_BIDIRECTIONAL_CONTROL_ARCHITECTURE.md](TABLET_BIDIRECTIONAL_CONTROL_ARCHITECTURE.md).

## Missing return channel — explicit blocker

The read-only token cannot publish acknowledgements, command receipts, execution results, screen captures or status updates. The repository currently has no authenticated tablet-to-GPT-6 return channel, and no hosted connector has been proven to continuously coordinate this mailbox.

A future two-way design must use separate command, receipt and screen planes, with a separate, narrowly scoped outbound identity or trusted broker, with:
- a separate private results destination (not write access to the command repository), and a distinct receipt credential if device-originated writes are ever approved;
- per-device identity and replay protection;
- bounded, redacted status receipts;
- an authenticated, expiring screen-transfer path with explicit Android MediaProjection consent; GitHub repository content is not approved as the screen-frame transport;
- owner-local STOP/revoke that works without network access;
- no generic proxy, arbitrary URL fetch, shell or unrestricted code execution.

Do not solve this by broadening the tablet's inbox token to Contents: write or by embedding a server secret in the APK. A text-only receipt repository is only a candidate interim and does not solve screen return or continuous coordination.

## Current decision

This is a protocol contract and threat-boundary document, not proof of an operational connection. The app still lacks owner-UI integration, outbound acknowledgements, screen return and physical Android validation. Real GPT-6 control remains NO-GO.
