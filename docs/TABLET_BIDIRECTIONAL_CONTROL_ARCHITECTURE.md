# Tablet Bidirectional Control — Architecture Decision (271–280)

**Status:** repository audit and Cloudflare relay guard PASS; end-to-end control remains BLOCKED.
**Scope:** tablet-only control without Cloudflare as relay/transport.

## 1. Executive decision

Reusable Android components already exist for:
- read-only GitHub Contents command inbox;
- bounded command validation, pairing, lease, replay protection and Accessibility dispatch;
- MediaProjection-consented WebRTC screen sender and viewer;
- HTTPS signaling metadata clients.

The only checked-in signaling server implementation is the Cloudflare Worker under `cloudflare/remote-control`. The Android WebRTC sender requires signaling, and project documentation confirms no ChatGPT Live integration. No non-Cloudflare broker, ChatGPT-side screen retrieval tool, or physical tablet session is proven.

**Decision:** preserve existing Android/WebRTC work but do not activate it through Cloudflare. The Android relay URL validator rejects known Cloudflare-managed host suffixes before credentials are attached. A different signaling/broker path and supported GPT-side retrieval/control path remain necessary.

## 2. Existing implementation audit

| Capability | Repository evidence | Decision |
|---|---|---|
| Command inbox | `GitHubCommandInboxClient` uses fixed-host HTTPS GET only | Reuse; remain read-only |
| Command execution | `RemoteCommandPoller` and `RemoteAccessibilityService` support allow-listed actions | Reuse after owner UI/session integration |
| Session safety | pairing, lease, sequence/replay guard, one-use owner confirmation | Reuse |
| Screen capture | `ScreenWebRtcSender` uses Android MediaProjection consent and video-only WebRTC | Reuse after approved signaling route |
| Screen signaling | `RemoteScreenSignalingClient` exchanges HTTPS signaling metadata | Client alone is not a deployed service |
| Relay backend | checked-in implementation is `cloudflare/remote-control/worker` | Prohibited for this mission |
| GPT-side control/view | no ChatGPT Live/custom tool integration is implemented or proven | BLOCKED |

## 3. Rounds 271–280 implementation

`RemoteControlRelayConfig.normalizeHttpsBaseUrl` rejects known Cloudflare-hosted suffixes: `cloudflare.com`, `cloudflareaccess.com`, `workers.dev`, `pages.dev`, `trycloudflare.com`, and `cfargotunnel.com`. Host matching handles case and trailing-dot variants. Regression tests cover direct/nested hosts.

This is a guard against known Cloudflare-managed hostnames, not proof that a custom domain is not proxied through Cloudflare. Any future endpoint requires ownership and infrastructure verification.

## 4. Route forward

1. Retain GPT-to-tablet command delivery through the existing GitHub connector publication path and the tablet's separate read-only Contents credential.
2. Never broaden the command credential to write.
3. Select a non-Cloudflare signaling/broker route only after verifying zero mandatory cost and ChatGPT-side accessibility.
4. Use a separate owner-provisioned identity for receipts; no credential was created in this batch.
5. Keep screen pixels on private authenticated expiring transfer or peer-to-peer WebRTC; no public screenshots or permanent URLs.
6. Require a supported ChatGPT-side tool/connector to retrieve frames or establish the peer connection.
7. Only then wire the coordinator into explicit owner UI and test on the physical tablet.

## 5. Rejected shortcuts

- Cloudflare Worker, Tunnel, Pages, R2 or Cloudflare-hosted relay as transport.
- Widening the tablet command token to write.
- Embedding broker secrets in the APK.
- Treating GitHub polling as a return channel.
- Treating WebRTC sender code as proof ChatGPT can view the tablet.
- Starting MediaProjection or Accessibility without explicit local consent.
- Deployment, credential provisioning, APK installation or cost without owner authorization.

## 6. Acceptance gates

- [x] Audit existing command, session, Accessibility, capture and WebRTC components.
- [x] Add a client-side guard rejecting known Cloudflare-managed relay hostnames.
- [x] Add regression tests for the hostname guard.
- [x] Android Build push and PR checks passed for HEAD `9a07f0bea1b935a28e057bd28a54bef0fc5a08eb`.
- [x] Remote Control Relay Validation PR check passed for the same HEAD.
- [x] Cloudflare Worker Typecheck PR check passed for the same HEAD (validation only; no deployment).
- [ ] Identify and verify a non-Cloudflare broker/signaling route.
- [ ] Prove supported ChatGPT-side command and screen-retrieval integration.
- [ ] Wire GitHub inbox coordinator into explicit owner UI.
- [ ] Add separate receipt identity, owner provisioning/revoke UI and bounded receipt transport.
- [ ] Physically test Android commands, screen consent, image return, STOP, expiry and offline behavior.
- [ ] Complete zero-cost review and prove no unexpected billing.

## 7. Current truth and decision

**PASS:** repository audit; reuse boundaries; known Cloudflare-hosted relay rejection; regression tests; CI for current code and report commits.
**BLOCKED:** non-Cloudflare signaling/broker; ChatGPT-side screen retrieval/control; receipt return; owner-UI wiring; physical Android tests.
**NO-GO:** do not deploy Cloudflare Worker, provision credentials, install APK, grant permissions, activate sessions, merge or claim bidirectional control.

No user action is required now. No deployment, merge, installation, credential creation, permission grant, paid service or Cloudflare resource change occurred.
