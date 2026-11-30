# Tablet Local Control — GitHub Command Protocol (Rounds 71–80)

## Status

This checkpoint completes the command-source boundary for the supported GitHub connector path.

**Implemented:** a generic bounded command source, a legacy relay adapter, and a read-only GitHub adapter.  
**Not claimed:** physical tablet control, screen return to GPT-6, or end-to-end Cloudflare operation.

## 1. Transport topology

`GPT-6 / supported GitHub connector -> private control repository -> command JSON -> Android read-only GitHub inbox -> command source -> existing validator/session guard -> owner-approved Accessibility executor`

Cloudflare is only the destination website. It is not used as the control transport.

## 2. Command document contract

The GitHub inbox document is JSON:

```json
{
  "state": "ACTIVE",
  "commands": [
    {
      "commandId": "UUID",
      "type": "TAP | SWIPE | BACK | HOME | RECENTS | STOP",
      "sequence": 1,
      "issuedAt": 1760000000,
      "expiresAt": 1760000020,
      "expired": false,
      "payload": {}
    }
  ]
}
```

The Android source accepts only `ACTIVE` or `STOPPED`, requires a commands array, and removes commands whose sequence is not newer than the local session sequence.

The existing `RemoteCommandEnvelopeValidator` and `RemoteSessionGuard` remain authoritative for command shape, lease, ordering, expiry and replay protection.

## 3. Read-only boundary

The Android GitHub client performs GET only against the fixed GitHub API host and a bounded repository path. Redirects are disabled, response size is bounded, and the credential is never logged.

The Android adapter has no GitHub write capability. Local STOP/revoke remains authoritative even when the transport is unavailable.

## 4. Session safety

The generic poller still requires:

- local remote-control switch enabled;
- active, owner-approved session;
- Accessibility service connected;
- maximum 10-minute lease;
- command lifetime no longer than 30 seconds;
- monotonically increasing command sequence;
- fail-closed behavior on malformed, expired, repeated or rejected commands.

A failed transport no longer requires the poller itself to know whether the transport is relay-backed or read-only GitHub-backed.

## 5. Remaining gates

1. Securely provision the read-only GitHub credential on the owner tablet.
2. Wire `GitHubCommandSource` into an explicit owner-selected control mode.
3. Add a publication/acknowledgement strategy so the connector can safely advance beyond consumed commands without requiring Android write access.
4. Build and run Android CI on the current head.
5. Perform physical tablet tests for TAP, SWIPE, BACK, HOME, RECENTS, STOP, expiry, replay and offline behavior.
6. Implement a safe tablet-to-GPT screen/status return channel; this must not require a broad GitHub write token or a public Android listener.
7. Only after those gates pass, test the first real browser navigation to Cloudflare.

## Decision

**NO-GO for unattended/end-to-end remote tablet control.**

**PASS for the command-source architecture foundation.**

No merge, deployment, paid infrastructure, public listener, arbitrary shell execution, credential extraction, or automatic activation is introduced by this checkpoint.
