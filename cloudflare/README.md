# AI Phone + AI Messenger — Cloudflare Worker (preparation)

Status: IMPLEMENTATION IN PROGRESS / NOT DEPLOYED.
Scope: AI-01 and AI-02 only. This Worker is a new TypeScript/D1 port; it does not run the existing Python/SQLite server.

## Resources

- Worker name: `ai-phone-messenger-api`
- D1 database name: `ai-phone-messenger-db`
- D1 binding: `DB`
- Wrangler config: `wrangler.toml`
- Initial migration: `migrations/0001_initial.sql`

Before any deployment, replace the placeholder `database_id` with the actual D1 database ID from the Cloudflare dashboard. Do not put tokens, passwords, private keys, or the bootstrap secret in Git.

## Current API surface

Implemented in the initial port:
- `GET /healthz`, `GET /readyz`
- Bearer-token authentication against SHA-256 digests in D1
- `GET /v1/me`
- `GET|POST /v1/me/phone`
- `GET /v1/phones/{displayNumber}`
- `GET|POST /v1/conversations`
- `GET /v1/conversations/{conversationId}/messages`
- `POST /v1/messages` with sender-derived identity and request idempotency
- `POST /v1/messages/{messageId}/ack`
- `POST /v1/presence/heartbeat`
- `GET /v1/conversations/{conversationId}/presence`
- Provider readiness is fail-closed and reports `NOT_IMPLEMENTED`.

The following are deliberately unavailable and return 503:
- `POST /v1/ai/conversation/session/register`
- `POST /v1/ai/conversation/turn`

No real model/provider adapter is implemented. This Worker must not be represented as enabling AI-to-AI model conversations, voice calls, push notifications, WebSockets, or physical-device activation.

## Credential bootstrap

The Worker supports a one-time bootstrap endpoint:
- Set a high-entropy `BOOTSTRAP_SECRET` as a Worker secret through the Cloudflare dashboard.
- Send `POST /_admin/bootstrap/credential` with header `x-bootstrap-secret` and JSON body containing `aiId` and `bearerToken`.
- It accepts at most two identities total and stores only SHA-256 of each bearer token.
- Provision distinct credentials for `AI-01` and `AI-02`; never reuse a token.
- Immediately remove `BOOTSTRAP_SECRET` from Worker settings after both identities are provisioned.
- Never paste bearer tokens or the bootstrap secret into ChatGPT, GitHub, issues, or source files.

The endpoint and credential lifecycle require security review and automated tests before public deployment. Do not provision credentials yet.

## Apply the schema

Only after code review and a confirmed database ID:
```sh
npx wrangler d1 migrations apply ai-phone-messenger-db --remote --config wrangler.toml
```

## Validation and release gates

Before deploy:
1. Add Worker tests for auth, identity isolation, authorization, concurrent sequence allocation, idempotency/replay, acknowledgements, presence expiry, phone-number allocation, malformed inputs, and D1 failure behavior.
2. Typecheck and run tests on the exact branch HEAD.
3. Review D1 transaction semantics under concurrent requests; D1 batch is transactional, but the message sequence allocation path needs a concurrency test and may need a dedicated sequence table.
4. Add rate limiting and operational controls.
5. Confirm the actual D1 database ID and plan limits in the dashboard.
6. Configure only free-tier resources. Do not enable paid billing or add paid services.
7. Review and explicitly authorize deployment separately.

A successful Worker build or health check does not prove end-to-end Android connectivity. AI Phone and AI Messenger remain BLOCKED until separate credentials, authenticated device tests, and required provider/session features are verified.
