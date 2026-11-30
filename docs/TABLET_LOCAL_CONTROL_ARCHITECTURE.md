# Tablet Local Control — architecture decision

Status: protocol foundation only; no GPT-6 connection is implemented.

## User goal
The Android tablet must be controllable by an authorized GPT-6 operator so the operator can inspect the screen, tap, type, scroll, and complete browser tasks such as Cloudflare setup. Cloudflare is the destination application, not the control transport.

## Explicitly rejected design
The standalone tablet-control APK must not require a Cloudflare Worker, D1 database, Cloudflare credentials, paid TURN, or Cloudflare deployment merely to control the tablet. Existing relay code is retained on its historical branch for reference and is not the target architecture for this work.

## Required components
1. Android executor — user-enabled AccessibilityService for allow-listed gestures and system navigation.
2. Consent-gated screen source — MediaProjection started only after Android's system consent dialog; capture must stop immediately on revoke, service loss, or owner stop.
3. Local companion transport — a separately reviewed local transport with explicit pairing, strong per-install secret, short command expiry, monotonic sequence, replay rejection, and a visible kill switch.
4. GPT-6 connector — a real ChatGPT tool/connector must be available to send commands and receive screen frames. An APK, local HTTP endpoint, or WebRTC session by itself does not give this ChatGPT conversation access to the tablet.

## Current milestone
LocalOperatorCommandValidator is a transport-independent validation primitive for a future paired local companion. It requires a URL-safe bearer of at least 32 characters, constant-time comparison, exact JSON keys and UUID identifiers, the next monotonic sequence, a 10-second command lifetime, 5-second clock skew, and strict gesture/navigation payloads. It rejects STOP and remote master-switch commands, which remain owner/local lifecycle controls.

It does not open a socket, expose the screen, pair a companion, or execute a command. It must not be represented as end-to-end remote control.

## Safety rules
- Default disabled; owner must explicitly enable Accessibility and screen capture.
- No shell execution, arbitrary code, arbitrary URLs, credential extraction, or hidden background control.
- Do not capture or transmit frames until the owner explicitly starts a visible session.
- Show a persistent notification and visible control indicator during active capture/control.
- A local stop/revoke action must work without network access.
- Never place bearer secrets in source control, logs, QR screenshots, or chat.
- No paid services or Cloudflare account changes as part of this milestone.

## Remaining blockers
- Implement and security-review a local companion transport and screen-frame delivery.
- Implement owner pairing and credential rotation for that local transport.
- Connect a supported ChatGPT tool/connector to the local companion. This requires an available ChatGPT integration surface; it cannot be fabricated by Android code.
- Test on the actual tablet: permission revocation, screen capture, touch, typing, app switching, reconnect, and kill switch.
- Only after those gates may the project claim GPT-6-operated tablet control.
