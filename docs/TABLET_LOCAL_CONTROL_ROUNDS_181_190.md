# Tablet local-control rounds 181–190

Date: 2026-11-30

## Scope

These rounds harden the existing tablet owner-approval path and session state machine. They do not complete the GPT-6 connector or activate remote control. The legacy `MainActivity` approval path uses the relay client; the new GitHub read-only source remains a separate, not-yet-wired composition primitive.

## Ten-round execution record

1. **Session replacement audit — PASS.** Found that `RemoteSessionGuard.beginPairing` could overwrite a WAITING_APPROVAL or ACTIVE session without first stopping/revoking it.
2. **Pairing state transition hardening — PASS.** `beginPairing` now accepts only a syntactically valid pairing ID and refuses to replace an in-progress pairing/session. A new pairing can begin only after a terminal state.
3. **Guard regression tests — PASS (source).** Added tests for active/pending replacement rejection, terminal-state re-pairing, malformed pairing IDs, and negative server time.
4. **OS owner authentication — PASS (source).** The positive approval action in `MainActivity` now requires Android's secure device-credential confirmation via `KeyguardManager`. Missing device lock, unavailable confirmation UI, cancellation, or failure do not approve.
5. **Approval-to-pairing binding — PASS.** The exact pending pairing ID is captured before opening Android confirmation and compared again after return. A changed/missing pairing cancels approval.
6. **Local execution preflight — PASS.** Before asking the relay to approve, the app now requires the process-local master switch to be enabled and the Android Accessibility service to be connected.
7. **Poller second preflight — PASS.** `RemoteCommandPoller.start` independently repeats the master-switch and Accessibility checks before transitioning the guard to ACTIVE.
8. **Race recovery — PASS (source).** If a local prerequisite changes after relay approval but before poller start, the app fails the local guard closed and requests relay STOP instead of leaving an approved remote lease unattended.
9. **Lifecycle and safety audit — PASS.** No change enables the switch automatically, grants Accessibility, starts screen capture, installs an APK, or activates the GitHub source. MediaProjection remains separately consent-gated.
10. **CI and PR evidence — PENDING FINAL CHECK.** The commits trigger Android unit-test and APK-build workflows. Their final outcomes are recorded after the report commit's workflows complete.

## Commits

- `4c16e56b103437a4faaf1488ab4b00eba0e76856` — prevent replacement of active/pending pairing.
- `2bd76b44bae958b57d5ad62be850ec357b228930` — session guard transition tests.
- `794d83965272a0b152dd765ba21e1c392f67891f` — require Android owner credential before approval.
- `d4d1cfb2927d25ddaff6aa02c47b213b12ead805` — poller local preflight.
- `4fd31006a383f459075c4ff095300d21309163ee` — bind owner confirmation to exact pairing.
- `b78646494e9eec33238aa7515682121794a5441b` — clear stale approval and request STOP on preflight race.
- Report commit and final CI evidence update: pending.

## Important remaining blockers

- The existing owner approval path is still backed by the legacy relay client. The GitHub read-only inbox source factory is not wired into this approval/poller flow.
- No complete supported GPT-6-to-tablet command publication/acknowledgement channel is proven.
- No safe tablet-screen/status return channel to GPT-6 is proven.
- No physical Android test has validated Keyguard behavior, Accessibility dispatch, STOP/revoke, lease expiry, process death, offline operation, or replay handling.
- No claim of actual GPT-6 control of the tablet is made.

## Authorization boundary

No token was requested or entered. No APK was installed. No Accessibility or MediaProjection permission was granted. No pairing or remote session was approved during these repository edits. No relay deployment, Cloudflare change, merge, paid service, reset, or force-push occurred. PR #268 remains Draft and unmerged.
