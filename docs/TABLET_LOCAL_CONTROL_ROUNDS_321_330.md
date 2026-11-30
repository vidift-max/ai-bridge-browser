# Tablet Local Control — Rounds 321–330

Date: 2026-11-30
PR: #268
Branch: feat/tablet-local-control-foundation

## Baseline audit (321)
- Starting PR HEAD: 8f9e944d11edf06684afdaf2601cdc31fa48a6d4.
- PR remains OPEN, Draft, unmerged.
- Baseline CI at starting HEAD: Android Build #2641 SUCCESS; Remote Control Relay Validation #297 SUCCESS; Cloudflare Worker Typecheck #226 SUCCESS.
- Confirmed the GitHub inbox coordinator existed but was not reachable from the readiness launcher.
- Confirmed the source repository is public and cannot be reused as the private command/receipt destination.
- Inspected repositories visible to the GitHub connector: no dedicated private command inbox or private receipt repository is provisioned. The two visible private repositories are unrelated and were not reused.

## Code changes in this batch
1. Added an owner-facing GitHub session activation Activity:
   - `tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/GitHubOwnerSessionActivity.java`
   - Generates an opaque UUID pairing ID for the owner to place in the private inbox document.
   - Requires Android device-credential confirmation for that exact pairing.
   - Issues the existing one-use OwnerCredentialConfirmation only after RESULT_OK.
   - Enables the local master switch only after owner confirmation.
   - Calls the existing GitHubInboxSessionCoordinator and existing receipt listener/publisher composition.
   - Local STOP terminates the poller and disables the master switch.
   - Session lease is capped at 10 minutes.
2. Registered the Activity as non-exported in AndroidManifest.xml.
3. Added a launcher/readiness button to open the GitHub pairing screen.
4. Added the allow-listed `GET_DEVICE_STATUS` command with an empty payload.
5. Adjusted session preflight so a read-only status command does not require Accessibility. Gesture commands still require a live AccessibilityService at execution.
6. Added regression tests for the status command and the status-only session preflight.

## Commits
- 4dcf836290219b625fc2290ac6331d6f81030e41 — status-only owner-approved session preflight.
- 89593de31c4e06a66b6ccf58d321e6bd99be7cbc — allow-listed GET_DEVICE_STATUS validation.
- 52949a44df23e8c470c68c8d79275dd8fe10b266 — poller status execution without Accessibility.
- 76521d0e10800d689d18c98d82771cf4dbef70c7 — owner-approved GitHub session Activity.
- 174329be66383f22af9e2c9f571b4177d1bdb1e9 — register non-exported Activity.
- af3a05e2041ff79020ad6a0801ccc5b0f9460ddc — readiness launcher integration.
- 4b19ec71a448850b7093dfdf36607ecdd59625f7 — status-only preflight regression test.
- e48da45812bae0d4355763065dffa71f173511bd — GET_DEVICE_STATUS regression tests.

## Round-by-round
- 321: PASS — audited HEAD, CI and exact integration points.
- 322: PARTIAL — existing fixed-host read-only inbox source/factory is reused; actual target/token not configured or authorized.
- 323: PARTIAL — existing independent write-only receipt publisher is reused; actual private destination/token not configured or authorized.
- 324: IMPLEMENTED — owner pairing Activity is now reachable from readiness; exact-pairing Android credential approval is required.
- 325: IMPLEMENTED — GET_DEVICE_STATUS validates with an empty payload and produces a bounded success receipt/status message.
- 326: IMPLEMENTED IN CODE — coordinator composes existing inbox poller and private receipt listener/publisher. Requires both destinations and credentials.
- 327: BLOCKED — no dedicated private command/receipt repositories are available to the connector, and no physical tablet session exists.
- 328: NOT RUN — only after 327 succeeds and Accessibility is locally granted.
- 329: NOT RUN — capture implementation exists, but no owner consent/physical capture/upload/retrieval was exercised.
- 330: BLOCKED — end-to-end acceptance criteria are not met.

## Security and scope
- No Cloudflare transport used or enabled.
- No token scopes expanded.
- No token, credential, private repository, Android permission or physical device was provisioned.
- No APK installed.
- No merge, deploy or infrastructure modification.
- No paid service or cost introduced.
- The new pairing Activity keeps control inactive until the owner explicitly confirms the exact pairing using Android's secure device credential. STOP remains local.

## Verification status
- Baseline HEAD CI was green as recorded above.
- New HEAD after source changes: e48da45812bae0d4355763065dffa71f173511bd.
- Android Build #2654: SUCCESS — unit tests, AI Bridge Browser debug APK build, standalone Tablet Remote Control debug APK build, and artifact uploads completed successfully.
- Cloudflare Worker Typecheck #231: SUCCESS (validation only; no Cloudflare transport).
- Remote Control Relay Validation #302: SUCCESS (validation only; no deployment).
- These checks validate compilation/tests only; they do not prove physical tablet or GPT-6 end-to-end operation.

## Remaining owner-side dependencies
1. Provision a dedicated private GitHub command repository with read-only Contents access for the tablet token and connector write access for GPT-6.
2. Provision a separate dedicated private receipt repository with a separate device token restricted to Contents write and connector read access for GPT-6.
3. Configure both repositories and credentials through the local Android setup screens.
4. Install the resulting APK only after the owner authorizes installation, then approve the displayed pairing ID locally.
5. Execute GET_DEVICE_STATUS and verify the receipt is retrieved by GPT-6.
6. Only then test Accessibility actions and real MediaProjection capture.
