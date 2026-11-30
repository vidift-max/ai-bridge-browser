# Android relay client and local approval — 10-round implementation report

## Scope and safety boundary

This change connects the Android local safety console to the existing authenticated pairing relay. It implements metadata exchange and a deliberate local approval step only.

It does **not** poll or execute remote commands, enable Accessibility, capture the screen, start MediaProjection, establish WebRTC, deploy Cloudflare Workers, apply D1 migrations, or create credentials. The app remains fail-closed for actual remote control.

## Ten implementation rounds

1. **Relay endpoint configuration** — Added a separate HTTPS relay URL setting; it does not overwrite the AI-PHONE registry URL.
2. **Transport validation** — Rejects cleartext HTTP, embedded credentials, query strings, and fragments.
3. **Credential reuse** — Reads the existing Android Keystore-backed AI-PHONE bearer credential; no token is displayed or logged.
4. **Bounded HTTPS client** — Added asynchronous requests, connect/read timeouts, no-cache headers, bounded response size, and safe user-facing errors.
5. **Pairing creation** — Tablet owner can request a one-use code and receives the server-provided 120-second expiry.
6. **Pairing-code handling** — Code is displayed locally for deliberate sharing; it is not persisted. The pairing ID is stored locally to support status/approval actions.
7. **Pending-request polling** — Tablet can ask the relay whether a separately authenticated operator claimed the code; only a partial operator fingerprint is displayed.
8. **Explicit local approval** — A confirmation dialog is required. Only its positive action calls the relay approval endpoint; the local session manager is marked ACTIVE only after server confirmation.
9. **Local STOP/REVOKE** — Local session state is stopped/revoked immediately; server invalidation is attempted asynchronously. If the network is unavailable, the UI states that server confirmation is pending.
10. **Regression coverage and evidence** — Added HTTPS URL validation tests in a pure Java configuration class so JVM tests do not initialize Android Handler/Looper state. The first CI attempt exposed that test-environment issue; the validator was separated from the Android networking client and the workflow was rerun.

## Important limitations

- The relay URL is not yet deployed or configured by this change.
- The D1 migrations remain unapplied.
- No physical tablet test has been performed.
- The app does not yet retrieve or execute queued commands. The existing Android accessibility execution path is not wired to network data.
- Screen sharing and WebRTC are not implemented.
- If the tablet is offline, a server-side STOP/REVOKE cannot be delivered immediately; the server lease remains bounded by its existing 10-minute expiry.
- The Android in-memory session manager intentionally fails closed after process death; a new local approval is required.

## Validation criteria

PASS only if the Android unit-test job and debug APK assembly both succeed. This does not constitute a live relay, physical-device, or remote-control validation.

## Operational restrictions

No merge, deploy, D1 migration, secret creation, paid-plan activation, or permission enablement was performed. PR remains draft and unmerged.
