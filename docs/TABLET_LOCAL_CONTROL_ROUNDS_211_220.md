# Tablet Local Control — Rounds 211–220

**Branch:** `feat/tablet-local-control-foundation`  
**PR:** #268 (OPEN, Draft, unmerged)  
**Scope:** enforce an already owner-approved local lease at the command-source boundary. This is not a live GPT-6-to-tablet integration.

## Ten rounds

1. **Transport boundary audit — PASS.** Confirmed the generic command-source interface was callable without a session-aware wrapper.
2. **Owner-approved source decorator — PASS.** Added `OwnerApprovedRemoteCommandSource`; it delegates reads only while the exact pairing has an active, unexpired local lease.
3. **Pairing isolation — PASS.** Requests for a different pairing ID are rejected before the delegate can perform network I/O.
4. **Cursor integrity — PASS.** Reads are rejected unless the requested sequence cursor exactly matches the guard's accepted local sequence.
5. **Lease expiry — PASS.** The wrapper rechecks the lease at each read boundary; expiry transitions the guard to EXPIRED and prevents delegation.
6. **Local STOP ordering — PASS.** The wrapper ends the local lease before best-effort delegate cleanup; mismatched STOP requests are rejected.
7. **Factory approval gate — PASS.** Added `createForApprovedSession`; the GitHub source is created only after the supplied pairing is already ACTIVE and unexpired.
8. **Raw factory isolation — PASS.** The raw GitHub-source constructor path is private to the factory, preventing callers from using the factory to bypass the approval wrapper.
9. **Poller local-stop semantics — PASS.** Explicit `RemoteCommandPoller.stop()` now also terminates the local session guard, in addition to invalidating in-flight callbacks.
10. **Regression verification — PENDING.** Added four JVM tests: no read before approval, exact pairing/cursor, expired lease, and local STOP. CI initially exposed two test-fixture mistakes (callbacks omitted in tests); those fixtures were corrected. Final CI for the corrected HEAD is pending.

## Commits

- `f783ac59b819f4c80b792e439cc7c22ba44f96f5` — owner-approved source boundary.
- `e6cd4836b79823b55b1b29df1bb4aa2f59e7558a` — initial boundary tests.
- `881fa1f49e3e08509834fbc9b60b96473bff5477` — approved-session factory entry point.
- `16dfd939a2d9a4be40126883193ca2fcf6222c91` — explicit poller stop ends guard.
- `f7647fe9dbc6d5eadd57303096eb6ec99c8e0c8f` — reject mismatched stop pairing.
- `ebe59d8edb1789d633b1de9609d67d297a74143f` — test callback fixture correction (first iteration).
- `c916623807693a633f08b658646fd89ef3c9b36d` — corrected tests with explicit callbacks.
- `8a3daaa8b5a2002ba0f888ddeae425ab8bd843a3` — keep raw factory private.

## Important limits / remaining gates

- The new approved-source factory is a safe composition point, but the Android owner UI has **not yet been wired** to create this source and start the poller. No live session is activated by this work.
- No hosted connector publication/ack path or authenticated screen/status return has been proven.
- No physical Android tablet test has occurred. Accessibility, Keyguard, STOP/revoke, lease expiry, replay, process restart and offline behavior remain unverified on hardware.
- No APK installation, token provisioning, Accessibility grant, Cloudflare navigation, merge, deployment, reset, force-push, or paid service occurred.
- GPT-6 does not yet have demonstrated live control of the physical tablet. GitHub remains a read-only tablet transport; Cloudflare remains a destination only.

**Decision:** implementation boundary PASS; release/readiness NO-GO until final CI succeeds, the owner UI is safely wired, connector return paths exist, and physical-device tests pass.
