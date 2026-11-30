# Audio signaling protocol v1 — implementation contract

## Scope
This implementation combines authenticated WebRTC signaling metadata with Android audio-only WebRTC clients. The Worker/D1 layer carries signaling metadata only; media travels peer-to-peer using WebRTC DTLS-SRTP. It does not include TURN, deployment, or D1 migration execution.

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

## Android clients and privacy
PR #263 adds the Android audio-only WebRTC engine, a tablet-side answerer, and an operator-side offerer. Both sides require a visible start action and Android `RECORD_AUDIO` permission before media capture. STOP, REVOKE, lease expiry, local hang-up, permission loss, and Activity destruction close the peer connection. The tablet also requests server-side STOP when an active call is torn down on backgrounding. No recording, transcription, camera, background microphone, or paid TURN fallback. The Worker carries signaling metadata only; media uses WebRTC DTLS-SRTP P2P.

## Migration
Apply `0002_remote_audio_signals.sql` only after explicit operator authorization and after confirming the existing D1 database ID. This PR does not apply migrations or deploy the Worker.

## Validation boundary
Unit tests validate payload policy and route behavior with a D1 test double. Passing CI does not prove live D1, deployed relay, NAT traversal, WebRTC media, or physical Android behavior.
