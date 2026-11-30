# Tablet local-control rounds 201–210

Date: 2026-11-30

## Scope

Harden asynchronous command polling against overlapping reads, duplicate callbacks, and callbacks that arrive after a session ends or is replaced. This is transport-neutral and does not activate GitHub polling or remote control.

## Ten-round record

1. **Concurrency audit — PASS (source).** The poller previously had no explicit in-flight request guard.
2. **Single-flight policy — PASS (source).** Added pure-Java RemoteCommandPollGate allowing one outstanding read per session.
3. **Session generation — PASS (source).** Starting a new poller session advances a generation token.
4. **Request identity — PASS (source).** Every request receives a unique request ID; a callback must match both current session and request.
5. **Duplicate callback rejection — PASS (source).** Completion succeeds only once; repeated or out-of-order callbacks cannot release a newer request.
6. **Late callback isolation — PASS (source).** Responses and errors from prior sessions are ignored after stop/restart.
7. **Poller integration — PASS (source).** RemoteCommandPoller gates result/error handling and invalidates outstanding reads on stop, local STOP, and fail-closed shutdown.
8. **Regression tests — PASS (source).** Added four unit tests for single-flight, stale-session callbacks, duplicate completion, and ending a session with a request in flight.
9. **Build/test validation — PENDING.** Android CI for the implementation and report commits must complete before final PASS.
10. **Activation boundary — PASS (source).** No source is instantiated by the owner UI, no polling begins automatically, and no permissions, pairing, or lease are granted.

## Commits

- 6321920a5014d96c9e4ade76bded5127c2955060 — add the pure-Java poll gate.
- 5449fab56e4ad9f3960a882a1088a8b4bd2bd477 — integrate request/session gating into RemoteCommandPoller.
- 05db66f9470178cdb5323cef0d2304790627e391 — add concurrency regression tests.

## Remaining blockers

- GitHub read-only inbox is not wired into a real approved session lifecycle.
- There is no proven hosted GPT-6-to-tablet command publishing/acknowledgement connector.
- There is no authenticated screen/status return path to GPT-6.
- Physical Android testing remains required for lock-screen confirmation, Accessibility, STOP/revoke, expiry, process death, offline behavior, and replay resistance.
- No real GPT-6 control of a physical tablet is claimed.

## Authorization boundary

No APK was installed. No token was requested or provisioned. No Accessibility or MediaProjection permission was granted. No pairing/session was approved. No deployment, Cloudflare modification, merge, paid service, reset, or force-push occurred. PR #268 remains open and Draft.
