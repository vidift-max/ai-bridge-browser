# GitHub Private Channels — Setup for the first Android handshake

This setup is required for the first real GPT-6 ↔ Android command round trip. The source repository `vidift-max/ai-bridge-browser` is public and must not be used as either private channel.

## 1. Create two dedicated private repositories

The GitHub connector available to this ChatGPT session can read repository metadata and GET repository resources and can write files only inside already-accessible repositories. It does not expose repository creation, repository visibility changes, or collaborator/installation-permission administration. Therefore the owner must create these two repositories in GitHub:

- `ai-bridge-command-inbox` — **Private**
- `ai-bridge-private-receipts` — **Private**

Do not reuse the existing private repositories for unrelated projects.

In GitHub mobile/web:
1. Open GitHub and sign in to the owner account.
2. Tap **+** → **New repository**.
3. Create `ai-bridge-command-inbox`, choose **Private**, initialize with a README, and create it.
4. Repeat for `ai-bridge-private-receipts`, also **Private**.
5. In GitHub app/connector settings, authorize the connected GitHub integration to access these two repositories. Grant the connector Contents write on the command inbox and Contents read on the receipts repository. Do not grant organization-wide or unrelated repository access.

The connector must be able to publish the inbox JSON and retrieve receipt JSON/PNG. The connector currently cannot add itself to repositories; owner authorization is required.

## 2. Create separate fine-grained tablet tokens

Create two separate fine-grained personal access tokens, each limited to exactly one of the new repositories:

- Inbox token: only `ai-bridge-command-inbox`, **Contents: Read-only**.
- Receipt token: only `ai-bridge-private-receipts`, **Contents: Read and write**.

GitHub's fine-grained Contents permission is repository-scoped, not path-scoped or HTTP-method-scoped. The Android app's receipt publisher is restricted in code to a fixed GitHub host and bounded PUT-only receipt/PNG uploads; nevertheless, GitHub's token permission itself is broader than one file path or PUT. Keep the token repository-scoped, short-lived where practical, and do not reuse it elsewhere.

Never paste either token into this conversation, an issue, a commit, or an APK. Enter each token only into its corresponding owner-authenticated setup screen on the Android tablet. The app stores them separately using Android Keystore.

## 3. Configure the tablet

In **Tablet Remote Control → Local Control Readiness**:

1. Open **Configurar credencial de leitura do inbox**.
   - Owner: your GitHub owner login.
   - Repository: `ai-bridge-command-inbox`.
   - Branch: `v2-saas-alpha`.
   - Path: `inbox/AI-01.json`.
   - Save the target and separately store the inbox read-only token.
2. Open **Configurar canal privado de respostas**.
   - Owner: same GitHub owner login.
   - Repository: `ai-bridge-private-receipts`.
   - Branch: `v2-saas-alpha`.
   - Root: `receipts`.
   - Device ID: choose a stable opaque ID, e.g. `tablet_ai01_001` (8–64 letters, digits, underscore or hyphen).
   - Save the target and separately store the receipt token.
3. Return and open **Parear e aprovar canal GPT-6 ↔ GitHub**.
4. Copy the displayed Pairing ID. Do not approve until the command document is ready and the ID/device ID are checked.
5. The session begins only after Android's secure device-credential confirmation. It expires within 10 minutes. STOP and local revocation remain available.

Saving credentials alone does not start polling.

## 4. Exact first inbox document

Before local approval, GPT-6 prepares only this preflight document using the actual values supplied from the tablet. The command list must remain empty:

```json
{
  "state": "ACTIVE",
  "pairingId": "<PAIRING_ID_FROM_TABLET>",
  "deviceId": "<DEVICE_ID_CONFIGURED_ON_TABLET>",
  "commands": []
}
```

After the tablet shows the exact pairing as locally approved and the session as active, GPT-6 may publish the first command by replacing the empty list with exactly one command:

```json
{
  "state": "ACTIVE",
  "pairingId": "<APPROVED_PAIRING_ID>",
  "deviceId": "<CONFIGURED_DEVICE_ID>",
  "commands": [
    {
      "commandId": "<UUID>",
      "type": "GET_DEVICE_STATUS",
      "sequence": 1,
      "issuedAt": "<CURRENT_UNIX_EPOCH_SECONDS>",
      "expiresAt": "<ISSUED_AT_PLUS_AT_MOST_30_SECONDS>",
      "expired": false,
      "payload": {}
    }
  ]
}
```

- `pairingId` must exactly match the pairing approved locally on the tablet.
- `deviceId` must exactly match the receipt destination's configured logical device ID.
- `commandId` must be a UUID.
- `sequence` begins at 1 and increases by exactly one for each command in the session.
- Timestamps are real Unix epoch seconds. `expiresAt` must be after `issuedAt`, no more than 30 seconds after issuance, and within the approved lease. Never use example or fabricated timestamps in a live command.
- `GET_DEVICE_STATUS` requires an empty payload.
- The inbox document has exactly four top-level keys: `state`, `pairingId`, `deviceId`, `commands`.

The Android app reads only the configured fixed path. It does not create or modify the inbox.

## 5. First receipt

On success, the tablet publishes a bounded JSON receipt under the configured private `receipts/` root. The receipt includes the configured device ID, pairing ID, sequence, command ID, result and timestamp. GPT-6 then reads the receipt through the GitHub connector.

A successful CI build is not proof that this round trip occurred. PASS requires the physical tablet to receive and execute the command and GPT-6 to retrieve the resulting receipt.

## 6. Safety boundary

- No Cloudflare transport, relay, tunnel or broker.
- No shell or arbitrary code execution.
- No Accessibility action for the first status query.
- No MediaProjection until separately approved by the owner.
- No public repository for commands, receipts or screenshots.
- No merge, deploy, installation or permission grant is performed by this setup document.
