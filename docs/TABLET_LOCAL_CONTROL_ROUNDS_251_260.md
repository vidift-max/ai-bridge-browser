# Tablet Local Control — Rounds 251–260

**Branch:** `feat/tablet-local-control-foundation`  
**PR:** #268 — OPEN, Draft, unmerged  
**Scope:** validate the GitHub read-only inbox contract and document the missing two-way return path. No physical tablet control is claimed.

## Ten rounds

1. **Previous batch CI verification — PASS.** CI #2544 (push) and #2545 (PR) for report head `1d4e03e8` completed SUCCESS.
2. **Owner UI integration audit — PASS.** Confirmed the launcher readiness screen intentionally exposes no credential or session-start action; the GitHub inbox coordinator has no Android UI caller.
3. **Transport direction audit — PASS.** Confirmed `GitHubCommandInboxClient` uses only HTTPS GET against the GitHub Contents API; `GitHubCommandSource.stop` is local-only and does not write to GitHub.
4. **JSON type-coercion finding — PASS.** Identified that `JSONObject.optString` could coerce non-string JSON values for `state` and `pairingId`.
5. **Strict document validation — PASS.** Updated `GitHubCommandDocumentValidator` to require actual JSON strings for `state` and `pairingId`.
6. **Type regression tests — PASS (pending CI).** Added tests rejecting numeric `state` and numeric `pairingId`, even when their string representation would otherwise match the expected format.
7. **Command-count boundary tests — PASS (pending CI).** Added tests accepting exactly 256 commands and rejecting 257.
8. **Protocol contract — PASS.** Added `docs/GITHUB_TABLET_INBOX_PROTOCOL.md` with exact document shape, command envelope, allowed actions, size/count/expiry boundaries, local-owner gates, and token permissions.
9. **Return-channel threat boundary — BLOCKED by architecture.** A Contents: Read-only tablet token cannot send acknowledgements, execution receipts, screen captures or status to GPT-6. No authenticated outbound channel or hosted continuous coordinator is present. Broadening the inbox token to write would violate least privilege and is not an acceptable shortcut.
10. **Final CI — PARTIAL PASS / INFRASTRUCTURE RETRY.** #2546 push, #2547 PR and #2548 push completed SUCCESS. #2551 PR for the command-count test also completed SUCCESS. #2549 PR failed before tests because Maven Central returned HTTP 429 while resolving the pre-existing WebRTC dependency (rate limiting, not a source/test assertion failure). #2550 push and #2552–#2555 for protocol/report commits were still in progress at last inspection. No final green result is claimed for the current report head.

## Commits

- `d7788cc9` — strict JSON string types for state and pairing ID.
- `9e342104` — regression tests for strict JSON types.
- `f67a0ac4` — 256/257 command-count boundary tests.
- `b3f3a3fb` — GitHub tablet inbox protocol and return-channel threat-boundary document.

## Verified CI

- #2544 push and #2545 PR — SUCCESS for prior head `1d4e03e8`.
- #2546, #2547, #2548, #2551 — SUCCESS.
- #2549 — FAILURE caused by Maven Central HTTP 429 resolving the existing WebRTC artifact; no code test failure was reported.
- #2550 and #2552–#2555 — in progress at last inspection.
- PR #268 remains OPEN, Draft and unmerged.

## What is and is not connected

- GitHub inbox read path: implemented in source, bounded and read-only.
- Android owner UI integration: not implemented.
- GPT-6 publishing into the inbox: not proven as an operational workflow for this tablet.
- Tablet-to-GPT-6 acknowledgements/status: absent.
- Screen/image return: absent.
- Physical Android test, APK install, token provisioning, Accessibility grant: not performed.

## Decision

The inbox document parser is stricter and its size/count contract is documented. **Do not wire the inbox into the active owner UI yet.** The current design has no safe authenticated return channel and no demonstrated pairing publication/coordination path. The correct next milestone is a separately scoped outbound broker/results channel and an end-to-end owner-visible protocol; it must not be simulated by claiming that read-only polling equals bidirectional control.

No user action, install, token, permission grant, merge, deployment, Cloudflare change or paid service is required or authorized.
