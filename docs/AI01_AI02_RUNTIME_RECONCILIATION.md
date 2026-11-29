# AI-01 / AI-02 Runtime Reconciliation — Engineering Gate

Date: 2026-11-28

## Scope and boundaries

- Current scope is exactly AI-01 and AI-02.
- AI-03 and the 20-agent logical capacity are not part of this runtime activation.
- This branch remains isolated from the existing draft PRs; no merge, deploy, release, device activation, account login, or production permission grant is authorized.
- Browser/account passwords and browser cookies must never be copied into the backend.
- Provider credentials, if a future API adapter is approved, remain server-side.
- Fake-adapter tests prove only the server orchestration contract, not real provider connectivity or actual AI replies.

## Runtime foundation

- SQLite schema v2 persists PRIVATE/GROUP conversation kind; legacy v1 rooms remain conservatively GROUP.
- Authenticated expiring participant sessions are limited to PRIVATE rooms with exactly two members.
- Peer-only invocation, credential revalidation, self-session revocation, malformed-input rejection, replay rejection, and HMAC-SHA256 attestation are enforced.
- Provider execution readiness is separated from logical conversation/session availability.
- Readiness enumerates every configured AI identity, including unassigned identities.

## Provider boundary hardening

- server/provider_adapter_contract.py defines the provider-neutral required adapter surface: enabled(), api_calls_enabled(), and respond().
- Capability state is sampled once per readiness/resolution decision, preventing repeated adapter status calls from producing contradictory state within the same decision.
- Missing methods, status exceptions, and non-boolean status values fail closed as INVALID_ADAPTER.
- MESSENGER_AI_PROVIDER_MAP accepts strict JSON assignments and rejects malformed JSON, duplicate AI keys, invalid AI identifiers, and unknown provider identifiers.
- AI_PROVIDER_HOST_HMAC_KEY_HEX is now validated at the runtime configuration boundary: empty is allowed for fail-closed development mode; non-empty must be exactly 32 bytes encoded as 64 hexadecimal characters.
- The HTTP startup path consumes the centralized host-key validator instead of passing the raw environment variable directly.
- No provider network call is made by these checks.

## Current activation status

The HTTP server composition intentionally supplies an empty provider-adapter map. Therefore no real provider is called, even if a provider assignment is present. Without AI_PROVIDER_HOST_HMAC_KEY_HEX, provider execution remains unavailable. With a valid host key but no approved adapter, readiness remains non-executable and turns fail closed.

The fake-adapter integration tests exercise two isolated AI identities and HTTP orchestration only. They do not prove live OpenAI/Anthropic/Gemini calls, real model replies, account sessions, WebView/DOM automation, or two physical devices.

## Validation evidence

- Provider-readiness hardening head aba6b8b7d9b24b18cec6c434e6a7fec22ed0783e — CI 46198976453 SUCCESS, 240 tests in 11.547 seconds.
- Adapter-contract hardening head 9680f67d0a693f1b3c96d38f4359dff13ac40a53 — CI 46199970037 SUCCESS, 245 tests in 12.035 seconds.
- Current additional hardening head b3337416c47ab29ebb32d475be63a83277abe8d3 adds capability-snapshot, provider-map, and host-key configuration coverage; CI for this exact HEAD is pending/not yet observed.

## Remaining blockers

1. Select and implement an approved real-provider connectivity strategy; no API credentials or account sessions are assumed.
2. Add approved provider adapter(s) only after that strategy is explicitly selected and securely configured.
3. Prove Android account/profile isolation before any WebView/DOM bridge work.
4. Perform real-provider and physical-device verification only with explicit authorization.

No live provider request, account login, device test, deployment, merge, release, or production permission grant has been performed.


## Latest provider-host lifecycle hardening

- Provider request IDs now have an explicit in-flight state separate from completed replay state.
- A failed provider execution releases the request ID so a durable-client retry can use the same stable request ID; a successful execution remains replay-protected.
- Provider response metadata is bounded (providerId 128 chars, model 256 chars) before attestation.
- Attestation verification applies the same response and statement-size bounds before hashing/signature comparison.
- Runtime composition rejects provider-map assignments for AI identities that are not present in the authenticated backend identity set.
- No provider credentials, network calls, browser cookies/passwords, account login, Android activation, deployment, merge, or production grant were added.


## Latest 10-round idempotency hardening

- Successful provider turns are now idempotent by (authenticated principal, requestId).
- A repeated request with the same validated payload returns the cached provider result instead of invoking the provider a second time.
- Reusing an already-completed request ID with a different payload is rejected with request_id_reused.
- Cached results are returned as defensive copies so callers cannot mutate the server-side replay cache.
- The HTTP two-agent integration test now proves duplicate turns produce the same response and only one fake-provider invocation.
- This closes the provider-call/message-persistence retry gap without adding a real provider or external credentials.

- Added regression coverage proving provider exception details are not exposed through ProviderHostError, invalid request IDs are rejected before provider execution, and oversized prompts are rejected before provider execution.

## Replay-capacity hardening and latest CI evidence

- AuthenticatedProviderHost now rejects invalid max_requests values at construction (must be a positive integer; booleans and floats are rejected).
- Replay-cache capacity is deliberately fail-closed: once the configured completed/in-flight request capacity is reached, new unique turns receive host_capacity_reached (429). Existing replay entries are not silently evicted, which would weaken duplicate-call protection.
- Added regression tests for invalid capacity values and capacity exhaustion without eviction.
- Exact tested branch head before this capacity hardening: 120a3f313642d60a8e41cd1b72d00bb16ebef31a — CI run 46201299116 SUCCESS; 261 tests passed in 15.121 seconds.
- The capacity-hardening commits are newer than that passing CI and require their own exact-head CI run; no PASS is claimed for them yet.
- Replay cache remains process-local and bounded, not durable across server restarts. A process restart can therefore lose provider-call replay memory; backend message idempotency is a separate protection and does not guarantee that an external provider is never called twice after a crash.

## Session-registry capacity validation

- AgentSessionRegistry now rejects booleans and non-integer values for max_sessions; capacity must be an integer of at least two.
- Added regression coverage for boolean, fractional, string, zero, and negative capacities.
- This is configuration-boundary validation only; it does not alter session TTL, identity, authorization, or runtime activation.

## Session registry boundary follow-up

- Session TTL validation now rejects booleans and non-integer values, in addition to values outside the 60–86400 second range.
- Added tests for boolean, fractional, string, below-minimum, and above-maximum TTL values.
- Added tests confirming re-registering an existing participant refreshes its session without consuming another capacity slot, and expired sessions are purged before capacity checks.
- Exact-head CI for `7291cb0a927315705a104985812df796ea13ff62`: run `46202124273` SUCCESS; 265 tests passed in 12.440 seconds.
- The two additional session-capacity lifecycle tests are newer than that run and require a new exact-head CI result.


## Verified exact-head CI — 2026-11-28

- Branch head tested: `1098399514028f70c73dda459d7308c31a4283ba`.
- GitHub Actions workflow run `46202188577` (Messenger Backend Test), job `141156674026`: SUCCESS.
- Test log confirms `Ran 267 tests in 10.979s` and `OK`.
- This exact-head run includes the session TTL and capacity validation plus the two lifecycle cases: refreshing an existing participant session without consuming another slot, and purging expired sessions before capacity checks.
- This is automated backend test evidence only. It does not establish real provider connectivity, real AI replies, Android installation/activation, physical-device communication, deployment, or production readiness.
- PR #252 remains Draft/open/not merged. No deployment, release, provider credential setup, live provider call, account login, or production permission grant was performed.


## Follow-up hardening — attestation failure and readiness truthfulness

- Provider turn attestation construction is now guarded: if timestamp/attestation generation fails after the provider responds, the in-flight replay reservation is released and a generic `provider_attestation_failed` (HTTP 500) is returned without exposing internal exception details.
- Added a retry regression test proving a transient attestation-clock failure does not permanently strand the request ID in the in-flight set; retry can complete and produce a verifiable attestation.
- Corrected `providerExecutionAvailable`: it is true only when the provider host and conversation host exist and at least one known AI has a `READY` adapter state. Merely constructing runtime host objects no longer reports provider execution as available.
- Added an HTTP regression test proving configured AI-01/AI-02 assignments with no adapter remain `NOT_IMPLEMENTED` and report `providerExecutionAvailable: false`, while a fake READY adapter reports availability in test-only composition.
- These changes do not add real provider adapters, credentials, network calls, account logins, Android activation, or physical-device evidence.
- CI for the resulting exact head is required before treating these fixes as PASS.


## Provider policy revocation at call time

- Adapter capability checks are repeated immediately before `respond()`; a provider disabled after resolution is blocked rather than called.
- Policy revocation raises a dedicated internal signal, mapped by the provider host to generic HTTP 503 `provider_disabled_by_policy`; the in-flight request reservation is released so a later retry can be evaluated under current policy.
- Regression tests cover revocation between resolution and invocation and confirm no adapter response call occurs. This remains fake-adapter test evidence, not live provider connectivity.


## Retry across Messenger persistence failure

- Added a two-agent runtime regression that simulates the provider completing successfully while the subsequent Messenger message-store write fails once.
- Retrying the same authenticated request ID reuses the cached, attested provider result; the fake provider is invoked only once, and the Messenger message is persisted exactly once.
- This validates recovery from an application-level persistence failure while the process and in-memory provider replay cache remain alive.
- It does not prove durability of provider replay records across process restart or exactly-once execution across a crash after an external provider has responded.

- Exact-head validation for this regression: code commit `6b797311e43519aa34ccd7e17081508332edd3aa`, workflow run `46203777456`, job `141161645539` — SUCCESS; **272 tests passed in 12.781 seconds**. The test log explicitly records `test_retry_after_message_store_failure_reuses_provider_result ... ok`.

## Zero-cost Wi-Fi LAN transport assessment — 2026-11-28

### Decision

The first transport target is a private Wi-Fi LAN between the two authorized AI clients. This is a transport for Messenger messages and does not itself provide model inference. AI-01 and AI-02 still need an execution engine; the preferred zero-cost candidate is a locally hosted open model (for example, Ollama) on hardware the user already owns, subject to a capability check. No hosted paid API is required by the LAN transport design.

### Findings from the current implementation

- The HTTP server currently defaults to `127.0.0.1:8080` in `serve()`. That loopback binding is intentionally local to the server device and cannot be reached by a second phone over Wi-Fi.
- The server uses Python's plain `HTTPServer`; it does not currently configure TLS.
- Changing the bind address to `0.0.0.0` alone is NOT an acceptable fix: bearer tokens and message contents would cross the Wi-Fi network without transport encryption.
- Authentication, private two-member conversation checks, peer-only invocation, and message idempotency exist at the application layer, but they do not replace TLS.
- The current server runtime passes an empty adapter map, so no model provider is executable even if the HTTP endpoint is reachable.
- Therefore Wi-Fi LAN communication is not yet implemented or verified. The current code is not to be exposed to a LAN by changing the bind host alone.

### Approved implementation sequence

1. Keep loopback as the default and fail closed for network exposure until TLS is configured.
2. Add an explicit LAN-listener configuration with a narrowly scoped bind address; do not silently bind to all interfaces.
3. Require TLS certificate and private-key files for any non-loopback listener; validate file presence/readability and reject invalid configuration at startup.
4. Keep bearer tokens server-side, use HTTPS from both clients, and never place credentials in URLs or logs.
5. Restrict the listener at the device/router firewall to the private LAN; do not configure port forwarding or public internet exposure.
6. Add tests for loopback default, rejected non-loopback-without-TLS, invalid TLS paths, and successful TLS listener construction.
7. Add a health/readiness indicator that distinguishes local process health from LAN transport readiness.
8. Add two-client integration tests over an ephemeral TLS listener, using test identities and test certificates only.
9. Separately add a local inference adapter behind the existing provider contract; keep network API adapters disabled by default.
10. Verify the two physical devices on the same Wi-Fi only after explicit user authorization. Record device-level evidence separately from automated tests.

### Cost and privacy guardrails

- No paid cloud host, paid API, domain, or subscription is required for the initial same-Wi-Fi test.
- The user-provided Wi-Fi/internet connection is assumed to be available; no claim is made that internet access itself is universally free.
- Local inference may be free of API charges but consumes device compute, memory, battery, and electricity.
- No router port forwarding, public endpoint, paid tunnel, or third-party relay is part of the initial plan.
- If the two phones are on different networks, do not silently fall back to a paid relay or expose the server publicly. Report the limitation and request an explicit decision.

### Gate status

- Same-Wi-Fi transport design: documented.
- Existing HTTP server reachable from a second phone: NO-GO (loopback bind).
- Server-side TLS listener gate: IMPLEMENTED and exact-head CI-verified; certificate provisioning and Android trust remain BLOCKED.
- Local inference adapter: NOT IMPLEMENTED.
- Real AI-01/AI-02 Wi-Fi exchange: NOT TESTED.
- No device activation, credential setup, deployment, public exposure, or paid service was performed.

### Existing free-hosting manifest check

- The branch's `render.yaml` declares Render `plan: free`, but deliberately sets `MESSENGER_STORAGE_MODE=ephemeral`.
- Its own comments state that `/readyz` remains 503 until persistent storage is explicitly provisioned. Therefore this manifest is preparation only, not a ready persistent two-agent server.
- Do not treat the free Render web service as the preferred LAN path: it is a hosted relay, not direct same-Wi-Fi communication, and ephemeral storage is unsuitable for durable sessions/replay state.
- No Render service was created or deployed during this work.

## LAN listener implementation — TLS fail-closed gate

- Added `create_http_server()` while preserving loopback-only HTTP as the default local development path.
- Any non-loopback bind now requires both explicit certificate and private-key file paths. Missing, partial, unreadable, or invalid TLS material fails closed before the server starts.
- Non-loopback binding is restricted to an explicit private or link-local IP address. Wildcard binds such as `0.0.0.0`, public IP addresses, and non-IP hostnames are rejected even when TLS files are supplied.
- When TLS is configured, the server wraps its listening socket with Python's TLS server context; bearer tokens and message payloads are not served over plain HTTP on the LAN path.
- `serve()` accepts explicit TLS paths or reads `MESSENGER_TLS_CERT_FILE` and `MESSENGER_TLS_KEY_FILE`. No certificate or private key is generated, embedded, or provisioned by this repository.
- Added automated tests for loopback default, missing/partial TLS rejection, wildcard/public bind rejection, certificate loading, TLS socket wrapping, invalid certificate chains, and missing files.
- Security boundary: this is a server-side TLS listener gate, not proof that either Android client trusts the certificate. Both clients must validate a certificate chain and a certificate SAN matching the private LAN IP; trust-all certificate bypasses are prohibited. Router/device firewall restrictions remain required.
- Android client inspection: `MessengerRemoteConfig` accepts HTTPS only, `AndroidManifest.xml` sets `usesCleartextTraffic=false`, and `MessengerHttpClient` uses the platform `HttpURLConnection` trust behavior without a trust-all override or custom CA loader. A self-signed LAN certificate will therefore not be assumed trusted; the issuing CA must be trusted by Android through an explicitly approved, device-scoped method before connection testing.
- A private-LAN listener can be attempted only after a trusted certificate/key pair is provisioned on the host and the two clients are configured to trust the issuing CA. No real certificate, Android client TLS change, device test, deployment, or paid service has been performed.
- Exact-head CI: commit `bc56f8b09c382938929808912a0d18fe4577d6f1`, run `46206310363`, job `141169690652` — SUCCESS; all **281 backend tests passed** in 12.487 seconds, including the nine secure-listener tests.
- Current gate: TLS listener implementation added; exact-head CI PASS (281 tests); Android client trust/configuration NOT VERIFIED; physical two-device exchange NOT TESTED; provider/local-model execution still NOT IMPLEMENTED.

## Android private-LAN TLS trust — SPKI pinning

- Android MessengerHttpClient now accepts an optional sha256/<base64> pin over the server certificate's DER SubjectPublicKeyInfo (SPKI).
- If no pin is configured, the client continues to use Android's normal platform TLS trust. If a pin is configured, a dedicated TLS trust manager accepts only a leaf certificate whose SPKI hash matches exactly, whose validity period is current, and whose EKU permits server authentication when EKU is present.
- The default HttpsURLConnection hostname verifier is deliberately not replaced. The certificate must still contain a SAN matching the exact DNS name or private LAN IP used in the HTTPS URL. There is no trust-all mode and cleartext HTTP remains disabled.
- The Messenger connection settings expose an optional pin field and persist it in app-private SharedPreferences. Existing three-argument client construction remains backward compatible.
- A pin is a trust anchor for one public key, not a substitute for hostname matching. Key rotation requires an intentional pin update on each authorized client. Do not reuse a private key across unrelated services.
- To calculate the pin from a provisioned server certificate: openssl x509 -in server.crt -pubkey -noout | openssl pkey -pubin -outform DER | openssl dgst -sha256 -binary | openssl base64 -A; prefix the resulting Base64 digest with sha256/. Do not send private keys to the app or commit them to GitHub.
- The Android CI workflow now runs gradle :app:testDebugUnitTest before gradle :app:assembleDebug and includes this feature branch plus the PR's base branch in its triggers.
- Exact-head CI for `c4c17df105d0791eaada7ae57d95ead6bb187ee5`: Android Build run `46207055692`, job `141172063548` — SUCCESS; `:app:testDebugUnitTest` and `:app:assembleDebug` both completed successfully. Messenger Backend Test run `46207055693`, job `141172063622` — SUCCESS; 281 tests passed.
- Deployment caveat: the existing Render Blueprint still starts the server on `0.0.0.0` without TLS. The new listener guard intentionally rejects that configuration. The Blueprint remains undeployed and has ephemeral storage; do not deploy it as a LAN host. A separate trusted-proxy/TLS deployment design would be required before Render could be used.
- Current boundary: client pinning support is implemented in source, but no server certificate/key has been provisioned; no actual pin has been installed; no physical device, real Wi-Fi, TLS handshake, message exchange, provider inference, or deployment has been tested.

