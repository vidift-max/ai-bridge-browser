# Tablet Remote Control — release readiness and Play Protect investigation

Date: 2026-12-01

## Scope and safety

This report covers only the standalone `:tablet-remote-control` Android module in PR #268. It does not authorize a merge, deployment, installation, or a change to the user's device. No signing key or password is committed.

## Baseline inspected

- Repository: `vidift-max/ai-bridge-browser`
- Branch: `feat/tablet-local-control-foundation`
- Baseline HEAD before this report's implementation: `caea681d12f181efdd7c1c013be14def36b32a2d`
- PR #268: OPEN, Draft, unmerged.
- Android Build #2713: SUCCESS on the baseline HEAD; unit tests, Browser debug build, standalone debug build, APK identity/signature verification and artifact uploads succeeded.
- Android Build #2712: failed because Maven Central returned HTTP 429 while Gradle resolved `io.github.webrtc-sdk:android:150.7871.09`; this is an external dependency-rate-limit failure, not evidence of a source compilation defect.
- Standalone identity: `com.vidiftmax.tabletremotecontrol`, versionName `0.1.0`, versionCode `1`, minSdk `29`, targetSdk `35`.
- Previously inspected debug APK: APK Signature Scheme v2 verified, certificate subject `CN=Android Debug`, `application-debuggable=true`. Debug signing is not a production signing identity.

## Release configuration added

- Added a `release` build type with `isDebuggable=false`.
- Minification and resource shrinking remain disabled deliberately. WebRTC, Accessibility and MediaProjection have not yet passed a minified release regression suite; enabling R8 now would add avoidable risk.
- Release signing is conditional on all four environment values being present:
  - `TABLET_RELEASE_STORE_FILE`
  - `TABLET_RELEASE_STORE_PASSWORD`
  - `TABLET_RELEASE_KEY_ALIAS`
  - `TABLET_RELEASE_KEY_PASSWORD`
- The workflow expects the keystore bytes in the protected GitHub Actions secret `TABLET_RELEASE_KEYSTORE_BASE64`; it writes the keystore only to the ephemeral runner temp directory, applies restrictive file permissions, validates the alias, and does not upload the keystore.
- The manually triggered workflow builds tests and debug first. If all protected signing values are supplied, it builds and verifies a signed APK and uploads a signed artifact. If they are absent, it produces a clearly labelled unsigned audit artifact only; it must not be installed or distributed.
- The workflow does not publish a GitHub Release or deploy anything.

## Signing identity and compatibility

- No `.jks`, `.keystore`, `.p12`, or `.pfx` signing file is tracked in the inspected repository tree.
- The GitHub connector used for this audit does not expose repository Actions secret values or metadata. Therefore, the existence of a previously configured protected release keystore secret is UNKNOWN, not proven absent.
- The debug certificate is `CN=Android Debug`. A release APK signed with a different private key cannot update an installed APK signed with the debug key under Android's normal package signature checks. Do not uninstall or clear data to work around this. First compare the actual installed app certificate and the release certificate.
- Package name and version are kept unchanged. A versionCode increment should be planned before a later public release, but changing it in this preparation step could alter the currently established identity/version assumptions.

## Manifest and Accessibility review

The inspected standalone manifest declares:
- `INTERNET`
- `ACCESS_NETWORK_STATE`
- `FOREGROUND_SERVICE`
- `FOREGROUND_SERVICE_MEDIA_PROJECTION`
- `POST_NOTIFICATIONS`
- `SYSTEM_ALERT_WINDOW`

It declares a non-exported `RemoteAccessibilityService` protected by `android.permission.BIND_ACCESSIBILITY_SERVICE`, plus non-exported foreground services for MediaProjection. The Accessibility service XML has `canPerformGestures=true`, `canRetrieveWindowContent=false`, and listens only for `typeWindowStateChanged`. It does not declare `isAccessibilityTool=true`. The owner must still explicitly enable Accessibility in Android Settings; source declarations do not prove that it was enabled or physically tested.

These are sensitive capabilities by design for a tablet-control tool. They must be accurately disclosed and only used after explicit local user approval. Do not remove or disguise them merely to change Play Protect classification; doing so would also break the core remote-interaction function.

## Play Protect investigation — evidence versus inference

Google's current developer guidance describes the exact warning heading “O app foi bloqueado para proteger seu dispositivo” for apps installed from Internet sideloading sources that declare sensitive permissions, including Accessibility. In selected markets, this combination can trigger an automatic installation block. The standalone module declares an Accessibility service and the APK was delivered as a downloaded APK. This is the strongest documented explanation for the reported warning.

This is a strong evidence-based hypothesis, not a final Google classification result: the full warning detail, device market policy state, Play Protect verdict, and exact APK hash from the earlier blocked installation were not available in this repository audit.

The separate “ferramenta de acessibilidade enganosa” warning is documented by Google as associated with declaring `isAccessibilityTool="true"` when the app is not an accessibility aid. This manifest does not set that attribute, so that particular trigger is not evidenced by the inspected XML.

A release certificate, v2/v3 signature, or `debuggable=false` does not remove the declared Accessibility capability and therefore cannot be promised to resolve this sideload restriction. The proper next path is a complete permissions/use review and, if the app complies and the block appears erroneous, submit Google's Play Protect classification appeal with the exact APK, SHA-256, signing certificate, package/version, manifest permissions, accessibility purpose, explicit-consent flow, and reproduction details. Do not bypass the warning.

## Current hard gates

1. Confirm whether the protected release keystore secrets already exist. Never paste a private key or password into chat or source control.
2. If no established key exists, have the owner create and securely back up one through a trusted local process, then configure the protected Actions secrets. Do not rotate it per build.
3. Compare the installed tablet package/signing certificate with the release certificate before any update attempt.
4. Run the new manual release workflow and inspect its report. A run without signing secrets is only an unsigned audit.
5. Complete a source-level review of all sensitive permission usage and provide prominent disclosure/consent before the Accessibility/overlay/MediaProjection activation paths.
6. Obtain Google's review outcome or an explicit Play Protect scan result before claiming the warning is resolved.
7. Physical installation, launch, local authorization, floating STOP, capture, commands and revoke remain untested until the owner performs those steps on the tablet.

## Official references

- Google Play Protect developer warning guidance: https://developers.google.com/android/play-protect/warning-dev-guidance?hl=pt-BR
- Google Play Protect potentially harmful applications: https://developers.google.com/android/play-protect/potentially-harmful-applications?hl=pt-BR
- Android app signing: https://developer.android.com/studio/publish/app-signing
- Android build variants and release signing: https://developer.android.com/build/build-variants?hl=pt

## Truth boundary

A successful CI build proves compilation/tests and the checks actually executed by CI. It does not prove that Play Protect approves the APK, that the tablet will accept an update, or that remote control works end-to-end on physical hardware.

## Follow-up implementation — rounds 544–548 (2026-12-01)

### STOP behavior tightened

- The GitHub inbox adapter remains read-only. A valid, pairing-bound `STOP` envelope with an empty payload is accepted by the existing strict command validator; the inbox may also publish a `STOPPED` state with an empty command list.
- On STOP, the poller ends the session generation, removes scheduled polling, stops the local lease guard, and ignores late callbacks from outstanding requests.
- All local session shutdown and fail-closed paths now also request termination of the active MediaProjection service through an in-process service reference. This operation does not require Internet or a GitHub response.
- Added validator tests for the STOP envelope shape.
- A local STOP remains independent of the read-only GitHub transport; the tablet does not receive a GitHub write credential.

### Explicit limitation — in-flight gestures

Android's public `AccessibilityService` API does not expose a dedicated `cancelAllGestures()` method. The implementation therefore stops accepting/scheduling new commands but cannot truthfully guarantee instantaneous cancellation of a gesture already dispatched to Android. The current validator permits SWIPE durations up to 10 seconds. This must be narrowed or redesigned if strict sub-second cancellation is a release requirement; no synthetic touch gesture is dispatched as a supposed cancellation workaround.

### Command authenticity and replay

- Existing checks bind commands to the active pairing/device, require exact envelope and payload keys, UUID command IDs, strictly increasing sequence numbers, a maximum 30-second command lifetime, and a maximum 10-minute owner-approved lease.
- These checks provide expiry and sequence-based replay resistance, but the GitHub JSON document is not individually signed by the owner. Private-repository access and HTTPS are not a substitute for a per-envelope cryptographic signature.
- Do not claim cryptographic command authentication is complete. Migration requires a versioned envelope, owner-held signing key, public-key enrollment/pinning on the tablet, key rotation/revocation, and test vectors. No incompatible schema or key provisioning was silently introduced in this batch.

### CI status

The Android Build, Remote Control Relay Validation, and Cloudflare Worker Typecheck workflows were automatically queued for the latest implementation commits. Their final conclusions must be read from the corresponding run IDs before this report can claim success. Earlier Android Build #2723 passed on the previous HEAD only; that result does not certify these later changes.

## Mission 551–560 implementation update (2026-12-01)

### CI reconciliation

- Branch HEAD at start of mission: `9591d2687f5966a1270de04aafd2ad49fadb5e2a`.
- PR #268 remains open, Draft, unmerged; base branch remains `feat/standalone-tablet-remote-control-apk`.
- On that HEAD, Android Build (PR), Remote Control Relay Validation, and Cloudflare Worker Typecheck all completed successfully.
- A separate push-triggered Android Build failed before compilation/tests because Maven Central returned no artifact for `io.github.webrtc-sdk:android:150.7871.09`. The same commit's PR build succeeded. No dependency version was changed because the artifact is listed in Maven Central and a PR build resolved it; treat the push failure as a transient repository/propagation failure unless it recurs.
- The passing PR build produced debug and unsigned-release-audit artifacts. The report's `GITHUB_SHA` is the PR merge ref SHA, not the source branch HEAD; do not conflate the two.

### Artifact evidence from the passing PR run

- Workflow run: `46580171592`.
- Debug artifact ID: `15455040819`.
- Unsigned release audit artifact ID: `15453709875`.
- Debug APK SHA-256: `e2819e93c5eb161241b35c48cd7ead5461c715afcf206893e86e57810d9f807f`.
- Unsigned release APK SHA-256: `06bf5c760fba29dbd76c808915c79c046a427bd4a7aeb9207709f975157a75c4`.
- Package: `com.vidiftmax.tabletremotecontrol`; version `0.1.0`, code `1`; minSdk 29, targetSdk 35; native ABIs arm64-v8a and armeabi-v7a.
- Debug APK uses APK Signature Scheme v2 and an ephemeral Android Debug certificate with SHA-256 `fbca9f755b9e3319acd6ce06ef3df14fcadcaf489d011d3c90dfc1f5b039469b`.
- The prior #2723 debug APK had a different debug certificate SHA-256 `a4ecb2f9bcc43aca04f7345a03cd1fddfcfe110d29d0f487257397b07a4398a5`. Therefore the new CI debug APK is not a safe in-place update to that earlier debug installation. Debug artifacts are test-only.
- Release audit is unsigned and not installable. No signed release APK exists from this run.

### Release certificate pinning

- The workflow now reads the optional public repository Actions variable `TABLET_RELEASE_CERT_SHA256`.
- If present, the workflow compares the normalized 64-hex fingerprint to the actual APK signer certificate SHA-256. A mismatch fails the job.
- If absent, the workflow labels any signed artifact `UNPINNED-NOT-FOR-INSTALL`; this is inspection-only and cannot be mistaken for a verified compatible update.
- Existing protected secrets remain `TABLET_RELEASE_KEYSTORE_BASE64`, `TABLET_RELEASE_STORE_PASSWORD`, `TABLET_RELEASE_KEY_ALIAS`, and `TABLET_RELEASE_KEY_PASSWORD`.
- GitHub connector access does not expose secret values or confirm whether they are configured. Their presence remains unknown. No keystore or secret was created or committed by this mission.

### STOP hardening

- Remote STOP now performs local session shutdown before invoking receipt publication.
- Session shutdown removes pending poll callbacks, ends the session generation, closes the local lease guard, stops the one-shot capture service, and requests shutdown of the WebRTC screen-video service.
- The screen-video service now has an in-process stop hook. WebRTC sender releases local capture/peer resources before attempting best-effort remote STOP signaling.
- Screen-capture and screen-video stop hooks execute synchronously when already on Android's main thread; they do not wait for network acknowledgment.
- Maximum remote SWIPE duration was reduced from 10,000 ms to 2,000 ms in both validator and executor. This bounds an in-progress swipe but does not create an Android API for cancelling a dispatched gesture immediately.
- Added/updated validator test for the 2,000 ms maximum.

### Android Accessibility disclosure

- The service configuration now sets `canRetrieveWindowContent=true`, because TYPE and SCROLL call `getRootInActiveWindow()`; with the previous false value those actions could not reliably work.
- The app disclosure now explains that Android provides the active window node tree only to locate the focused editable field and perform scrolling. The implementation does not read back or transmit existing displayed text; TYPE supplies only the text included in an allowed command.
- This is a sensitive Accessibility capability and may affect Play Protect review. It must not be hidden or described as a disability accessibility tool.

### Remaining architectural blockers

- The GitHub Inbox session coordinator starts the GitHub command poller and private receipt path, but it does not start the WebRTC screen-video service.
- The WebRTC video sender/viewer are currently composed through the separate relay/MainActivity/OperatorActivity path. The launcher readiness screen still provides a one-shot PNG capture, not a live video view attached to the GitHub Inbox session.
- Consequently, GitHub Inbox command execution and live screen viewing are not yet a single proven GPT-6 ↔ tablet session. The relay credentials/configuration and signaling channel would need to be explicitly composed with the approved GitHub session, or a separate approved screenshot request/receipt protocol would need to be implemented.
- The command envelope still has structural validation, pairing/device binding, monotonic sequence, UUID, expiry and lease checks, but no individual owner signature. Cryptographic signing is not complete. It requires a versioned protocol and a signer available to the command publisher; placing a private signing key in the Android APK or a GitHub repository is prohibited.
- The owner-installed certificate cannot be queried remotely by the current tooling. Compatibility remains unconfirmed until the tablet reports the installed package signer fingerprint and version.

### Next validation

The latest commits automatically queued new Android Build, Relay Validation and Cloudflare Typecheck workflows. Their results must be checked against the final branch HEAD before this mission can claim CI completion.
