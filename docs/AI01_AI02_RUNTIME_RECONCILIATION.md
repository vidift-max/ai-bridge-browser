# AI-01 / AI-02 Runtime Reconciliation — Engineering Gate

Date: 2026-11-28

## Scope and boundaries

- Current scope is exactly AI-01 and AI-02.
- AI-03 and the 20-agent logical capacity are not part of this runtime activation.
- This branch remains isolated from the existing draft PRs; no merge, deploy, release, device activation, account login, or production permission grant is authorized.
- Browser/account passwords and browser cookies must never be copied into the backend.
- Provider credentials, if a future API adapter is approved, remain server-side.
- Fake-adapter tests prove only the server orchestration contract, not real provider connectivity or actual AI replies.

## Current stack prerequisites

The current Messenger stack now persists conversation kind in SQLite schema v2:

- Schema v1 remains supported by read-only recovery validation. Legacy rooms are treated as GROUP because v1 contains no trustworthy PRIVATE/GROUP metadata.
- Schema v2 requires the conversations.kind column.
- Only PRIVATE and GROUP are accepted; NULL and unknown values are rejected.
- PRIVATE rooms must contain exactly two members.
- Recovery and restore validation remain read-only and do not migrate or modify the inspected database.
- Backend exposes defensive snapshots through conversation_members() and conversation_kinds().

## Runtime foundation implemented on this branch

Reviewed server-side components from historical PR #192 were ported selectively:

- server/ai_conversation_host.py — bounded-TTL authenticated participant sessions and two-agent conversation host.
- server/ai_provider_host.py — authenticated provider execution contract, replay rejection, response validation, and HMAC-SHA256 attestation.
- server/agent_provider_router.py — explicit AI-to-provider assignments, deny-by-default resolution, and adapter-contract validation.
- server/provider_adapter_contract.py — provider-neutral required adapter surface and fail-closed status validation; it performs no network calls.
- server/two_agent_runtime.py — shared composition factory.
- server/http_server.py — authenticated endpoints:
  - GET /v1/ai/provider/readiness
  - POST /v1/ai/conversation/session/register
  - POST /v1/ai/conversation/turn
  - DELETE /v1/ai/conversation/session/{conversationId}

Runtime invariants:
- Each AI registers its own authenticated Messenger session.
- Registration is limited to PRIVATE rooms with exactly two members.
- A participant cannot invoke its own session; it can invoke only the other room member.
- Expired or missing sessions are rejected.
- Registered credentials are revalidated on every peer-session resolution; revoked or rotated credentials invalidate the in-memory session.
- Each authenticated AI can revoke only its own session in the specified private room.
- Malformed turn identities and oversized inputs are rejected before provider invocation.
- Provider execution is unavailable when the HMAC host key is absent or an assigned adapter is unavailable.
- An assigned adapter that lacks the required callable surface or returns non-boolean status values is reported as INVALID_ADAPTER and cannot execute.
- Provider responses are bound to a server HMAC attestation; verification enforces the exact statement schema and rejects altered signatures, response bodies, and unexpected fields.
- Provider tokens remain in server memory with bounded TTL; they are not returned in API responses.

## Current activation status

The HTTP server composition currently supplies an empty provider-adapter map. This is intentional fail-closed behavior: no real provider is called, even if a provider assignment is present. Without AI_PROVIDER_HOST_HMAC_KEY_HEX, session registration and conversation execution remain unavailable. If a host key is supplied without an approved adapter, sessions can be registered but turns fail closed as provider unavailable. The authenticated readiness endpoint reports providerExecutionAvailable separately from the logical conversation host and session registry, so a constructed orchestration host is not mistaken for an enabled provider execution path.

The fake-adapter integration tests exercise two isolated AI identities and the HTTP endpoints. They do not prove live OpenAI/Anthropic/Gemini calls, real model replies, account sessions, or two physical devices.

## Validation evidence

- Recovery/schema compatibility CI: run 46196820943 — SUCCESS, 202 tests.
- Runtime foundation CI: run 46197009756 — SUCCESS, 221 tests.
- Head `40e2aaf9885894d8ba4ba1b465cf9491fb963cca` CI run `46197903936` — SUCCESS (233 tests).
- Head `8452dc248da9ec4c40aa2263d91e6b8c4757d7a4` CI run `46197961660` — SUCCESS (233 tests).
- Runtime code head `685c29b2e6206c85a115a6749c48e93b44e228a2` CI run `46197981628` — SUCCESS (235 tests).
- Final documented head `1aa6ada48046b3e7cfedb4e8b9a435088b48511c` CI run `46198026110` — SUCCESS (235 tests).
- Provider-readiness hardening head `aba6b8b7d9b24b18cec6c434e6a7fec22ed0783e` CI run `46198976453` — SUCCESS, 240 tests in 11.547 seconds.
- New adapter-contract hardening is pending CI on the current branch head.

## Remaining blockers

1. Decide and implement the approved provider connectivity strategy. No API keys or account credentials are assumed.
2. Add provider adapter(s) only after that strategy is explicitly selected and securely configured.
3. Design and prove Android account/profile isolation before porting any WebView/DOM bridge.
4. Run physical-device and real-provider verification only after explicit operator authorization.

No live provider request, account login, device test, deployment, merge, release, or production permission grant has been performed.
