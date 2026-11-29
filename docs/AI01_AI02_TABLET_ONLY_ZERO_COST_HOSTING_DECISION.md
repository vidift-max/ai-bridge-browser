# AI-01 / AI-02 — Tablet-only zero-cost hosting decision

Date: 2026-11-29
Status: ARCHITECTURE DECISION / IMPLEMENTATION BLOCKED
Scope: AI-01 and AI-02 only. No AI-03 onboarding.

## Executive decision

The user has only an Android tablet and requires a zero-cost path with no unexpected charges. Do not require a continuously running PC and do not deploy the current Render Blueprint as a durable Messenger service.

The current Python backend is experimental and is not production-ready:
- `render.yaml` selects the Free plan and `MESSENGER_STORAGE_MODE=ephemeral`.
- The backend readiness contract intentionally returns 503 for ephemeral hosted storage.
- Render Free web services use an ephemeral filesystem; free web services cannot attach persistent disks. They also spin down after 15 minutes of inactivity.
- The existing backend runtime creates its provider host with an empty adapter map. No real provider response can be generated.
- No real deployment, secrets, external provider adapters, or device-to-device test has been performed.

## Hosting evaluation

### Rejected for durable activation: current Render Free Blueprint

Render's official free-service documentation states that free web services have ephemeral filesystems; local SQLite files are lost on restart, redeploy, or spin-down; free web services cannot attach persistent disks; and idle services spin down after 15 minutes. The existing Blueprint itself declares ephemeral storage and is explicitly marked preparation-only. Therefore it cannot meet the project's durable-message requirement.

Official references:
- https://render.com/docs/free
- https://render.com/docs/disks

### Candidate for zero-cost hosted backend: Cloudflare Workers + D1

Official Cloudflare documentation currently describes a Workers Free plan with 100,000 requests/day and a 10 ms CPU-time limit per invocation. D1 Free includes 5 million rows read/day, 100,000 rows written/day, 5 GB total account storage, and 500 MB maximum per database. Free-tier query limits are enforced; once exceeded, queries fail until the daily reset. This is a capped free tier, not unlimited capacity.

Official references:
- https://developers.cloudflare.com/workers/platform/limits/
- https://developers.cloudflare.com/d1/platform/limits/
- https://developers.cloudflare.com/d1/platform/pricing/
- https://developers.cloudflare.com/d1/reference/faq/

Important engineering consequence: Cloudflare Workers/D1 does not run the existing Python HTTP server unchanged. A Worker-compatible API layer and D1 schema/transaction implementation must be built and tested against the exact Android HTTP contracts. Do not claim the existing Python/SQLite service is already ported.

## Android client contract observations

- AI Phone settings require an HTTPS base URL, one AI_ID and a Bearer token. The Android registry client calls authenticated `POST /v1/me/phone`; the server's identity map, not a client-supplied AI_ID, determines the authenticated principal.
- AI Messenger settings use the same HTTPS base URL and token vault, then call the authenticated `/v1/me` identity endpoint before saving the enabled state.
- The current settings screen correctly reports failure when the base URL is empty (`server_url_required` / mandatory server address).
- One installation's local SharedPreferences and Android Keystore-backed token are removed by uninstalling that app. Reinstallation therefore requires reconfiguration unless credentials are restored securely.
- Each participating device/installation must have its own authorized AI_ID and distinct token. Do not reuse one bearer token for AI-01 and AI-02.

## Signing / update gate

The inspected APK manifest identifies package `com.vidiftmax.aibridgebrowser`, version 0.1.0, and `debuggable=true`. The signing certificate supplied by the user is an Android Debug certificate.

GitHub-hosted CI creates a fresh runner for each workflow. Unless a stable keystore is explicitly provisioned, the Android debug keystore is runner-local and must not be assumed identical between builds. Therefore do not instruct the user to install a new CI debug APK over an existing installation or uninstall a working app merely to test it. First provision a persistent, user-controlled release keystore through a secure secret workflow; never commit the keystore or passwords.

## Icon work

A native Android adaptive icon was added:
- `app/src/main/res/drawable/ic_launcher_foreground.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- `app/src/main/res/values/launcher_colors.xml`
- AndroidManifest now references `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`.

The Android Build workflow passed unit tests, assembled the debug APK, and uploaded the artifact. This is CI evidence only; visual appearance on the user's launcher and release-signing/update compatibility still require device validation.

## Required next gates

1. Build the Cloudflare Worker API layer and D1 schema matching Android client contracts and backend authorization rules.
2. Add automated tests for authentication, identity isolation, phone registration, conversations, message idempotency, acknowledgements, replay/revocation and quota failures.
3. Ensure D1 transaction behavior preserves authorization and idempotency invariants; do not port only happy-path endpoints.
4. Add explicit fail-closed quota/availability responses and operational backup/export guidance.
5. Provision a persistent release signing key using a user-controlled secure process.
6. After the user creates/authorizes the Cloudflare account and supplies only non-secret resource identifiers through the dashboard, deploy only the free plan; do not attach paid resources or enable paid billing.
7. Set separate secrets for AI-01 and AI-02 through Cloudflare's secret manager; never ask the user to paste tokens into chat or commit them.
8. Run authenticated end-to-end tests and then validate the tablet app. Until all pass, AI Phone and AI Messenger remain BLOCKED, not ACTIVE.

## Evidence snapshot

- Branch: `feat/ai01-ai02-runtime-reconciliation`
- Commit containing adaptive icon and Manifest wiring: `9d5fe36152fc415026a28b84a58958c8c81a5ea8`
- Android Build run: `46316387223` — SUCCESS (unit tests, debug APK assembly, artifact upload).
- Messenger Backend Test run: `46316387306` — SUCCESS.
- PR #252 remains Draft/open/unmerged.
- No cloud account setup, deployment, secrets provisioning, provider API call, or physical-device connectivity test is claimed.
