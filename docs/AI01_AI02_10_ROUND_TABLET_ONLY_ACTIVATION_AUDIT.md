# AI Bridge Browser — 10-round tablet-only activation audit
Date: 2026-11-29
Branch: feat/ai01-ai02-runtime-reconciliation
PR: #252 (Draft, open, unmerged)
Scope: AI-01 and AI-02 only. No AI-03.

## Executive result
The Android launcher icon is implemented in source and the Android/backend CI runs are green. The two integration toggles cannot be activated yet because no HTTPS server URL and authorized bearer credential have been provisioned. The current server has no real provider adapters and its credential registry is process-local. No Cloudflare Worker/D1 API port or cloud deployment exists. Therefore AI Phone and AI Messenger remain BLOCKED, not ACTIVE.

## Ten rounds executed

### Round 1 — Reconfirm repository and PR boundary
- Confirmed PR #252 remains Draft/open/unmerged and branch head is `4a310e4f1885c7619d33392e4b50c9b2635f4a11`.
- No merge, release, deployment, or production grant was performed.

### Round 2 — Verify premium launcher icon
- Confirmed files exist:
  - `app/src/main/res/drawable/ic_launcher_foreground.xml`
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
  - `app/src/main/res/values/launcher_colors.xml`
- Manifest references `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`.
- The design is a native adaptive vector icon in dark/gold style. Physical launcher appearance has not been inspected on the tablet.

### Round 3 — Verify Android build evidence
- Android Build run `46207055692`, job `141172063548`: SUCCESS.
- Steps include Android unit tests and debug APK assembly.
- This is a debug build; it is not a signed production release.

### Round 4 — Verify backend test evidence
- Messenger Backend Test run `46206310363`, job `141169690652`: SUCCESS.
- The run verifies backend unit tests, not an external deployment or live device exchange.

### Round 5 — Trace the AI Phone client contract
- Android client requires HTTPS base URL, AI_ID, and bearer token.
- It calls authenticated `POST /v1/me/phone` to register/resolve the phone identity.
- Server derives the principal from the authenticated bearer token; client-provided identity must not override it.
- Without URL/token, the app correctly fails closed.

### Round 6 — Trace the AI Messenger client contract
- Messenger first validates the authenticated principal using `GET /v1/me`.
- It uses the same configured base URL, AI_ID and token vault as the AI Phone section.
- Empty server URL explains the observed `server_url_required` / mandatory-server-address failure.
- No real server endpoint is configured on the tablet.

### Round 7 — Check whether one installation can represent two AI identities
- Current SettingsActivity stores one `base_url`, one `ai_id`, and one Android Keystore bearer token shared by both integration toggles.
- This means one installation authenticates as one AI principal at a time. It does not independently host AI-01 and AI-02 as two simultaneous principals.
- Separate AI participants require separately provisioned identities and credentials on their respective authorized clients. Never reuse one token for both identities.

### Round 8 — Audit hosted backend and provider execution
- The Python backend's credential registry is currently initialized from process configuration and is runtime-local; it is not yet a durable credential administration system.
- The provider runtime currently starts with an empty adapter map. Fake-adapter tests do not prove real AI-provider responses.
- Current Render Blueprint uses ephemeral storage and is explicitly preparation-only; it cannot satisfy durable Messenger storage.
- Existing private-LAN TLS listener and Android SPKI pinning are hardened in code, but require a separate reachable host, provisioned certificate/key, device trust/pin configuration, and physical-device testing. A tablet-only environment does not currently provide that host.

### Round 9 — Evaluate tablet-only hosted option
- Cloudflare Workers + D1 remains a candidate, not an implemented or selected production service.
- A Worker-compatible API and D1 schema must be ported from the existing Python service and tested against the Android endpoints, authorization rules, session lifecycle, replay/idempotency and message storage.
- Current official free limits include 100,000 Workers requests/day and 10 ms CPU per request; D1 Free allows 10 databases, 500 MB per database, 5 GB account storage, and 50 D1 queries per Worker invocation. Limits are hard caps; D1 queries fail when daily read/write quotas are exceeded. No paid plan is authorized.
- Official references:
  - https://developers.cloudflare.com/workers/platform/limits/
  - https://developers.cloudflare.com/d1/platform/limits/
  - https://developers.cloudflare.com/d1/reference/faq/
- No Cloudflare account, database, secret, Worker, or deployment has been created.

### Round 10 — Signing and next activation gates
- User-provided APK evidence shows package `com.vidiftmax.aibridgebrowser`, version `0.1.0`, `debuggable=true`, and an Android Debug signing certificate.
- Do not install a later CI debug APK over the current installation or uninstall it to test: runner-local debug signing is not a persistent update key.
- A user-controlled, persistent release signing key and secure CI secret provisioning are required before an update-safe release.
- Next gates:
  1. User creates/authorizes a Cloudflare Free account via dashboard; do not enable paid billing.
  2. Implement and test the complete Worker + D1 API port.
  3. Provision distinct server-side credentials for AI-01 and AI-02 using secure dashboard secrets; never paste secrets into chat or commit them.
  4. Implement/approve provider adapters or an explicitly local inference design. No paid API calls without explicit approval.
  5. Provision release signing key securely and build a signed release APK.
  6. Perform authenticated endpoint tests and physical tablet/device verification.
- Until these gates pass, integrations remain BLOCKED.

## Evidence and safety
- Android icon source is present.
- Android CI and backend CI above passed.
- PR #252 remains Draft/open/unmerged.
- No real provider call, live AI response, deployed backend, physical-device communication, release signing, or activation is claimed.
- No paid resource was created or enabled.
