# Tablet Local Control — Rounds 241–250

**Branch:** `feat/tablet-local-control-foundation`  
**PR:** #268 — OPEN, Draft, unmerged  
**Scope:** strengthen the local owner-approval boundary and make poller startup require a one-use, pairing-bound proof. No physical tablet control is claimed.

## Ten rounds

1. **Previous batch CI closure — PASS.** Runs #2525 (push) and #2526 (PR) for commit `24c00550` completed SUCCESS; PR #268 remained open/Draft.
2. **Owner UI flow audit — PASS.** Confirmed the legacy owner approval path prompts for explicit APPROVE/RECUSAR, binds the pending pairing ID, and calls the approval method only after Android returns RESULT_OK for request `7102`.
3. **Credential-vs-session distinction — PASS.** The GitHub inbox credential activity's keyguard confirmation is only for storing/revoking settings and tokens; it is not accepted as remote-session approval.
4. **One-use approval capability — PASS.** Added `OwnerCredentialConfirmation`, issued only through a package-private factory, bound to an exact pairing, valid for at most 60 seconds, and consumed once.
5. **Poller startup enforcement — PASS (code).** `RemoteCommandPoller.start` now requires and consumes that exact one-use capability before it can approve the local lease or begin polling.
6. **Legacy owner approval wiring — PASS (code).** `MainActivity` creates the capability only inside the successful RESULT_OK approval path and passes it to poller startup. If the relay callback is delayed beyond the capability window, startup fails closed and existing STOP handling remains in place.
7. **GitHub inbox coordinator boundary — PASS (code).** Coordinator now requires the same capability and passes it through to poller startup; it cannot manufacture proof from saved credentials or settings.
8. **Master-switch write visibility — PASS.** `LocalRemoteControlSwitch.setEnabled` is package-private; remote subpackages can read the switch but cannot change it. The owner-facing app package retains the existing floating switch behavior.
9. **Regression tests — PASS (CI on earlier commits).** Added tests for default-disabled/toggle behavior and exact-pairing, one-use, mismatch rejection for owner proof. Push/PR CI for commits `0ba7a451` and `3c31fc4d` completed SUCCESS; later compile checks for `4635d741` also completed SUCCESS.
10. **Final batch verification — PENDING.** The latest poller/MainActivity/coordinator changes triggered CI #2536–#2541. At last check, these runs were still in progress; no final green status is claimed for the latest head.

## Commits

- `b641946e` — restrict master-switch writes to owner-facing app package.
- `0ba7a451` — test local master switch.
- `3c31fc4d` — add one-use owner confirmation capability.
- `854d00d3` — test pairing-bound one-use capability.
- `4635d741` — require owner proof in GitHub inbox coordinator.
- `3b445976` — require owner proof at poller start boundary.
- `37875aed` — wire proof from successful Android approval result in MainActivity.
- `a3563854` — pass capability through GitHub inbox coordinator to poller.
- This report commit is recorded separately below.

## Boundaries and remaining blockers

- The GitHub inbox coordinator is still not invoked by the owner UI; the capability hardens its API but does not create an end-to-end GitHub inbox session.
- The existing MainActivity approval path is still the legacy relay path. Do not conflate that with GitHub inbox command delivery.
- GitHub inbox transport is read-only: no hosted GPT-6 command publishing/acknowledgement path or authenticated screen/status return channel is proven.
- No physical Android validation, APK installation, token provisioning, Accessibility grant, Cloudflare navigation, merge, deployment, reset, force-push or paid service is claimed.
- No user action is required at this stage.

**Decision:** owner approval is now represented as a short-lived, exact-pairing, one-use capability at the poller boundary. Batch CI remains PENDING on the latest changes. Real GPT-6-to-tablet control remains NO-GO until the GitHub transport/return channel, owner UI integration and physical tests are complete.
