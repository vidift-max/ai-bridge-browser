# Android audio signaling client — stage 1

## Implemented
- `RemoteAudioSignalingClient` uses the existing AI Phone bearer credential and HTTPS-only relay base URL validation.
- Requires `RemoteSessionManager.isActiveForSession(pairingId, now)` at construction and before every send/poll; a foreign, stopped, revoked, or expired local session is blocked.\n- Sends only the allow-listed signaling records: `AUDIO_OFFER`, `AUDIO_ANSWER`, `AUDIO_ICE_CANDIDATE`, and `AUDIO_HANGUP`.
- Polls only the other participant's records for the exact pairing UUID.
- Persists per-pairing send sequence and receive cursor in app-private SharedPreferences.
- Advances the local send sequence only after HTTP 202. The Worker exposes `nextSenderSequence` so a later poll can reconcile a request whose server acknowledgement was lost.
- Copies JSON payloads before asynchronous dispatch, enforces payload shape and size, uses bounded responses/timeouts, and returns generic safe errors.

## Explicitly not implemented
- No `RECORD_AUDIO` permission or microphone request.
- No Android WebRTC dependency, peer connection, audio capture/playback, foreground audio service, or call UI.
- No operator-side WebRTC client yet.
- No TURN service, paid fallback, Worker deployment, D1 migration, or device test.

## WebRTC dependency investigation\n- Pinned build-evaluation dependency: `io.github.webrtc-sdk:android:150.7871.09` from Maven Central.\n- The upstream Android packaging repository is MIT-licensed; the Maven POM declares BSD 3-Clause for the AAR; the underlying WebRTC fork identifies BSD core and Apache 2.0 patches. `THIRD_PARTY_NOTICES.md` records provenance, and the exact bundled notices must be verified before release.\n- The dependency is added only to validate resolution and build. No microphone permission or media capture is enabled.\n\n## Required next work
1. Add route-level Worker tests with a D1 test double for participant isolation, active-session expiry, per-sender sequence, rate limits, cursor paging, and acknowledgement recovery.
2. Verify the selected WebRTC Android library's active maintenance, Maven availability, native ABI coverage, license, and reproducible build before adding it.
3. Implement a peer-connection abstraction and lifecycle tests without requesting microphone permission.
4. Add the explicit Android permission flow and live media only after the operator-side endpoint and lifecycle behavior are ready.
5. Validate P2P on the physical tablet. If P2P fails and no free, explicitly approved relay exists, audio must report unavailable rather than silently use a paid TURN service.

## Security boundary
The Android class only transports bounded signaling metadata. It does not establish that the remote operator is the current ChatGPT voice session. A separate compatible operator client and explicit session binding are required.
