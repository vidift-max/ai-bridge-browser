# Tablet Local Control — Rounds 151–160

Branch: `feat/tablet-local-control-foundation`  
PR: #268 (Draft, open, unmerged)  
Starting HEAD: `27401dd43452601e97a20217ffe4591325ab3a35`  
Implementation HEAD before this report: `0e61f7da75c7c963f6ae8f7f027e009d9307b0cf`

## Rounds

151. Re-audited the GitHub inbox `STOPPED` path. `GitHubCommandSourcePolicy` preserves the state, and `RemoteCommandPoller.handleResponse` rejects STOPPED with commands, calls the local session-stop path, stops polling, and terminates the guard. No missing STOPPED handling was found.
152. Added `GitHubInboxCredentialActivity` as a local-only credential management screen. It does not instantiate the inbox client, poll, start a session, enable the master switch, or grant Accessibility.
153. Required Android device-credential confirmation before storing/replacing or revoking a token. If the device has no secure screen lock, or Android cannot provide the confirmation intent, the operation is refused.
154. Marked the token field as password input, disabled autofill, disabled view-state persistence, enabled `FLAG_SECURE`, and clear the field and pending token after the operation and on Activity destruction.
155. Added presence-only status via `hasStoredCredential()`; it checks preference presence and does not decrypt or return the token.
156. Added local replacement/rotation and revocation operations using the existing dedicated AES-256-GCM Android Keystore store. Revocation removes the encrypted preference and dedicated key alias.
157. Added a local navigation button from the readiness screen to credential settings; readiness remains explicit that remote control is disabled and not operational.
158. Registered the credential activity as `exported=false`; the readiness activity remains the sole launcher. No new permission or exported network surface was added.
159. CI caught an ordering defect in the first UI commit: the new screen referenced `hasStoredCredential()` before the method commit landed. The missing method was added, subsequent builds for the corrected commits passed, and the input field was hardened against state restoration. This failure is retained in the record rather than hidden.
160. Rechecked the scope boundary: credential settings alone do not configure owner/repository/branch/path, instantiate the GitHub inbox client, wire it to the poller, or activate remote control. Connector publication/acknowledgement, safe screen/status return, and physical tablet validation remain blocked.

## Commits

- `090c123a2adceabb32fb3cc86f7dacf7c5397507` — owner-authenticated credential screen (initial CI exposed method-ordering defect).
- `d271ef79c2ebf64c7862454ecae9b919fb956538` — presence-only credential status method.
- `b255141106172321c2578a5a89f27b10b0ab06ff` — non-exported manifest registration.
- `98511499a3dbb235888aaa4bfe7169f41af73f48` — readiness-screen navigation.
- `a8887a9eb3cfd955b2cc88e2dc9ac69f812b65d5` — prevent token field state persistence and clear on destruction.
- `0e61f7da75c7c963f6ae8f7f027e009d9307b0cf` — make credential screen scrollable on smaller displays.

## CI evidence

- Android Build #2411 and #2412: **FAILURE** on initial commit `090c123...` because `hasStoredCredential()` had not yet landed.
- Android Build #2413, #2414, #2415, #2416, #2417, #2418: **SUCCESS** on corrected commits through `a8887a9...`.
- Android Build #2419 (PR event for `a8887a9...`) and #2420 (push for `0e61f7d...`) were pending at report authoring; do not treat them as PASS until completed.

## Decision

**PASS:** local credential settings foundation, owner device-credential confirmation, Keystore-backed storage/revocation integration, UI isolation, manifest isolation, and corrected commit builds.

**BLOCKED / NO-GO:** real token provisioning, activation, polling, GPT-6 command delivery, tablet screen/status return, physical-device behavior, and Cloudflare navigation. No token was requested or provisioned. Do not install for operational use, enable Accessibility, or enable remote control based on this checkpoint.

No merge, deployment, paid service, broad write token, public listener, Cloudflare change, reset, or force-push was performed.
