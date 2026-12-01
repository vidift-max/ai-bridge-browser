# Tablet Local Control — architecture decision

Status: protocol foundation only; end-to-end GPT-6 control is NOT implemented.

## User goal
The Android tablet must be controllable by an authorized GPT-6 operator so the operator can inspect the screen, tap, type, scroll, and complete browser tasks such as Cloudflare setup. Cloudflare is the destination application, not the control transport.

## Explicitly rejected design
The standalone tablet-control APK must not require a Cloudflare Worker, D1 database, Cloudflare credentials, paid TURN, or Cloudflare deployment merely to control the tablet. The previous relay implementation is historical and must not be presented as the target architecture.

## Current repository audit (2026-11-30)
The PR branch has a clean history based on `feat/standalone-tablet-remote-control-apk`, but the app inherited relay-oriented runtime code from that base:

- `MainActivity` still constructs `RelaySetupStore`, `AndroidKeystoreRelayCredentials`, `RemoteControlRelayClient`, and `RemoteCommandPoller`.
- Its visible UI still asks the owner to configure a relay URL and AI credential, create a pairing code, poll relay approval, and start a relay-backed session.
- `ScreenVideoService` still requires a relay URL and pairing ID and creates `ScreenWebRtcSender`; it is not a local companion transport.
- `ScreenCaptureService` obtains MediaProjection frames but intentionally discards the pixels. It does not export or deliver frames.
- `RemoteAccessibilityService` supports approved tap, swipe, BACK, HOME, and RECENTS actions, but the currently inspected command path is coupled to the legacy relay poller. No local authenticated caller is implemented.
- The manifest declares the AccessibilityService and MediaProjection foreground services as non-exported; this is a useful boundary, not proof of a secure local transport.
- `LocalOperatorCommandValidator` is a transport-independent validation primitive only. It does not bind a socket, pair a companion, deliver screen frames, or execute commands.

Therefore the current APK is NOT yet Cloudflare-independent at the app-UI/runtime level, even though PR #268 documents the intended target architecture. This mismatch must be resolved before any readiness claim.

## Required components
1. Android executor — user-enabled AccessibilityService for allow-listed gestures and system navigation.
2. Consent-gated screen source — MediaProjection started only after Android's system consent dialog; capture must stop immediately on revoke, service loss, or owner stop.
3. Local companion transport — a separately reviewed transport with explicit pairing, strong per-install secret, short command expiry, monotonic sequence, replay rejection, and a visible kill switch.
4. GPT-6 connector — a real ChatGPT tool/connector must be available to send commands and receive screen frames. An APK, local HTTP endpoint, or WebRTC session by itself does not give this ChatGPT conversation access to the tablet.

## Transport decision
Do not implement an unauthenticated LAN listener, an internet-exposed control endpoint, or a localhost-only service and claim it connects to hosted ChatGPT. A local-only endpoint is not reachable from this cloud conversation by default. Any future transport must identify the actual connector execution location, network reachability, authentication, TLS/pinning strategy, pairing ceremony, revocation, and cost before implementation. No paid provider or public relay is authorized.

## Current protocol foundation
The validator requires a URL-safe bearer of at least 32 characters, constant-time comparison, exact JSON keys and UUID identifiers, the next monotonic sequence, a 10-second command lifetime, 5-second clock skew, and strict gesture/navigation payloads. It rejects STOP and remote master-switch commands, which remain owner/local lifecycle controls.

## Safety rules
- Default disabled; owner must explicitly enable Accessibility and screen capture.
- No shell execution, arbitrary code execution, credential extraction, or hidden background control.
- Do not capture or transmit frames until the owner explicitly starts a visible session.
- Show a persistent notification and visible control indicator during active capture/control.
- A local stop/revoke action must work without network access.
- Never place bearer secrets in source control, logs, QR screenshots, or chat.
- Do not navigate to or change Cloudflare settings until the owner explicitly asks and a working, approved control channel exists.
- No paid services or Cloudflare account changes as part of this milestone.

## Remaining blockers
- Remove or isolate relay-specific UI and runtime calls from the target standalone APK without destroying historical source history.
- Implement and security-review a real local companion transport only after the connector/network topology is decided.
- Implement owner pairing and credential rotation for that transport.
- Deliver screen frames to the authorized companion with bounded memory, explicit consent, and immediate teardown.
- Add safe text-entry support only after command policy and visible-screen context are reviewed.
- Connect a supported ChatGPT tool/connector to the companion. This requires an available ChatGPT integration surface; it cannot be fabricated by Android code.
- Test on the actual tablet: permission revocation, screen capture, touch, typing, app switching, reconnect, and kill switch.
- Only after those gates may the project claim GPT-6-operated tablet control.
