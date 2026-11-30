# Tablet Bidirectional Control — Architecture Decision (261–270)

**Status:** DESIGN ONLY — implementation and activation remain NO-GO  
**Scope:** establish a safe two-way architecture for the Android tablet and hosted GPT-6 without widening the command token, treating Cloudflare as transport, or introducing an unapproved paid service.

## 1. Executive decision

The existing GitHub Contents inbox is a one-way command mailbox. It is suitable only for bounded command delivery after local owner approval. It is not a complete remote-control channel.

The next architecture must have three independently controlled planes:

1. **Command plane:** GPT-6 publishes a bounded command document to a dedicated private command repository. The tablet reads it with a fine-grained, read-only credential.
2. **Receipt plane:** the tablet sends small, redacted execution receipts to a different private results destination using a distinct device identity. The command credential must never gain write access.
3. **Screen plane:** screen frames travel through an authenticated, short-lived upload/download path with explicit Android MediaProjection consent. A screen frame must never be embedded in a command, log, commit message, or public URL.

A receipt repository by itself does not complete the screen plane or provide continuous coordination. No currently verified connector path gives this tablet a persistent, authenticated screen-return channel. Therefore **real GPT-6 control remains NO-GO** until the complete end-to-end path and physical tests exist.

## 2. Trust boundaries

| Component | May do | Must not do |
|---|---|---|
| Hosted GPT-6 / connected GitHub integration | Publish bounded command documents; inspect authorized receipts when asked | Obtain tablet credentials; bypass local owner approval; assume background polling |
| Private command repository | Store short-lived command documents | Store secrets, screenshots, arbitrary scripts, or results |
| Tablet command client | HTTPS GET only; validate pairing, sequence, expiry and lease | POST/PUT/PATCH/DELETE; follow redirects; fetch arbitrary URLs |
| Android owner UI | Pair, approve exact session, enable/disable, revoke, grant capture consent | Allow remote activation or remote re-grant of permissions |
| Tablet receipt client | Send bounded, schema-validated, redacted receipts to a separate destination | Write to the command repository; upload credentials or screen pixels |
| Screen-transfer component | Upload/download only session-scoped, size-limited frames after explicit consent | Expose a public bucket, persistent bearer URL, generic proxy or arbitrary file transfer |
| Cloudflare website | Be a browser destination after explicit navigation approval | Act as command relay, broker, tunnel or screen store |

## 3. Command plane — keep current least privilege

- Keep the tablet inbox credential fine-grained and **Contents: Read-only** for one dedicated private command repository.
- The command repository is separate from application source and results storage.
- GPT-side publication must use an authorized GitHub connector identity; no token or server secret is placed in the APK.
- Each command remains bound to the exact approved pairing, monotonic sequence, short expiry, allow-listed action and active local lease.
- The tablet continues to accept only HTTPS GET from the fixed GitHub API host, with redirects disabled and bounded response/timeouts.
- A GitHub write token must never be added to the command client as a shortcut.

## 4. Receipt plane — isolated candidate, not yet approved for implementation

A possible low-cost text-only interim is a **second dedicated private results repository** with a separate fine-grained device credential. That credential would be scoped only to that repository and only the minimum repository content permission required to create/update receipt files. It must not have access to the command repository, source repository, Actions, administration, organizations, or unrelated repositories.

This is still a write-capable credential and carries repository-wide content-write risk. Before implementation it requires:
- an owner-facing provisioning, rotation and revoke UI;
- a separate Android Keystore alias and private preference namespace;
- a per-device identity and exact pairing binding;
- atomic receipt naming and replay/idempotency rules;
- strict schema, byte-size and rate limits;
- redaction by construction (no tokens, passwords, page text, cookies, URL query secrets or personal data);
- local STOP that disables receipt sending as well as command execution;
- documented recovery for lost/revoked credentials.

A receipt is metadata only. Suggested fields: protocol version, device pseudonymous ID, pairing ID, command ID, sequence, result enum (ACCEPTED, COMPLETED, REJECTED, STOPPED, FAILED), bounded error code, and timestamp. No free-form page text or screenshot bytes. Do not treat a commit appearing in the results repository as proof that the command was physically executed; only an app-generated receipt after the Android dispatch callback may report that the action was accepted, and even that is not proof of the intended visual outcome.

**Decision:** keep this as a candidate for a later text-only milestone. Do not add a write credential or UI now; it would not solve screen return or continuous coordination.

## 5. Screen plane — separate authenticated transfer

The screen plane needs a dedicated transfer service or broker that:
- issues a short-lived, pairing-bound upload capability after local owner consent;
- accepts only a fixed image format, bounded dimensions and strict byte limit;
- rejects arbitrary paths, content types, redirects and oversized bodies;
- stores frames privately and expires them quickly;
- gives GPT-side retrieval a separately authenticated, short-lived read capability;
- never stores long-lived service secrets in the APK;
- records only redacted metadata in receipts;
- stops capture and invalidates transfer capabilities immediately on local STOP, revoke, lease expiry, permission loss or app background policy.

Android MediaProjection consent must be explicit and visible for each capture session as required by Android. The user must be able to stop capture locally. No screenshot capture or upload may start automatically on pairing, app launch, receipt polling or command arrival.

A GitHub repository is not approved as the screen transport: repository content is not an appropriate private, expiring frame store, and the current connector/tool path has not demonstrated reliable visual retrieval of private binary artifacts.

## 6. Why the obvious shortcuts are rejected

| Shortcut | Decision | Reason |
|---|---|---|
| Change tablet command token to Contents: Write | **REJECT** | Breaks least privilege and lets a compromised tablet alter command documents |
| Put a server/API secret in APK | **REJECT** | Extractable client secret; cannot be trusted |
| Use Cloudflare as relay/tunnel/storage | **REJECT** | Cloudflare is only the browser destination in this project |
| Publish screenshots publicly or use permanent URLs | **REJECT** | Leaks private screen content |
| Treat GitHub polling as real-time duplex control | **REJECT** | Polling is one-way; no return channel or persistent coordinator is proven |
| Use a free-tier hosted service without explicit cost review | **REJECT** | Free tiers can sleep, impose limits or begin billing; no unexpected spend |
| Open an unauthenticated tablet listener | **REJECT** | Exposes the device and bypasses the trust boundary |

## 7. Required end-to-end sequence

1. Owner opens the tablet app and explicitly starts a pairing flow.
2. Tablet displays a pairing challenge; hosted-side operator confirms the exact device/pairing through an authenticated channel.
3. Owner approves that pairing with Android device credential. Local master switch and Accessibility remain independently required.
4. GPT-6 publishes one bounded command to the private command repository.
5. Tablet polls via read-only GET, validates all fields and executes only the allow-listed action while the lease is valid.
6. Tablet emits a minimal receipt through the separate receipt plane; no receipt is accepted as proof of visual success.
7. If visual inspection is required, owner explicitly starts MediaProjection; the screen plane uploads a short-lived private frame and returns a one-use retrieval capability.
8. GPT-6 retrieves the frame through a supported authenticated connector/tool path and reports what it can actually observe.
9. Owner STOP/revoke works offline, terminates execution and capture, invalidates capabilities, and prevents automatic restart.

If any step is unsupported, the session must remain disabled rather than silently falling back to a weaker channel.

## 8. Acceptance gates before implementation

- [ ] A supported hosted GPT-6 connector can publish commands to the dedicated command repository.
- [ ] A supported hosted GPT-6 path can retrieve tablet receipts without tablet credentials.
- [ ] A broker or transfer service can deliver private screen frames to a supported GPT-side retrieval path.
- [ ] Command, receipt and screen identities are separate and scoped.
- [ ] No long-lived server secret is embedded in the APK.
- [ ] Owner UI supports explicit consent, rotation and revoke for each capability.
- [ ] STOP works offline and invalidates all active local capabilities.
- [ ] Threat review covers stolen device, leaked receipt token, replay, stale callbacks, screenshot leakage, network loss and service outage.
- [ ] Automated tests cover schema, limits, expiry, replay, pairing mismatch, STOP and revoke.
- [ ] Physical Android tests prove capture consent, action behavior, visible status and offline STOP.
- [ ] Cost review proves the chosen route has no mandatory paid service or unexpected billing.

## 9. Current implementation truth

Implemented in the repository: a read-only GitHub command client, strict command document validation, pairing/lease/replay checks, one-use owner approval proof, local master switch and local fail-closed behavior.

Not implemented/proven: Android UI wiring for the GitHub inbox coordinator, tablet-to-GPT receipts, authenticated screen return, persistent hosted coordinator, physical tablet execution, APK installation, credential provisioning, Accessibility grant, or end-to-end GPT-6 control.

## 10. Decision for rounds 261–270

**PASS — architecture and trust boundaries documented.**  
**BLOCKED — no verified safe screen-return/broker path and no proven continuous hosted coordinator.**  
**NO-GO — do not wire the GitHub inbox into active owner UI, provision write credentials, enable capture, install the APK, or claim remote control.**

No user action is required at this stage. No merge, deployment, Cloudflare change, paid service, token creation, permission grant or device installation is authorized by this design document.
