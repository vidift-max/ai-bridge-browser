# AI Bridge Browser — Remote Control and Audio Relay (pre-release)

This directory contains the authenticated Cloudflare Worker relay and D1 schema for the Android remote-assistance control plane and WebRTC audio signaling.

## Implemented in the feature branch

- Authenticates participants using existing AI bearer credentials by checking SHA-256 digests in the existing D1 `ai_credentials` table.
- Creates a one-use pairing code (12 random bytes, base64url) with a 120-second claim window.
- Requires a distinct authenticated AI identity to claim the code.
- Keeps a claimed pairing in `WAITING_FOR_LOCAL_APPROVAL` until the tablet owner explicitly approves it.
- Limits approved sessions to 10 minutes and commands to a maximum 30-second lifetime.
- Enforces command allow-lists, strict payload schemas, monotonic sequence numbers, and request limits.
- Supports owner-side REVOKE and participant STOP.
- Provides audio signaling endpoints for bounded WebRTC offer/answer/ICE/hang-up metadata.
- Android code includes an operator audio screen, a signaling client, and a WebRTC audio engine. Both devices revalidate the exact ACTIVE server pairing before microphone permission/start. The engine acquires Android voice-communication audio focus, mutes the local track on focus loss, never auto-unmutes on focus regain, and restores the previous audio mode when closed. The microphone permission is requested only after explicit user action.
- WebRTC media is intended to flow peer-to-peer using DTLS-SRTP. D1 stores signaling metadata only, never audio frames.

## Audio signaling endpoints

All endpoints except `GET /healthz` require `Authorization: Bearer <existing AI credential>`.

| Method | Path | Purpose |
|---|---|---|
| POST | `/v1/remote/pairings/{id}/audio/signals` | Send short-lived WebRTC signaling metadata |
| GET | `/v1/remote/pairings/{id}/audio/signals?after=N` | Poll the other participant's signaling metadata |

The signaling handler accepts only `AUDIO_OFFER`, `AUDIO_ANSWER`, `AUDIO_ICE_CANDIDATE`, and `AUDIO_HANGUP`. SDP is restricted to a single audio media section; payload sizes, sequence numbers, session state, and rate limits are checked. Signaling records have a 60-second TTL. No raw audio is accepted by the Worker.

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

## D1 configuration and migrations

The database ID in `cloudflare/remote-control/wrangler.toml` is intentionally still a placeholder:

```toml
database_id = "REPLACE_WITH_THE_D1_DATABASE_ID"
```

Do not deploy until it is replaced with the already-authorized existing database ID and verified against the root Worker configuration. Do not create a second database.

Apply migrations only after explicit deployment/migration authorization. The relay schema and audio signaling schema are under `migrations/`; the audio migration is `0002_remote_audio_signaling.sql`. No migration is applied by CI or by this source change.

## Validation status and release gates

**Code/CI:** the current feature-branch head includes Android audio-focus lifecycle management, fail-muted behavior after focus loss, stale approval/permission callback invalidation, and active-session signaling TTL cleanup. Android Build, Worker Typecheck, Relay Validation, and Security Checks are being rerun on the exact current head; treat validation as pending until those runs finish.

**Not yet proven:** Worker deployment, D1 migration, production credentials, physical installation, Android microphone permission flow, speaker/microphone routing, two-device WebRTC connection, NAT traversal, STOP/REVOKE during a live call, and real-device cleanup.

The current WebRTC configuration uses public Google STUN only and no TURN. Direct P2P is best-effort and may fail on restrictive networks. If it fails, show an unavailable state; do not activate a paid relay or service. A peer may learn the other peer's public IP during direct connectivity.

## Privacy, security, and cost boundaries

- No microphone auto-start; exact server approval, explicit user action, and Android permission are required.
- Android audio-focus loss disables the local microphone track; regaining focus never auto-unmutes.
- No recording, transcription, camera, screen sharing, or background microphone use is part of this implementation.
- The tablet owner can stop/revoke the remote session; terminal session state must tear down audio.
- No audio frames are sent to or stored by D1, Worker logs, or the command queue.
- No ChatGPT Live session integration is implemented. This is a custom Android-to-operator WebRTC path.
- No paid TURN, hosted voice, OpenAI API, or other paid service is enabled. Do not incur cost without explicit authorization.
- Successful CI is not evidence of deployed or working live audio.
