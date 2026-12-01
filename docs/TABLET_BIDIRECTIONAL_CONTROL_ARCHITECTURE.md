# Tablet Bidirectional Control — Architecture Decision (281–290)

**Status:** GitHub receipt transport foundation implemented; end-to-end Android/GPT control remains BLOCKED.
**Scope:** tablet-only communication using the GitHub connector already available in this ChatGPT session. No Cloudflare relay, external broker, computer host, or paid API.

## 1. Decision

**Selected initial route: hybrid GitHub control inbox + separate private receipt repository + Android-native consent-gated screen capture.**

The existing GitHub connector is already callable in this ChatGPT session. It can publish bounded command documents and retrieve receipt files. The tablet keeps a read-only token for the command inbox. A different token, scoped only to Contents: write on a dedicated private receipt repository, is used by the tablet to publish bounded acknowledgements and PNG snapshots.

The GitHub connector reads a returned PNG file as base64. The ChatGPT tool runtime can pass a PNG data URL to the model's image input. A synthetic 2×2 PNG data URL was successfully forwarded as an image in this session. This validates the model-side image handoff mechanism, not a real tablet screenshot or the complete GitHub image retrieval path.

This is a request/response and on-demand snapshot channel, **not live video or realtime remote desktop**. GitHub API rate limits, polling interval, repository visibility and file-size limits apply.

## 2. Comparison of five routes

| Route | ChatGPT compatibility in this session | Android | Server/cost | Latency | Image return | Decision |
|---|---|---|---|---|---|---|
| GitHub command inbox + separate receipt repo | Existing GitHub connector is available here; can write commands and read receipts if the connected identity has access | Native HTTPS; inbox token read-only, receipt token separate | No additional server; GitHub Free limits/rate limits apply | Poll interval + API round trips; not realtime | Bounded PNG file can be fetched as base64 and forwarded as an image | **SELECTED for first working milestone** |
| Self-hosted open-source broker/MCP | Requires a remote MCP connection supported by the active ChatGPT product/account; not callable automatically from this mobile chat | Android can initiate outbound HTTPS/WebSocket | Requires public always-on host, TLS, monitoring; zero-cost uptime not guaranteed | Low when always-on | Yes, if MCP returns image content | Not selected as first route |
| WebRTC + non-Cloudflare signaling | No connected ChatGPT-side WebRTC peer/tool exists in this session | Existing WebRTC sender/viewer can be reused | Requires signaling service; direct ICE may fail behind NAT; TURN can create costs | Potentially realtime | Yes | Deferred; more dependencies and NAT/TURN risk |
| Custom MCP server connected to ChatGPT | Official guidance says custom MCP setup is web-only; eligibility varies by plan/workspace. This account is Free and the current mobile chat has no custom MCP connection configured | Android can call a public MCP/broker | Public host or Secure MCP Tunnel; Responses API route requires API credentials and usage may cost | Tool-call latency | MCP can return image content if implemented | Not available as the immediate route |
| Hybrid GitHub + Android native | Uses existing GitHub connector for GPT-side calls and Android HTTPS APIs for device-side work | Native app handles pairing, allow-listed actions, MediaProjection consent | No additional service; private repositories and free-tier limits | Seconds/minutes depending on polling and user confirmation | On-demand PNG snapshots, not streaming | Same selected route; staged rollout |

## 3. Current ChatGPT capability boundary

- The GitHub connector is available to this conversation and can be used for repository operations.
- This is not proof that the connected GitHub identity already has access to a future private receipt repository; access must be verified when that repository exists.
- ChatGPT custom MCP server connections are documented as web-only, not mobile. Eligibility depends on plan/workspace. This account is Free, and no custom MCP server is connected to this conversation.
- ChatGPT Work Cloud Browser operates on a separate cloud computer and cannot access this tablet's local browser session or Android screen.
- OpenAI Responses API remote MCP is a developer integration, not an automatic bridge from this ChatGPT conversation. It would require a separate application/API credential and could incur usage charges, so it is not selected.

## 4. Implemented in rounds 281–290

New Android components:
- `GitHubReceiptCredentials`: separate credential interface; must not reuse the command inbox token.
- `AndroidKeystoreGitHubReceiptCredentials`: separate AES-256-GCM Android Keystore alias and private preferences namespace for the receipt token.
- `GitHubReceiptPolicy`: validates dedicated `receipts/` path, device identity, bounded JSON/PNG sizes, pairing/command IDs, sequence, timestamp and allow-listed result/error codes.
- `GitHubReceiptPublisher`: fixed-host HTTPS PUT-only publisher; unique immutable receipt paths; no GET, update, delete, arbitrary URL, command or relay operation. JSON fields are generated from an allow-list rather than accepting arbitrary caller JSON. PNG uploads require a fresh one-use `OwnerApprovedScreenCapture` capability.
- `OwnerApprovedScreenCapture`: one-use capability created only from an Android RESULT_OK MediaProjection consent result.
- `GitHubReceiptSettingsStore`: stores only non-secret destination settings.
- `GitHubReceiptPublisherFactory`: on-demand composition; it does not start polling or upload by itself.
- `GitHubReceiptPolicyTest`: target, identifier, result-code, size and PNG-signature regression tests.

The tablet's existing command inbox remains GET-only. Its token is not used for receipts.

## 5. Repository layout and credential separation

Recommended eventual setup:
- Private command repository: GPT-side connector writes one bounded command document; tablet token has Contents: read-only.
- Separate private receipt repository: tablet receipt token has Contents: write only on this repository; GPT-side connector has read access.
- Receipt paths: `receipts/<device-id>/<timestamp>-<random-id>.json` and `.png`.
- No screenshot in the public source repository.
- No token in the APK, logs, command document, or receipt.
- Receipt JSON contains only schema version, device ID, pairing ID, sequence, command ID, allow-listed result, allow-listed error code and timestamp. It must not contain page text, form values, URLs with secrets, credentials or arbitrary exception messages.

## 6. Image retrieval protocol

1. Android requests and receives explicit MediaProjection consent.
2. Android captures a single frame, bounds dimensions/bytes, encodes PNG and obtains a one-use upload capability.
3. Android uploads the PNG to the dedicated private receipt repository using the receipt-only credential.
4. GPT-6 reads the private PNG through the connected GitHub integration as base64.
5. The tool runtime converts the base64 to a `data:image/png;base64,...` image input for model vision.
6. The image is inspected only within the authorized session; files are not made public.

The image handoff helper was validated with a synthetic PNG. The Android capture-to-upload-to-GPT path has not yet been integrated or tested.

## 7. Remaining implementation and activation gates

- [ ] Wire receipt settings and credential provisioning/revoke into a local owner-authenticated Android screen.
- [ ] Wire `GitHubReceiptPublisherFactory` to the command result lifecycle.
- [ ] Extract bounded PNG pixels from MediaProjection in `ScreenCaptureService` and invoke upload only after explicit consent.
- [ ] Wire GitHub inbox coordinator into the explicit owner UI; preserve local STOP and default-disabled state.
- [ ] Confirm GitHub connector access to the dedicated private command/receipt repositories.
- [ ] Confirm the connector can publish the exact command schema and fetch a private PNG as base64.
- [ ] Physically test tablet polling, allow-listed action, receipt upload, image capture/upload, image viewing, STOP, revoke, expiry, replay, restart and offline behavior.
- [ ] Verify polling interval and GitHub API rate-limit budget for expected usage.

## 8. Safety and cost

- No Cloudflare Worker/Tunnel/Pages/R2 or Cloudflare-hosted transport.
- No public screenshot URLs.
- No shared token between command read and receipt write.
- No broad GitHub permissions or write access to the source repository.
- No arbitrary shell/code or unauthenticated listener.
- No automatic activation, installation, deployment, merge, credential provisioning, permission grant or paid service.
- GitHub free-tier use is subject to current limits and terms; no external server or paid API was added.

## 9. Current truth

**PASS:** existing connector availability in this conversation; synthetic PNG-to-model image handoff; separate receipt credential boundary; isolated Android Keystore store; bounded write-only receipt publisher; allow-listed receipt schema; non-secret settings store; Android code/test changes committed.
**BLOCKED:** owner UI/provisioning, wiring into command and screen capture lifecycle, private repo provisioning/access, CI for final HEAD, physical tablet test, and real screenshot retrieval.
**NO-GO:** do not install APK, provision tokens, grant Accessibility/MediaProjection, activate remote control, deploy, merge or claim end-to-end control.

No user action is required in this batch.
