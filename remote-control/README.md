# Tablet Remote Control — Foundation

Status: DESIGN + FOUNDATION ONLY. Not enabled, not paired, not remotely accessible.

## Goal

Provide an explicit-consent remote-assistance channel for the user's own Android tablet. The tablet remains the security boundary: remote control is disabled by default and every session requires local approval.

The first implementation target is AI Bridge Browser on Android. It must support:

- live session status;
- optional screen streaming only after Android MediaProjection consent;
- pointer/tap gestures through Android AccessibilityService only after the user enables the service;
- explicit session approval/revocation;
- short-lived pairing codes;
- command audit trail;
- immediate local emergency stop;
- no stored Android password or Cloudflare password;
- no unattended control by default.

## Security boundaries

1. Remote control is OFF by default.
2. Pairing is initiated on the tablet.
3. A human on the tablet approves the remote session.
4. Pairing codes expire quickly and are single-use.
5. Session tokens are scoped to one tablet and one session.
6. Commands are allow-listed; arbitrary shell commands are never accepted.
7. Screen capture is separately authorized by Android MediaProjection.
8. AccessibilityService is separately enabled by the user in Android Settings.
9. Leaving AI Bridge Browser pauses remote automation.
10. The tablet has a persistent emergency STOP control.
11. Cloudflare is a relay/control-plane candidate, not a trusted device identity.
12. No production deployment is implied by this repository foundation.

## Planned components

- Android agent: receives authenticated, allow-listed control commands.
- Relay API: Cloudflare Worker + D1 for pairing/session metadata only.
- Browser control panel: HTTPS web UI for the user.
- Optional screen transport: WebRTC or another end-to-end encrypted media channel.
- Audit: immutable session/command records without screen contents by default.

## Explicit non-goals

- hidden control;
- bypassing Android security prompts;
- bypassing another app's authentication;
- collecting passwords, OTPs, private keys, or secrets;
- arbitrary remote shell;
- persistence after the user revokes access;
- automatic deployment to Cloudflare.

## Current state

This directory contains the protocol and security boundary only. Android service implementation, relay endpoints, screen transport, pairing UI, tests, and deployment are still pending.
