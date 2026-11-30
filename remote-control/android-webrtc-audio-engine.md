# Android WebRTC audio engine — implementation boundary

The tablet-side engine is audio-only and uses WebRTC DTLS-SRTP for media. The Worker carries signaling metadata only. The Android app requests RECORD_AUDIO only after the user taps **Iniciar áudio** in the local safety console.

The tablet is currently the answerer. It waits for an authenticated AUDIO_OFFER, applies the remote SDP, creates an AUDIO_ANSWER, exchanges ICE candidates, and closes on remote hang-up, local hang-up, session invalidation, or Activity destruction.

## Network and privacy
- Uses the public Google STUN endpoint `stun:stun.l.google.com:19302` for direct candidate discovery.
- STUN is best-effort and not a relay. Direct P2P can fail on restrictive NAT/firewall networks.
- STUN-assisted P2P may expose each peer's public IP address to the other peer.
- No TURN, paid fallback, recording, transcription, video, or cloud media storage.
- No background audio service. Leaving/destroying the console closes the call.

## Still required
A compatible authorized operator-side offerer client is not included. Until it exists and is tested against this Worker protocol, a real two-way call is not available. No physical tablet test, Worker deployment, or D1 migration is claimed.
