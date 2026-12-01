# Tablet Local Control — Rounds 91–100

Date: 2026-11-30  
Repository: `vidift-max/ai-bridge-browser`  
Branch: `feat/tablet-local-control-foundation`  
PR: #268 (draft; not merged)

## Round 91 — Keep Android command execution on the main thread

The GitHub inbox client performs HTTP reads on a background executor. The poller now posts source success/error callbacks to the Android main-thread Handler before validation, listener notifications, and Accessibility dispatch. The poller independently rejects a STOPPED response carrying commands.

Commit: `cd89377d30b88863c41c45614ea3e637ee1f5186`.

## Round 92 — Correct the readiness screen's truth statement

The readiness screen now accurately says the GitHub read-only adapter and protocol validation exist in source, but credential provisioning, owner-selected activation, complete connector wiring, and screen return are not operational or tested. It still offers no remote start action and requests no credentials.

Commit: `a9e42bc0954a6317af4eeb8fab1425700e10d12b`.

## Round 93 — Add explicit push CI coverage for the working branch

Added `feat/tablet-local-control-foundation` to the Android Build workflow's push branch filter. Corrected the Gradle setup step to remain a single valid action step.

Commits: `738dd7455cd2b82b3cffede1baeb3748eb56e4af` (initial workflow edit) and `3303626d8da9877d3ca87032496cc64d329a3cab` (corrected workflow).

## Round 94 — Verify GitHub API version pin

Checked GitHub's official API version documentation and changelog. The client pins `2026-03-10`, an officially supported REST API version. The pin is retained.

## Round 95 — Tighten inbox credential input validation

The immutable inbox configuration now accepts only a bounded token character set (`[A-Za-z0-9_-]`, 20–512 characters), rejecting spaces, tabs, CR/LF, and control characters before the token is placed in an HTTP Authorization header.

Commit: `09c0cc027aa25fea6f32fab677e92e84a8643320`.

## Round 96 — Add credential-shape regression tests

Expanded `GitHubCommandInboxConfigTest` to cover valid private inbox configuration, path traversal, invalid owner segments, missing credentials, whitespace/control characters, and too-short credentials.

Commit: `f5119f55b4c308c5005714f384676f73315346f1`.

## Round 97 — Audit credential lifecycle honestly

The config validates the credential string but does **not** implement secure owner provisioning. The config object still holds a token in memory; no Android Keystore-backed encrypted persistence, local-only entry flow, rotation, revocation UI, or secure migration exists. No token was requested from the owner or committed.

## Round 98 — Recheck CI evidence limits

The available GitHub workflow-run wrapper returns only pull-request-triggered runs. It returned no fresh PR-triggered run for the latest commits and cannot confirm whether a push-triggered run started after the workflow filter change. No fresh Android CI PASS is claimed. Earlier run #2347 applies only to its earlier commit.

## Round 99 — Close the command-envelope validation gap

A further code audit found that the poller previously validated action payloads but did not independently require an exact top-level command envelope. Added `validEnvelope` to `RemoteCommandEnvelopeValidator`, requiring exactly `commandId`, `type`, `sequence`, `issuedAt`, `expiresAt`, `expired`, and `payload`; UUID, integer timestamp/sequence types, expiry window, boolean expiry flag, and action payload are all checked before dispatch. The poller now calls this validator before reading command fields. Regression tests cover extra/missing fields, string sequence, fractional timestamp, expired flag, malformed UUID, overlong lifetime, and extra payload keys.

Commits:
- `b90e0de74eaae7a631d83af889e5a0f2d283c39a` — exact envelope validator.
- `1c487c152fa463372d9d6b678dfd890d0b1fc2cb` — poller enforces complete envelope.
- `5a9f7723064fc5604b093ff15c7681893df85a5e` — envelope regression tests.
- `e2b546b7ab60daae1339fb8ffe26a9f989ce60c5` — remove redundant command identifier parsing.

## Round 100 — Final decision

**PASS (code changes made):**
- Android poller processes source callbacks and Accessibility dispatch on the main thread.
- Poller independently enforces the exact complete command envelope before dispatch.
- Readiness screen describes actual implementation status.
- Active branch has explicit push CI trigger configuration.
- GitHub API version pin is officially supported.
- Credential strings are bounded and reject whitespace/control characters.
- Credential and envelope regression tests were added.

**BLOCKED / NO-GO (operation):**
- Latest Android CI result is not evidenced by the available workflow-run query.
- Secure credential provisioning/storage/rotation is not implemented.
- GitHub connector publication and acknowledgement are not proven end-to-end.
- Tablet-to-GPT screen/status return is not implemented.
- Physical tablet testing is not performed.
- GPT-6 tablet control is not operational and must not be claimed.

No APK installation, Accessibility grant, token provisioning, merge, deployment, paid service, reset, or force-push occurred.

## Commit trail

- `cd89377d30b88863c41c45614ea3e637ee1f5186` — main-thread command processing.
- `a9e42bc0954a6317af4eeb8fab1425700e10d12b` — accurate readiness screen.
- `738dd7455cd2b82b3cffede1baeb3748eb56e4af` — initial workflow push trigger.
- `3303626d8da9877d3ca87032496cc64d329a3cab` — corrected Android workflow.
- `09c0cc027aa25fea6f32fab677e92e84a8643320` — strict credential string validation.
- `f5119f55b4c308c5005714f384676f73315346f1` — credential validation tests.
- `b90e0de74eaae7a631d83af889e5a0f2d283c39a` — exact command envelope validator.
- `1c487c152fa463372d9d6b678dfd890d0b1fc2cb` — poller envelope enforcement.
- `5a9f7723064fc5604b093ff15c7681893df85a5e` — envelope regression tests.
- `e2b546b7ab60daae1339fb8ffe26a9f989ce60c5` — poller cleanup.
