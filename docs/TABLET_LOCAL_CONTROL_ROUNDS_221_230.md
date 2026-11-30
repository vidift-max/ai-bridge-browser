# Tablet Local Control — Rounds 221–230

**Branch:** `feat/tablet-local-control-foundation`  
**PR:** #268 (OPEN, Draft, unmerged)  
**Scope:** remove the circular dependency between preparing the read-only GitHub command source and activating the owner-approved local lease. No live control is claimed.

## Ten rounds

1. **Previous CI verification — PASS.** The corrected rounds 211–220 HEAD `9b587645f51541e3ddecdf4672f23d69683b48f5` completed push #2493 and PR #2494 with SUCCESS.
2. **Lifecycle audit — PASS.** Found a sequencing deadlock: the source factory required ACTIVE while the poller was responsible for transitioning WAITING_APPROVAL to ACTIVE.
3. **Exact pending-state query — PASS.** Added `RemoteSessionGuard.isWaitingFor(id)`; it is true only for the exact pairing in WAITING_APPROVAL.
4. **Factory lifecycle correction — PASS.** Replaced active-only construction with `createForPendingOwnerApproval`. It requires the exact pending pairing and wraps the source before poller activation.
5. **Pre-activation read denial — PASS.** The wrapper still checks ACTIVE lease on every read, so source preparation does not permit network reads while the guard is WAITING_APPROVAL.
6. **Owner-gated coordinator — PASS.** Added `GitHubInboxSessionCoordinator.startAfterOwnerCredentialConfirmation`, documented for invocation only after successful Android device-credential confirmation.
7. **Local prerequisite enforcement — PASS.** Coordinator refuses preparation unless exact pending pairing, local master switch and live Accessibility service are all present. Poller independently rechecks these conditions before activating.
8. **Factory encapsulation — PASS.** Pending source factory is package-private; raw GitHub source construction remains private. The coordinator is the intended composition entry point.
9. **Policy regression tests — PASS (code added).** Added tests for exact pending pairing, disabled master switch, disconnected Accessibility, null/terminal/active sessions. Added a source test proving the prepared source cannot read until the lease is approved.
10. **Final CI — PENDING.** CI runs are active for the new commits. Do not mark this batch fully verified until the latest push and PR checks complete.

## Commits

- `780dabb9` — exact pending-pairing state.
- `418efa38` — pending owner-approval source preparation.
- `b61c7743` — pending-state guard test.
- `c50b6a21` — owner-gated GitHub inbox coordinator.
- `41a9c9a2` — source remains closed until lease activation test.
- `f83e478c` — package-private factory boundary.
- `8ed0bff3` — pure session-start policy.
- `770e6eb4` — coordinator uses centralized policy.
- `24d6c994` — policy regression tests.

## Remaining gates and limitations

- The coordinator is a composition point, **not yet called by the Android owner UI**. Existing owner UI still follows the legacy relay workflow; GitHub inbox settings and source have not been connected to a real owner-approved tablet session.
- The coordinator method must be invoked only after successful Android device-credential confirmation. It does not itself authenticate the owner; it enforces the exact pending pairing and local master-switch/Accessibility prerequisites.
- GitHub inbox is read-only. It does not publish command acknowledgements or provide a safe screen/status return channel to hosted GPT-6.
- No physical tablet test, live GPT-6 connection, APK install, token provisioning, Accessibility grant, Cloudflare navigation, merge, deployment, reset, force-push or paid service is claimed.

**Decision:** lifecycle deadlock corrected in code; integration readiness remains NO-GO pending CI, UI wiring, supported return channel and physical-device validation.
