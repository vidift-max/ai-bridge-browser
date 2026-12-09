# AI Bridge Browser — Cloudflare Worker foundation

Status: isolated health-check foundation; first deployment is pending.

## Strict project boundary

- Worker: `ai-bridge-browser-api`
- D1 database: `ai-bridge-browser-db`
- D1 binding: `DB`
- Wrangler config: `cloudflare-browser/wrangler.toml`

The D1 database ID for the dedicated `ai-bridge-browser-db` is configured in
`wrangler.toml`. It is an identifier, not an API token. Do not replace it
with an ID from another project.

This Worker is exclusively for AI Bridge Browser. Do not connect it to
`ai-phone-messenger-db`, AI Phone/Messenger migrations, command inbox,
private receipts, or any other project.

## Current endpoints

- `GET /healthz`: confirms that the Worker is running.
- `GET /readyz`: runs the read-only query `SELECT 1 AS ok` through D1 binding
  `DB`; it does not create or modify tables or records.
- Other paths return 404. Non-GET methods return 405.

No user data, credentials, cookies, browser sessions, messages, or commands are
stored or processed. No remote tablet control, provider calls, AI-to-AI
messaging, audio, WebSocket, or push functionality is implemented.

## Cloudflare Git integration

- Repository: `vidift-max/ai-bridge-browser`
- Production branch: `feat/ai-bridge-browser-cloudflare-health-foundation`
- Root directory: `cloudflare-browser`
- Build command: none
- Deploy command: `npx wrangler deploy`
- Preview builds: disabled initially

The Worker name in this repository is `ai-bridge-browser-api`. Keep it
separate from the existing `ai-bridge-browser` Worker.

Do not run D1 migrations yet. The database is intentionally left empty until
the Browser API data contract and schema are designed and reviewed. Keep all
resources on the free tier; do not enable paid plans or paid add-ons.
