# Tablet Remote Control — standalone Android application

This is a separate Android application module, not a feature packaged inside AI Bridge Browser.

- Application ID: `com.vidiftmax.tabletremotecontrol`
- Gradle module: `:tablet-remote-control`
- Independent APK output: `tablet-remote-control/build/outputs/apk/debug/tablet-remote-control-debug.apk`
- Minimum Android version: API 29
- No paid service is required by this module.

## Implemented foundations

- Standalone launcher and package identity.
- Android MediaProjection system-consent request and foreground capture service.
- Local STOP for the capture service.
- User-enabled AccessibilityService declaration with no window-content retrieval.
- HTTPS-only relay client ported into this module; it accepts a credential provider interface and does not persist credentials itself.
- Pairing, approval, status, command-polling, STOP and REVOKE relay calls.
- Strict command payload validator and local pairing/lease/sequence guard.
- Unit tests for URL validation, command payloads, sequence/replay, expiry and STOP/REVOKE state transitions (using the standalone module's real JSON test dependency).

## Operator mode

The standalone APK now contains an operator console that claims a one-time pairing code using a separate AI identity, receives the tablet's video-only WebRTC stream, and can send bounded TAP/SWIPE/BACK/HOME/RECENTS/STOP commands. This source milestone still needs fresh CI and physical two-device end-to-end testing. It is a human-operated UI; it does not prove GPT-6/ChatGPT runtime compatibility.

## Not yet a working remote-control product

- The relay Worker has not been deployed and D1 migrations have not been applied.
- No real relay URL or provisioned device credential exists in this module.
- No Keystore-backed credential provider is wired.
- The local owner UI can save an HTTPS relay URL, store an existing bearer credential using Android Keystore, create a one-time pairing code, poll for an operator claim, and require an explicit local approval tap. The relay itself is still undeployed, so this cannot yet be used against a live service.
- A consent-gated WebRTC screen-video sender and dedicated signaling channel are implemented in source. The authenticated operator viewer/answerer, proven direct media connectivity, and physical tablet stream test remain pending.
- A fail-closed command poller and TAP/SWIPE/BACK/HOME/RECENTS dispatcher are implemented in source. Commands are checked against the locally approved lease, expiry, sequence and exact payload schema before AccessibilityService dispatch. Android CI run 46361738638 passed and generated standalone APK artifact 15350637288; physical-device verification remains pending.
- The ChatGPT operator path has not been proven compatible with this relay protocol.
- A separate screen-signaling relay endpoint and D1 migration are implemented and validated, but they carry SDP/ICE metadata only; no Android screen-video sender or operator viewer is included yet.
- No physical tablet installation or end-to-end device test has been performed.

## Security boundaries

Android system consent is required for MediaProjection. Accessibility must be enabled manually by the tablet owner. The relay is only a message broker; local approval, session identity, sequence, command expiry and payload validation must be rechecked on-device. If the relay is unreachable or the lease expires, the device must fail closed. STOP and REVOKE cannot be described as instantaneous while the device is offline.

No Worker deployment, D1 migration, paid service activation, or Cloudflare resource modification is part of this change.

## Build

From the repository root:

```sh
./gradlew :tablet-remote-control:assembleDebug
```

This produces an APK separate from the AI Bridge Browser APK.
