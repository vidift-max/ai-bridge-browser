# FM-02 — Standalone Tablet Remote Control: 10-round execution log

This application is a separate Android package and Gradle module. It is not part of AI Bridge Browser.

- Gradle module: `:tablet-remote-control`
- Application ID: `com.vidiftmax.tabletremotecontrol`
- Minimum SDK: 29
- Target SDK: 35
- Build task: `gradle :tablet-remote-control:assembleDebug`
- Artifact name in CI: `tablet-remote-control-debug-apk`

## Round-by-round evidence

| Round | Scope | Result |
|---|---|---|
| 01 | Independent Gradle module, namespace, application ID and launcher | PASS in source |
| 02 | Android MediaProjection system-consent request | PASS in source; device test pending |
| 03 | Foreground capture service, VirtualDisplay and ImageReader lifecycle | PASS in source; frame capture not physically verified |
| 04 | Explicit local STOP for capture service | PASS in source; device test pending |
| 05 | Accessibility permission remains user-controlled; settings opened only after tap | PASS in source |
| 06 | Gesture executor foundation and normalized coordinate validation | PARTIAL; no authenticated remote dispatcher |
| 07 | Unit tests for coordinate validation | Added; CI result pending for latest head |
| 08 | Pairing relay integration in this independent app | BLOCKED; existing relay client still belongs to Browser module and must be ported with credential provisioning |
| 09 | Screen transport and operator viewer | BLOCKED; local capture is not screen streaming; audio WebRTC is not a video channel |
| 10 | End-to-end remote operation, STOP/REVOKE, Cloudflare workflow and physical validation | BLOCKED pending rounds 08–09, deployment authorization, installation and real-device testing |

## Security boundaries

- MediaProjection is requested through Android's system consent dialog. No silent capture or consent bypass.
- Capture runs as a foreground service with an ongoing notification.
- Current capture milestone drains and closes ImageReader frames; it does not inspect, save, or transmit pixels.
- Accessibility is not enabled automatically. The user must explicitly enable the service in Android Settings.
- Accessibility configuration does not request window-content retrieval.
- The current gesture method is not connected to a network command queue.
- STOP terminates the local capture service. A complete remote STOP/REVOKE protocol is not yet implemented in this module.
- No Cloudflare resources were created or modified. No D1 migration or Worker deployment was performed.
- No paid TURN, hosted relay, or paid API was enabled.

## Release gate

Do not describe this APK as a working remote-control solution until the standalone app can pair securely, stream screen frames to an authenticated operator, receive bounded commands, execute them only while the local session is approved, and demonstrate immediate STOP/REVOKE on a physical device. The operator side must be proven compatible with the actual ChatGPT runtime before claiming GPT can directly operate the tablet.


## FM-03 — Relay integration foundations (next 10 implementation rounds)

| Round | Scope | Result |
|---|---|---|
| 01 | Port relay HTTPS client into the standalone package | PASS in source |
| 02 | Credential-provider boundary; no hardcoded or logged bearer token | PASS in source; secure provider not wired |
| 03 | HTTPS-only origin validation and redirect rejection | PASS in source; unit tests added |
| 04 | Create one-time pairing and claim code client calls | PASS in source |
| 05 | Local-confirmation-only approval API method | PASS in source; no UI wired |
| 06 | Poll approval, status and command queue APIs | PASS in source |
| 07 | STOP and owner REVOKE client calls | PASS in source |
| 08 | Strict TAP/SWIPE/system-command payload validation | PASS in source; unit tests added |
| 09 | Local pairing, lease, expiry, sequence and replay guard | PASS in source; unit tests added |
| 10 | Automated validation suite and fresh APK build | CI pending for latest head |

### Explicitly not complete
The Worker is still undeployed, the D1 migration remains unapplied, and no device credential has been provisioned. The new client is not yet wired to the app UI or a polling loop. The AccessibilityService does not receive or execute network commands. Screen frames are not streamed. No ChatGPT operator viewer or compatible tool path has been validated. The newly added tests must pass CI before this milestone can be called verified.
