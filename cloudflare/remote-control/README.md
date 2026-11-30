# AI Bridge Browser — Remote Control and Audio Relay (pre-release)

This directory contains the authenticated Cloudflare Worker relay and D1 schema for the standalone Android Tablet Remote Control APK. The relay is a control/signaling plane only; it does not proxy audio or screen media.

## Implemented in the feature branch

- Authenticates participants using SHA-256 digests in the isolated `remote_ai_credentials` D1 table (migration 0004).
- Creates a one-use pairing code (12 random bytes, base64url) with a 120-second claim window.
- Requires a distinct authenticated AI identity to claim the code.
- Keeps a claimed pairing in `WAITING_FOR_LOCAL_APPROVAL` until the tablet owner explicitly approves it.
- Limits approved sessions to 10 minutes and commands to a maximum 30-second lifetime.
- Enforces command allow-lists, strict payload schemas, monotonic sequence numbers, and request limits.
- Supports owner-side REVOKE and participant STOP.
- Supports explicit `ENABLE_CONTROL` and `DISABLE_CONTROL` operator commands with empty payloads. Migration 0005 updates the persisted D1 CHECK constraint to match the Worker allow-list while preserving existing command rows.
- Provides separate audio and screen signaling endpoints. Audio SDP is restricted to a single audio media section; screen SDP is restricted to a single video media section. The two policies remain isolated.
- Android standalone APK source includes owner configuration/pairing/approval UI, a fail-closed command poller/dispatcher, a MediaProjection-consented WebRTC screen sender, and an operator claim/viewer/command console.
- WebRTC media is intended to flow peer-to-peer using DTLS-SRTP. D1 stores signaling metadata only, never audio frames or screen pixels.

## Signaling endpoints

All endpoints except `GET /healthz` require `Authorization: Bearer <provisioned AI credential>`.

| Method | Path | Purpose |
|---|---|---|
| POST | `/v1/remote/pairings/{id}/audio/signals` | Send short-lived audio WebRTC signaling metadata |
| GET | `/v1/remote/pairings/{id}/audio/signals?after=N` | Poll the other participant's audio signaling metadata |
| POST/GET | `/v1/remote/pairings/{id}/screen/signals` | Exchange bounded video-only SDP/ICE signaling metadata |

Audio accepts only `AUDIO_OFFER`, `AUDIO_ANSWER`, `AUDIO_ICE_CANDIDATE`, and `AUDIO_HANGUP`. Screen accepts only `SCREEN_OFFER`, `SCREEN_ANSWER`, `SCREEN_ICE_CANDIDATE`, and `SCREEN_STOP`. Each signaling table has a 60-second TTL. Screen SDP rejects audio, data-channel, and multiple media sections. The Worker never receives raw media frames.

The other remote-control endpoints are:

| Method | Path | Role |
|---|---|---|
| POST | `/v1/remote/pairings` | Tablet owner creates a one-time code |
| POST | `/v1/remote/pairings/claim` | Distinct operator identity claims code |
| GET | `/v1/remote/pairings/{id}/request` | Tablet polls for a pending approval request |
| POST | `/v1/remote/pairings/{id}/approve` | Tablet owner approves locally |
| GET | `/v1/remote/pairings/{id}` | Participant reads session state |
| POST | `/v1/remote/pairings/{id}/commands` | Operator queues an allow-listed command |
| GET | `/v1/remote/pairings/{id}/commands?after=N` | Tablet polls commands |
| POST | `/v1/remote/pairings/{id}/stop` | Either participant stops |
| POST | `/v1/remote/pairings/{id}/revoke` | Tablet owner revokes |

## Activation runbook

See [ACTIVATION_RUNBOOK.md](ACTIVATION_RUNBOOK.md) for the staged, approval-gated procedure covering read-only D1 inventory, migration, credentials, deployment, and device validation. It deliberately does not execute Cloudflare account operations.

## Offline activation preflight

From the repository's `cloudflare/` directory, run:

```sh
node remote-control/scripts/preflight-relay.mjs
```

This local-only check validates the Worker entrypoint, expected D1 binding name, database ID format, and presence/order of migrations. It does not contact Cloudflare. It intentionally exits BLOCKED while the D1 ID remains a placeholder. CI uses `--allow-placeholder` only to validate the repository layout while preserving that deployment block:

```sh
node remote-control/scripts/preflight-relay.mjs --allow-placeholder
```

A successful offline preflight is not evidence that the existing database belongs to the intended account, exists, or has migrations applied. Those checks require a separately authorized read-only account inspection before any migration or deploy.

## D1 configuration and migrations

The database ID in `wrangler.toml` is intentionally still a placeholder:

```toml
database_id = "REPLACE_WITH_THE_D1_DATABASE_ID"
```

Do not deploy until it is replaced with the already-authorized existing database ID and verified against the target account. Do not create a second database.

Apply migrations only after explicit deployment/migration authorization. Apply in order:

1. `0001_remote_control.sql` — pairings, commands, and rate limits.
2. `0002_remote_audio_signaling.sql` — audio signaling metadata.
3. `0003_remote_screen_signaling.sql` — screen signaling metadata.
4. `0004_remote_ai_credentials.sql` — isolated hashed bearer credential registry.
5. `0005_remote_control_toggle_commands.sql` — expands the persisted command CHECK constraint for `ENABLE_CONTROL` and `DISABLE_CONTROL`, copying existing command rows into the replacement table.

Migration 0005 is a schema change and must be applied to an existing D1 database before deploying code that persists the toggle commands. No migration is applied by CI or by this source change.

## AI credential provisioning

After the D1 database ID is configured and migrations 0001–0005 have been explicitly applied, provision two distinct identities from the `cloudflare/` directory:

```sh
node remote-control/scripts/provision-credential.mjs --ai-id AI-01 --apply
node remote-control/scripts/provision-credential.mjs --ai-id AI-02 --apply
```

The script requires the explicit `--apply` flag, generates a random 256-bit base64url bearer, inserts only its SHA-256 digest, and prints the bearer once after a successful insert. It does not save the token to disk. Enter each token directly into the corresponding device's local Android Keystore setup screen. Never paste bearer values into GitHub, issue comments, or ChatGPT. The script has not been run; no credentials have been created.

## Validation status and release gates

- On commit `d54bfb75cae24f7080cdbfa75f6cc351042cdee6`, Android Build, Worker TypeScript, and Remote Control Relay Validation all passed. The Relay workflow includes offline preflight, isolated SQLite migration checks, policy tests, TypeScript, and Wrangler dry-run.
- The Tablet Remote Control debug APK artifact was uploaded by Android Build run `46380830283` (artifact `15358482397`, expires 2026-12-07). This is a debug build, not a production-signed release.
- CI does not prove a deployed Worker, applied live D1 schema, provisioned credentials, physical installation, or live two-device connection.

## Privacy, security, and cost boundaries

- MediaProjection requires Android's own consent dialog. No silent screen capture.
- Accessibility must be enabled manually by the device owner. No window-content retrieval is requested.
- The device enforces pairing identity, local approval, lease expiry, command TTL, sequence/replay checks, and fail-closed behavior.
- STOP/REVOKE cannot reach an offline tablet instantly; the device must also enforce short polling and lease expiry.
- No audio or screen frames are sent to or stored by D1, Worker logs, or the command queue.
- WebRTC uses public STUN only and no TURN. Direct P2P may fail on restrictive NAT; if it fails, show unavailable and do not activate a paid relay.
- The operator UI is human-operated. No ChatGPT Live integration exists, and GPT-6/ChatGPT runtime viewing/command compatibility is unproven.
- No paid TURN, hosted voice, OpenAI API, or other paid service is enabled.
- No Worker deployment, D1 migration, credential creation, Cloudflare resource change, merge, or paid service activation has been performed.
