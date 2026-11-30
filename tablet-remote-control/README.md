# Tablet Remote Control — standalone Android application

This is a separate Android application module, not a feature packaged inside AI Bridge Browser.

- Application ID: `com.vidiftmax.tabletremotecontrol`
- Gradle module: `:tablet-remote-control`
- Independent APK output: `tablet-remote-control/build/outputs/apk/debug/tablet-remote-control-debug.apk`
- Minimum Android version: API 29
- No paid service is required by this module.

## Current implementation boundary

The standalone launcher shell is in place. It does **not** yet provide a working remote session:
- no screen capture or screen streaming;
- no operator viewer or remote command execution;
- no active relay pairing integration;
- no MediaProjection consent flow;
- no AccessibilityService activation or command dispatch.

Those capabilities must be implemented and tested in this module before describing the APK as a functioning remote controller. Android screen capture and Accessibility access must remain explicitly approved by the tablet owner. STOP/REVOKE must be effective before remote operation is enabled.

## Build

From the repository root:

```sh
./gradlew :tablet-remote-control:assembleDebug
```

This produces an APK separate from the AI Bridge Browser APK.
