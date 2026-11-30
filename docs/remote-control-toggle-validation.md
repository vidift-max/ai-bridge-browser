# Remote control enable/disable validation

The standalone Tablet Remote Control command protocol supports two explicit empty-payload commands:

- `ENABLE_CONTROL`: enables gesture execution inside an already owner-approved, unexpired session.
- `DISABLE_CONTROL`: disables gesture execution and stops screen capture/video.

Both commands are authenticated through the existing distinct operator identity, pairing approval, session lease, command sequence and command TTL checks.

Disabling gestures does not terminate the command poller, so the authenticated operator can later re-enable control without creating a new pairing. While disabled, TAP, SWIPE, BACK, HOME and RECENTS are consumed but not executed. STOP remains available.

Re-enabling gestures does not restart Android MediaProjection. The tablet owner must grant fresh screen-capture consent before video can resume.

Automated checks:
- Android unit test: `:tablet-remote-control:testDebugUnitTest`
- Android APK build: `:tablet-remote-control:assembleDebug`
- Worker policy test: `npm test`
- Worker typecheck: `npm run typecheck`

This document does not claim physical two-device or production relay verification.
