# Tablet local-control rounds 191–200

Date: 2026-11-30

## Scope

Harden the local pairing lifecycle after rounds 181–190. These changes do not connect the GitHub read-only inbox to the relay approval path and do not activate remote control.

## Ten-round execution record

1. **Pairing creation order — PASS (source).** Local RemoteSessionGuard.beginPairing must accept the new pairing before the new pairing ID is persisted.
2. **Active/pending preservation — PASS (source).** If the guard rejects a new pairing because another pairing is pending or active, the previous local state is preserved.
3. **Remote orphan cleanup — PASS (source).** A newly created remote pairing that cannot be claimed/persisted locally is revoked best-effort.
4. **Persistent reference recovery — PASS (source).** On local creation failure, the activity reloads the previously persisted pairing ID instead of retaining the rejected new ID in memory.
5. **Terminal pairing reuse — PASS (source).** STOPPED, REVOKED and EXPIRED pairings cannot be resumed through the approval-poll button; the owner must create a fresh pairing.
6. **Approval state binding — PASS (source).** Positive approval now also requires the guard to remain in WAITING_APPROVAL, in addition to the exact pending pairing ID.
7. **Stale callback isolation — PASS (source).** Approval poll callbacks capture the requested pairing ID and ignore late results/errors after the local pairing changes or leaves WAITING_APPROVAL.
8. **Terminal transition regression tests — PASS (source).** Added coverage that a revoked/expired pairing cannot be resumed and a STOPPED pairing cannot be re-approved.
9. **CI verification — PENDING.** Latest Android Build push/PR workflows are triggered by the implementation commits; final conclusions will be appended after completion.
10. **PR and safety audit — PASS (source).** No remote session was approved, no master switch was enabled, and no permission or deployment action was performed.

## Commits

- fe5ddc5129c22014e4f75b07a1f7c40e634765cb — claim local pairing before persisting; reject terminal pairing reuse; require WAITING_APPROVAL for owner approval.
- ffcd77c22e4bbd9a2861a375e8f748be32d1e4e7 — ignore stale approval callbacks.
- 523d1576053cdab166b55287f91f6638ba3162a6 — add terminal pairing recovery tests.
- 2e5e276d934ee761226ead0084363f4d895063fc — preserve prior active/pending state if a new pairing claim is rejected.

## Remaining blockers

- GitHub read-only inbox is not wired into this owner-approval/poller path.
- The tablet still has no proven supported channel for GPT-6 to publish commands and receive acknowledgements.
- No authenticated screen/status return path to GPT-6 is proven.
- No physical Android test has validated Keyguard, Accessibility dispatch, STOP/revoke, expiry, process death, offline behavior, or replay protection.
- No actual GPT-6 control of a physical tablet is claimed.

## Authorization boundary

No token was requested or provisioned. No APK was installed. No Accessibility or MediaProjection permission was granted. No pairing or remote session was approved during these repository edits. No relay deployment, Cloudflare change, merge, paid service, reset, or force-push occurred. PR #268 remains open and Draft.
