# AI Bridge Browser — Cloudflare Worker foundation

Status: isolated health-check foundation; **not deployed**.

## Strict project boundary

- Worker: `ai-bridge-browser-api`
- D1 database: `ai-bridge-browser-db`
- D1 binding: `DB`
- Wrangler config: `cloudflare-browser/wrangler.toml`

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

## Before first deploy

1. In Cloudflare D1, open the existing database `ai-bridge-browser-db`.
2. Copy its database ID (not an API token).
3. Replace `REPLACE_WITH_AI_BRIDGE_BROWSER_DB_ID` in
   `wrangler.toml` with that exact ID.
4. Confirm the database name remains exactly `ai-bridge-browser-db`.
5. Confirm the Worker name remains exactly `ai-bridge-browser-api`.
6. Deploy only after reviewing the selected GitHub branch and root directory.

For the Cloudflare Git integration, select branch
`feat/ai-bridge-browser-cloudflare-health-foundation` and set the project root
directory to `cloudflare-browser`. The build/deploy command is
`npx wrangler deploy`.

Do not run D1 migrations yet. The database is intentionally left empty until
the Browser API data contract and schema are designed and reviewed. Keep all
resources on the free tier; do not enable paid plans or paid add-ons.
