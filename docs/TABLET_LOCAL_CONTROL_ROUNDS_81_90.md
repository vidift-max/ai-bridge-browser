# Tablet Local Control — Rounds 81–90

Date: 2026-11-30  
Repository: `vidift-max/ai-bridge-browser`  
Branch: `feat/tablet-local-control-foundation`  
PR: #268 (draft; not merged)

## Round 81 — Recheck Android CI evidence

Found Android Build run #2347, run ID `46482571336`, associated with the earlier connector checkpoint commit `d567b6918639175a001d53512f9816a77a579a9d`. The `debug-build` job completed SUCCESS, including Android unit tests, AI Bridge Browser debug APK build, standalone Tablet Remote Control debug APK build, and artifact uploads.

Boundary: this run predates the pairing-binding changes in rounds 82–90. It does not certify the final head after these changes.

## Round 82 — Identify cross-session inbox weakness

Audit found that the GitHub command document previously contained only `state` and `commands`. The source accepted a valid-looking document without proving that it belonged to the currently owner-approved pairing. This was a real cross-session isolation gap.

## Round 83 — Require pairing identity in the document

Changed `GitHubCommandDocumentValidator` to require exactly three top-level keys: `state`, `pairingId`, and `commands`. The pairing identifier must match a bounded safe character set and length.

## Round 84 — Bind source to the active pairing

Changed `GitHubCommandSource.getCommands` to reject invalid request arguments and call `belongsToPairing` before forwarding any command. A document for a different pairing now fails closed. The normalized response still exposes only the state and fresh commands needed by the existing poller.

## Round 85 — Enforce exact sequence representation

The document validator accepts only integral JSON number representations (`Integer` or `Long`) for sequence values. Fractional values and numeric strings are rejected instead of being silently coerced.

## Round 86 — Expand protocol regression tests

Updated `GitHubCommandDocumentValidatorTest` to cover active/stopped documents, unknown state, duplicate and unordered sequences, extra/missing top-level fields, malformed/mismatched pairing identifiers, fractional sequences, string sequences, and STOPPED documents containing commands.

## Round 87 — Update connector protocol documentation

Updated `docs/TABLET_CHATGPT_GITHUB_CONNECTOR_PATH.md` with the exact three-key document shape, pairing binding, sequence rules, STOPPED semantics, and current remaining gates. It reiterates that Android remains a read-only GitHub client and remote content cannot enable the local master switch or grant Accessibility permission.

## Round 88 — Make poller transport-neutral and null-safe

Updated `RemoteCommandPoller` failure/status messages to refer to the generic command source rather than assuming the legacy relay. A null response now fails closed instead of causing a null dereference. Error messages remain generic and do not expose credentials.

## Round 89 — Recheck latest-head workflow evidence

Queried workflow runs for the code commits after the pairing-binding changes. No fresh pull-request-triggered Android Build run was returned. Therefore these changes are **not yet CI-verified**. Do not treat the earlier run #2347 as evidence for later changes.

## Round 90 — Final decision for this checkpoint

**PASS (implementation):**
- GitHub inbox document is bound to the active pairing identifier.
- Sequence values are exact positive integer JSON numbers, unique, and strictly increasing in document order.
- STOPPED documents must contain zero commands, preventing a stopped inbox from carrying actions that the poller might otherwise execute before processing the stopped state.
- Regression tests cover the new pairing, sequence, and stopped-state invariants.
- Poller diagnostics are transport-neutral and null-safe.
- GitHub remains read-only transport; Cloudflare remains only a destination website.

**BLOCKED / NO-GO (operation):**
- Fresh Android CI for the latest code is not yet evidenced.
- No secure owner credential provisioning UI/storage lifecycle has been implemented or physically tested.
- No explicit owner-selected GitHub mode has been wired into the local UI.
- No connector-side publication/acknowledgement workflow has been proven end-to-end.
- No safe tablet-to-GPT screen/status return path exists.
- No physical tablet test has been performed.
- No claim that GPT-6 controls the tablet is permitted.

No APK installation, Accessibility grant, credential provisioning, public listener, paid infrastructure, merge, deployment, reset, or force-push was performed.

## Commit trail in this checkpoint

- `6c6730d1cb1b085cd8445494125f2d96e0eedd35` — pairing-bound document validator.
- `322dd39b90b73bf7c495b4acbaadbdabc12194db` — source rejects cross-pairing documents.
- `df57d0ec75cb734d7d9c25c9c5db4451a245c003` — pairing regression tests.
- `7c72203b2876dbf1df958dfc76381426cd1fe278` — connector protocol documentation.
- `179804e684c2055d499b70e973cb09dabacdd0f4` — strict integer sequence validation.
- `e78de8aae73794c6419296348a7532863d1d1d64` — fractional/string sequence regression tests.
- `bf008fa9e5e3c73d23ca2f36ed3ea55166019509` — transport-neutral, null-safe poller.
- `4441f0a4a3118a4a92d9e9e8ea4fe8e2b49eb794` — reject commands in STOPPED inboxes and require increasing order.
- `a08e51d5d815890a3842a0b7b48046cef9676aea` — regression tests for STOPPED state and command ordering.

