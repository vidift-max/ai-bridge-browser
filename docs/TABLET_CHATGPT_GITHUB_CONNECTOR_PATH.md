# GPT-6 ↔ Tablet Companion — Connector Path

## Decision

The first supported external connector path is **GitHub Connector → private GitHub command inbox → Android companion**.

This is not Cloudflare transport. Cloudflare remains only a destination website that the approved Android operator may navigate to.

GitHub's repository-contents API supports reading a file with a fine-grained token limited to **Contents: read**. The Android adapter uses only that GET operation and does not expose an arbitrary URL or write capability.

## Required topology

GPT-6 / supported GitHub connector
→ private control repository
→ bounded JSON command document
→ Android companion read-only inbox client
→ existing strict command validator
→ owner-approved Accessibility executor

The control repository must be separate from the public application source. Commands must never be placed in a public repository.

## Credential boundary

The Android side receives a dedicated read-only credential for the private control repository. It must not have write, workflow, administration, or repository-management permission.

The credential is not hard-coded, committed, logged, or displayed by the readiness screen.

No credential is provisioned by this commit.

## Command boundary

The GitHub inbox is only a transport adapter. It does not authorize commands.

Every command must still pass the existing local validator and session guard:
- exact command envelope;
- strong bearer/session policy;
- UUID identifiers;
- monotonic sequence;
- short expiry;
- strict TAP/SWIPE payloads;
- owner-only STOP/master-switch lifecycle;
- Accessibility service present;
- local remote-control switch enabled.

A malformed, expired, replayed, or unverifiable command remains fail-closed.

## Current implementation

Added:
- `GitHubCommandInboxConfig`
- `GitHubCommandInboxClient`
- configuration regression tests

The client:
- uses only `https://api.github.com`;
- accepts only a repository owner/name, branch, and bounded path;
- rejects path traversal and arbitrary hosts;
- follows no redirects;
- uses bounded connection/read timeouts;
- bounds the response and decoded command document;
- reads only;
- never writes to GitHub;
- never logs the bearer token;
- returns safe generic errors.

## Remaining gates

This resolves the **connector-path design block**, but it does not yet claim operational tablet control.

Still required:
1. Wire the inbox client into a command-source interface used by the poller.
2. Define a single-command/sequence publication protocol so stale GitHub commits cannot be replayed.
3. Establish a secure owner provisioning flow for the read-only credential.
4. Establish a safe tablet → GPT screen/status return path; this must not use a public repository or unrestricted upload token.
5. Run Android CI for the new code.
6. Test on the physical tablet.
7. Verify STOP/revoke/restart/offline behavior.
8. Only after those gates, perform the first real Cloudflare navigation test.

## Cost

No paid service, TURN server, Cloudflare Worker/D1, Render service, or other billable infrastructure is required by this design.
