# Tablet Local Control — audit and engineering rounds 21–30

Date: 2026-11-30
Repository: `vidift-max/ai-bridge-browser`
Branch: `feat/tablet-local-control-foundation`
PR: #268 (Draft; intentionally not merged)

## Scope and evidence boundary

These ten rounds are a repository/code audit and architecture-gate exercise. They do not claim physical tablet testing, a working ChatGPT connector, or end-to-end control. The audit read the branch's Phase 2 plan, architecture decision, and current `MainActivity.java`. The prior Android Build run associated with protocol commit `af5925fedff58405a501692e1b813181ed9698b4` is run `46383979511`, conclusion `success`; it is not evidence that later code or physical operation passed.

## Ten rounds

### Round 21 — Reconfirm target and non-goals
Confirmed Cloudflare is only a destination UI, never the control transport. No Worker, D1, public relay, paid TURN, or billable hosting is authorized.

### Round 22 — Re-read Phase 2 acceptance gates
Confirmed the plan requires connector reachability to be proven before choosing loopback, LAN, or gateway transport. A hosted ChatGPT conversation cannot reach Android localhost/private LAN merely because an APK opens a socket.

### Round 23 — Inspect actual owner entry point
Read `tablet-remote-control/src/main/java/com/vidiftmax/tabletremotecontrol/MainActivity.java`. The current activity still imports and initializes `RelaySetupStore`, `AndroidKeystoreRelayCredentials`, `RemoteControlRelayClient`, and `RemoteCommandPoller`.

### Round 24 — Inspect visible setup semantics
The activity's initial status text explicitly tells the owner that a relay must be deployed and a valid HTTPS URL configured. This contradicts the intended Cloudflare-independent runtime and must be removed from the target owner UX.

### Round 25 — Inspect pairing and approval flow
The current activity retains relay-backed pairing, approval polling, and relay session handling. Do not present this path as the new local companion pairing flow.

### Round 26 — Check screen-delivery assumptions
The architecture/Phase 2 plan records that `ScreenCaptureService` captures and discards frames, while `ScreenVideoService` remains relay/WebRTC-oriented. There is no evidence of frames reaching GPT-6.

### Round 27 — Check command-source assumptions
Existing accessibility primitives do not establish a local authenticated command source. The protocol validator is only a validation primitive; it is not a transport, pairing mechanism, or command executor.

### Round 28 — Recheck security boundaries
Keep STOP, permission changes, pairing approval, and master enable/disable local-owner-only. No unauthenticated listener, public bind, arbitrary shell/code execution, arbitrary URL control, credential extraction, or hidden background control.

### Round 29 — Recheck CI evidence
Verified the repository associates run `46383979511` with commit `af5925fedff58405a501692e1b813181ed9698b4`; its reported conclusion is `success`. This proves only that the workflow passed for that commit. It does not prove that the current activity is relay-free or that the tablet can be controlled.

### Round 30 — Decision and next safe action
Decision: **NO-GO** for installing this APK as a GPT-6 remote-control solution, exposing a network listener, or claiming end-to-end operation.

Next implementation slice, once connector reachability is proven: replace the misleading relay setup UI with an honest local readiness/owner-control screen; isolate the legacy relay runtime without deleting historical code; add static regression tests proving the new owner entry path has no relay dependencies. Only then proceed to owner pairing, consented bounded screen-frame delivery, and allow-listed commands.

## Status matrix

| Area | Result |
|---|---|
| Existing protocol validator / prior CI | PASS for the previously tested commit only |
| MainActivity free of relay dependencies | FAIL — relay imports, initialization and UX remain |
| Independent local pairing | NOT IMPLEMENTED |
| Local authenticated command transport | NOT IMPLEMENTED |
| Screen frames delivered to companion/GPT-6 | NOT IMPLEMENTED |
| Supported ChatGPT connector reachability | BLOCKED / not available in this session |
| Physical tablet end-to-end test | NOT RUN |
| Merge / deployment / paid service | NOT performed |

## Owner action

No installation, Android permission change, Cloudflare operation, credential entry, or payment is requested in this phase. Keep PR #268 Draft and unmerged.
