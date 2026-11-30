# Android WebRTC audio engine — implementation boundary

The tablet-side engine is audio-only and uses WebRTC DTLS-SRTP for media. The Worker carries signaling metadata only. The Android app requests RECORD_AUDIO only after the user taps **Iniciar áudio** in the local safety console.

The tablet-side `RemoteControlActivity` is the answerer. The new `OperatorAudioActivity` is the offerer: it claims the one-time pairing code using its own AI-PHONE credential, checks tablet approval, then requests microphone permission only after the operator taps Start. The tablet separately requires local approval and its own explicit Start action. Both exchange SDP/ICE metadata through the authenticated Worker signaling route. Incoming SDP/ICE/hang-up payloads are checked against the same strict allow-list before use; SDP validation requires an audio media section and rejects video/data sections, ICE candidates must use the candidate syntax, and queued ICE candidates are capped at 128. Pure-Java unit tests cover the audio-only SDP boundary. Both Activities close local media when leaving the foreground or being destroyed. The tablet also stops its local session and requests server-side STOP when an active call is torn down on backgrounding, so a lost HANGUP cannot leave the operator lease active. The tablet handles the Android microphone permission result explicitly. If a POST receives a sequence conflict, Android reads the server's next expected sequence and retries the current signal once only when the sequence gap is unambiguous; larger gaps fail closed instead of replaying potentially duplicated signaling.

## Network and privacy
- Uses the public Google STUN endpoint `stun:stun.l.google.com:19302` for direct candidate discovery.
- STUN is best-effort and not a relay. Direct P2P can fail on restrictive NAT/firewall networks.
- STUN-assisted P2P may expose each peer's public IP address to the other peer.
- No TURN, paid fallback, recording, transcription, video, or cloud media storage.
- No background audio service. Leaving/destroying either console closes the call; the operator also requests server-side STOP so the tablet observes lease termination even if the hang-up signal races local session shutdown.

## Still required
The code paths are present, but a real two-way call is not yet proven. The Worker must be deployed and D1 migration `0002_remote_audio_signals.sql` must be applied only after explicit authorization; then both Android devices need a physical end-to-end test. No physical tablet test, Worker deployment, or D1 migration is claimed.
