# Tablet Local Control — Rounds 161–170

Branch: `feat/tablet-local-control-foundation`  
PR: #268 (Draft, open, unmerged)  
Starting HEAD: `a0cd6ba909c42728700fb41510d2686726d8a54b`

## Rounds

161. Audited the existing target configuration boundary. The GitHub API host remains fixed in the client; no user-supplied URL, host, port, scheme or redirect target was introduced.
162. Separated non-secret inbox target data (owner, repository, branch, file path) from the bearer token. Target settings never contain or serialize the token.
163. Extracted reusable target validation into `GitHubCommandInboxConfig.validateTarget`, so the local settings UI can validate configuration without manufacturing a placeholder credential.
164. Added `GitHubCommandInboxSettingsStore` in a dedicated private SharedPreferences namespace. It stores only owner/repository/branch/path and uses synchronous commit confirmation.
165. Added owner, repository, branch and path fields to the local credential/settings screen, with prefill of previously saved valid settings.
166. Added local Android device-credential confirmation before saving target settings. Validation happens before the authentication prompt; invalid values are rejected without persistence.
167. Added local owner confirmation before clearing target settings. Clearing the target does not revoke or modify the separate Keystore token.
168. The settings store revalidates values when loading. If persisted data is malformed, it clears that target settings namespace and returns no configuration (fail closed).
169. Added JVM regression coverage for valid nested branch/path targets and invalid traversal, query and repeated path segments, without requiring a token.
170. Re-audited the activation boundary: settings save/load/clear does not instantiate `GitHubCommandInboxClient`, create a `GitHubCommandSource`, start `RemoteCommandPoller`, approve a pairing/lease, enable the master switch, grant Accessibility, or connect to GPT-6. Remote control remains disabled.

## Commits

- `688b0baaa2a1b823a5b8be0c3e4e3a8ce6173845` — reusable target validation.
- `ba4bbbaebabcd713e0bd4150350520e3eeba80f2` — non-secret local settings store.
- `f5cded255e18c2d90ca5d35cbdafd7c60ece0811` — target settings UI and owner-confirmed save.
- `05f6213ed8399cbdc0272721057e3f690770fe68` — owner-confirmed clear operation.
- `d2f3dfd62540a0481672d8abd88001cea045fa96` — target validation regression tests.

## CI evidence

- Android Build #2424 on `688b0ba...`: **FAILURE** because Maven Central returned HTTP 429 while resolving the existing WebRTC dependency; the failure occurred during dependency resolution, before unit tests.
- Android Build #2425 for the same commit: **SUCCESS**.
- Android Builds #2426/#2427 for `ba4bbba...`: **SUCCESS**.
- Android Builds #2428/#2429 for `f5cded2...` and #2430 for `05f6213...`: pending at report authoring; do not treat as PASS until complete.
- Android Builds #2431/#2432 for this test/report HEAD: pending at report authoring; do not treat as PASS until complete.

## Decision

**PASS:** target settings are separated from the secret token, validated, stored locally, and owner-confirmed for save and clear. Automated regression coverage was added for target validation.

**BLOCKED / NO-GO:** the settings and token are not yet composed into an active client configuration; no client/poller wiring, owner-approved pairing/session activation, connector publication/acknowledgement, tablet-to-GPT screen/status return, or physical-device testing is proven.

No token was requested or provisioned. No APK installation, Accessibility grant, activation, merge, deployment, paid service, Cloudflare change, reset, or force-push occurred. GitHub remains transport only; Cloudflare remains destination only.


## Final CI update

- Android Build #2424 — **FAILURE** from Maven Central HTTP 429 during dependency resolution (transient external rate limit; no test or source compilation failure was reported).
- Android Build #2425 — **SUCCESS** for `688b0ba...`.
- Android Builds #2426/#2427 — **SUCCESS** for `ba4bbba...`.
- Android Builds #2428/#2429 — **SUCCESS** for `f5cded2...`.
- Android Build #2430 — **SUCCESS** for `05f6213...`.
- Android Builds #2431/#2432 — **SUCCESS** for target validation tests `d2f3dfd...`.
- Android Builds #2433/#2434 — **SUCCESS** for report HEAD `edf9201...`.

All corrected implementation commits and the report commit passed both push and pull-request checks. The transient #2424 dependency-rate-limit failure remains visible in this record.
