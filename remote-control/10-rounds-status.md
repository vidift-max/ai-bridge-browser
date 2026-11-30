# 10 Rodadas — Status

1. **Threat model** — defined relay-compromise and local-consent boundaries.
2. **Session state machine** — OFF/PAIRING/WAITING/ACTIVE/STOPPED/EXPIRED/REVOKED.
3. **Command envelope** — session, expiry, sequence and typed payload.
4. **Replay protection** — monotonic command sequence per session.
5. **Freshness validation** — command expiry and bounded clock skew.
6. **Payload validation** — normalized coordinates and bounded swipe duration.
7. **Android Accessibility foundation** — TAP/SWIPE/BACK/HOME/RECENTS/STOP allow-list.
8. **Screen-capture boundary** — MediaProjection foreground-service placeholder; no capture starts automatically.
9. **Android registration** — manifest/service configuration added; remote control remains disabled until local setup.
10. **Unit-test foundation** — approval, replay, wrong-session, expiry and coordinate validation tests added.

## Result

The security/control core is implemented as a foundation only.

**PASS:** architecture can be extended without granting hidden access.

**BLOCKED:** live remote control is not active; no pairing server, WebRTC stream, Cloudflare deployment, AccessibilityService user enablement, or MediaProjection approval has occurred.

**No secrets are stored in source.**
