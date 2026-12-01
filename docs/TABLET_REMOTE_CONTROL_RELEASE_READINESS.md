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
