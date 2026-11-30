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


## Implementation checkpoint — rounds 31–40 (2026-11-30)

The launcher entry point has now been redirected to a new `LocalControlReadinessActivity`:
- The new launcher explicitly states that ChatGPT is not connected and that local transport, safe screen delivery, and a compatible connector are not implemented.
- It exposes no remote-control start action and asks the owner not to enter credentials.
- `MainActivity` is no longer the exported launcher activity; it is declared non-exported in the manifest.
- The legacy `MainActivity`, relay client, pairing flow, and relay-backed `ScreenVideoService` remain in source. This is an isolation step, not complete removal of legacy runtime code.
- The manifest still declares the network permission and old services because legacy source remains; this PR must not claim that all relay/network code has been removed.

Commit containing the launcher change: `213fc66b46e0aa3a4910fcd8d5d85be08ee60c6c`.

Android Build run `46385619863` was observed in progress after checkout/JDK setup; Gradle setup was still running and unit tests had not started at that observation. Do not call the new code build-passing until the run completes successfully.

Decision remains NO-GO for install-for-operation, network exposure, or GPT-6 control. No device installation, permissions, Cloudflare operation, paid service, or merge was performed.


## Implementation checkpoint — rounds 41–50 (2026-11-30)

- `LocalControlReadinessActivity` now places its content in a fill-viewport `ScrollView` to avoid clipping the safety explanation on compact displays or with larger text.
- Added `AndroidManifestSafetyTest`, a JUnit regression test that parses the tablet module manifest and asserts the readiness activity is the sole MAIN/LAUNCHER activity while legacy `MainActivity` remains non-exported and non-launcher. JUnit was already a declared test dependency.
- Existing Android Build run `46385619863` was rechecked: its `debug-build` job completed successfully. That run predates the round 41–50 test commit, so it does not verify the new regression test.
- No workflow run was returned for commit `6f159e5ca4e316fc600718d43262d724cf4b26c4` at this checkpoint. The new test is added but not yet CI-verified.
- Legacy relay UI, services, relay-backed WebRTC, and network permissions remain. No local transport, frame delivery to ChatGPT, connector, or physical tablet test was added.

Round log: `docs/TABLET_LOCAL_CONTROL_ROUNDS_41_50.md`.
Round commits: `bfbb652e53486f6ac4e9d6edfd31f5e11ea44395`, `6f159e5ca4e316fc600718d43262d724cf4b26c4`, and report commit `087c775605bec334954ae0bcd4afed8a29dbee5b`.

Decision remains NO-GO for installation as a GPT-6 control solution or network exposure. No merge, deployment, paid service, or device operation occurred.


## Implementation checkpoint — rounds 51–60 (2026-11-30)

- Re-audited the relay-backed execution path without introducing it into the new launcher.
- Extended command validation tests for malformed SWIPE payloads.
- Hardened `RemoteSessionGuard.accept()` against non-positive sequences and sequence-counter wraparound at `Long.MAX_VALUE`.
- Confirmed `RemoteSessionGuardTest.java` already provides lifecycle, approval, pairing, expiry, replay/order, fail-closed, STOP, and revoke coverage.
- No local transport or connector was invented. Cloudflare remains only a possible destination website, not a control transport.
- No physical tablet operation, merge, deployment, credential change, or paid service was performed.

Round log: `docs/TABLET_LOCAL_CONTROL_ROUNDS_51_60.md`.
