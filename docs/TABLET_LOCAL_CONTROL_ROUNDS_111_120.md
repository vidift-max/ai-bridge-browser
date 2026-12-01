# Tablet Local Control — Rounds 111–120

Date: 2026-11-30  
Repository: `vidift-max/ai-bridge-browser`  
Branch: `feat/tablet-local-control-foundation`  
PR: #268 (OPEN, DRAFT, not merged)

## Round 111 — Close prior CI verification

Verified Android Build runs #2380 and #2381 for commit `f03577c6204383486bcecc914700aaf67f3b56f2`: both completed SUCCESS. Verified Android Build runs #2382 and #2383 for report checkpoint `72e76324e09bde44a3cf7814592cf2982082951d`: both completed SUCCESS. Those workflows run the Android unit-test task and build/upload both debug APKs.

## Round 112 — Verify current GitHub REST API version

Checked the official GitHub REST API version page. `2026-03-10` is currently supported; `2022-11-28` remains supported through 2028-03-10. Retained the existing pinned API version. Sources: https://docs.github.com/en/rest/about-the-rest-api/api-versions and https://github.blog/changelog/2026-03-12-rest-api-version-2026-03-10-is-now-available/.

## Round 113 — Audit repository and branch input validation

Found that owner/repository values and branch refs accepted a broader character set than required. This was not an arbitrary-host vulnerability because the API host is fixed, but stricter validation reduces malformed paths and ref confusion.

## Round 114 — Restrict owner and repository segments

Updated `GitHubCommandInboxConfig` to accept only bounded GitHub-style owner/repository segments and reject dot-only segments.

## Round 115 — Restrict branch refs

Added bounded branch validation, rejecting traversal-like values, repeated/leading/trailing separators, whitespace, control/non-ASCII characters and ref metacharacters.

## Round 116 — Restrict inbox paths

Added a 512-character maximum and rejected leading/trailing/repeated separators, traversal markers, backslashes, control/non-ASCII characters, query and fragment delimiters. The API host remains a fixed constant and each path segment is percent-encoded.

Commit: `f057f58423e090ebc2c95b4ce15c07ed8943cda9`.

## Round 117 — Add regression coverage

Extended `GitHubCommandInboxConfigTest` for empty/repeated path segments, leading/trailing slash, unsafe branch refs, query/fragment injection, and existing traversal/credential cases.

Commit: `edbb5db48a03d05998efaacfc12d0af72c4cd4b1`.

## Round 118 — Re-audit credential storage

Confirmed an Android Keystore-backed encrypted credential implementation exists for the legacy relay path. It encrypts bearer material with AES-GCM and stores ciphertext in private SharedPreferences. This is not yet a GitHub-specific provisioning workflow, rotation UX, or an activation gate. No credential was requested or provisioned.

## Round 119 — Reconcile app wiring and safety boundary

Confirmed the launcher remains the readiness screen. The legacy owner console is non-exported and not launcher-accessible. The GitHub inbox adapter is not yet wired into owner-selected UI/session startup; no claim of operational GitHub control is made. Do not enable it by bypassing the readiness gate.

## Round 120 — Final decision and CI

**PASS (prior verified checkpoints):**
- Android Build #2380 and #2381 succeeded for `f03577c`.
- Android Build #2382 and #2383 succeeded for `72e76324`.
- GitHub API version pin is supported.
- GitHub inbox configuration now has stricter owner/repository/ref/path validation with regression tests.

**PENDING CI:** New commits `f057f58` and `edbb5db` require a fresh Android Build tied to the resulting HEAD.

**BLOCKED / NO-GO (operation):**
- GitHub credential provisioning/storage/rotation has not been wired for the inbox.
- Owner-selected GitHub control mode is not wired into the app.
- Connector-side command publication/acknowledgement and private control-repository boundary are not proven end-to-end.
- Tablet-to-GPT screen/status return is not implemented.
- No physical tablet tests or actual GPT-6 control have occurred.

No APK installation, Accessibility grant, token provisioning, merge, deployment, public listener, paid infrastructure, reset or force-push occurred. GitHub is transport only; Cloudflare remains destination only.
