# Tablet Local Control — Phase 2 implementation plan

Status: BLOCKED pending a real ChatGPT connector and approved transport topology.
Branch: `feat/tablet-local-control-foundation`
PR: #268 (Draft; not merged)
Checkpoint commit before this plan: `af5925fedff58405a501692e1b813181ed9698b4`

## Objective
Replace the inherited relay-dependent runtime with a Cloudflare-independent control path that can actually be reached by a supported ChatGPT connector. Cloudflare remains only the website GPT-6 may operate after the owner authorizes a session.

## Critical discovery
The current branch's docs describe the new target, but `MainActivity` and `ScreenVideoService` still use `RelaySetupStore`, `RemoteControlRelayClient`, `RemoteCommandPoller`, and `ScreenWebRtcSender`. The current app therefore still exposes relay URL/credential configuration and relay-backed pairing. `ScreenCaptureService` separately captures and discards pixels. The existing accessibility executor has tap/swipe/global-navigation primitives but no independent local command source.

Do not call this implementation complete or tell the owner to install the APK for GPT-6 control.

## Architecture gate — do this before networking code
A hosted ChatGPT conversation cannot reach Android localhost or a private LAN merely because an APK opens a socket. Before selecting transport, prove one of:
- a supported ChatGPT connector can run on the owner's local network/device and invoke the companion; or
- a separately approved, reachable gateway exists with a documented free-cost model, authentication, TLS, and revocation.

The current ChatGPT session has no Android device-control connector. Do not claim otherwise. No public endpoint, paid relay, Cloudflare Worker, D1, TURN, or other billable service may be provisioned without explicit owner approval.

## Work packages
### P2-A — remove misleading legacy UX
- Replace relay URL, AI credential, relay pairing, and relay approval UI in the target APK with an honest local readiness screen.
- Keep owner STOP and revoke controls local and functional.
- Do not delete legacy relay implementation or historical PRs; isolate it from the target path and label it deprecated.
- Verify there are no reachable call sites from the new owner UI into relay classes.

### P2-B — local pairing and credential lifecycle
- Pairing must be owner-initiated, short-lived, one-time, and displayed only locally.
- Generate per-install cryptographically random secrets; store only through Android Keystore-backed encryption.
- Rotate/revoke on owner request, app data reset, suspected compromise, or session teardown.
- Never log secrets or include them in screenshots, analytics, or source control.

### P2-C — transport
- No unauthenticated listener and no public bind by default.
- Document exact bind address, network scope, TLS/authentication, origin restrictions, rate limits, request size limits, replay handling, and disconnect behavior.
- Require a supported connector reachability proof before selecting loopback, LAN, or gateway transport.
- Reject arbitrary URLs, shell commands, code execution, file access, and credential extraction.

### P2-D — screen delivery
- Use MediaProjection only after the Android system consent flow.
- Deliver frames only to the paired, authorized companion during a visible foreground session.
- Bound frame dimensions, frame rate, queue depth, and memory; drop stale frames instead of building an unbounded queue.
- Stop and clear frame buffers on revoke, STOP, service destruction, permission loss, or session expiry.

### P2-E — command execution
- Preserve exact-schema validation, strong bearer comparison, UUIDs, strict next sequence, short expiry, and allow-listed action types.
- Add text entry only with a narrowly scoped, explicit command type and tests; no arbitrary intent, shell, or clipboard scraping.
- Keep STOP, permission toggles, pairing approval, and master enable/disable local-owner-only.
- Add command rate limits and session-level maximum duration.

### P2-F — verification
- JVM unit tests for protocol, expiry, replay, token, payload, and rate limits.
- Android instrumentation tests for service lifecycle and permission revocation where practical.
- CI build and artifact evidence.
- Physical tablet test signed off by the owner: screen view, tap, swipe, typing, app switch, reconnect, STOP offline, revoke, and restart fail-closed.
- Separate PASS for code/CI from BLOCKED for unperformed physical tests and missing connector.

## Acceptance criteria
The project may claim "GPT-6 can control the tablet" only when all are true:
1. The app contains no active dependency on the rejected relay path.
2. A supported ChatGPT connector is actually connected to the companion.
3. Owner pairing and Android permissions are explicit and revocable.
4. Screen frames reach GPT-6 and commands reach the tablet through the same authenticated session.
5. STOP works locally without network access.
6. Physical end-to-end tests pass on the owner's tablet.
7. The owner approves any hosting/network cost before provisioning.

## Current decision
NO-GO for exposing a network control server or installing this debug APK for GPT-6 operation. Continue with non-networking refactor/specification work until the connector reachability gate is solved.
