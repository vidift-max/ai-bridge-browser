# Third-party notices — WebRTC Android

This project evaluates the following Maven Central artifact:

- Coordinate: `io.github.webrtc-sdk:android:150.7871.09`
- Upstream Android distribution: https://github.com/webrtc-sdk/android
- Maven Central metadata: https://central.sonatype.com/artifact/io.github.webrtc-sdk/android

License notes from upstream metadata:
- The `webrtc-sdk/android` repository identifies its packaging/build repository as MIT licensed.
- The published Maven Central POM declares BSD 3-Clause for the Android AAR artifact.
- The upstream `webrtc-sdk/webrtc` project states that Google WebRTC is BSD licensed and that some included patches originate from projects licensed under Apache 2.0.

Distribution requirement:
- Preserve and ship the exact license/notice bundle applicable to the pinned AAR and its bundled native libraries. The upstream Android repository maintains `Licenses/WEBRTC.md`; verify the contents of the resolved AAR before release.
- Do not remove, rewrite, or replace upstream notices.
- Re-check notices whenever the pinned artifact version changes.

This file records dependency provenance; it is not a legal opinion. The dependency is pinned for reproducible build evaluation only. It does not enable microphone access or start media capture.
