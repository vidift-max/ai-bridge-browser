# AI-01 / AI-02 Runtime Reconciliation — Engineering Gate

Date: 2026-11-28

## Starting point

This branch is based exactly on the current outbox stack head:
`3a2313300efb1a36ee73dbd56a111a7db4cf8aac` (PR #251, `feat/reliable-message-outbox`).

No existing PR has been merged or rewritten. This branch is an isolated integration workspace.

## Verified source inventory

### Current product stack (#251)

The current stack contains the premium settings/connectors, private AI-01/AI-02 collective room, authenticated Messenger HTTP client, durable local outbox and idempotent retry behavior. It does **not** contain these files at the inspected paths:

- `server/two_agent_runtime.py`
- `server/ai_conversation_host.py`
- `server/ai_provider_host.py`
- `server/agent_provider_router.py`
- `app/src/main/java/com/vidiftmax/aibridgebrowser/TwoAiChatOrchestrator.java`
- `app/src/main/java/com/vidiftmax/aibridgebrowser/ChatGPTDomBridge.java`

### Historical runtime (#192)

PR #192 contains the server composition/runtime files above. Its factory builds a provider router, authenticated provider host, session registry and two-agent conversation host. The code is provider-neutral at composition time and its tests use fake adapters. This is not evidence of real external provider calls or real AI replies.

### Historical Android bridge (#210 / #213)

PR #210 contains `TwoAiChatOrchestrator.java` and `ChatGPTDomBridge.java`; PR #213 modifies the orchestrator. These are absent from the current #251 tree at the inspected paths. Their existence on an old branch does not establish compatibility with the current settings, session isolation, Android lifecycle or current Messenger transport.

### GPT-6 Tool Hub (#247)

PR #247 contains `AgentCoordinator.java`, `AgentToolDispatcher.java`, Tool Hub server files and permission checks. Its exact tested head is `84e13b3fb4c3469e87701f842934c3cef0dc4608`. Backend CI passed (run 46193133109; 249 tests); Android unit tests and debug APK passed (runs 46193133140 and 46193130406). This branch is historically divergent from the current stack and must not be merged wholesale.

## Non-negotiable integration constraints

1. Scope is only AI-01 and AI-02 as provider sessions. No AI-03 activation.
2. Logical roster capacity is not a license to create or activate more provider sessions.
3. Every provider session must be bound to a server-authenticated principal; never trust a browser-supplied AI ID.
4. Provider credentials remain server-side; never copy browser cookies or account passwords into the backend.
5. No default production tool grants; deny by default.
6. A real provider call, a real assistant reply, an Android WebView relay, and two-device communication are separate proof levels.
7. Preserve explicit user initiation, bounded turns, cancellation, timeouts and idempotent message delivery.
8. No merge, deployment, release, production grant, credential change, account login or device activation without explicit authorization.

## Reconciliation sequence

1. Port only the smallest server runtime dependency graph from #192; inspect every imported module and endpoint before adding.
2. Adapt server startup and authenticated Messenger session registration to the current #251 API; reject identity mismatches and duplicate active sessions.
3. Add deterministic fake-adapter integration tests for two isolated principals, expiry, invalid host key, wrong conversation membership and fail-closed provider policy.
4. Port the Android orchestrator only after verifying current WebView/profile isolation and lifecycle hooks; do not port stale MainActivity wiring blindly.
5. Keep DOM automation behind an explicit user-started feature gate; verify selectors, response-completion detection, duplicate suppression, turn limits and stop behavior.
6. Add CI for the new branch, then collect exact commit and run evidence.
7. Only then open a Draft PR targeting the current stack head.

## Additional compatibility findings

The current #251 backend is not yet a drop-in runtime backend:

- Current `MessengerBackend` exposes `authenticate`, but does not expose the `conversation_members()` and `conversation_kinds()` methods required by the old `AgentSessionRegistry` and `TwoAgentConversationHost`.
- Current SQLite conversation persistence stores only `conversation_id` and member IDs. The old runtime requires the conversation kind to be available and to remain `PRIVATE` after restart. The current store therefore cannot safely establish that invariant from persisted data.
- The current HTTP server uses `HTTPServer`; the old runtime's HTTP integration was written against a different server composition. Endpoint registration and lifecycle must be ported explicitly.
- The old Android bridge imports `ChatGPTDomBridge` and uses separate WebViews. It is not connected to the current Messenger activity or current settings/session lifecycle. Porting it without an explicit profile/session design could mix accounts.

These are concrete integration blockers, not merely branch-history concerns. Before enabling runtime sessions, add a schema migration that persists conversation kind, compatibility tests for old databases, and authenticated backend accessors that return immutable/copy-safe membership and kind snapshots. Then add HTTP tests proving only PRIVATE rooms with exactly AI-01 and AI-02 can register and execute sessions.

## Current gate

Status: **PARTIAL PASS — schema/API prerequisite implemented; runtime execution remains BLOCKED.**

Implemented on this branch:

- SQLite schema version 2 persists `PRIVATE` / `GROUP` conversation kind.
- Existing version-1 databases migrate conservatively: every legacy room becomes `GROUP`; no old room is silently promoted to `PRIVATE`.
- `MessengerBackend.conversation_members()` and `conversation_kinds()` return defensive snapshots for runtime consumers.
- New conversation creation persists its kind; conversation listings expose it.
- Added tests for legacy migration, kind persistence across restart, private-room recovery, and copy-safe accessors.

Still required before a runtime can be enabled:

- Run backend CI on this branch and inspect exact results.
- Port/adapt the server-side two-agent runtime and authenticated session endpoints; the HTTP server currently has no runtime registration/execution routes.
- Add tests proving that only an authenticated PRIVATE room with exactly AI-01 and AI-02 can register/execute sessions.
- Review the legacy runtime dependency graph and provider policy before adding code.
- Android WebView relay remains out of scope until isolated account profiles and lifecycle controls are designed.

No live provider request, account login, device test, deployment, merge, release or production permission grant has been performed.
