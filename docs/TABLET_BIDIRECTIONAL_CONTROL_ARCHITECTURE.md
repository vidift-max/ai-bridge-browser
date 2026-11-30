# Tablet Bidirectional Control — Architecture Decision (271–280)

**Status:** implementation audit and relay safety guard complete; end-to-end control remains BLOCKED.  
**Scope:** move from architecture-only work toward an implementable tablet-only route while honoring the prohibition on Cloudflare as relay/transport.

## 1. Executive decision

The repository already contains Android components for:
- a read-only GitHub Contents command inbox;
- bounded command validation, pairing, lease, replay protection and Accessibility dispatch;
- a MediaProjection-consented WebRTC screen sender and viewer;
- HTTPS signaling metadata clients.

However, the current repository's only checked-in signaling server implementation is the Cloudflare Worker under `cloudflare/remote-control`. The Android WebRTC sender depends on a signaling endpoint, and the project README explicitly says no ChatGPT Live integration exists. No non-Cloudflare signaling/broker endpoint, hosted GPT-6 screen retrieval tool, or physical tablet session has been proven.

**Decision:** preserve the existing Android/WebRTC work, but do not activate it through Cloudflare. The Android relay URL validator now rejects known Cloudflare-managed host suffixes before credentials are attached. A different signaling/broker path and a supported GPT-side retrieval/control path are still required.

## 2. Existing implementation audit

| Capability | Repository evidence | Decision |
|---|---|---|
| Command inbox | `GitHubCommandInboxClient` performs fixed-host HTTPS GET only | Reuse; keep read-only |
| Command execution | `RemoteCommandPoller` and `RemoteAccessibilityService` support allow-listed actions | Reuse only after local owner approval and coordinator/UI integration |
| Session safety | pairing, lease, sequence/replay guard, one-use owner confirmation | Reuse |
| Screen capture | `ScreenWebRtcSender` uses Android MediaProjection consent and sends a video-only WebRTC track | Reuse after signaling route is replaced/approved |
| Screen signaling | `RemoteScreenSignalingClient` sends/polls HTTPS signaling metadata | Existing generic client is not itself a safe deployed service |
| Relay backend | checked-in implementation is `cloudflare/remote-control/worker` | Not permitted for this mission |
| GPT-side control/view | no ChatGPT Live/custom tool integration is implemented or proven | BLOCKED |

## 3. Change made in rounds 271–280

`RemoteControlRelayConfig.normalizeHttpsBaseUrl` now rejects known Cloudflare-hosted endpoint suffixes:
- `cloudflare.com`
- `cloudflareaccess.com`
- `workers.dev`
- `pages.dev`
- `trycloudflare.com`
- `cfargotunnel.com`

The validator also normalizes host matching case and trailing dot. Regression tests cover direct and nested Cloudflare hostnames. This is a guard against accidental use of known Cloudflare-managed relay hosts; it cannot identify a custom domain proxied through Cloudflare, so a future non-Cloudflare endpoint still requires ownership and infrastructure verification.

## 4. Required route forward

1. Keep GPT-to-tablet command delivery through the existing GitHub connector publication path and the tablet's separate read-only Contents credential.
2. Do not add write permission to the command credential.
3. Select a non-Cloudflare signaling/broker host only after confirming it is available, affordable at zero mandatory cost, and accessible from the ChatGPT side.
4. The tablet must use a distinct, owner-provisioned identity for any receipt path. No credential is created or requested in this batch.
5. Screen pixels must remain peer-to-peer WebRTC or use a private, authenticated, expiring transfer route. No public screenshots or permanent URLs.
6. A supported ChatGPT-side tool/connector must retrieve the screen or establish the peer connection. A browser tab or GitHub connector alone does not establish this.
7. Only then wire the existing session coordinator into an owner UI and test on the physical tablet.

## 5. Rejected shortcuts

- Cloudflare Worker, Tunnel, Pages, R2, or Cloudflare-hosted relay as transport.
- Widening the tablet command token to write.
- Embedding broker secrets in the APK.
- Treating GitHub polling as a return channel.
- Claiming the WebRTC sender proves ChatGPT can view the tablet.
- Starting MediaProjection or Accessibility without explicit local consent.
- Deploying, provisioning credentials, installing APK, or incurring cost without explicit owner authorization.

## 6. Acceptance gates

- [x] Audit existing command, session, Accessibility, capture and WebRTC components.
- [x] Add a client-side guard rejecting known Cloudflare-managed relay hostnames.
- [x] Add regression tests for the hostname guard.
- [ ] Run and pass CI for the guard changes.
- [ ] Identify and verify a non-Cloudflare broker/signaling route.
- [ ] Prove a supported ChatGPT-side command and screen-retrieval integration.
- [ ] Wire the GitHub inbox coordinator into explicit owner UI.
- [ ] Add separate receipt identity, provisioning/revoke UI and bounded receipt transport.
- [ ] Physically test Android commands, screen consent, image return, STOP, expiry and offline behavior.
- [ ] Complete a zero-cost review and prove no unexpected billing.

## 7. Current truth and decision

**PASS:** repository audit; reuse boundaries; known Cloudflare-hosted relay rejection and regression tests added.  
**BLOCKED:** CI pending; non-Cloudflare signaling/broker; ChatGPT-side screen retrieval/control; receipt return; owner-UI wiring; physical Android tests.  
**NO-GO:** do not deploy the Cloudflare Worker, provision credentials, install APK, grant permissions, activate sessions, merge or claim bidirectional control.

No user action is required in this batch. No deployment, merge, installation, credential creation, permission grant, paid service, or Cloudflare resource change occurred.
