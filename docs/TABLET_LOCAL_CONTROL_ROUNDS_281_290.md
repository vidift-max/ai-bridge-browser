# Tablet Local Control — Rounds 281–290

Branch: feat/tablet-local-control-foundation
PR: #268 — OPEN, Draft, unmerged
HEAD at report creation: 30bb12c95a549b9b999d20941952e5739650da3b

## Ten-round execution record

1. 281 — ChatGPT capability audit: PASS. The GitHub connector is available to this conversation. Official OpenAI documentation says custom MCP connections are web-only and plan/workspace eligibility applies. This Free mobile session has no custom MCP server connected.
2. 282 — Architecture comparison: PASS. Compared GitHub inbox/receipt repositories, self-hosted MCP broker, WebRTC with independent signaling, custom MCP, and GitHub + Android hybrid.
3. 283 — Architecture decision: PASS. Selected GitHub command inbox plus a separate private receipt repository for the first functional milestone. No always-on server, Cloudflare relay, API usage charge, or second computer. This is asynchronous/on-demand, not realtime streaming.
4. 284 — Receipt transport: IMPLEMENTED. Added fixed-host HTTPS PUT-only publisher for immutable receipt files. No arbitrary URL, GET, update, delete, or command execution.
5. 285 — Receipt identity/data minimization: IMPLEMENTED. Added separate credential interface, isolated AES-256-GCM Android Keystore store, destination settings store, and allow-listed receipt fields. Receipt token is separate from read-only inbox token and intended only for Contents: write on a dedicated private receipt repository.
6. 286 — Screen image return: IMPLEMENTED / BLOCKED. Added one-use Android MediaProjection-consent capability and PNG upload path. PNG is bounded to 512 KiB and 1280×1280. A synthetic PNG data URL was forwarded to model vision in this session. Actual MediaProjection pixel extraction and tablet-to-GitHub-to-GPT path are not wired or tested.
7. 287 — Android integration: BLOCKED. Receipt publisher factory and settings store exist, but are not connected to owner UI, command result lifecycle, or ScreenCaptureService.
8. 288 — GPT-6 integration: PARTIAL / BLOCKED. GitHub connector is callable in this conversation. Future private receipt repository has not been provisioned or authorized for this connector. No persistent command polling or physical device session exists.
9. 289 — Tests: PENDING. Added JVM tests for receipt target, IDs, result/error allow-list, size bounds, PNG signature and dimensions. Final HEAD CI still in progress. Intermediate commit 452a23949a4604d8437d389c8ac74396f63baf2 failed because publisher landed before policy method; method was added in b73d7cd7491da46b4d6495b8bd7e635940d45ca4. Do not treat intermediate failure as final, and do not mark final CI green until final HEAD checks complete.
10. 290 — Final decision: BLOCKED / NO-GO for activation. Receipt transport foundation exists, but owner UI, screenshot extraction, private repo setup, end-to-end tests and physical tablet validation remain.

## Implementation commits

- 80347a1a5ae7c8718f19b7585acb8f29084c04b7 — separate receipt credential interface.
- 2528656c3ec15d0ed2004980adc9ab1507a61aaf — bounded receipt policy.
- 8ca0d466474d317b7b7477643da874d572db448d — fixed-host write-only receipt publisher.
- ba6e83c197c3d98d966306a7629f5af3ff1fb627 — isolated Android Keystore receipt credential.
- 452a23949a4604d8437d389c8ac74396f63baf2d — allow-listed receipt envelope generation.
- b73d7cd7491da46b4d6495b8bd7e635940d45ca4 — strict receipt field validation.
- b041403b8181c55c92c8eb461e8020abf48b4488 — receipt policy tests.
- 868b432e75559e40239da115ea0c8160f92c7405 — one-use screen-capture consent capability.
- 66bd1dab3af3085ea1e087e61374c547bb9b7ad2 — require one-use consent for PNG upload.
- 93320e02dc880a37f96c52d5ab732c3f254d5aeb — non-secret receipt destination settings.
- c96f7dde5b4669d794154109891350d411595a68 — on-demand receipt publisher factory.
- dd17dff6315468997925891b3207e78097d1c850 — defer credential decryption until upload.
- 93573067de9f843371ded4e2bb4ab61aaa497207 — PNG dimension bounds.
- 30bb12c95a549b9b999d20941952e5739650da3b — PNG dimension regression tests.

## Files added

- tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/remote/GitHubReceiptCredentials.java
- tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/remote/GitHubReceiptPolicy.java
- tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/remote/GitHubReceiptPublisher.java
- tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/remote/AndroidKeystoreGitHubReceiptCredentials.java
- tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/remote/OwnerApprovedScreenCapture.java
- tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/remote/GitHubReceiptSettingsStore.java
- tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/remote/GitHubReceiptPublisherFactory.java
- tablet-remote-control/src/test/java/com/vidiftmax/tabletremotecontrol/remote/GitHubReceiptPolicyTest.java
- Updated docs/TABLET_BIDIRECTIONAL_CONTROL_ARCHITECTURE.md.

## Selected protocol

- GPT-6 publishes command JSON using the connected GitHub integration.
- Tablet reads commands with its existing Contents: read-only token.
- Tablet publishes bounded allow-listed receipt JSON and consent-gated PNG frames to a separate private repository using a separate receipt token.
- GPT-6 reads receipt JSON or PNG through the GitHub connector. PNG base64 can be forwarded to model vision as an image data URL.
- This supports asynchronous command/ack and on-demand screenshots, not live streaming.
- Never put screenshots in the public source repository.

## Remaining gates

1. Owner-authenticated local UI to configure receipt repository and provision/rotate/revoke its separate token.
2. Wire receipt publisher to actual command result lifecycle.
3. Extract bounded MediaProjection pixels, encode PNG, and upload only after explicit owner consent.
4. Wire GitHub inbox coordinator into explicit owner UI while retaining local STOP and default-disabled state.
5. Create/authorize separate private command and receipt repositories; verify connected GitHub integration access.
6. Verify private PNG retrieval as base64 through GitHub connector.
7. Run final CI for HEAD 30bb12c95a549b9b999d20941952e5739650da3b.
8. Physically test Android command execution, receipt upload, image return, STOP, revoke, expiry, replay, restart and offline behavior.
9. Review GitHub API rate limits and confirm no additional service or paid API is required.

No user action is required now. No repository was created, no token was requested or provisioned, no APK installed, no Accessibility/MediaProjection permission granted, no service deployed, no Cloudflare resource changed, no merge performed, and no cost incurred.