# Tablet Local Control — Rounds 131–140

Date: 2026-11-30  
Repository: `vidift-max/ai-bridge-browser`  
Branch: `feat/tablet-local-control-foundation`  
PR: #268 (OPEN, DRAFT, not merged)

## Round 131 — Close rounds 121–130 CI

Verified Android Build #2390 and #2391 for test commit `2ba785db7270db297a688dc8fa17d1f2c1dd562a`: both **SUCCESS**. The new positive nested branch/path regression test is CI-verified.

## Round 132 — Verify report commit CI

Verified Android Build #2392 and #2393 for report commit `819ee1050a3498d2dc5854d717b322bc39028dec`: both **SUCCESS**.

## Round 133 — Re-audit credential architecture

Confirmed the existing `AndroidKeystoreRelayCredentials` is explicitly scoped to the legacy relay token and uses a relay-specific SharedPreferences file and Keystore alias. Reusing it for GitHub would blur credential boundaries, so the GitHub inbox now has a dedicated storage class and alias.

## Round 134 — Add dedicated GitHub token policy

Added `GitHubInboxCredentialPolicy` with bounded opaque-token syntax (20–512 printable GitHub-compatible ASCII characters) and fail-closed rejection of missing, short, long, whitespace, and non-ASCII values.

Commit: `b0bdb355c21ed056233cc40f70116f85d58dfda3`.

## Round 135 — Add dedicated Android Keystore storage

Added `AndroidKeystoreGitHubCredentials`, using a separate private preferences namespace, separate AES-256-GCM Android Keystore alias, random IV, authenticated encryption, and no plaintext persistence/logging. Storage and retrieval validate token syntax. Clear removes both the encrypted value and its dedicated key.

Commit: `a24c735550d45b8f0273a3b5ddded7a501d462a8`.

## Round 136 — Harden missing-key behavior

Decryption requires the existing Keystore key; it does not silently create a replacement key when an encrypted token exists but its key is missing. Invalid/corrupt stored material is cleared and retrieval fails closed. This behavior still requires physical Android/Keystore validation.

## Round 137 — Add credential-policy tests

Added JVM unit tests for valid bounded GitHub token syntax and rejection of missing, short, oversized, whitespace and non-ASCII values.

Commit: `7f7e9e50003e8d6b567048652edfd48c3076a9ce`.

## Round 138 — Fix GitHub Contents response size accounting

Found that a 128 KiB decoded JSON document expands to roughly 171 KiB when base64-encoded inside the GitHub Contents API response. The prior shared 128 KiB cap would reject a portion of documents that the decoded-document limit claimed to allow. Split the bounds: 192 KiB for the API response and 128 KiB for decoded command JSON.

Commit: `3b18d94884c7df84566fdae8db5c21d3d3eaf014`.

## Round 139 — Check current CI

Android Build #2390–#2393 are **SUCCESS** for the nested-path test and report commits. Android Build #2394–#2397 were started for the new credential policy, storage, tests and response-bound fix; at report time they were **IN PROGRESS**, so those changes are not yet CI-verified.

## Round 140 — Final decision

**PASS (previous checkpoints):**
- Rounds 121–130 test commit: #2390/#2391 SUCCESS.
- Rounds 121–130 report commit: #2392/#2393 SUCCESS.
- New GitHub credential policy, dedicated Keystore class, JVM tests and response-size fix have been committed.

**PENDING CI:** #2394–#2397 must complete successfully against latest commit `3b18d94884c7df84566fdae8db5c21d3d3eaf014` (or latest report commit).

**BLOCKED / NO-GO (operational control):**
- No owner-authenticated local UI to provision/rotate/revoke the GitHub token.
- The new Keystore store is not wired to the GitHub inbox client or a user-selected activation flow.
- No proof of GitHub connector-side publication/acknowledgement using a separate private control repository.
- No safe tablet-to-GPT screen/status return.
- No physical Android Keystore, tablet, Accessibility, STOP/revoke, lease, restart or offline test.
- No operational ChatGPT-to-tablet control claim.

No token was requested or provisioned. No APK was installed. No Accessibility grant, merge, deployment, public listener, arbitrary shell/code execution, broad write token, paid infrastructure, reset, force-push, or Cloudflare change occurred. GitHub remains transport only; Cloudflare remains destination only.
