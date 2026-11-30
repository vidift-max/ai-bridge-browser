# Audio bridge for remote assistance — architecture and safety contract

## Goal

Provide a two-way, live voice channel between the tablet user and a separately authenticated remote operator while an approved remote-assistance session is active. Audio is an independent media plane; it must never be mixed into remote-control commands or stored in the D1 database.

## Important product boundary

This feature can connect the Android tablet to a remote operator client that implements this protocol. It does not automatically attach the user's current ChatGPT voice conversation to the app. A direct ChatGPT voice connection would require a separately supported ChatGPT/OpenAI voice integration and its own authorization, product availability, and potentially paid API usage. No such integration, API key, paid service, or billing has been enabled by this change.

## Proposed architecture

1. **Control plane:** existing authenticated Cloudflare relay handles short-lived session metadata and WebRTC offer/answer/ICE signaling only.
2. **Media plane:** WebRTC audio travels peer-to-peer when possible. D1 must never receive, proxy, or persist audio frames.
3. **NAT traversal:** use a public STUN server only as a best-effort free path. A TURN relay may be required on restrictive networks; TURN hosting can incur cost and must remain disabled until the user explicitly approves a free/local or paid option.
4. **Android audio:** request RECORD_AUDIO only when the user taps “Iniciar áudio”; never request or enable it during install, pairing, or remote-control approval.
5. **Remote operator:** must authenticate as a distinct identity and belong to the exact ACTIVE pairing session.
6. **Lifecycle:** audio can start only after local approval and while the remote-control session lease remains valid. Audio ends on STOP, REVOKE, session expiry, app interruption, permission loss, or explicit hang-up.
7. **No recording:** no audio recording, transcription, cloud storage, or background microphone use in the initial version.

## User controls required in the Android UI

- Explicit “Conectar áudio” action, separate from “Aprovar controle”.
- OS microphone permission prompt only after the explicit action.
- Clear microphone-active indicator.
- Mute/unmute control.
- End-call control always visible.
- Independent audio and remote-control STOP controls, with global STOP ending both.
- Clear disconnected/reconnecting state; never imply audio is connected before WebRTC reports a live track.
- Audio must not start automatically when a pairing is approved or a control session resumes.

## Signaling contract (future implementation)

Use authenticated, session-scoped, short-lived signaling messages: AUDIO_OFFER, AUDIO_ANSWER, AUDIO_ICE_CANDIDATE, AUDIO_HANGUP.

Every message must include pairing/session ID, sender identity, monotonically increasing sequence, creation/expiry time, and a bounded payload. Reject stale, replayed, oversized, cross-session, unauthenticated, or unexpected signaling. Expire signaling records quickly (target <= 60 seconds) and delete/consume them after delivery. Signaling payloads are metadata only; never accept raw audio or arbitrary URLs from the operator.

## Security and privacy requirements

- WebRTC DTLS-SRTP media encryption required; reject non-secure media transports.
- No automatic microphone activation.
- No remote ability to enable the microphone, suppress the Android privacy indicator, or bypass OS permission.
- Mute must stop local audio capture, not merely silence playback.
- End-call must close peer connection and release microphone resources.
- Audio-only by default; no camera, screen share, or recording.
- The tablet owner can terminate audio at any time, even if the remote operator is unresponsive.
- Remote-control session and audio session are coupled for authorization but have separate state and user controls.
- No D1 audio storage and no audio payload in command queue.

## Cost policy

The implementation must prefer open-source WebRTC and peer-to-peer media. No paid TURN provider, hosted voice API, transcription service, or OpenAI API usage may be activated without explicit approval. If direct P2P fails and no authorized TURN path exists, show “áudio indisponível nesta rede”; do not silently fall back to a paid relay.

## Implementation status

This document defines the architecture only. This PR does not add microphone permission, WebRTC dependency, signaling endpoints, audio service, or a live audio connection. No deployment, D1 migration, permission request, recording, or paid service was performed.

## Acceptance criteria for a later implementation PR

1. Unit tests cover session binding, sequence/replay protection, expiry, and signaling payload limits.
2. Android instrumentation tests verify permission denial leaves microphone inactive.
3. Mute demonstrably stops microphone capture; hang-up releases the audio device.
4. Audio cannot start unless the exact remote session is locally approved and ACTIVE.
5. Global STOP/REVOKE tears down WebRTC and remote-control session.
6. No audio frames appear in D1, logs, analytics, or artifacts.
7. Physical tablet test confirms Android microphone indicator and reliable mute/hang-up.
8. CI validates build and tests; live P2P tests are separately labeled and never inferred from a successful build.
