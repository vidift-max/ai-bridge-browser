# Audio signaling protocol v1 — implementation contract

## Scope
This change implements only authenticated WebRTC signaling metadata in the existing remote-control Worker. It does not add Android microphone access, WebRTC media, a remote operator UI, TURN, deployment, or a D1 migration execution.

## Routes
Both routes require an existing AI bearer credential and an exact pairing participant identity:
- POST /v1/remote/pairings/{pairingId}/audio/signals — enqueue one signal.
- GET /v1/remote/pairings/{pairingId}/audio/signals?after={signalId} — poll signals sent by the other participant.

Only the exact ACTIVE pairing and unexpired lease are eligible. Each sender has its own contiguous sequence beginning at 1. Polling excludes the caller's own signals and returns `nextSenderSequence` for the authenticated caller, allowing Android to reconcile a lost POST acknowledgement before sending the next signal. Signals expire after 60 seconds. Rows remain available while the pairing is active to preserve the sender sequence; all signaling rows for a pairing are purged on the first audio request after STOP, REVOKE, or lease expiry.

## Signal payload allow-list
- AUDIO_OFFER / AUDIO_ANSWER: { "sdp": "<bounded SDP>" }, max 12,000 characters; SDP must begin with `v=0` and contain exactly one `m=audio` media section (no video, data, text, or other media sections).
- AUDIO_ICE_CANDIDATE: bounded `candidate:` syntax without control characters, sdpMid, sdpMLineIndex and optional usernameFragment.
- AUDIO_HANGUP: {}.
Unknown keys, oversized payloads, malformed values, replay/gap sequence, inactive sessions, and cross-session access fail closed. No arbitrary URLs or binary/base64 media fields are accepted. D1 stores signaling metadata only; media must use WebRTC DTLS-SRTP P2P.

## Session and privacy
This route does not activate a microphone or create an audio call. Android must still require a separate local “Conectar áudio” tap and OS RECORD_AUDIO permission. STOP, REVOKE, lease expiry, permission loss, and hang-up must close the future peer connection. No recording, transcription, camera, background microphone, or paid TURN fallback.

## Migration
Apply `0002_remote_audio_signaling.sql` only after explicit operator authorization and after confirming the existing D1 database ID. This PR does not apply migrations or deploy the Worker.

## Validation boundary
Unit tests validate payload policy and route behavior with a D1 test double. Passing CI does not prove live D1, deployed relay, NAT traversal, WebRTC media, or physical Android behavior.
