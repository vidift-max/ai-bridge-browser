# Relay activation runbook — gated, no-cost-first

This runbook prepares the existing AI Bridge Remote Control Relay for activation. It does not authorize deployment, D1 changes, credential creation, or paid services.

## Current verified source state

- PR: #266, open Draft; do not merge as part of preparation.
- Branch: `feat/remote-control-toggle-protocol`.
- Android/APK implementation baseline: commit `d54bfb75cae24f7080cdbfa75f6cc351042cdee6` (the source commit used for the downloadable debug APK).\n- Latest preparation branch head at this runbook update: `e4e5027610159809d785b0930d8972546f83b05e`.
- Worker config: `remote-control/wrangler.toml`.
- Existing D1 database expected by project documentation: `ai-phone-messenger-db`.
- D1 database ID remains a placeholder. Do not create a new D1 database.
- CI: Android Build, Worker Typecheck, and Remote Control Relay Validation succeeded on implementation commit `d54bfb75cae24f7080cdbfa75f6cc351042cdee6`; latest preparation commits add stricter credential identity/configuration guards and CI checks that must finish before treating the newest head as validated.
- No Cloudflare deployment, D1 migration, or credentials were performed.

## Stage 0 — local-only checks (safe to run)

Run from the repository's `cloudflare/` directory:

```sh
node remote-control/scripts/preflight-relay.mjs --allow-placeholder
python remote-control/scripts/validate-migrations.py
npm run test:remote-control
npx tsc --noEmit -p remote-control/tsconfig.json
npx wrangler deploy --dry-run --config remote-control/wrangler.toml
```

The strict preflight without `--allow-placeholder` must remain BLOCKED until the real existing D1 ID is verified and intentionally configured.

## Stage 1 — read-only Cloudflare inventory (requires user to run while logged in)

These commands only identify the active account and list D1 databases. Do not share account tokens or secrets:

```sh
npx wrangler whoami
npx wrangler d1 list
```

Confirm manually:
1. The account shown is the intended account.
2. Exactly the already-existing database named `ai-phone-messenger-db` is identified.
3. Record its database ID locally; do not paste credentials into chat or commit them.
4. If the database is absent, ambiguous, or belongs to another account, STOP. Do not create a replacement.

No account inspection was performed by this runbook preparation.

## Stage 2 — configuration review (requires explicit approval)

Only after Stage 1 confirms the existing database, update `database_id` in `remote-control/wrangler.toml` to that existing database's ID. Review the diff and run strict preflight:

```sh
node remote-control/scripts/preflight-relay.mjs
```

This is still a source configuration change, not a deployment. Never add account IDs, custom domains, routes, API tokens, or secrets to the repository.

## Stage 3 — schema migration (requires separate explicit authorization)

Before migration:
- Confirm the intended account and D1 ID again.
- Take/verify a recoverable D1 backup or export using the account's supported mechanism.
- Confirm the current schema and pending migration list.
- Confirm migration files 0001–0005 are in order.
- Review the 0005 table rebuild and confirm legacy command rows are preserved.

Only then, with explicit authorization, apply migrations to the existing database:

```sh
npx wrangler d1 migrations apply ai-phone-messenger-db --remote --config remote-control/wrangler.toml
```

Do not run this command during preparation. Do not apply migrations to a newly created database.

## Stage 4 — credential provisioning (requires separate explicit authorization)

Only after all migrations are verified:
- Generate one credential for AI-01 and one separate credential for AI-02.
- Use the documented provisioner with `--apply`.
- Each bearer is displayed once. Enter it directly into the matching device's local Android Keystore flow.
- Never place bearer tokens in GitHub, logs, issue comments, screenshots, chat, or source files.
- If provisioning output is lost, revoke/rotate rather than trying to recover the plaintext token.

Commands (do not run until authorized):

```sh
node remote-control/scripts/provision-credential.mjs --ai-id AI-01 --apply
node remote-control/scripts/provision-credential.mjs --ai-id AI-02 --apply
```

## Stage 5 — Worker deployment (requires separate explicit authorization)

Only after verified D1 schema and credentials:
- Re-run strict preflight, tests, typecheck, and Wrangler dry-run.
- Review the final source SHA and deployment target.
- Deploy only the named Worker:

```sh
npx wrangler deploy --config remote-control/wrangler.toml
```

Then verify `GET /healthz` and authenticated endpoints. Do not treat healthz as proof of authentication or pairing.

## Stage 6 — device and end-to-end verification

- Install the debug APK only for controlled testing; production release requires a separately managed signing key and release build.
- Pair AI-01 owner and AI-02 operator using explicit owner approval.
- Verify remote DISABLE blocks gestures and stops capture; ENABLE restores gesture commands only and does not silently restart MediaProjection.
- Verify STOP and REVOKE, expiry, offline behavior, and replay/sequence rejection.
- Test audio and screen independently; public STUN only. If direct P2P fails, report unavailable. Do not enable paid TURN.
- No physical device test or ChatGPT Live runtime bridge is implied by CI success.

## Cost and safety gates

- No paid TURN, hosted voice, OpenAI API, or paid relay.
- No Cloudflare resource creation.
- No deploy, migration, or credential provisioning without separate explicit approval.
- Never merge PR #266 as part of preparation.
