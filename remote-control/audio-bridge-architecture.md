# Audio bridge for remote assistance — architecture and safety contract

## Goal

Provide a two-way voice channel between the Android tablet and a separately authenticated remote operator during an explicitly approved remote-assistance session. Audio is an independent media plane; it must never be mixed into remote-control commands or stored in D1.

## Product boundary

This implementation connects the Android app to a compatible remote operator client. It does **not** attach the user's current ChatGPT voice conversation to the app. Direct ChatGPT voice integration is separate work and may require a separately authorized integration and paid API usage. None is implemented or enabled here.

## Current architecture

1. **Control plane:** authenticated Cloudflare Worker routes carry short-lived WebRTC offer/answer/ICE/hang-up signaling metadata.
2. **Media plane:** WebRTC audio is intended to travel peer-to-peer with DTLS-SRTP. D1 stores signaling metadata only, never audio frames.
3. **NAT traversal:** the Android engine currently uses public Google STUN only. This is best-effort; restrictive NAT/firewalls may prevent a direct connection. No TURN relay is configured.
4. **Android audio:** `RECORD_AUDIO` is declared in the manifest and is requested only after explicit start and live server approval. `MODIFY_AUDIO_SETTINGS` is declared for communication-mode/audio-focus management. The WebRTC engine acquires Android voice-communication audio focus, enters `MODE_IN_COMMUNICATION`, mutes the local track when focus is lost, never auto-unmutes on focus regain, and restores the previous audio mode/speakerphone state when the call closes.
5. **Identity/session:** the Worker authenticates the bearer credential and binds signaling to the active pairing. The operator UI checks that the server session is ACTIVE before starting its local WebRTC client.
6. **Lifecycle:** audio is intended to end on STOP, REVOKE, lease expiry, app interruption, permission loss, or explicit hang-up. Physical validation of every lifecycle edge remains outstanding.
7. **Privacy:** no recording, transcription, cloud audio storage, camera, or background microphone service is implemented.

## User controls

The operator screen includes pairing, approval-state check, explicit call start, mute, and end-call controls. The tablet remote-control screen separately owns local pairing approval and emergency stop/revoke. Do not infer that the complete user experience or lifecycle behavior has passed physical-device testing solely from source code or CI.

## Signaling contract

The Worker accepts only `AUDIO_OFFER`, `AUDIO_ANSWER`, `AUDIO_ICE_CANDIDATE`, and `AUDIO_HANGUP`. Messages are authenticated and pairing-scoped, have positive sender sequence numbers, bounded payloads, rate limits, and a 60-second expiry. SDP is restricted to one audio media section; video/data sections are rejected. ICE candidate payloads are bounded. The Worker does not accept raw audio or arbitrary URLs.

## Security and privacy requirements

- WebRTC DTLS-SRTP media encryption is required by the WebRTC transport.
- No automatic microphone activation or remote bypass of Android permission.
- Mute must disable the local audio track; device-level capture behavior still requires physical confirmation.
- End-call must close the peer connection, abandon Android audio focus, and restore the previous audio mode/speakerphone state; physical confirmation remains outstanding.
- Loss of Android audio focus immediately disables the local microphone track. Focus regain must not automatically re-enable microphone capture; the user must explicitly unmute.
- Audio-only: no camera, screen share, recording, or transcription.
- STOP/REVOKE and session expiry must tear down the call; test this on two devices before release.
- No D1 audio frames, no audio payload in command queues, and no logging of SDP/ICE payloads beyond the short-lived signaling storage.

## Cost and network policy

Use the open-source WebRTC stack and direct P2P where possible. No paid TURN provider, hosted voice API, transcription service, or OpenAI API usage may be activated without explicit approval. If direct P2P fails and no authorized TURN path exists, report that audio is unavailable on the current network. Never silently fall back to a paid relay. Direct connectivity can expose each peer's public IP to the other peer.

## Implementation and verification status

**Implemented in source:** Android WebRTC dependency and audio engine; operator audio activity; live exact-pairing approval checks on both devices; microphone permission declaration; Android audio-focus acquisition/release and fail-muted focus-loss handling; explicit start/mute/end controls; authenticated Worker signaling routes; D1 migration `0002_remote_audio_signaling.sql`; bounded audio signaling validation and tests.

**CI evidence:** the current source tree (code commit `d5623e24e00048d66353f0dc908564ff476428a0`; branch head additionally includes documentation-only commit `44a71816ad29c90d1b1de3bb289dfbd184033196`) passed Android Build including unit tests and debug APK upload, Remote Control Security Checks, and Remote Control Relay Validation. Cloudflare Worker Typecheck passed on `c6ae02fcb4f03f3fe98e779c479d1ea0b9a69237`; Worker source was unchanged in the subsequent commits. This validates CI/code only, not live audio.

**Not yet verified:** Worker deployment, D1 migration application, production credentials, APK installation, actual Android permission prompt, microphone/speaker routing, live two-device P2P audio, NAT traversal, mute at the hardware capture boundary, teardown under STOP/REVOKE/expiry/background, and real-device resource release.

**Release status: BLOCKED** until authorized deployment/migration and a controlled two-device test are completed. CI success is not proof of a live call. The D1 database ID remains a placeholder in `wrangler.toml`; do not deploy until it is configured and reviewed. No paid services have been activated.

## Acceptance checklist for release

1. Unit tests cover session binding, sequence/replay protection, expiry, and payload limits.
2. Permission denial leaves the microphone inactive.
3. Mute stops microphone capture; hang-up releases the audio device.
4. Audio starts only for the exact approved ACTIVE pairing.
5. STOP/REVOKE/expiry/background interruption tears down WebRTC.
6. No audio frames appear in D1, logs, analytics, or artifacts.
7. Two physical Android devices complete a P2P call and confirm microphone indicator, mute, hang-up, and network failure behavior.
8. Android and Worker CI pass on the exact release commit.
9. D1 migration and Worker deployment are performed only after explicit authorization.
