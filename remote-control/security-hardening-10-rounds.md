# Remote-control security hardening — 10-round report

Branch: `feat/tablet-remote-control-security-hardening`
Parent: `f18e6e4ed6e269c8057bebcec417e8745dfa101a`
Status: implementation committed; CI result must be checked on GitHub Actions.

## Ten rounds

1. **Command identity** — reject empty/oversized command and session identifiers.
2. **Sequence integrity** — require positive sequence numbers and strictly increasing order.
3. **Command lifetime** — cap command validity to 30 seconds and reject invalid time windows.
4. **Session lifetime** — cap a pending/active session to ten minutes.
5. **Session-bound expiry** — reject commands whose expiry exceeds the approved session expiry.
6. **Foreign-session isolation** — a command carrying another session ID is rejected without expiring or stopping the valid local session.
7. **Payload schema** — require exact key sets for TAP/SWIPE and empty payloads for global actions.
8. **Coordinate/duration bounds** — enforce normalized finite coordinates and integer swipe duration between 50 and 10,000 ms.
9. **Mutable-data isolation** — defensively copy command payload maps; stop active session when the accessibility service is interrupted or destroyed.
10. **Regression automation** — add tests for approval, replay, ordering, foreign-session denial, expiration, TTL, malformed IDs, exact payload schema, defensive copy, STOP and revoke; add a dedicated GitHub Actions workflow for this branch.

## Evidence boundaries

- This is Android-side validation hardening only.
- No pairing relay, internet endpoint, screen capture, WebRTC, browser remote panel, or cloud deployment is included.
- The AccessibilityService remains disabled unless the tablet owner explicitly enables it in Android Settings.
- No MediaProjection permission prompt is started.
- A passing CI build would prove only unit tests and debug APK assembly, not live control on the physical tablet.
- No merge, release, installation, or remote session activation is authorized by this work.

## Remaining gates

- Verify GitHub Actions result for the latest branch head.
- Review Android service lifecycle and consent UX on a physical test device.
- Implement an authenticated pairing relay and explicit local pairing/approval UI.
- Implement MediaProjection consent and a separate secure screen transport.
- Add rate limits, short-lived pairing codes, revocation propagation and end-to-end tests before any deployment.
