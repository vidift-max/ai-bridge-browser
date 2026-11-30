# Tablet Remote Control — implementation and verification status

This is a standalone Android application, separate from AI Bridge Browser.

- Gradle module: `:tablet-remote-control`
- Application ID: `com.vidiftmax.tabletremotecontrol`
- Minimum SDK: 29; target SDK: 35
- Build task: `gradle :tablet-remote-control:assembleDebug`
- Unit-test task: `gradle :tablet-remote-control:testDebugUnitTest`
- CI artifact: `tablet-remote-control-debug-apk`

## FM-02 — standalone app and local consent foundations

| Round | Scope | Result |
|---|---|---|
| 01 | Independent Gradle module, namespace, application ID and launcher | PASS in source |
| 02 | Android MediaProjection system-consent request | PASS in source; physical-device test pending |
| 03 | Foreground capture service, VirtualDisplay and ImageReader lifecycle | PASS in source; capture frames are drained and closed, not streamed |
| 04 | Local STOP for capture service | PASS in source; physical-device test pending |
| 05 | Accessibility permission remains user-controlled; settings opened only after tap | PASS in source |
| 06 | Gesture executor foundation and normalized coordinate validation | PARTIAL; no network command dispatcher |
| 07 | Coordinate validation unit tests | Source tests present; latest CI now runs this module's test task |
| 08 | Relay integration in this independent app | PASS as client/policy foundations only; no UI, live polling or credential provider |
| 09 | Screen transport and operator viewer | BLOCKED; no video transport or viewer |
| 10 | End-to-end remote operation and physical validation | BLOCKED |

## FM-03 — relay integration foundations

| Round | Scope | Result |
|---|---|---|
| 01 | Port HTTPS relay client into standalone package | PASS in source |
| 02 | Credential-provider boundary; no hardcoded/logged bearer token | PASS in source; Keystore implementation not wired |
| 03 | HTTPS-only origin validation and redirect rejection | PASS in source; unit tests present |
| 04 | Create one-time pairing and claim code API calls | PASS in source |
| 05 | Local-confirmation-only approval API method | PASS in source; confirmation UI not wired |
| 06 | Poll approval, status and command queue API methods | PASS in source; no polling loop |
| 07 | STOP and owner REVOKE API methods | PASS in source; UI/execution wiring pending |
| 08 | Strict TAP/SWIPE/system-command payload validation | PASS in source; unit tests present |
| 09 | Local pairing, lease, expiry, sequence and replay guard | PASS in source; unit tests present |
| 10 | Run standalone module unit tests and build its APK in CI | PASS — Android Build run `46360494517` completed SUCCESS on corrected source commit `fa55f35222297c00874590d079c714a4778d498c`; `debug-build` job succeeded and uploaded standalone artifact `15350400554`. |

## FM-06 — owner setup and pairing approval UI

- Added a local owner console for HTTPS relay URL and existing AI bearer credential entry.
- Relay URL is validated and stored as non-secret metadata; bearer token is encrypted with the existing Android Keystore AES-256-GCM provider and the input is cleared after storage.
- Added explicit local actions to create a pairing, display the one-time code, poll for a pending operator claim, show the operator fingerprint, and require a positive local confirmation before calling the relay approval endpoint.
- Added owner STOP and REVOKE actions; STOP also stops local MediaProjection capture. Errors use safe messages and do not include credential values.
- Added persistent pairing reference storage; no pairing code or bearer token is persisted by this new UI.
- Commits: `b3e710e22509ba5080b855576723aa6673c57256`, `7e952d5b39319877493b5337c9d6cc1768b37938`, `33ac82035b6a5928629aacb871340b3988ec9433`.
- Android Build run `46361371272` is queued for the latest source; compilation and tests are not yet claimed for FM-06.
- This UI is a setup/approval milestone only. It does not make the relay available: the Worker remains undeployed and no production URL or valid owner credential has been provisioned.
- No remote command dispatcher, active command poller, screen video transport, or operator viewer is included in FM-06.

## FM-07 — guarded command polling and local dispatch

- Added a lifecycle-bound foreground-activity poller for the owner's approved pairing; it polls the existing relay command endpoint at 1.5-second intervals.
- Before dispatch, the client checks command UUID, exact allow-listed payload schema, expiry, maximum 30-second command lifetime, session expiry, and contiguous sequence/replay guard.
- The session lease is anchored to the relay-issued `expiresInSeconds` and Android's monotonic elapsed-realtime clock, rather than extending the lease when the device wall clock changes.
- TAP/SWIPE use the manually enabled Android AccessibilityService; BACK/HOME/RECENTS use the corresponding global actions. Missing accessibility, malformed/expired/replayed command, or relay error closes the local session and best-effort sends STOP.
- STOP from the relay ends polling and local screen capture. Owner STOP/REVOKE controls remain in the local UI.
- The poller intentionally does not resume an ACTIVE server session after process restart; it sends STOP and requires a fresh pairing and local approval.
- Commits: `a5ffce7d4be1a00e6d91d6bebbc6b128df042eb0`, `7924bccfd9405f2d6941ded8ee08f2cbeca6d315`, `1dc5c221d2b012fe0fc1542239aa64fe9934b36c`, `c9d7b8c195b83059fd15591af3ce9d035147b68f`, `65134796a52e99ad87ed325a01ddf6c62ec81a82`, `fbded7cbe216a738bbf05bcdc280b1a8ae28f54a`, `94d7555c8322ca1d2893dc79e83e4b82848f2600`.
- The first lease-signature integration run `46361679218` failed because MainActivity still called the earlier one-argument poller API. MainActivity was corrected to pass both relay-issued expiry fields.
- Latest Android Build run `46361738638` completed SUCCESS on PR head `7e11ade9a0e046c48425a790adb9a3a9dcdd2fcc`; Android unit tests, Browser APK build, standalone APK build, and both artifact uploads succeeded.
- Standalone artifact ID `15350637288`; extracted APK SHA-256 `55586359ac6423b321c2760956dcfd1dd2029d0f27f0921975e246ee781f1363`; APK size 2,598,506 bytes.
- No Worker deployment, D1 migration, live relay, operator app, screen video transport, or GPT-6 operator compatibility is included.

## FM-08 — isolated screen-signaling relay foundation

- Added a separate `/v1/remote/pairings/{id}/screen/signals` endpoint, independent of the audio-only signaling contract.
- Added D1 migration `0003_remote_screen_signaling.sql`; signaling rows contain only bounded video SDP/ICE metadata and expire after 60 seconds. Screen pixels are never stored or proxied.
- Worker policy accepts only one video media section, rejects audio/data/multiple media sections, validates video ICE candidate fields, enforces per-sender contiguous sequences and rate limits, and removes screen signaling rows when a session ends.
- Added Vitest coverage for video-only SDP, rejected audio/data SDP, bounded ICE candidates, STOP payload, and malformed/unknown payloads.
- Worker validation run `46362103794` SUCCESS; Cloudflare Worker Typecheck run `46362103799` SUCCESS. Wrangler dry-run bundle succeeded; no deployment occurred.
- Commits: `4908958fdb06504458c95c17732c85bfe3f0777c`, `3391c79319756553e0c4a00bc5f6ed81135c2822`, `24d4df410b93494bfe838b5b13d6dd2c886ce7dc`, `2ed053efbcbc0649f88af3bd08f8636ebb0d91a6`, `254c0413e8cda4e9db50b285fa36c1beb88f2bb9`.
- This is signaling metadata only. Android WebRTC screen capture, operator viewer, media connectivity, and GPT-6 operator compatibility remain unimplemented/unproven. Migration `0003` is not applied.

## FM-09 — Android screen-video sender foundation

- Added the open-source WebRTC Android SDK dependency to the standalone module.
- Added an authenticated HTTPS screen-signaling client with per-pairing send sequence and receive cursor; bearer credentials are fetched from Android Keystore for each request and never logged.
- Added a client-side screen signaling policy that accepts only video-only SDP, bounded video ICE candidates, and empty SCREEN_STOP metadata.
- Added `ScreenWebRtcSender`: Android `ScreenCapturerAndroid` consumes the one-use MediaProjection consent result, creates a video-only WebRTC track, uses STUN only, exchanges offer/answer/ICE through the dedicated screen-signaling endpoint, and stops on session lease expiry, relay heartbeat failure, local guard termination, or Android capture revocation.
- Added `ScreenVideoService`, a foreground mediaProjection service; MainActivity now requires an ACTIVE owner-approved session before requesting Android's screen-capture consent and starting the sender.
- No microphone, camera, screen recording to disk, media proxy, or paid TURN service is enabled.
- Android Build run `46362631387` completed SUCCESS for the source including the WebRTC sender/service; Android unit tests and standalone APK build/upload passed. Follow-up run `46362701477` is checking the latest Activity-only cleanup change.
- Worker screen-signaling validation run `46362701535` SUCCESS and Worker Typecheck run `46362701600` SUCCESS.
- This remains sender/signaling infrastructure only: no authenticated operator viewer/answerer UI, no proven direct media path between devices, no GPT-6 operator compatibility, and no physical tablet E2E test. STUN-only connectivity may fail behind restrictive NAT; no paid TURN fallback is activated.

## FM-10 — operator-side viewer and command console

- Added a second in-app operator mode, separate from the tablet-owner console.
- Operator enters a separate existing AI bearer credential and the one-time pairing code. The relay rejects the same AI identity as both owner and operator.
- Operator mode polls authoritative pairing status, creates a WebRTC answerer only after the relay reports ACTIVE, receives the video-only screen track, and exchanges SDP/ICE through the dedicated screen-signaling channel.
- Added bounded human operator controls: tap/click, swipe/drag, BACK, HOME, RECENTS, and STOP. Every command reads the current server sequence before enqueueing and permits only one command in flight.
- Operator bearer token is stored via Android Keystore and never displayed/logged. No credentials are sent to GPT-6 or another external system by this UI.
- Uses STUN only; direct media may fail on restrictive NAT. No paid TURN is configured or enabled.
- Fresh Android CI for the operator UI/viewer is pending. No build PASS is claimed yet for FM-10.
- This is a human-operated viewer path, not proof of GPT-6/ChatGPT runtime control. Physical two-device pairing, video, gesture, STOP and revoke E2E tests remain mandatory. Added ARM-only ABI filters (`arm64-v8a`, `armeabi-v7a`) to remove unused x86 native WebRTC libraries. Android Build run `46363564088` completed SUCCESS on commit `ee559775e226e1c4741f442650ab074d3124e39e`; the latest Android Build run `46364065596` also completed SUCCESS after the credential-registry changes and provisioner syntax check. Latest standalone artifact ID `15351433049`; extracted APK size 22,333,648 bytes; SHA-256 `d1fcc53272ac74e6deeb9d5eb56df55f963dbacbff99139ca740b61cd62ba6b1`. Worker validation `46364065648` and typecheck `46364065551` also passed.

## FM-05 — CI failure diagnosis and correction

- Exact-head Android Build run `46360285742` failed during Java compilation.
- Root cause: the bearer-policy integration edit in `RemoteControlRelayClient` removed the credential retrieval declaration and introduced an extra closing brace.
- Corrected by retrieving the token from the injected `RelayCredentials` provider inside the request worker, validating it, and only then constructing the Authorization header.
- Correction commit: `fa55f35222297c00874590d079c714a4778d498c`.
- The documentation-head run `46360298519` also failed because it contained the same broken source revision.
- Fresh Android Build run `46360494517` completed SUCCESS on corrected source commit `fa55f35222297c00874590d079c714a4778d498c`; `debug-build` job succeeded. The run uploaded standalone APK artifact `15350400554` (`tablet-remote-control-debug-apk`, 822,378 bytes as ZIP). This confirms compilation and unit-test workflow success, not runtime or end-to-end remote-control readiness.

## FM-04 — credential storage hardening

| Round | Scope | Result |
|---|---|---|
| 01 | Add Android Keystore AES-256-GCM credential storage | PASS in source; Android device verification pending |
| 02 | Centralize printable-ASCII bearer token policy | PASS in source |
| 03 | Reject control characters, whitespace, non-ASCII and out-of-range tokens | PASS in source tests; CI pending |
| 04 | Verify encrypted payload shape and GCM authentication on read | PASS in source; device tamper test pending |
| 05 | Clear malformed or unauthentic stored credential fail-closed | PASS in source |
| 06 | Require successful preference removal before key deletion | PASS in source |
| 07 | Validate credential again immediately before HTTP Authorization header use | PASS in source |
| 08 | Ensure no credential values appear in errors or logs | PASS by source inspection; runtime log audit pending |
| 09 | Keep provisioning out of the app until authenticated owner UI exists | PASS; intentionally not provisioned |
| 10 | Rebuild both APK modules and execute unit tests | PENDING fresh CI after FM-04 commits |

## Remaining release blockers — do not represent as complete

1. The relay Worker is not deployed; D1 migration is not applied; no real relay URL is configured.
2. No Android Keystore-backed credential provider or secure in-app provisioning flow is wired.
3. Owner configuration, pairing creation, operator fingerprint display, explicit local approval UI, and command polling are implemented in source; live relay and physical approval verification remain pending.
4. The command poller and allow-listed TAP/SWIPE/BACK/HOME/RECENTS dispatcher are implemented in source with local lease/sequence/expiry checks; CI passes, but physical-device verification is pending.
5. STOP/REVOKE UI, relay calls, local guard transitions and service teardown are wired in source; their physical two-device end-to-end behavior is not yet verified.
6. A consent-gated WebRTC screen-video sender, separate signaling contract, and authenticated operator viewer/answerer now exist in source and pass CI. Proven media connectivity and a physical stream test are still missing.
7. Existing audio WebRTC is not screen video and is not a ChatGPT operator interface.
8. No proof exists that the actual ChatGPT runtime can view the tablet stream and issue approved commands.
9. No physical APK installation, Android permission exercise, real pairing, screen-stream test, or end-to-end device test has been performed.

## Security and cost boundaries

- MediaProjection requires Android's own consent dialog. No silent capture or consent bypass.
- Accessibility must be enabled manually by the device owner. No window-content retrieval is requested.
- Capture runs as a foreground service with an ongoing notification.
- The relay client fails closed on missing credentials and uses HTTPS only.
- The relay Worker stores control metadata only; it does not transport screen pixels.
- A disconnected tablet cannot receive STOP/REVOKE instantly; the future device agent must enforce short polling, lease expiry, and fail-closed behavior.
- No Cloudflare resource was created or modified, no D1 migration was applied, no Worker was deployed, and no paid TURN/API/service was enabled.
- Do not merge, deploy, migrate, provision credentials, enable permissions, or activate paid infrastructure without explicit authorization.

## Release gate

Call this a working remote-control product only after the standalone APK is installed on the physical tablet, pairing is authenticated and locally approved, the tablet streams screen video to a compatible authenticated operator, bounded commands are executed only during the approved lease, and STOP/REVOKE are demonstrated end-to-end. GPT-6/ChatGPT operator compatibility must be separately demonstrated; a browser viewer alone is not proof of ChatGPT control.
